package org.nexus.app.calls

import android.util.Log
import java.security.SecureRandom
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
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
import org.nexus.app.core.Radio
import org.nexus.app.core.ffi.CallSignal
import org.nexus.app.core.ffi.HangupReason
import org.nexus.app.mesh.CallMessage
import org.nexus.app.mesh.CallPath
import org.nexus.app.mesh.DirectLink
import org.nexus.app.mesh.Mesh
import org.nexus.app.mesh.TAG

private val RING_TIMEOUT = 45.seconds
private val CONNECT_TIMEOUT = 30.seconds

/** Opening a direct link and joining it takes longer. */
private val DIRECT_TIMEOUT = 45.seconds

/** Then Wi-Fi Direct gets its turn. */
private val AWARE_TIMEOUT = 15.seconds
private const val NO_DIRECT_LINK = "Direct call failed — send a voice note instead"

/** Phones on one network search for each other every 30 seconds. */
private val RECONNECT_TIMEOUT = 60.seconds
private val SHOW_ENDED = 3.seconds

/** The DHT carries about 8 kB of text, no sound. */
const val OUT_OF_RANGE = "Out of range. Calls work only nearby, over the same Wi-Fi or Wi-Fi Direct. The internet relay carries texts only."
private val SHOW_OUT_OF_RANGE = 10.seconds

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
    /** The other phone rings. Only known to the caller. */
    val reached: Boolean = false,
    /** Brought up for this call only. Gone together with the call. */
    val direct: DirectLink? = null,
    /** There is a Wi-Fi link that can carry the call. */
    val linked: Boolean = false,
    /** Why it ended. */
    val ended: String? = null,
) {
    val active get() = phase != CallPhase.Ended

    val status: String get() {
        val linking = direct?.takeIf { !linked }?.let { "Connecting over ${it.radio.label}…" }
        return when (phase) {
            CallPhase.Ringing -> if (video) "Incoming video call" else "Incoming voice call"
            CallPhase.Calling -> listOfNotNull(if (reached) "Ringing…" else phase.label, linking).joinToString("\n")
            CallPhase.Connecting -> linking ?: phase.label
            CallPhase.Ended -> ended ?: phase.label
            CallPhase.Reconnecting -> "${phase.label}\n$OUT_OF_RANGE"
            else -> phase.label
        }
    }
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
 * for the same call; the other follows. Without a Wi-Fi link, the call is set up over Bluetooth, and
 * the caller chooses a radio that both phones bring up for it.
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
        set(value) {
            field = value
            update { copy(linked = value != null) }
        }

    /** Ours on [path]. */
    private var port: Int? = null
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

    private fun send(signal: CallSignal) = _call.value?.let { mesh.sendCall(it.peerId, path, signal) } ?: false

    private fun sendPort(id: Long) = port?.let { send(CallSignal.IceCandidate(id, it.toUShort())) } ?: true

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
        if (mesh.pipe(peerId) == null) return@act end("$name is out of reach", null)
        path = mesh.callPath(peerId)
        val media = newMedia(id)
        port = path?.let(media::openPath)
        if (video) update { copy(camera = media.setCamera(true)) }
        val sent = send(CallSignal.Offer(id, video, media.offer())) && sendPort(id)
        if (sent) expire(RING_TIMEOUT) { end("No answer", HangupReason.HUNG_UP) } else end("Connection lost", null)
    }

    fun answer(camera: Boolean) = act { accept(camera) }

    private suspend fun accept(camera: Boolean) {
        val call = _call.value?.takeIf { it.phase == CallPhase.Ringing } ?: return
        val theirOffer = offer ?: return
        update { copy(phase = CallPhase.Connecting, speaker = video) }
        val media = newMedia(call.id)
        port = path?.let(media::openPath)
        val on = camera && core.device.value?.paused != true && media.setCamera(true)
        update { copy(camera = on) }
        val answer = media.answer(theirOffer)
        peerPort?.let(media::setPeerPort)
        send(CallSignal.Answer(call.id, answer))
        sendPort(call.id)
        send(CallSignal.Camera(call.id, on))
        expireConnecting()
    }

    private fun expireConnecting() = expire(if (path == null) DIRECT_TIMEOUT else CONNECT_TIMEOUT) {
        end(if (path == null) NO_DIRECT_LINK else "Could not connect", HangupReason.FAILED)
    }

    /** The caller chooses, once it knows what the other phone can do. */
    private fun openDirect(call: Call, radios: Set<Radio>) {
        if (path != null) return
        val radio = radios.minOrNull() ?: return end(NO_DIRECT_LINK, HangupReason.FAILED)
        val key = ByteArray(16).also(SecureRandom()::nextBytes)
        update { copy(direct = DirectLink(radio, key.toHexString(), owner = true)) }
        send(CallSignal.Direct(call.id, radio == Radio.WifiAware, key))
        if (radio == Radio.WifiAware && radios.size > 1) scope.launch {
            delay(AWARE_TIMEOUT)
            tasks.send { _call.value?.takeIf { it.id == call.id && it.active }?.let { openDirect(it, radios - radio) } }
        }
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
                    expireConnecting()
                    // The first one may have overtaken the offer, which can still be on its way over Bluetooth.
                    sendPort(call.id)
                }
                media?.accept(signal.sdp)
            }
            is CallSignal.IceCandidate -> if (signal.callId == call.id) {
                val link = message.path ?: return
                peerPort = signal.port.toInt()
                if (link !== path) moveTo(link)
                media?.setPeerPort(signal.port.toInt())
            }
            is CallSignal.Hangup -> if (signal.callId == call.id) {
                end(
                    when (signal.reason) {
                        HangupReason.DECLINED -> "Declined"
                        HangupReason.BUSY -> "${call.name} is on another call"
                        HangupReason.SAVING_BATTERY -> "${call.name}'s phone is saving battery. Try a voice call."
                        HangupReason.FAILED -> if (call.connectedAt != null) OUT_OF_RANGE else if (path == null) NO_DIRECT_LINK else "Call failed"
                        HangupReason.HUNG_UP -> if (call.phase == CallPhase.Ringing) "Missed call" else "Call ended"
                    },
                    null,
                )
            }
            is CallSignal.Camera -> if (signal.callId == call.id) update { copy(remoteCamera = signal.on) }
            is CallSignal.Ringing -> if (signal.callId == call.id && !call.incoming && !call.reached) {
                update { copy(reached = true) }
                val theirs = setOfNotNull(Radio.WifiAware.takeIf { signal.aware }, Radio.WifiDirect.takeIf { signal.direct })
                openDirect(call, mesh.directRadios() intersect theirs)
            }
            is CallSignal.Direct -> if (signal.callId == call.id && call.incoming && path == null) {
                val radio = if (signal.aware) Radio.WifiAware else Radio.WifiDirect
                update { copy(direct = DirectLink(radio, signal.key.toHexString(), owner = false)) }
            }
            is CallSignal.Offer -> Unit
        }
    }

    private suspend fun onOffer(message: CallMessage, signal: CallSignal.Offer) {
        val current = _call.value?.takeIf { it.active }
        fun refuse(reason: HangupReason) {
            mesh.sendCall(message.peerId, message.path, CallSignal.Hangup(signal.callId, reason))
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
        offer = signal.sdp
        _call.value = Call(
            signal.callId, message.peerId, name, incoming = true, signal.video, CallPhase.Ringing, remoteCamera = signal.video,
        )
        path = message.path ?: mesh.callPath(message.peerId)
        val radios = mesh.directRadios()
        send(CallSignal.Ringing(signal.callId, Radio.WifiAware in radios, Radio.WifiDirect in radios))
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
                expire(RECONNECT_TIMEOUT) { end(OUT_OF_RANGE, HangupReason.FAILED) }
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
        port = media?.openPath(link) ?: return
        sendPort(call.id)
        if (call.phase == CallPhase.Connecting) expireConnecting()
    }

    private fun nameOf(peerId: String) = core.chats.value.find { it.peerId == peerId }?.name

    /** [tell] is what the other phone hears, if it does not know yet. */
    private fun end(why: String, tell: HangupReason?) {
        val call = _call.value?.takeIf { it.active } ?: return
        if (tell != null) send(CallSignal.Hangup(call.id, tell))
        update { copy(phase = CallPhase.Ended, ended = why, camera = false, remoteCamera = false) }
        clear()
        expire(if (why == OUT_OF_RANGE) SHOW_OUT_OF_RANGE else SHOW_ENDED) { _call.value = null }
    }

    private fun clear() {
        timer?.cancel()
        val old = media
        media = null
        path = null
        port = null
        offer = null
        peerPort = null
        old?.close()
    }
}
