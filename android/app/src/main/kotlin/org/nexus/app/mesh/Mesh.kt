package org.nexus.app.mesh

import android.net.Network
import android.util.Log
import java.io.IOException
import java.net.InetAddress
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.nexus.app.core.Neighbour
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState
import org.nexus.app.core.SYNC_TAG
import org.nexus.app.core.ffi.CallSignal
import org.nexus.app.core.ffi.CoreException
import org.nexus.app.core.ffi.Link
import org.nexus.app.core.ffi.TunnelFrame
import org.nexus.app.core.ffi.WifiOffer

const val TAG = "NexusMesh"

/** Within a minute. Greetings and texts stay below it, photos and voice notes do not. */
private const val TRANSFER = 100_000

private val HANDSHAKE_TIMEOUT = 20.seconds

/** Retries in Rust start at 5 s, but new messages wake the link at once. */
private val TICK = 30.seconds

/** Peers say hello every 5 minutes, so two missed ones mean the link is dead. */
private val IDLE_TIMEOUT = 11.minutes

/** Between signs of life on Wi-Fi while the app is open. The third without an answer ends the link, so after about 6 seconds. */
private val HEARTBEAT = 2.seconds
private const val MAX_UNANSWERED = 2u

private val NO_WIFI = WifiOffer("", "")

/** Where call media can go: the two ends of one Wi-Fi link. [network] is null if the usual route is right. */
class CallPath(val network: Network?, val local: InetAddress, val remote: InetAddress)

/** [path] is null over Bluetooth. */
class CallMessage(val peerId: String, val signal: CallSignal, val path: CallPath?)

/** A connection that two phones agreed on for one call. [key] names and protects its Wi-Fi Direct group. */
data class DirectLink(val radio: Radio, val key: String, val owner: Boolean)

class TunnelMessage(val peerId: String, val pipe: Pipe, val frame: TunnelFrame)

/** An ordered, reliable connection to one device. Closing [packets] ends it. */
interface Pipe {
    val radio: Radio

    /** True on the side that connected. */
    val initiator: Boolean
    val maxPacket: Int
    val packets: ReceiveChannel<ByteArray>
    val rssi: StateFlow<Int?>

    /** Null if this radio is too slow for calls. */
    val callPath: CallPath? get() = null

    /** Returns once the next packet may be sent. */
    suspend fun send(packet: ByteArray)
    fun close()
}

/** Runs every connection, whichever radio it came from. The protocol itself is in Rust. */
class Mesh(private val core: NexusCoreRepository) {
    private class Entry(val link: Link, val peerId: String, val pipe: Pipe, val wake: Channel<Unit>, var relaysFor: Set<String> = emptySet()) {
        /** The hotspot that the other side knows about. */
        var toldWifi = NO_WIFI
        val radio get() = pipe.radio
        val callPath get() = pipe.callPath
    }

    private val entries = mutableListOf<Entry>() // guarded by itself

    /** Connections being set up count too, so a burst cannot exceed the limit. */
    // shortcut: first come, first served, give contacts priority if strangers fill the slots
    private val running = MutableStateFlow<Map<Radio, Int>>(emptyMap())

    /** Signals from contacts. If nobody reads them, links wait. */
    val calls = Channel<CallMessage>(16)

    /** Pieces of gateway connections. */
    val tunnels = Channel<TunnelMessage>(64)

    /** Counted per radio: one device can be linked over several, and Bluetooth must not keep Wi-Fi out. */
    fun hasRoom(radio: Radio) = (running.value[radio] ?: 0) < maxOf(2, core.device.value?.limits?.maxConcurrentTransfers?.toInt() ?: 2)

    fun isLinked(peerId: String, radio: Radio) = synchronized(entries) { entries.any { it.peerId == peerId && it.radio == radio } }

    fun linkCount(radio: Radio) = synchronized(entries) { entries.count { it.radio == radio } }

    /** The fastest Wi-Fi link to this contact. */
    fun callPath(peerId: String) = synchronized(entries) {
        entries.filter { it.peerId == peerId && it.callPath != null }.minByOrNull { it.radio }?.callPath
    }

    fun isOpen(path: CallPath) = synchronized(entries) { entries.any { it.callPath === path } }

    /** The fastest link to this device. */
    fun pipe(peerId: String) = synchronized(entries) { entries.filter { it.peerId == peerId }.minByOrNull { it.radio }?.pipe }

