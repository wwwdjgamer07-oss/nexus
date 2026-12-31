package org.nexus.app.ui.calls

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.nexus.app.R
import org.nexus.app.calls.Call
import org.nexus.app.calls.CallPhase
import org.nexus.app.calls.VideoFeed
import org.nexus.app.calls.WebRtcMedia
import org.nexus.app.ui.Avatar
import org.nexus.app.ui.Glyph
import org.nexus.app.ui.theme.palette
import org.webrtc.EglBase
import org.webrtc.RendererCommon.ScalingType
import org.webrtc.SurfaceViewRenderer
import kotlin.math.roundToInt

// Red and green mean the same in both themes. White on them stays readable.
private val HangUp = Color(0xFFDC2626)
private val Accept = Color(0xFF15803D)
private val Scrim = Color(0x99000000)

interface CallActions {
    fun start(peerId: String, video: Boolean)
    fun answer(video: Boolean)
    fun hangUp()
    fun setMuted(on: Boolean)
    fun setSpeaker(on: Boolean)
    fun setCamera(on: Boolean)
    fun flipCamera()

    /** Leaves the screen; the call goes on. */
    fun leave()
}

/** The other side's picture fills the screen. */
val Call.showsVideo get() = remoteCamera && (phase == CallPhase.Connected || phase == CallPhase.Reconnecting)

@Composable
fun CallScreen(call: Call, media: () -> WebRtcMedia?, saving: Boolean, actions: CallActions) {
    BackHandler { actions.leave() }
    val rtc = media()
    val fullVideo = call.showsVideo && rtc != null
    val content = if (fullVideo) Color.White else MaterialTheme.colorScheme.onSurface
    // The Surface also keeps touches away from the screen below.
    Surface(Modifier.fillMaxSize().then(if (call.video && call.active) Modifier.keepScreenOn() else Modifier), color = if (fullVideo) Color.Black else MaterialTheme.colorScheme.background) {
        if (fullVideo) Video(rtc.remote, rtc.eglContext, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .then(if (fullVideo) Modifier.background(Scrim, RoundedCornerShape(20.dp)).padding(20.dp, 10.dp) else Modifier.padding(top = 72.dp)),
                Arrangement.spacedBy(if (fullVideo) 2.dp else 12.dp),
                Alignment.CenterHorizontally,
            ) {
                if (!fullVideo) {
                    Avatar(call.name, Modifier.padding(36.dp).scale(2.5f))
                }
                Text(
                    call.name,
                    Modifier.semantics { heading() },
                    color = content,
                    textAlign = TextAlign.Center,
                    style = if (fullVideo) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
                )
                Status(call, if (fullVideo) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (call.active) {
                Box(if (fullVideo) Modifier.background(Scrim, RoundedCornerShape(28.dp)).padding(12.dp) else Modifier.padding(12.dp)) {
                    if (call.phase == CallPhase.Ringing) IncomingControls(call, saving, content, actions)
                    else Controls(call, saving, content, actions)
                }
            }
        }
        if (call.camera && rtc != null) Preview(rtc)
    }
}

@Composable
private fun Status(call: Call, color: Color) {
    val since = call.connectedAt
    if (call.phase == CallPhase.Connected && since != null) {
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(since) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1_000 - (now - since).mod(1_000L))
            }
        }
        Text(DateUtils.formatElapsedTime((now - since).coerceAtLeast(0) / 1_000), color = color)
    } else {
        val text = when (call.phase) {
            CallPhase.Ringing -> if (call.video) "Incoming video call" else "Incoming voice call"
            CallPhase.Ended -> call.ended ?: call.phase.label
            else -> call.phase.label
        }
        Text(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = color, textAlign = TextAlign.Center)
    }
}

@Composable
private fun IncomingControls(call: Call, saving: Boolean, content: Color, actions: CallActions) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
        Round(R.drawable.ic_call_end, "Decline", HangUp, content, onClick = actions::hangUp)
        Round(if (call.video) R.drawable.ic_videocam else R.drawable.ic_call, "Answer", Accept, content) { actions.answer(call.video && !saving) }
    }
}

