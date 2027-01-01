package org.nexus.app.mesh

import android.net.Network
import android.util.Log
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.nexus.app.core.Neighbour
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState
import org.nexus.app.core.ffi.CallSignal
import org.nexus.app.core.ffi.CoreException
import org.nexus.app.core.ffi.Link
import org.nexus.app.core.ffi.TunnelFrame
import java.io.IOException
import java.net.InetAddress
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

const val TAG = "NexusMesh"

private val HANDSHAKE_TIMEOUT = 20.seconds

/** Retries in Rust start at 5 s, but new messages wake the link at once. */
private val TICK = 30.seconds

/** Peers say hello every 5 minutes, so two missed ones mean the link is dead. */
private val IDLE_TIMEOUT = 11.minutes

/** Where call media can go: the two ends of one Wi-Fi link. [network] is null if the usual route is right. */
class CallPath(val network: Network?, val local: InetAddress, val remote: InetAddress)

class CallMessage(val peerId: String, val signal: CallSignal, val path: CallPath)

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

    /** False if the link is gone. */
    fun sendCall(path: CallPath, signal: CallSignal): Boolean = synchronized(entries) {
        val entry = entries.find { it.callPath === path } ?: return false
        try {
            entry.link.sendCall(signal)
        } catch (e: CoreException) {
            Log.w(TAG, "Call signal not sent: ${e.message}")
            return false
        }
        core.outgoing.update { it + 1 }
        true
    }

    fun setState(radio: Radio, state: RadioState) = core.radios.update { it + (radio to state) }

    /** Serves one connection until it ends, then closes it. */
    suspend fun serve(pipe: Pipe, onPeer: (String) -> Unit = {}) {
        var link: Link? = null
        running.update { it + (pipe.radio to (it[pipe.radio] ?: 0) + 1) }
        try {
            link = core.openLink(pipe.initiator, pipe.maxPacket, pipe.callPath != null)
            withContext(Dispatchers.IO) { exchange(pipe, link, onPeer) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Normal when people walk away. No identities in the log.
            Log.i(TAG, "${pipe.radio} link ended: ${e.message ?: e}")
        } finally {
            running.update { it + (pipe.radio to it.getValue(pipe.radio) - 1) }
            if (link != null) synchronized(entries) { entries.removeAll { it.link === link } }
            publish()
            linkChanges.update { it + 1 }
            pipe.close()
            link?.close()
        }
    }

    private suspend fun exchange(pipe: Pipe, link: Link, onPeer: (String) -> Unit) = coroutineScope {
        val wake = Channel<Unit>(Channel.CONFLATED)
        launch { core.outgoing.collect { wake.trySend(Unit) } }
        launch {
            while (true) {
                while (true) pipe.send(link.nextPacket(System.currentTimeMillis()) ?: break)
                withTimeoutOrNull(TICK) { wake.receive() }
            }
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
            val update = link.receive(packet, System.currentTimeMillis())
            val peerId = update.peerId
            if (!known && peerId != null) {
                known = true
                handshakeLimit.cancel()
                onPeer(peerId)
                if (!add(Entry(link, peerId, pipe, wake))) break
            }
            val call = update.call
            val path = pipe.callPath
            if (call != null && path != null && peerId != null) calls.send(CallMessage(peerId, call, path))
            val tunnel = update.tunnel
            if (tunnel != null && peerId != null) tunnels.send(TunnelMessage(peerId, pipe, tunnel))
            if (update.changed) {
                val relaysFor = link.relaysFor(System.currentTimeMillis()).toSet()
                synchronized(entries) { entries.find { it.link === link }?.relaysFor = relaysFor }
                publish()
                core.onMeshChange()
            }
            wake.trySend(Unit)
        }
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