    fun isOpen(pipe: Pipe) = synchronized(entries) { entries.any { it.pipe === pipe } }

    /** False if the link is gone. */
    fun sendTunnel(pipe: Pipe, frame: TunnelFrame): Boolean = synchronized(entries) {
        val entry = entries.find { it.pipe === pipe } ?: return false
        try {
            entry.link.sendTunnel(frame)
        } catch (_: CoreException) {
            return false
        }
        entry.wake.trySend(Unit)
        true
    }

    /** Hotspots of friends nearby, by their ID. */
    val wifiOffers = MutableStateFlow<Map<String, WifiOffer>>(emptyMap())

    /** This phone's own hotspot. Friends are told, now and when they come into range. */
    var ownWifi: WifiOffer? = null
        set(value) = synchronized(entries) {
            field = value
            entries.forEach(::tellWifi)
        }

    private fun tellWifi(entry: Entry): Unit = synchronized(entries) {
        val offer = ownWifi ?: NO_WIFI
        if (entry.toldWifi == offer) return
        try {
            // Strangers are not told. They may become friends later.
            if (entry.link.sendWifi(offer)) entry.toldWifi = offer
        } catch (e: CoreException) {
            Log.w(TAG, "Hotspot not announced: ${e.message}")
        }
        entry.wake.trySend(Unit)
    }

    /** Radios that could connect to one phone for a call, as far as this phone is concerned. Empty while the mesh is off. */
    @Volatile var directRadios: () -> Set<Radio> = { emptySet() }

    /** Over [path] if it is open, else over any other link. False if there is none. */
    fun sendCall(peerId: String, path: CallPath?, signal: CallSignal): Boolean = synchronized(entries) {
        val links = entries.filter { it.peerId == peerId }
        val onPath = links.filter { path != null && it.callPath === path }
        val chosen = when (signal) {
            // A port belongs to one link.
            is CallSignal.IceCandidate -> onPath
            // The link made for the call ends with it, so this goes everywhere.
            is CallSignal.Hangup -> links
            else -> onPath.ifEmpty { listOfNotNull(links.minByOrNull { it.radio }) }
        }
        val sent = chosen.count {
            try {
                it.link.sendCall(signal)
                true
            } catch (e: CoreException) {
                Log.w(TAG, "Call signal not sent: ${e.message}")
                false
            }
        }
        if (sent > 0) core.outgoing.update { it + 1 }
        sent > 0
    }

    /** Changes while much data moves, over any radio and in either direction. So both phones notice, and both wake their Wi-Fi. */
    val transfers = MutableStateFlow(0)
    private var movedSince = 0L // guarded by transfers, like the next
    private var movedBytes = 0

    private fun moved(bytes: Int) = synchronized(transfers) {
        val now = System.currentTimeMillis()
        if (now - movedSince !in 0..60_000) {
            movedSince = now
            movedBytes = 0
        }
        movedBytes += bytes
        if (movedBytes >= TRANSFER) {
            movedBytes = 0
            transfers.update { it + 1 }
        }
    }

    fun setState(radio: Radio, state: RadioState) = core.radios.update { it + (radio to state) }