@Composable
private fun Controls(call: Call, saving: Boolean, content: Color, actions: CallActions) {
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            Toggle(if (call.muted) R.drawable.ic_mic_off else R.drawable.ic_mic, "Mute", call.muted, content, onChange = actions::setMuted)
            Toggle(R.drawable.ic_speaker, "Speaker", call.speaker, content, onChange = actions::setSpeaker)
            Toggle(if (call.camera) R.drawable.ic_videocam else R.drawable.ic_videocam_off, "Camera", call.camera, content, enabled = !saving, onChange = actions::setCamera)
            Round(R.drawable.ic_flip, "Flip", palette.incoming, content, MaterialTheme.colorScheme.onSurface, enabled = call.camera, onClick = actions::flipCamera)
        }
        Round(R.drawable.ic_call_end, "Hang up", HangUp, content, onClick = actions::hangUp)
    }
}

@Composable
private fun Labelled(label: String, content: Color, button: @Composable () -> Unit) {
    // The button itself carries the label for screen readers.
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        button()
        Text(label, Modifier.semantics { hideFromAccessibility() }, color = content, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Round(
    @DrawableRes icon: Int,
    label: String,
    background: Color,
    content: Color,
    tint: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = Labelled(label, content) {
    FilledIconButton(
        onClick,
        Modifier.size(60.dp),
        enabled,
        CircleShape,
        IconButtonDefaults.filledIconButtonColors(background, tint, background.copy(alpha = 0.4f), tint.copy(alpha = 0.4f)),
    ) { Glyph(icon, label, tint = if (enabled) tint else tint.copy(alpha = 0.4f)) }
}

@Composable
private fun Toggle(@DrawableRes icon: Int, label: String, on: Boolean, content: Color, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    Labelled(label, content) {
        val tint = if (on) Color.White else MaterialTheme.colorScheme.onSurface
        FilledIconToggleButton(
            on,
            onChange,
            Modifier.size(60.dp),
            enabled,
            CircleShape,
            IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = palette.incoming,
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = palette.incoming.copy(alpha = 0.4f),
            ),
        ) { Glyph(icon, label, tint = if (enabled) tint else tint.copy(alpha = 0.4f)) }
    }

/** Our own picture. Starts in the top right corner and can be dragged anywhere on the screen. */
@Composable
private fun Preview(rtc: WebRtcMedia) {
    val front by rtc.frontCamera.collectAsStateWithLifecycle()
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
        val density = LocalDensity.current
        val (width, height) = 108.dp to 144.dp
        val limit = with(density) { Offset((maxWidth - width).toPx(), (maxHeight - height).toPx()) }
        var at by remember(limit) { mutableStateOf(Offset(limit.x, with(density) { 72.dp.toPx() }.coerceAtMost(limit.y))) }
        Video(
            rtc.local,
            rtc.eglContext,
            Modifier
                .offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }
                .size(width, height)
                .clip(RoundedCornerShape(16.dp))
                .pointerInput(limit) {
                    detectDragGestures { change, moved ->
                        change.consume()
                        at = Offset((at.x + moved.x).coerceIn(0f, limit.x), (at.y + moved.y).coerceIn(0f, limit.y))
                    }
                },
            onTop = true,
            mirror = front,
        )
    }
}

@Composable
private fun Video(feed: VideoFeed, egl: EglBase.Context, modifier: Modifier, onTop: Boolean = false, mirror: Boolean = false) = AndroidView(
    factory = { context ->
        SurfaceViewRenderer(context).apply {
            setZOrderMediaOverlay(onTop)
            setScalingType(ScalingType.SCALE_ASPECT_FILL)
            init(egl, null)
            feed.target = this
        }
    },
    modifier = modifier,
    onRelease = {
        if (feed.target === it) feed.target = null
        it.release()
    },
    update = { it.setMirror(mirror) },
)
