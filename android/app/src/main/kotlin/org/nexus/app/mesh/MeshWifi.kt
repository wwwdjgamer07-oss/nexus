package org.nexus.app.mesh

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.core.Radio
import org.nexus.app.core.ffi.WifiOffer
import org.nexus.app.share.Hotspot
import org.nexus.app.share.Reach
import org.nexus.app.share.localAddresses
import org.nexus.app.share.localHotspot
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.time.Duration.Companion.seconds

private const val JOIN_TIMEOUT_MS = 60_000

/** A hotspot of one phone that friends nearby join, for fast links without a router. It has no internet. */
class MeshWifi(private val context: Context, private val mesh: Mesh) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    /** The user wants this phone to open one. */
    val hosting = MutableStateFlow(false)
    val hotspot = MutableStateFlow<Hotspot>(Hotspot.Off)

    /** The friend's hotspot that the user wants to be on. */
    val joining = MutableStateFlow<WifiOffer?>(null)
    val joined = MutableStateFlow<LocalNetwork?>(null)

    val offers get() = mesh.wifiOffers

    /** Why joining did not work. */
    val problem = MutableStateFlow<String?>(null)

    /** Runs with the mesh. Both end when the battery runs low. */
    suspend fun run(saving: Flow<Boolean>): Unit = coroutineScope {
        launch { saving.collect { if (it) stop() } }
        launch { hosting.collectLatest { if (it) host() } }
        try {
            joining.collectLatest { if (it != null && Build.VERSION.SDK_INT >= 29) join(it) }
        } finally {
            stop()
        }
    }

    private fun stop() {
        hosting.value = false
        joining.value = null
    }

    private suspend fun host() {
        try {
            hotspot.value = Hotspot.Starting
            // Wi-Fi Direct and Aware need a moment to let go of the radio.
            delay(1.seconds)
            localHotspot(context, "switch off any other hotspot and try again.").collectLatest {
                hotspot.value = it
                mesh.ownWifi = (it as? Hotspot.On)?.run { WifiOffer(ssid, password) }
                if (it is Hotspot.On) attempt { serve() }
                if (it is Hotspot.Failed) hosting.value = false
            }
        } finally {
            mesh.ownWifi = null
            if (hotspot.value !is Hotspot.Failed) hotspot.value = Hotspot.Off
        }
    }

    private suspend fun serve(): Unit = withContext(Dispatchers.IO) {
        var usual: InetAddress? = null
        launch { connectivity.wifi().collect { usual = it?.own?.address } }
        // Android does not announce the address of its own hotspot.
        while (true) {
            delay(1.seconds)
            val own = localAddresses(usual).find { it.reach == Reach.Hotspot } ?: continue
            attempt { mesh.host(ServerSocket(MESH_WIFI_PORT, 8, own.address), Radio.Lan) }
        }
    }

    @RequiresApi(29)
    private suspend fun join(offer: WifiOffer) {
        problem.value = null
        try {
            network(offer).collect {
                joined.value = it
                if (it == null) {
                    problem.value = "Not connected. Stay close, and allow the connection when Android asks."
                    joining.value = null
                }
            }
        } finally {
            joined.value = null
        }
    }

    /** Android asks the user once. Only this app uses the network, and only while this is collected. Null when it is over. */
    @RequiresApi(29)
    private fun network(offer: WifiOffer) = callbackFlow<LocalNetwork?> {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
                localNetwork(network, properties)?.let { trySend(it) }
            }

            override fun onUnavailable() {
                trySend(null)
            }

            override fun onLost(network: Network) {
                trySend(null)
            }
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(WifiNetworkSpecifier.Builder().setSsid(offer.ssid).setWpa2Passphrase(offer.password).build())
            .build()
        connectivity.requestNetwork(request, callback, JOIN_TIMEOUT_MS)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }
}
