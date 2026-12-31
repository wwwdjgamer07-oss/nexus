package org.nexus.app.mesh

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.aware.AttachCallback
import android.net.wifi.aware.DiscoverySession
import android.net.wifi.aware.DiscoverySessionCallback
import android.net.wifi.aware.PeerHandle
import android.net.wifi.aware.PublishConfig
import android.net.wifi.aware.PublishDiscoverySession
import android.net.wifi.aware.SubscribeConfig
import android.net.wifi.aware.SubscribeDiscoverySession
import android.net.wifi.aware.WifiAwareManager
import android.net.wifi.aware.WifiAwareNetworkInfo
import android.net.wifi.aware.WifiAwareNetworkSpecifier
import android.net.wifi.aware.WifiAwareSession
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.nexus.app.core.Radio
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext
import kotlin.time.Duration.Companion.seconds

private const val SERVICE_NAME = "org.nexus.mesh"

/** Public on purpose: Android wants one to pass the port along. Noise does the real encryption. */
private const val PASSPHRASE = "nexus-open-mesh"
private const val NETWORK_TIMEOUT_MS = 30_000
private const val MAX_TRACKED = 64

/**
 * Wi-Fi Aware: finds phones without an access point and opens a direct network to each. Every phone
 * both publishes and subscribes. The one with the lower token asks, the other hosts a socket.
 */
@RequiresApi(29)
@SuppressLint("MissingPermission") // MeshService starts this only with the permission granted.
class AwareRadio(context: Context, private val mesh: Mesh) {
    private val aware = context.getSystemService(WifiAwareManager::class.java)
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val token = newToken()

    /** One job per device, so repeated discoveries do not connect twice. */
    private val clients = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val hosted = ConcurrentHashMap.newKeySet<String>()

    suspend fun run(): Unit = coroutineScope {
        val session = attach()
        try {
            val publisher = CompletableDeferred<PublishDiscoverySession>()
            val subscriber = CompletableDeferred<SubscribeDiscoverySession>()
            session.publish(
                PublishConfig.Builder().setServiceName(SERVICE_NAME).setServiceSpecificInfo(token.encodeToByteArray()).build(),
                object : DiscoverySessionCallback() {
                    override fun onPublishStarted(session: PublishDiscoverySession) {
                        publisher.complete(session)
                    }

                    override fun onSessionConfigFailed() {
                        publisher.completeExceptionally(IOException("publish failed"))
                    }

                    override fun onMessageReceived(peer: PeerHandle, message: ByteArray) {
                        val theirs = message.decodeToString()
                        if (theirs.length != token.length || !mesh.hasRoom(Radio.WifiAware) || hosted.size >= MAX_TRACKED || !hosted.add(theirs)) return
                        launch {
                            try {
                                attempt { host(publisher.await(), peer) }
                            } finally {
                                hosted.remove(theirs)
                            }
                        }
                    }
                },
                handler,
            )
            session.subscribe(
                SubscribeConfig.Builder().setServiceName(SERVICE_NAME).build(),
                object : DiscoverySessionCallback() {
                    override fun onSubscribeStarted(session: SubscribeDiscoverySession) {
                        subscriber.complete(session)
                    }

                    override fun onSessionConfigFailed() {
                        subscriber.completeExceptionally(IOException("subscribe failed"))
                    }

                    override fun onServiceDiscovered(peer: PeerHandle, info: ByteArray?, filters: MutableList<ByteArray>?) {
                        val theirs = info?.decodeToString() ?: return
                        if (theirs.length != token.length || token >= theirs || clients.size >= MAX_TRACKED) return
                        val name = "$theirs/${peer.hashCode()}"
                        if (clients.putIfAbsent(name, CompletableDeferred()) == null) {
                            launch { keepConnecting(name, subscriber.await(), peer) }
                        }
                    }

                    /** The other side is hosting now. */
                    override fun onMessageReceived(peer: PeerHandle, message: ByteArray) {
                        clients.entries.find { it.key.endsWith("/${peer.hashCode()}") }?.value?.complete(Unit)
                    }
                },
                handler,
            )
            publisher.await()
            subscriber.await()
            awaitCancellation()
        } finally {
            session.close()
        }
    }

    private suspend fun attach(): WifiAwareSession {
        val attached = CompletableDeferred<WifiAwareSession>()
        aware.attach(
            object : AttachCallback() {
                override fun onAttached(session: WifiAwareSession) {
                    // Too late if the radio was stopped meanwhile.
                    if (!attached.complete(session)) session.close()
                }

                override fun onAttachFailed() {
                    attached.completeExceptionally(IOException("Wi-Fi Aware did not start"))
                }
            },
            handler,
        )
        try {
            return attached.await()
        } catch (e: CancellationException) {
            attached.cancel()
            throw e
        }
    }

