package org.nexus.app.calls

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import org.nexus.app.MainActivity
import org.nexus.app.NexusApplication
import org.nexus.app.R
import org.nexus.app.mesh.TAG

private const val HANG_UP = "org.nexus.app.HANG_UP"
private const val NOTIFICATION = 2
const val ONGOING_CHANNEL = "ongoing-call"

/** Keeps microphone and camera working when the app is not on screen. [CallEffects] starts and stops it. */
class CallService : Service() {
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val calls = (application as NexusApplication).calls
        val call = calls.call.value?.takeIf { it.active }
        if (intent?.action == HANG_UP) {
            calls.hangUp()
            if (call == null || call.phase == CallPhase.Ringing) stopSelf()
            return START_NOT_STICKY
        }
        var type = 0
        if (Build.VERSION.SDK_INT >= 30) {
            type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            // Android 14 refuses this type without the camera permission, so only claim it when used.
            if (call?.camera == true) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION, notification(call), type)
        } catch (e: Exception) {
            // Refused in the background. The call goes on while the app stays on screen.
            Log.w(TAG, "Call service could not start: $e")
            stopSelf()
        }
        if (call == null) stopSelf()
        return START_NOT_STICKY
    }

    private fun notification(call: Call?) = NotificationCompat.Builder(this, ONGOING_CHANNEL)
        .setSmallIcon(R.drawable.ic_call)
        .setContentTitle(call?.name ?: getString(R.string.app_name))
        .setContentIntent(openApp(this))
        .setOngoing(true)
        .apply { if (call != null) setStyle(NotificationCompat.CallStyle.forOngoingCall(person(call), hangUp(this@CallService))) }
        .build()

    companion object {
        fun person(call: Call) = Person.Builder().setName(call.name).setImportant(true).build()

        fun openApp(context: Context, answer: Long? = null): PendingIntent = PendingIntent.getActivity(
            context,
            if (answer == null) 0 else 1,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .apply { if (answer != null) putExtra(MainActivity.ANSWER, answer) },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun hangUp(context: Context): PendingIntent = PendingIntent.getService(
            context, 0, Intent(context, CallService::class.java).setAction(HANG_UP), PendingIntent.FLAG_IMMUTABLE,
        )

        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, CallService::class.java))
        fun stop(context: Context) = context.stopService(Intent(context, CallService::class.java))
    }
}
