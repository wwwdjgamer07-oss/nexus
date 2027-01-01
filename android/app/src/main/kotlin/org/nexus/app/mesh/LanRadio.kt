package org.nexus.app.mesh

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState

private const val SERVICE_TYPE = "_nexus._tcp"
/** Where a phone with Mesh Wi-Fi waits for the others. It cannot announce itself on its own hotspot. */
internal const val MESH_WIFI_PORT = 47_823
private const val MAX_TRACKED = 64
private val SEARCH = 10.seconds
private val PAUSE = 20.seconds

/**
 * Phones on the same Wi-Fi network, with or without internet. They announce a random token by
 * DNS-SD; the one with the lower token connects.
 */
class LanRadio(context: Context, private val mesh: Mesh, private val joined: Flow<LocalNetwork?>) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val nsd = context.getSystemService(NsdManager::class.java)

    /** Android looks up one service at a time. */
    private val resolving = Mutex()

    suspend fun run() = coroutineScope {
        val sessions = HashMap<LocalNetwork, Job>()
        combine(connectivity.wifi(), joined) { usual, joined -> setOfNotNull(joined, usual) }.collect { networks ->
            mesh.setState(Radio.Lan, if (networks.isEmpty()) RadioState.NoNetwork else RadioState.Searching)
            (sessions.keys - networks).forEach { sessions.remove(it)?.cancelAndJoin() }
            for (network in networks - sessions.keys) sessions[network] = launch { session(network) }
        }
    }

    private suspend fun session(local: LocalNetwork) = coroutineScope {
        val (network, own, router) = local
        // If this is the hotspot of a phone with Nexus, that phone is the router.
        if (router != null) launch {
            while (true) {
                if (mesh.hasRoom(Radio.Lan)) attempt { connect(InetSocketAddress(router, MESH_WIFI_PORT), network) }
                delay(PAUSE)
            }
        }
        val token = newToken()
        // Only on this network's address, not on mobile data.
        val server = ServerSocket(0, 8, own.address)
        launch { mesh.host(server, Radio.Lan, network) }
        val announcement = NsdServiceInfo().apply {
            serviceName = token
            serviceType = SERVICE_TYPE
            port = server.localPort
            if (Build.VERSION.SDK_INT >= 33) setNetwork(network)
        }
        val registered = CompletableDeferred<Unit>()
        val registration = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                registered.complete(Unit)
            }

            override fun onRegistrationFailed(info: NsdServiceInfo, error: Int) {
                registered.completeExceptionally(IOException("announcing failed: $error"))
            }

            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, error: Int) = Unit
        }
        val connecting = ConcurrentHashMap.newKeySet<String>()
        nsd.registerService(announcement, NsdManager.PROTOCOL_DNS_SD, registration)
        try {
            registered.await()
            while (true) {
                search { found ->
                    val theirs = found.serviceName
                    if (theirs.length == token.length && token < theirs && mesh.hasRoom(Radio.Lan) &&
                        connecting.size < MAX_TRACKED && connecting.add(theirs)
                    ) {
                        launch {
                            try {
                                attempt { join(found, network, own) }
                            } finally {
                                connecting.remove(theirs)
                            }
                        }
                    }
                }
                delay(PAUSE)
            }
        } finally {
            quietly { nsd.unregisterService(registration) }
        }
    }

    /** One short search. Each one reports everybody again, so lost connections are retried. */
    private suspend fun search(onFound: (NsdServiceInfo) -> Unit) {
        val started = CompletableDeferred<Unit>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) {
                started.complete(Unit)
            }

            override fun onStartDiscoveryFailed(type: String, error: Int) {
                started.completeExceptionally(IOException("search failed: $error"))
            }

            override fun onServiceFound(info: NsdServiceInfo) = onFound(info)
            override fun onServiceLost(info: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onStopDiscoveryFailed(type: String, error: Int) = Unit
        }
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        try {
            started.await()
            delay(SEARCH)
        } finally {
            quietly { nsd.stopServiceDiscovery(listener) }
        }
    }

    private suspend fun join(found: NsdServiceInfo, network: Network, own: LinkAddress) {
        val target = resolving.withLock { withTimeout(SEARCH) { resolve(found, own) } }
        connect(target, network)
    }

    private suspend fun connect(target: InetSocketAddress, network: Network) {
        val socket = network.socketFactory.createSocket()
        try {
            socket.connect(target, 10_000)
        } catch (e: IOException) {
            socket.close()
            throw e
        }
        mesh.serve(SocketPipe(socket, Radio.Lan, initiator = true, network))
    }

    @Suppress("DEPRECATION") // The replacement needs Android 14.
    private suspend fun resolve(found: NsdServiceInfo, own: LinkAddress): InetSocketAddress {
        val resolved = CompletableDeferred<NsdServiceInfo>()
        nsd.resolveService(found, object : NsdManager.ResolveListener {
            override fun onServiceResolved(info: NsdServiceInfo) {
                resolved.complete(info)
            }

            override fun onResolveFailed(info: NsdServiceInfo, error: Int) {
                resolved.completeExceptionally(IOException("lookup failed: $error"))
            }
        })
        val info = resolved.await()
        val addresses = if (Build.VERSION.SDK_INT >= 34) info.hostAddresses else listOfNotNull(info.host)
        // A phone also lists its Wi-Fi Direct address. And announcements are not authenticated,
        // so never let one send us out to the internet.
        val address = addresses.firstOrNull { own.covers(it) } ?: throw IOException("not on this network")
        return InetSocketAddress(address, info.port)
    }
}

/** A Wi-Fi network and this phone's own address there. */
data class LocalNetwork(val network: Network, val own: LinkAddress, val router: InetAddress?)

/** Null without an IPv4 address. */
internal fun localNetwork(network: Network, properties: LinkProperties): LocalNetwork? {
    val own = properties.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return null
    val router = (if (Build.VERSION.SDK_INT >= 30) properties.dhcpServerAddress else null)
        ?: properties.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway
    return LocalNetwork(network, own, router?.takeIf { own.covers(it) && it != own.address })
}

/** The Wi-Fi network that this phone joined last, or null. */
internal fun ConnectivityManager.wifi() = callbackFlow {
    val known = LinkedHashMap<Network, LocalNetwork>()
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            val now = localNetwork(network, properties)
            if (now == null) known.remove(network) else known[network] = now
            trySend(known.values.lastOrNull())
        }

        override fun onLost(network: Network) {
            known.remove(network)
            trySend(known.values.lastOrNull())
        }
    }
    trySend(null)
    registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), callback)
    awaitClose { unregisterNetworkCallback(callback) }
}.distinctUntilChanged()

/** True if [other] is on the same network. */
internal fun LinkAddress.covers(other: InetAddress) = sameNetwork(address.address, other.address, prefixLength)

internal fun sameNetwork(a: ByteArray, b: ByteArray, prefix: Int) =
    a.size == b.size && (0 until prefix).all { bit -> (a[bit / 8].toInt() xor b[bit / 8].toInt()) shr (7 - bit % 8) and 1 == 0 }