    /** Android reports a device only once, so this keeps trying for about an hour and a half. */
    private suspend fun keepConnecting(name: String, session: SubscribeDiscoverySession, peer: PeerHandle) {
        try {
            var failures = 0
            var peerId: String? = null
            while (failures < 20) {
                // The same phone can be reported twice. A second link would replace the first, over and over.
                val linked = peerId?.let { mesh.isLinked(it, Radio.WifiAware) } == true
                val connected = linked || mesh.hasRoom(Radio.WifiAware) && attempt { join(name, session, peer) { peerId = it } }
                failures = if (connected) 0 else failures + 1
                delay(10.seconds * (1 shl minOf(failures, 5)))
            }
        } finally {
            clients.remove(name)
        }
    }

    private suspend fun join(name: String, session: DiscoverySession, peer: PeerHandle, onPeer: (String) -> Unit) {
        val hosting = CompletableDeferred<Unit>()
        clients[name] = hosting
        session.sendMessage(peer, 1, token.encodeToByteArray())
        withTimeoutOrNull(15.seconds) { hosting.await() } ?: throw IOException("no answer")
        val specifier = WifiAwareNetworkSpecifier.Builder(session, peer).setPskPassphrase(PASSPHRASE).build()
        withNetwork(specifier) { network, info ->
            val address = info.peerIpv6Addr ?: throw IOException("no address")
            val socket = network.socketFactory.createSocket()
            socket.connect(InetSocketAddress(address, info.port), NETWORK_TIMEOUT_MS)
            mesh.serve(SocketPipe(socket, Radio.WifiAware, initiator = true, network), onPeer)
        }
    }

    private suspend fun host(session: PublishDiscoverySession, peer: PeerHandle) {
        ServerSocket(0).use { server ->
            val specifier = WifiAwareNetworkSpecifier.Builder(session, peer)
                .setPskPassphrase(PASSPHRASE).setPort(server.localPort).build()
            withNetwork(specifier, { session.sendMessage(peer, 2, byteArrayOf(1)) }) { network, _ ->
                val socket = server.acceptCancellable(NETWORK_TIMEOUT_MS)
                mesh.serve(SocketPipe(socket, Radio.WifiAware, initiator = false, network))
            }
        }
    }

    /** Holds the network for as long as [use] runs, and stops it when the network is lost. */
    private suspend fun withNetwork(
        specifier: WifiAwareNetworkSpecifier,
        requested: () -> Unit = {},
        use: suspend CoroutineScope.(Network, WifiAwareNetworkInfo) -> Unit,
    ) {
        val ready = CompletableDeferred<Pair<Network, WifiAwareNetworkInfo>>()
        val lost = CompletableDeferred<Unit>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                (capabilities.transportInfo as? WifiAwareNetworkInfo)?.let { ready.complete(network to it) }
            }

            override fun onUnavailable() {
                ready.completeExceptionally(IOException("no network"))
            }

            override fun onLost(network: Network) {
                ready.completeExceptionally(IOException("network lost"))
                lost.complete(Unit)
            }
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI_AWARE)
            .setNetworkSpecifier(specifier)
            .build()
        connectivity.requestNetwork(request, callback, NETWORK_TIMEOUT_MS)
        try {
            requested()
            val (network, info) = ready.await()
            coroutineScope {
                val work = launch { use(network, info) }
                val watch = launch {
                    lost.await()
                    work.cancel()
                }
                work.join()
                watch.cancel()
            }
        } finally {
            connectivity.unregisterNetworkCallback(callback)
        }
    }
}

/** Logs a failure instead of ending the whole radio. True if it worked. */
internal suspend fun attempt(action: suspend () -> Unit): Boolean = try {
    action()
    true
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Log.i(TAG, "Wi-Fi attempt failed: ${e.message ?: e}")
    false
}

/** Serves everyone who connects to [server], until cancelled. */
internal suspend fun Mesh.host(server: ServerSocket, radio: Radio, network: Network? = null) = coroutineScope {
    server.use {
        while (true) {
            val socket = server.acceptCancellable()
            if (!hasRoom(radio)) socket.close()
            else launch { serve(SocketPipe(socket, radio, initiator = false, network)) }
        }
    }
}

/** `accept` cannot be cancelled, so it waits in short rounds. */
internal suspend fun ServerSocket.acceptCancellable(timeoutMs: Int = Int.MAX_VALUE): Socket {
    soTimeout = 1_000
    var waited = 0
    while (waited < timeoutMs) {
        coroutineContext.ensureActive()
        try {
            return accept()
        } catch (_: SocketTimeoutException) {
            waited += soTimeout
        }
    }
    throw IOException("nobody connected")
}