    /** Serves one connection until it ends, then closes it. */
    suspend fun serve(pipe: Pipe, onPeer: (String) -> Unit = {}) {
        var link: Link? = null
        running.update { it + (pipe.radio to (it[pipe.radio] ?: 0) + 1) }
        try {
            link = core.openLink(pipe.initiator, pipe.maxPacket)
            if (pipe.radio == Radio.Ble) link.setBluetooth()
            withContext(Dispatchers.IO) { exchange(pipe, link, onPeer) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Normal when people walk away. No identities in the log.
            Log.i(TAG, "${pipe.radio} link ended: ${e.message ?: e}")
        } finally {
            running.update { it + (pipe.radio to it.getValue(pipe.radio) - 1) }
            if (link != null) synchronized(entries) {
                entries.removeAll { it.link === link }
                wifiOffers.update { offers -> offers.filterKeys { id -> entries.any { it.peerId == id } } }
            }
            publish()
            linkChanges.update { it + 1 }
            pipe.close()
            link?.close()
            val gone = synchronized(entries) { core.presence.value.keys - entries.map { it.peerId }.toSet() }
            core.presence.update { it - gone }
            core.onMeshChange() // the core noted when they were last seen, and that they may be out of range
        }
    }

    private suspend fun exchange(pipe: Pipe, link: Link, onPeer: (String) -> Unit) = coroutineScope {
        val wake = Channel<Unit>(Channel.CONFLATED)
        launch { core.outgoing.collect { wake.trySend(Unit) } }
        launch {
            while (true) {
                while (true) {
                    val packet = link.nextPacket(System.currentTimeMillis()) ?: break
                    pipe.send(packet)
                    moved(packet.size)
                }
                withTimeoutOrNull(untilNext(TICK)) { wake.receive() } // all links at the same moment
            }
        }
        // Bluetooth notices by itself when the other phone is gone. TCP can take many minutes.
        if (pipe.radio != Radio.Ble) launch {
            var unanswered = 0u
            while (unanswered <= MAX_UNANSWERED) {
                if (core.onScreen.value || unanswered > 1u) delay(HEARTBEAT)
                else withTimeoutOrNull(untilNext(TICK)) { core.onScreen.first { it } }
                unanswered = link.ping()
                wake.trySend(Unit)
            }
            Log.d(SYNC_TAG, "${pipe.radio} link gives no sign of life")
            pipe.close() // also frees a blocked write
        }
        val handshakeLimit = launch {
            delay(HANDSHAKE_TIMEOUT)
            throw IOException("handshake timed out")
        }
        launch {
            pipe.rssi.filterNotNull().collect { dbm ->
                link.setRssi(dbm.toShort())
                publish()
            }
        }
        var known = false
        while (true) {
            val packet = withTimeoutOrNull(IDLE_TIMEOUT) { pipe.packets.receiveCatching().getOrNull() } ?: break
            moved(packet.size)
            val update = link.receive(packet, System.currentTimeMillis())
            val peerId = update.peerId
            if (!known && peerId != null) {
                known = true
                handshakeLimit.cancel()
                onPeer(peerId)
                if (!add(Entry(link, peerId, pipe, wake))) break
            }
            val call = update.call
            if (call != null && peerId != null) calls.send(CallMessage(peerId, call, pipe.callPath))
            val tunnel = update.tunnel
            if (tunnel != null && peerId != null) tunnels.send(TunnelMessage(peerId, pipe, tunnel))
            val wifi = update.wifi
            if (wifi != null && peerId != null) wifiOffers.update { if (wifi.ssid.isEmpty()) it - peerId else it + (peerId to wifi) }
            val presence = update.presence
            if (presence != null && peerId != null) core.presence.update { it + (peerId to presence) }
            if (update.changed) {
                synchronized(entries) { entries.find { it.link === link } }?.let(::tellWifi)
                val relaysFor = link.relaysFor(System.currentTimeMillis()).toSet()
                synchronized(entries) { entries.find { it.link === link }?.relaysFor = relaysFor }
                publish()
                core.onMeshChange()
            }
            wake.trySend(Unit)
        }
        pipe.close() // a blocked write cannot be cancelled
        coroutineContext.cancelChildren()
    }

    /** False if this device is already connected over the same radio. */
    private fun add(entry: Entry): Boolean {
        val old = synchronized(entries) {
            val old = entries.find { it.peerId == entry.peerId && it.radio == entry.radio }
            // A phone that lost Wi-Fi comes back long before TCP notices that the old link is dead.
            // Bluetooth notices by itself.
            if (old != null && entry.callPath == null) return false
            entries.remove(old)
            entries += entry
            old
        }
        old?.pipe?.close()
        tellWifi(entry)
        publish()
        linkChanges.update { it + 1 }
        return true
    }

    /** Changes whenever a link comes or goes, even if the same devices stay connected. */
    val linkChanges = MutableStateFlow(0)

    private fun publish() = synchronized(entries) {
        val byPeer = entries.groupBy { it.peerId }
        core.neighbours.value = byPeer.map { (peerId, links) ->
            // Radios are listed fastest first. Only that one carries messages.
            val best = links.minBy { it.radio }
            links.forEach { it.link.setCarriesMessages(it === best) }
            Neighbour(peerId, links.map { it.radio }.sorted(), links.firstNotNullOfOrNull { it.pipe.rssi.value }, best.relaysFor)
        }
    }
}
