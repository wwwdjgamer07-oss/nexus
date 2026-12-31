package org.nexus.app.calls

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.ffi.CallSignal
import org.nexus.app.core.ffi.HangupReason
import org.nexus.app.mesh.CallMessage
import org.nexus.app.mesh.CallPath
import org.nexus.app.mesh.Mesh
import org.nexus.app.mesh.TAG
import java.security.SecureRandom
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val RING_TIMEOUT = 45.seconds
private val CONNECT_TIMEOUT = 30.seconds

/** Phones on one network search for each other every 30 seconds. */
private val RECONNECT_TIMEOUT = 60.seconds
private val SHOW_ENDED = 3.seconds

enum class CallPhase(val label: String) {
    Ringing("Incoming call"),
    Calling("Calling…"),
    Connecting("Connecting…"),
    Connected("Connected"),
    Reconnecting("Reconnecting…"),
    Ended("Call ended"),
}

data class Call(
    val id: Long,
    val peerId: String,
    val name: String,
    val incoming: Boolean,
    /** How it was started. Either side can switch its camera at any time. */
    val video: Boolean,
    val phase: CallPhase,
    val muted: Boolean = false,
    val speaker: Boolean = false,
    val camera: Boolean = false,
    val remoteCamera: Boolean = false,
    val connectedAt: Long? = null,
    /** Why it ended. */
    val ended: String? = null,
) {
    val active get() = phase != CallPhase.Ended
}

enum class MediaState { Connected, Interrupted }

/** Audio and video of one call. WebRTC in the app, a stand-in in tests. */
interface CallMedia {
    /** Also for a call that is already running: WebRTC gives up on a link after 30 silent seconds and must start afresh. */
    suspend fun offer(restart: Boolean = false): String
    suspend fun answer(offer: String): String
    suspend fun accept(answer: String)

    /** Sends over this link from now on. Returns the port to tell the other phone. */
    fun openPath(path: CallPath): Int
    fun setPeerPort(port: Int)
    fun setMuted(muted: Boolean)

    /** False if there is no camera to switch on. */
    fun setCamera(on: Boolean): Boolean
    fun flipCamera()
    fun close()
}

/**
 * One call at a time. The caller sends an offer, the other side answers, and each names its port on
 * the link. When the link changes, the caller moves over, names its new port and sends a new offer
 * for the same call; the other follows.
 */
