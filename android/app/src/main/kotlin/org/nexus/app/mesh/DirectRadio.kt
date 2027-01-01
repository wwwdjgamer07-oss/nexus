package org.nexus.app.mesh

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceInfo
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceRequest
import android.os.Looper
import androidx.annotation.RequiresApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

private const val PORT = 47_821

/** Public on purpose: joining with a known passphrase avoids a dialog. Noise does the encryption. */
private const val PASSPHRASE = "nexus-open-mesh"
private const val FORGET_MS = 5 * 60_000L
private const val MAX_TRACKED = 64
private val ROUND = 45.seconds
private val JOIN_TIMEOUT = 30.seconds

/**
 * Wi-Fi Direct, for phones without Wi-Fi Aware. Phones announce a random token; the one with the
 * lowest token opens a group named after it, and the others join. With a [call], it connects those
 * two phones only.
 */
// shortcut: a phone is in one group at a time, so separate groups only meet over Bluetooth
@RequiresApi(29)
@SuppressLint("MissingPermission") // MeshService starts this only with the permission granted.
class DirectRadio(private val context: Context, private val mesh: Mesh, private val call: DirectLink? = null) {
    private val manager: WifiP2pManager? = context.getSystemService(WifiP2pManager::class.java)
    private val token = newToken()
    private val seen = ConcurrentHashMap<String, Long>()

    private data class Group(val owner: Boolean, val address: InetAddress)

    suspend fun run() {
        val manager = manager ?: return mesh.setState(Radio.WifiDirect, RadioState.Unsupported)
        broadcasts(context, WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            // Android repeats the current state right after registering.
            .map { it?.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, 0) == WifiP2pManager.WIFI_P2P_STATE_ENABLED }
            .distinctUntilChanged()
            .collectLatest { on ->
                mesh.setState(Radio.WifiDirect, if (on) RadioState.Searching else RadioState.Unavailable)
                if (on) session(manager)
            }
    }

    private suspend fun session(manager: WifiP2pManager) = coroutineScope {
        val channel = manager.initialize(context, Looper.getMainLooper(), null) ?: throw IOException("no Wi-Fi Direct")
        suspend fun ask(action: (WifiP2pManager.ActionListener) -> Unit) = suspendCancellableCoroutine { waiting ->
            action(object : WifiP2pManager.ActionListener {
                override fun onSuccess() = waiting.resume(true)
                override fun onFailure(reason: Int) = waiting.resume(false)
            })
        }

        val group = MutableStateFlow<Group?>(null)
        launch {
            broadcasts(context, WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION).collect { intent ->
                @Suppress("DEPRECATION")
                val info = intent?.getParcelableExtra<WifiP2pInfo>(WifiP2pManager.EXTRA_WIFI_P2P_INFO)
                val address = info?.groupOwnerAddress
                group.value = if (info?.groupFormed == true && address != null) Group(info.isGroupOwner, address) else null
            }
        }
        launch { group.collectLatest { if (it != null) attempt { if (it.owner) {
            // Only on the group's own address, not on the home network.
            mesh.host(ServerSocket(PORT, 8, it.address), Radio.WifiDirect)
        } else join(it.address) } } }
        try {
            manager.setDnsSdResponseListeners(channel, null) { _, record, _ ->
                val theirs = record["t"]
                if (theirs?.length == token.length && theirs != token && seen.size < MAX_TRACKED) seen[theirs] = System.currentTimeMillis()
            }
            // A group left over from a crash would block a new one.
            ask { manager.removeGroup(channel, it) }
            while (call != null) {
                val config = callGroup(call.key)
                if (group.value == null) {
                    val asked = ask { if (call.owner) manager.createGroup(channel, config, it) else manager.connect(channel, config, it) }
                    // The other phone may still be opening its group.
                    val ready = asked && withTimeoutOrNull(JOIN_TIMEOUT / 2) { group.first { it != null } } != null
                    if (!ready) ask { manager.cancelConnect(channel, it) }
                }
                delay(2.seconds)
            }
            ask { manager.addLocalService(channel, WifiP2pDnsSdServiceInfo.newInstance("nexus", "_nexus._tcp", mapOf("t" to token)), it) }
            ask { manager.addServiceRequest(channel, WifiP2pDnsSdServiceRequest.newInstance(), it) }
            while (true) {
                // Searching disturbs a working connection, and stops by itself after a while.
                if (mesh.linkCount(Radio.WifiDirect) == 0) {
                    ask { manager.discoverServices(channel, it) }
                    delay(ROUND / 3)
                    val now = System.currentTimeMillis()
                    seen.values.removeIf { now - it > FORGET_MS }
                    val lowest = seen.keys.minOrNull()
                    val current = group.value
                    if (lowest != null && lowest < token) {
                        if (current?.owner == true) ask { manager.removeGroup(channel, it) }
                        if (current?.owner != false) {
                            val asked = ask { manager.connect(channel, config(lowest), it) }
                            val joined = asked && withTimeoutOrNull(JOIN_TIMEOUT) { group.first { it?.owner == false } } != null
                            if (!joined) {
                                // That phone left, or restarted with a new token. It is found again if it is there.
                                ask { manager.cancelConnect(channel, it) }
                                seen.remove(lowest)
                                continue
                            }
                        }
                    } else if (lowest != null && current == null) {
                        ask { manager.createGroup(channel, config(token), it) }
                    }
                }
                delay(ROUND)
            }
        } finally {
            manager.clearServiceRequests(channel, null)
            manager.clearLocalServices(channel, null)
            manager.cancelConnect(channel, null)
            manager.removeGroup(channel, null)
            channel.close()
        }
    }

    private fun config(owner: String) = WifiP2pConfig.Builder()
        .setNetworkName("DIRECT-nx-$owner")
        .setPassphrase(PASSPHRASE)
        .enablePersistentMode(false)
        .build()

    /** Made for one call, so unlike the others it has a secret passphrase. */
    private fun callGroup(key: String) = WifiP2pConfig.Builder()
        .setNetworkName("DIRECT-nc-${key.take(16)}")
        .setPassphrase(key.drop(16))
        .enablePersistentMode(false)
        .build()

    private suspend fun join(owner: InetAddress) {
        while (true) {
            // The host may need a moment to open its port.
            attempt {
                val socket = Socket()
                try {
                    socket.connect(InetSocketAddress(owner, PORT), 10_000)
                } catch (e: IOException) {
                    socket.close()
                    throw e
                }
                mesh.serve(SocketPipe(socket, Radio.WifiDirect, initiator = true))
            }
            delay(if (call != null) 1.seconds else 10.seconds)
        }
    }
}
