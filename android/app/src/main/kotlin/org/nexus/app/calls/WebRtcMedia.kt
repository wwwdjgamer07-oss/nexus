package org.nexus.app.calls

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.nexus.app.core.ffi.DeviceTier
import org.nexus.app.mesh.CallPath
import org.nexus.app.mesh.TAG
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnection.PeerConnectionState
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** `rtx` resends lost packets. AV1, VP9 and H.265 are left out: too slow or not on every phone. */
private val CODECS = setOf("opus", "VP8", "H264", "rtx")
private const val STREAM = "nexus"

/** Where frames go while a screen shows them. */
class VideoFeed : VideoSink {
    @Volatile var target: VideoSink? = null

    override fun onFrame(frame: VideoFrame) {
        target?.onFrame(frame)
    }
}

/** One call through WebRTC. It only sees this phone's loopback address; [MediaBridge] does the rest. */
class WebRtcMedia(private val context: Context, tier: DeviceTier, private val onState: (MediaState) -> Unit) : CallMedia {
    val local = VideoFeed()
    val remote = VideoFeed()
    val frontCamera = MutableStateFlow(true)

    private val bridge = MediaBridge()
    private val egl = EglBase.create()
    val eglContext: EglBase.Context get() = egl.eglBaseContext
    private val audio = JavaAudioDeviceModule.builder(context).createAudioDeviceModule()
    private val factory = factory()
    private val audioSource = factory.createAudioSource(MediaConstraints())
    private val audioTrack = factory.createAudioTrack("audio", audioSource)
    private val videoSource = factory.createVideoSource(false)
    private val videoTrack = factory.createVideoTrack("video", videoSource)
    private val connection = factory.createPeerConnection(configuration(), Observer()) ?: throw IOException("WebRTC did not start")
    private val capture = if (tier == DeviceTier.LOW) Triple(640, 480, 24) else Triple(1280, 720, 30)
    private var camera: CameraVideoCapturer? = null
    private var cameraTexture: SurfaceTextureHelper? = null

    init {
        videoTrack.setEnabled(false)
        videoTrack.addSink(local)
        // Video is always negotiated, so that a camera can be switched on later without a new offer.
        connection.addTrack(audioTrack, listOf(STREAM))
        connection.addTrack(videoTrack, listOf(STREAM))
    }

