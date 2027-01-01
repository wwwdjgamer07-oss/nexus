package org.nexus.app.ui.chats

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.text.format.DateUtils
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.nexus.app.R
import org.nexus.app.mesh.TAG
import org.nexus.app.ui.Glyph
import java.io.File
import java.io.IOException

/** About 180 kB per minute. */
private const val BIT_RATE = 24_000
private const val MAX_RECORDING_MS = 3 * 60_000
/** Shorter ones are slips of the finger. */
private const val MIN_RECORDING_MS = 700

class VoiceNote(val durationMs: Int, val content: ByteArray)

fun durationLabel(ms: Int): String = DateUtils.formatElapsedTime(ms / 1000L)

/** Records AAC in an M4A file. Use it on the main thread. */
class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null

    /** Android cannot write M4A to memory. Deleted after each recording, and whenever Nexus starts. */
    private val file get() = File(context.openedFiles, "recording.m4a")

    /** When it started, in [SystemClock.elapsedRealtime], or null. */
    var startedAt by mutableStateOf<Long?>(null)
        private set

    /** False if the microphone is not available. */
    fun start(onFull: () -> Unit): Boolean {
        discard()
        @Suppress("DEPRECATION")
        val fresh = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        recorder = fresh
        return try {
            file.parentFile?.mkdirs()
            fresh.setAudioSource(MediaRecorder.AudioSource.MIC)
            fresh.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            fresh.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            fresh.setAudioChannels(1)
            fresh.setAudioSamplingRate(16_000)
            fresh.setAudioEncodingBitRate(BIT_RATE)
            fresh.setMaxDuration(MAX_RECORDING_MS)
            fresh.setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) onFull() }
            fresh.setOutputFile(file.path)
            fresh.prepare()
            fresh.start()
            startedAt = SystemClock.elapsedRealtime()
            true
        } catch (e: Exception) { // IOException, or RuntimeException if another app holds the microphone
            Log.w(TAG, "Recording did not start: $e")
            discard()
            false
        }
    }

    /** Null if it was too short or nothing was recorded. */
    fun finish(): VoiceNote? {
        val length = (SystemClock.elapsedRealtime() - (startedAt ?: return null)).toInt().coerceAtMost(MAX_RECORDING_MS)
        return try {
            recorder?.stop()
            if (length < MIN_RECORDING_MS) null else VoiceNote(length, file.readBytes())
        } catch (e: RuntimeException) { // stopped before the first sound arrived
            null
        } catch (e: IOException) {
            null
        } finally {
            discard()
        }
    }

    fun discard() {
        recorder?.release()
        recorder = null
        startedAt = null
        file.delete()
    }
}

/** Plays one voice note at a time, from memory: no decrypted copy is ever written. Use it on the main thread. */
class VoicePlayer(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val speech = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    // Calls and other apps take the sound away.
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(speech)
        .setOnAudioFocusChangeListener { if (it < 0) pause() }.build()
    private var player: MediaPlayer? = null

    /** The message it belongs to. */
    var current by mutableStateOf<String?>(null)
        private set
    var playing by mutableStateOf(false)
        private set
    val positionMs get() = player?.currentPosition ?: 0

    fun play(messageId: String, content: ByteArray) {
        stop()
        val fresh = MediaPlayer()
        try {
            fresh.setAudioAttributes(speech)
            fresh.setDataSource(Bytes(content))
            fresh.prepare()
        } catch (e: IOException) {
            fresh.release()
            throw IOException("this voice note is damaged", e)
        }
        fresh.setOnCompletionListener {
            it.seekTo(0)
            pause()
        }
        player = fresh
        current = messageId
        resume()
    }

    fun resume() {
        // Refused during a call.
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        player?.start()
        playing = player != null
    }

    fun pause() {
        if (playing) {
            if (player?.isPlaying == true) player?.pause()
            playing = false
            audio.abandonAudioFocusRequest(focus)
        }
    }

    fun stop() {
        pause()
        player?.release()
        player = null
        current = null
    }

    private class Bytes(private val content: ByteArray) : MediaDataSource() {
        override fun getSize() = content.size.toLong()
        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (position >= content.size) return -1
            val n = minOf(size, content.size - position.toInt())
            content.copyInto(buffer, offset, position.toInt(), position.toInt() + n)
            return n
        }

        override fun close() = Unit
    }
}

/** Hold to record, release to send, slide away to discard. Screen readers start and send with a double tap. */
@Composable
fun MicButton(recording: Boolean, onStart: () -> Boolean, onEnd: (send: Boolean) -> Unit) {
    val start by rememberUpdatedState(onStart)
    val end by rememberUpdatedState(onEnd)
    Box(
        Modifier
            .padding(bottom = 4.dp)
            .size(48.dp)
            .background(if (recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick(if (recording) "Send" else "Start recording") {
                    if (recording) {
                        end(true)
                        true
                    } else start()
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    if (start()) {
                        var released = false
                        try {
                            released = tryAwaitRelease()
                        } finally {
                            end(released)
                        }
                    }
                })
            },
        Alignment.Center,
    ) { Glyph(R.drawable.ic_mic, "Voice note", Modifier.size(22.dp), if (recording) MaterialTheme.colorScheme.onError else Color.White) }
}
