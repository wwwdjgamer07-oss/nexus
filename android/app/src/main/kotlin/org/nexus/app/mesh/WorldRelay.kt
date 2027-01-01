package org.nexus.app.mesh

import android.util.Log
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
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
import org.nexus.app.core.SYNC_TAG
import org.nexus.app.core.ffi.CoreException
import org.nexus.app.core.ffi.DhtNode
import org.nexus.app.core.ffi.MailCarrier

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
    private val grace: Duration = 4.seconds,
    /** There is a network, but nobody knows yet whether it reaches the internet. */
    connected: Flow<Boolean> = online,
    private val openDht: () -> Dht,
) {
    val state: StateFlow<RelayState> = combine(
        on, combine(online, connected, ::Pair), core.mesh.map { it?.gateway?.usable == true }.distinctUntilChanged(), core.device.map { it?.paused }.distinctUntilChanged(),
    ) { on, (online, connected), friend, paused ->
        when {
            !on -> RelayState.Off
            paused != false -> RelayState.Paused
            online -> RelayState.Own
            friend -> RelayState.Friend
            connected -> RelayState.Own // trying costs little
            else -> RelayState.NoInternet
        }
    }.stateIn(scope, SharingStarted.Eagerly, RelayState.Off)

    /** The last round did not reach the DHT. */
    val failing = MutableStateFlow(false)

    private var lostAt = 0L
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
            lost.filter { it }.collect {
                lostAt = System.currentTimeMillis()
                // From then on the friend counts as gone, see Core.reach.
                delay(grace + 100.milliseconds)
                core.onMeshChange()
                wake.trySend(Unit)
            }
        }
        scope.launch { merge(core.written.drop(1), visible.filter { it }).collect { wake.trySend(Unit) } }
        scope.launch(Dispatchers.IO) {
            state.collectLatest { way ->
                if (way == RelayState.Own || way == RelayState.Friend) run(way)
            }
        }
    }

    private suspend fun run(way: RelayState) {
        var failures = 0
        while (true) {
            core.setMail(true, grace.inWholeMilliseconds)
            val report = (if (way == RelayState.Own) openDht() else gateway.friendsDht()).use { core.syncMail(Logged(it, way)) }
            failing.value = report.failed
            failures = if (report.failed) failures + 1 else 0
            val longest = if (visible.value) 120_000 else BURST.inWholeMilliseconds
            val lostFor = (System.currentTimeMillis() - lostAt).milliseconds
            val pause = when {
                // Just after a change of network the first try often fails.
                report.failed -> minOf(longest, 5_000L shl minOf(failures - 1, 8))
                report.grace -> grace.inWholeMilliseconds
                // Both phones change over at about the same time, and one may look just before the other has written.
                visible.value -> if (lostFor < 2.minutes) 10_000 else 30_000
                lostFor < JUST_LOST -> 60_000
                else -> untilNext(BURST)
            }
            withTimeoutOrNull(pause) { wake.receive() }
            // Several messages written in a row go out together.
            delay(minOf(grace, 1.seconds))
            wake.tryReceive()
        }
    }
}

/** How long the phone looks often, even in the background, after a friend went out of range. */
private val JUST_LOST = 10.minutes

/** Says what is asked of the DHT, without the content or for whom. */
private class Logged(private val dht: MailCarrier, private val way: RelayState) : MailCarrier {
    override fun perform(request: ByteArray): ByteArray? {
        val start = System.currentTimeMillis()
        val answer = dht.perform(request)
        // The first byte is the kind, see Request in mail.rs.
        val kind = if (request.first() < 2) "DHT_GET" else "DHT_PUT"
        val outcome = if (answer == null) "failed" else if (kind == "DHT_GET") "${answer.size} bytes" else "ok"
        Log.d(SYNC_TAG, "INTERNET_SYNC ($way) -> $kind $outcome, ${System.currentTimeMillis() - start} ms")
        return answer
    }
}