    private fun factory(): PeerConnectionFactory {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context.applicationContext).createInitializationOptions(),
        )
        val options = PeerConnectionFactory.Options().apply {
            networkIgnoreMask = 0 // the default leaves out loopback
            disableNetworkMonitor = true
        }
        return PeerConnectionFactory.builder()
            .setOptions(options)
            .setAudioDeviceModule(audio)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, false))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
    }

    private fun configuration() = PeerConnection.RTCConfiguration(emptyList()).apply {
        sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        // One port for everything.
        bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
        rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
        tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.DISABLED
    }

    private inner class Observer : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) {
            // "candidate:<id> <part> udp <priority> <address> <port> typ host ..."
            val fields = candidate.sdp.split(' ')
            if (fields.getOrNull(4) == "127.0.0.1") fields.getOrNull(5)?.toIntOrNull()?.let { bridge.webRtcPort = it }
        }

        override fun onConnectionChange(state: PeerConnectionState) = when (state) {
            PeerConnectionState.CONNECTED -> onState(MediaState.Connected)
            PeerConnectionState.DISCONNECTED, PeerConnectionState.FAILED -> onState(MediaState.Interrupted)
            else -> Unit
        }

        override fun onTrack(transceiver: RtpTransceiver) {
            (transceiver.receiver.track() as? VideoTrack)?.addSink(remote)
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) = Unit
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit
        override fun onIceCandidatesRemoved(candidates: Array<IceCandidate>) = Unit
        override fun onAddStream(stream: MediaStream) = Unit
        override fun onRemoveStream(stream: MediaStream) = Unit
        override fun onDataChannel(channel: DataChannel) = Unit
        override fun onRenegotiationNeeded() = Unit
    }

    override suspend fun offer(restart: Boolean): String {
        limitCodecs()
        if (restart) connection.restartIce()
        val offer = await { connection.createOffer(it, MediaConstraints()) }
        await { connection.setLocalDescription(it, offer) }
        return offer!!.description
    }

    override suspend fun answer(offer: String): String {
        setRemote(SessionDescription.Type.OFFER, offer)
        limitCodecs()
        val answer = await { connection.createAnswer(it, MediaConstraints()) }
        await { connection.setLocalDescription(it, answer) }
        return answer!!.description
    }

    override suspend fun accept(answer: String) = setRemote(SessionDescription.Type.ANSWER, answer)

    private suspend fun setRemote(type: SessionDescription.Type, sdp: String) {
        // The other phone must not choose where we send. That is always the bridge.
        val clean = sdp.lineSequence().map { it.trimEnd('\r') }
            .filterNot { it.isEmpty() || it.startsWith("a=candidate") }.joinToString("") { "$it\r\n" }
        await { connection.setRemoteDescription(it, SessionDescription(type, clean)) }
        val mid = connection.transceivers.firstOrNull()?.mid ?: throw IOException("nothing to send")
        connection.addIceCandidate(IceCandidate(mid, 0, "candidate:1 1 udp 2122260223 127.0.0.1 ${bridge.port} typ host"))
    }

    private fun limitCodecs() = connection.transceivers.forEach { transceiver ->
        val known = factory.getRtpReceiverCapabilities(transceiver.mediaType).codecs.filter { it.name in CODECS }
        transceiver.setCodecPreferences(known)
    }

    /** Result of a "create", null for a "set". */
    private suspend fun await(action: (SdpObserver) -> Unit) = suspendCancellableCoroutine<SessionDescription?> { waiting ->
        action(object : SdpObserver {
            override fun onCreateSuccess(description: SessionDescription) = waiting.resume(description)
            override fun onSetSuccess() = waiting.resume(null)
            override fun onCreateFailure(error: String?) = waiting.resumeWithException(IOException(error))
            override fun onSetFailure(error: String?) = waiting.resumeWithException(IOException(error))
        })
    }

    override fun openPath(path: CallPath) = bridge.open(path)
    override fun setPeerPort(port: Int) = bridge.setPeerPort(port)

    override fun setMuted(muted: Boolean) {
        audioTrack.setEnabled(!muted)
    }

    override fun setCamera(on: Boolean): Boolean {
        if (on) {
            val camera = camera ?: openCamera() ?: return false
            camera.startCapture(capture.first, capture.second, capture.third)
        } else {
            camera?.stopCapture()
        }
        videoTrack.setEnabled(on)
        return on
    }

    private fun openCamera(): CameraVideoCapturer? {
        val cameras = Camera2Enumerator(context)
        val name = cameras.deviceNames.firstOrNull(cameras::isFrontFacing) ?: cameras.deviceNames.firstOrNull() ?: return null
        frontCamera.value = cameras.isFrontFacing(name)
        val texture = SurfaceTextureHelper.create("nexus-camera", egl.eglBaseContext)
        return cameras.createCapturer(name, null).also {
            it.initialize(texture, context, videoSource.capturerObserver)
            cameraTexture = texture
            camera = it
        }
    }

    override fun flipCamera() {
        camera?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(front: Boolean) {
                frontCamera.value = front
            }

            override fun onCameraSwitchError(error: String?) {
                Log.i(TAG, "Camera not switched: $error")
            }
        })
    }

    override fun close() {
        camera?.stopCapture()
        camera?.dispose()
        cameraTexture?.dispose()
        connection.dispose()
        videoTrack.dispose()
        audioTrack.dispose()
        videoSource.dispose()
        audioSource.dispose()
        factory.dispose()
        audio.release()
        egl.release()
        bridge.close()
    }
}