class Calls(
    private val scope: CoroutineScope,
    private val core: NexusCoreRepository,
    private val mesh: Mesh,
    private val newMedia: (onState: (MediaState) -> Unit) -> CallMedia,
) {
    private val _call = MutableStateFlow<Call?>(null)
    val call: StateFlow<Call?> = _call.asStateFlow()

    /** Everything below is touched only by the task loop, one task at a time. */
    private val tasks = Channel<suspend () -> Unit>(16)

    @Volatile var media: CallMedia? = null
        private set
    private var path: CallPath? = null
    private var offer: String? = null
    private var peerPort: Int? = null
    private var timer: Job? = null

    init {
        scope.launch {
            for (task in tasks) {
                try {
                    task()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Call failed: $e")
                    end("Call failed", HangupReason.FAILED)
                }
            }
        }
        scope.launch { for (message in mesh.calls) tasks.send { onSignal(message) } }
        scope.launch { mesh.linkChanges.collect { tasks.send(::followLink) } }
        scope.launch {
            core.device.collect { device ->
                if (device?.paused == true) tasks.send { if (_call.value?.camera == true) switchCamera(false) }
            }
        }
    }

    private fun act(task: suspend () -> Unit) {
        scope.launch { tasks.send(task) }
    }

    private fun update(change: Call.() -> Call) {
        _call.value = _call.value?.change()
    }

    private fun send(signal: CallSignal) = path?.let { mesh.sendCall(it, signal) } ?: false

    /** Ends the call if it is still in the same phase by then. */
    private fun expire(after: Duration, action: () -> Unit) {
        timer?.cancel()
        val expected = _call.value ?: return
        timer = scope.launch {
            delay(after)
            tasks.send { if (_call.value?.id == expected.id && _call.value?.phase == expected.phase) action() }
        }
    }

    private fun newMedia(id: Long) = newMedia { state -> act { if (_call.value?.id == id) onMedia(state) } }.also { media = it }

    /** The caller must have microphone permission, and camera permission for video. */
    fun start(peerId: String, video: Boolean) = act {
        if (_call.value?.active == true) return@act
        val name = nameOf(peerId) ?: return@act
        val id = SecureRandom().nextLong()
        _call.value = Call(id, peerId, name, incoming = false, video, CallPhase.Calling, speaker = video, remoteCamera = video)
        val link = mesh.callPath(peerId) ?: return@act end("No direct Wi-Fi link", null)
        path = link
        val media = newMedia(id)
        val port = media.openPath(link)
        if (video) update { copy(camera = media.setCamera(true)) }
        val sent = send(CallSignal.Offer(id, video, media.offer())) && send(CallSignal.IceCandidate(id, port.toUShort()))
        if (sent) expire(RING_TIMEOUT) { end("No answer", HangupReason.HUNG_UP) } else end("Connection lost", null)
    }

    fun answer(camera: Boolean) = act { accept(camera) }

    private suspend fun accept(camera: Boolean) {
        val call = _call.value?.takeIf { it.phase == CallPhase.Ringing } ?: return
        val link = path ?: return
        val theirOffer = offer ?: return
        update { copy(phase = CallPhase.Connecting, speaker = video) }
        val media = newMedia(call.id)
        val port = media.openPath(link)
        val on = camera && core.device.value?.paused != true && media.setCamera(true)
        update { copy(camera = on) }
        val answer = media.answer(theirOffer)
        peerPort?.let(media::setPeerPort)
        send(CallSignal.Answer(call.id, answer))
        send(CallSignal.IceCandidate(call.id, port.toUShort()))
        send(CallSignal.Camera(call.id, on))
        expire(CONNECT_TIMEOUT) { end("Could not connect", HangupReason.FAILED) }
    }

    fun hangUp() = act {
        val call = _call.value?.takeIf { it.active } ?: return@act
        end("Call ended", if (call.phase == CallPhase.Ringing) HangupReason.DECLINED else HangupReason.HUNG_UP)
    }

    fun setMuted(muted: Boolean) = act {
        media?.setMuted(muted)
        update { copy(muted = muted) }
    }

    fun setSpeaker(on: Boolean) = act { update { copy(speaker = on) } }

    /** Needs camera permission. */
    fun setCamera(on: Boolean) = act { switchCamera(on) }

    fun flipCamera() = act { media?.flipCamera() }

    private fun switchCamera(on: Boolean) {
        val call = _call.value?.takeIf { it.active } ?: return
        if (on && core.device.value?.paused == true) return
        val now = media?.setCamera(on) ?: return
        update { copy(camera = now) }
        send(CallSignal.Camera(call.id, now))
    }

    private suspend fun onSignal(message: CallMessage) {
        val signal = message.signal
        if (signal is CallSignal.Offer) return onOffer(message, signal)
        val call = _call.value?.takeIf { it.active && it.peerId == message.peerId } ?: return
        when (signal) {
            is CallSignal.Answer -> if (signal.callId == call.id && !call.incoming) {
                if (call.phase == CallPhase.Calling) {
                    update { copy(phase = CallPhase.Connecting) }
                    expire(CONNECT_TIMEOUT) { end("Could not connect", HangupReason.FAILED) }
                }
                media?.accept(signal.sdp)
            }
            is CallSignal.IceCandidate -> if (signal.callId == call.id) {
                peerPort = signal.port.toInt()
                if (message.path !== path) moveTo(message.path)
                media?.setPeerPort(signal.port.toInt())
            }
            is CallSignal.Hangup -> if (signal.callId == call.id) {
                end(
                    when (signal.reason) {
                        HangupReason.DECLINED -> "Declined"
                        HangupReason.BUSY -> "${call.name} is on another call"
                        HangupReason.SAVING_BATTERY -> "${call.name}'s phone is saving battery. Try a voice call."
                        HangupReason.FAILED -> "Call failed"
                        HangupReason.HUNG_UP -> if (call.phase == CallPhase.Ringing) "Missed call" else "Call ended"
                    },
                    null,
                )
            }
            is CallSignal.Camera -> if (signal.callId == call.id) update { copy(remoteCamera = signal.on) }
            is CallSignal.Offer -> Unit
        }
    }

    private suspend fun onOffer(message: CallMessage, signal: CallSignal.Offer) {
        val current = _call.value?.takeIf { it.active }
        fun refuse(reason: HangupReason) {
            mesh.sendCall(message.path, CallSignal.Hangup(signal.callId, reason))
        }
        // Both called each other at once: both phones keep the call with the lower ID.
        val crossed = current != null && current.peerId == message.peerId && current.phase == CallPhase.Calling
        when {
            crossed && signal.callId >= current.id -> return
            current != null && !crossed -> {
                if (signal.callId != current.id || message.peerId != current.peerId) refuse(HangupReason.BUSY)
                else if (current.incoming) media?.let { send(CallSignal.Answer(current.id, it.answer(signal.sdp))) }
                return
            }
            signal.video && core.device.value?.paused == true -> {
                refuse(HangupReason.SAVING_BATTERY)
                if (!crossed) return
                return end("Saving battery. Try a voice call.", null)
            }
        }
        val name = nameOf(message.peerId) ?: return
        clear()
        path = message.path
        offer = signal.sdp
        _call.value = Call(
            signal.callId, message.peerId, name, incoming = true, signal.video, CallPhase.Ringing, remoteCamera = signal.video,
        )
        if (crossed) accept(current.camera) else expire(RING_TIMEOUT) { end("Missed call", null) }
    }

    private fun onMedia(state: MediaState) {
        val call = _call.value?.takeIf { it.active } ?: return
        when (state) {
            MediaState.Connected -> {
                timer?.cancel()
                update { copy(phase = CallPhase.Connected, connectedAt = connectedAt ?: System.currentTimeMillis()) }
            }
            MediaState.Interrupted -> if (call.phase == CallPhase.Connected) {
                update { copy(phase = CallPhase.Reconnecting) }
                expire(RECONNECT_TIMEOUT) { end("Connection lost", HangupReason.FAILED) }
            }
        }
    }

    /** The caller decides on the link, so that both sides never move to different ones. */
    private suspend fun followLink() {
        val call = _call.value?.takeIf { it.active && !it.incoming } ?: return
        if (path?.let(mesh::isOpen) == true) return
        moveTo(mesh.callPath(call.peerId) ?: return)
        // Before the first answer, the old offer still stands.
        if (call.phase != CallPhase.Calling) media?.let { send(CallSignal.Offer(call.id, call.video, it.offer(restart = true))) }
    }

    private fun moveTo(link: CallPath) {
        val call = _call.value ?: return
        path = link
        val port = media?.openPath(link) ?: return
        send(CallSignal.IceCandidate(call.id, port.toUShort()))
    }

    private fun nameOf(peerId: String) = core.chats.value.find { it.peerId == peerId }?.name

    /** [tell] is what the other phone hears, if it does not know yet. */
    private fun end(why: String, tell: HangupReason?) {
        val call = _call.value?.takeIf { it.active } ?: return
        if (tell != null) send(CallSignal.Hangup(call.id, tell))
        update { copy(phase = CallPhase.Ended, ended = why, camera = false, remoteCamera = false) }
        clear()
        expire(SHOW_ENDED) { _call.value = null }
    }

    private fun clear() {
        timer?.cancel()
        val old = media
        media = null
        path = null
        offer = null
        peerPort = null
        old?.close()
    }
}
