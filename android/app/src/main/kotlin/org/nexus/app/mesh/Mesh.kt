package org.nexus.app.mesh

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
import org.nexus.app.core.ffi.Link
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

const val TAG = "NexusMesh"

private val HANDSHAKE_TIMEOUT = 20.seconds

/** Retries in Rust start at 5 s, but new messages wake the link at once. */
private val TICK = 30.seconds

/** Peers say hello every 5 minutes, so two missed ones mean the link is dead. */
private val IDLE_TIMEOUT = 11.minutes

/** An ordered, reliable connection to one device. Closing [packets] ends it. */
interface Pipe {
    val radio: Radio

    /** True on the side that connected. */
    val initiator: Boolean
    val maxPacket: Int
    val packets: ReceiveChannel<ByteArray>
    val rssi: StateFlow<Int?>

    /** Returns once the next packet may be sent. */
    suspend fun send(packet: ByteArray)
    fun close()
}

/** Runs every connection, whichever radio it came from. The protocol itself is in Rust. */
class Mesh(private val core: NexusCoreRepository) {
    private class Entry(val link: Link, val peerId: String, val radio: Radio, var rssi: Int?, var relaysFor: Set<String> = emptySet())

    private val entries = mutableListOf<Entry>() // guarded by itself

    /** Connections being set up count too, so a burst cannot exceed the limit. */
    // shortcut: first come, first served, give contacts priority if strangers fill the slots
    private val running = MutableStateFlow(0)

    val hasRoom get() = running.value < maxOf(2, core.device.value?.limits?.maxConcurrentTransfers?.toInt() ?: 2)

    fun isLinked(peerId: String, radio: Radio) = synchronized(entries) { entries.any { it.peerId == peerId && it.radio == radio } }

    fun linkCount(radio: Radio) = synchronized(entries) { entries.count { it.radio == radio } }

    fun setState(radio: Radio, state: RadioState) = core.radios.update { it + (radio to state) }

    /** Serves one connection until it ends, then closes it. */
    suspend fun serve(pipe: Pipe, onPeer: (String) -> Unit = {}) {
        var link: Link? = null
        running.update { it + 1 }
        try {
            link = core.openLink(pipe.initiator, pipe.maxPacket)
            withContext(Dispatchers.IO) { exchange(pipe, link, onPeer) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Normal when people walk away. No identities in the log.
            Log.i(TAG, "${pipe.radio} link ended: ${e.message ?: e}")
        } finally {
            running.update { it - 1 }
            if (link != null) synchronized(entries) { entries.removeAll { it.link === link } }
            publish()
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
                synchronized(entries) { entries.find { it.link === link }?.rssi = dbm }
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
                if (!add(Entry(link, peerId, pipe.radio, pipe.rssi.value))) break
            }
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
        synchronized(entries) {
            if (isLinked(entry.peerId, entry.radio)) return false
            entries += entry
        }
        publish()
        return true
    }

    private fun publish() = synchronized(entries) {
        val byPeer = entries.groupBy { it.peerId }
        core.neighbours.value = byPeer.map { (peerId, links) ->
            // Radios are listed fastest first. Only that one carries messages.
            val best = links.minBy { it.radio }
            links.forEach { it.link.setCarriesMessages(it === best) }
            Neighbour(peerId, links.map { it.radio }.sorted(), links.firstNotNullOfOrNull { it.rssi }, best.relaysFor)
        }
    }
}
