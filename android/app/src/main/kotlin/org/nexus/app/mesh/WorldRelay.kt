package org.nexus.app.mesh

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.ffi.CoreException
import org.nexus.app.core.ffi.DhtNode
import org.nexus.app.core.ffi.MailCarrier
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** One way into the public DHT, for one round. */
interface Dht : MailCarrier, AutoCloseable

/** Over this phone's own internet. Starts with the first request, as a round often has none. */
class OwnDht : Dht {
    private val node = lazy { DhtNode.open() }

    override fun perform(request: ByteArray) = try {
        node.value.perform(request)
    } catch (e: CoreException) {
        Log.i(TAG, "No DHT: ${e.message}")
        null
    }

    override fun close() {
        if (node.isInitialized()) node.value.close()
    }
}

enum class RelayState { Off, Paused, NoInternet, Own, Friend }

/**
 * Carries texts to friends who are out of range, through sealed mailboxes in the BitTorrent DHT.
 * Rust decides who is out of range and what to send; this decides when to look.
 */
class WorldRelay(
    scope: CoroutineScope,
    private val core: NexusCoreRepository,
    private val gateway: Gateway,
    online: Flow<Boolean>,
    /** What the user chose. Kept by the caller. */
    val on: MutableStateFlow<Boolean>,
    private val visible: StateFlow<Boolean>,
    /** A link lost for less than this changes nothing. */
    private val grace: Duration = 60.seconds,
    private val openDht: () -> Dht,
) {
    val state: StateFlow<RelayState> = combine(
        on, online, core.mesh.map { it?.gateway?.usable == true }.distinctUntilChanged(), core.device.map { it?.paused }.distinctUntilChanged(),
    ) { on, online, friend, paused ->
        when {
            !on -> RelayState.Off
            paused != false -> RelayState.Paused
            online -> RelayState.Own
            friend -> RelayState.Friend
            else -> RelayState.NoInternet
        }
    }.stateIn(scope, SharingStarted.Eagerly, RelayState.Off)

    private val wake = Channel<Unit>(Channel.CONFLATED)

    init {
        // On its own, so that it also stops a round that is running.
        scope.launch { state.collect { core.setMail(it == RelayState.Own || it == RelayState.Friend, grace.inWholeMilliseconds) } }
        scope.launch {
            var near = emptySet<String>()
            val lost = core.neighbours.map { now ->
                val ids = now.map { it.peerId }.toSet()
                (near - ids).isNotEmpty().also { near = ids }
            }
            merge(core.written.drop(1), visible.filter { it }, lost.filter { it }).collect { wake.trySend(Unit) }
        }
        scope.launch(Dispatchers.IO) {
            state.collectLatest { way ->
                if (way == RelayState.Own || way == RelayState.Friend) run(way)
            }
        }
    }

    private suspend fun run(way: RelayState) {
        while (true) {
            core.setMail(true, grace.inWholeMilliseconds)
            val report = (if (way == RelayState.Own) openDht() else gateway.friendsDht()).use { core.syncMail(it) }
            val pause = when {
                report.failed -> 2.minutes
                report.grace -> grace
                visible.value -> 1.minutes
                else -> 15.minutes
            }
            withTimeoutOrNull(pause) { wake.receive() }
            // Several messages written in a row go out together.
            delay(minOf(grace, 3.seconds))
            wake.tryReceive()
        }
    }
}
