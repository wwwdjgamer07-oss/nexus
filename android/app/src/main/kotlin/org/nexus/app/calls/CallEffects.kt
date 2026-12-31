package org.nexus.app.calls

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.nexus.app.R
import org.nexus.app.mesh.TAG

private const val INCOMING_CHANNEL = "incoming-call"
private const val INCOMING = 3
private const val MAX_CALL_MS = 4 * 60 * 60_000L

private val HEADSETS = buildSet {
    add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
    add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
    add(AudioDeviceInfo.TYPE_USB_HEADSET)
    add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
    if (Build.VERSION.SDK_INT >= 31) add(AudioDeviceInfo.TYPE_BLE_HEADSET)
}

/** What a call does to the phone besides the screen: ringing, notifications, sound output, the service. */
class CallEffects(private val context: Context, scope: CoroutineScope, calls: Calls) {
    /** Set by the activity. While it is on screen, its own call screen replaces the notification. */
    val onScreen = MutableStateFlow(false)

    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)

    @Suppress("DEPRECATION") // The replacement needs Android 12.
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private var ringtone: Ringtone? = null
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).build())
        .build()

    /** Switches the screen off at the ear, so that a cheek cannot hang up. */
    private val proximity = context.getSystemService(PowerManager::class.java)
        .takeIf { it.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK) }
        ?.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "nexus:call")

    init {
        // Silent: the ringtone below also works without permission for notifications.
        val incoming = NotificationChannel(INCOMING_CHANNEL, "Incoming calls", NotificationManager.IMPORTANCE_HIGH)
        incoming.setSound(null, null)
        notifications.createNotificationChannel(incoming)
        notifications.createNotificationChannel(NotificationChannel(ONGOING_CHANNEL, "Current call", NotificationManager.IMPORTANCE_LOW))

        val ringing = calls.call.map { call -> call?.takeIf { it.phase == CallPhase.Ringing } }.distinctUntilChanged()
        val talking = calls.call.map { call -> call?.takeIf { it.active && it.phase != CallPhase.Ringing } }
        scope.launch { ringing.map { it != null }.distinctUntilChanged().collect { attempt { ring(it) } } }
        scope.launch {
            combine(ringing, onScreen) { call, visible -> call.takeIf { !visible } }.distinctUntilChanged().collect { call ->
                attempt { if (call != null) notifications.notify(INCOMING, notification(call)) else notifications.cancel(INCOMING) }
            }
        }
        scope.launch {
            // Again when the camera is switched, because the service must say what it uses.
            talking.map { call -> call?.camera }.distinctUntilChanged().collect { camera ->
                attempt { if (camera != null) CallService.start(context) else CallService.stop(context) }
            }
        }
        scope.launch { talking.map { it?.speaker }.distinctUntilChanged().collect { attempt { route(it) } } }
        scope.launch {
            talking.map { it != null && !it.speaker && !it.camera && !it.remoteCamera }.distinctUntilChanged().collect { atEar ->
                if (atEar) proximity?.acquire(MAX_CALL_MS) else if (proximity?.isHeld == true) proximity.release()
            }
        }
    }

    /** A phone that refuses a sound or a notification must still be able to make the call. */
    private inline fun attempt(action: () -> Unit) {
        try {
            action()
        } catch (e: Exception) {
            Log.w(TAG, "Call effect failed: $e")
        }
    }

    private fun ring(on: Boolean) {
        ringtone?.stop()
        ringtone = null
        vibrator?.cancel()
        if (!on) return
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build()
        if (audio.ringerMode != AudioManager.RINGER_MODE_SILENT) {
            @Suppress("DEPRECATION") // The replacement needs Android 13.
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 1_200), 0), attributes)
        }
        val uri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE) ?: return
        ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
            audioAttributes = attributes
            if (Build.VERSION.SDK_INT >= 28) isLooping = true
            play()
        }
    }

    private fun notification(call: Call) = NotificationCompat.Builder(context, INCOMING_CHANNEL)
        .setSmallIcon(R.drawable.ic_call)
        .setContentTitle(call.name)
        .setContentText(if (call.video) "Incoming video call" else "Incoming voice call")
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setPriority(NotificationCompat.PRIORITY_HIGH) // before Android 8 channels existed; harmless later
        .setFullScreenIntent(CallService.openApp(context), true)
        .setContentIntent(CallService.openApp(context))
        .setOngoing(true)
        .setStyle(
            NotificationCompat.CallStyle.forIncomingCall(
                CallService.person(call),
                CallService.hangUp(context),
                CallService.openApp(context, answer = call.id),
            ).setIsVideo(call.video),
        )
        .build()

    /** Null after the call. */
    private fun route(speaker: Boolean?) {
        if (speaker == null) {
            if (Build.VERSION.SDK_INT >= 31) audio.clearCommunicationDevice()
            audio.mode = AudioManager.MODE_NORMAL
            audio.abandonAudioFocusRequest(focus)
            return
        }
        if (audio.mode != AudioManager.MODE_IN_COMMUNICATION) {
            audio.requestAudioFocus(focus)
            audio.mode = AudioManager.MODE_IN_COMMUNICATION
        }
        @SuppressLint("InlinedApi")
        if (Build.VERSION.SDK_INT >= 31) {
            val devices = audio.availableCommunicationDevices
            val wanted = devices.find { if (speaker) it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else it.type in HEADSETS }
                ?: devices.find { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
            if (wanted != null) audio.setCommunicationDevice(wanted) else audio.clearCommunicationDevice()
        } else {
            @Suppress("DEPRECATION")
            audio.isSpeakerphoneOn = speaker
        }
    }
}
