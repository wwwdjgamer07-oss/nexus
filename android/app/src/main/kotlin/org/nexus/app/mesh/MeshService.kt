package org.nexus.app.mesh

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.wifi.aware.WifiAwareManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.nexus.app.MainActivity
import org.nexus.app.NexusApplication
import org.nexus.app.R
import org.nexus.app.core.Radio
import org.nexus.app.core.RadioState
import kotlin.time.Duration.Companion.seconds

private const val CHANNEL = "mesh"
private const val NOTIFICATION = 1

/**
 * Keeps the mesh running while the app is in the background. In Conservation mode Wi-Fi Aware and Direct stop and
 * Bluetooth searches rarely, but links stay up, so messages are still sent and relayed.
 */
class MeshService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Mesh", NotificationManager.IMPORTANCE_LOW))
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
            ServiceCompat.startForeground(this, NOTIFICATION, notification(0), type)
        } catch (e: Exception) {
            // Android can refuse when it restarts us in the background, or a permission was taken away.
            Log.w(TAG, "Mesh could not start: $e")
            stopSelf()
            return START_NOT_STICKY
        }
        if (!started && requiredPermissions.all(::granted)) {
            started = true
            run()
        }
        return START_STICKY
    }

    private fun run() {
        val app = application as NexusApplication
        val core = app.core
        val mesh = app.mesh
        app.gateway // passes connections on even if the app was never opened since the restart
        app.callEffects // rings even if the app was never opened since the restart
        val inCall = app.calls.call.map { it?.active == true }
        val saving = core.device.filterNotNull().map { it.paused }.distinctUntilChanged()
        scope.launch { keepRunning(mesh, Radio.Ble) { BleRadio(this@MeshService, mesh, saving).run() } }
        // Cheap enough to stay on in Conservation mode, so that voice calls remain possible.
        scope.launch { keepRunning(mesh, Radio.Lan) { LanRadio(this@MeshService, mesh).run() } }
        scope.launch {
            // Never pull the link out from under a call.
            combine(saving, app.hotspot, inCall) { save, hotspot, call -> (save || hotspot) && !call }.distinctUntilChanged().collectLatest { on ->
                if (!on) runWifi(mesh)
                else listOf(Radio.WifiAware, Radio.WifiDirect).forEach { mesh.setState(it, RadioState.Paused) }
            }
        }
        scope.launch {
            core.neighbours.map { it.size }.distinctUntilChanged().collect {
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification(it))
            }
        }
    }

    /** Wi-Fi Aware where the phone has it and it is free, otherwise Wi-Fi Direct. */
    private suspend fun runWifi(mesh: Mesh) {
        val hasAware = packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE)
        if (Build.VERSION.SDK_INT < 29 || !granted(wifiPermission)) {
            // Older versions cannot open these connections without a dialog on every phone.
            val state = if (Build.VERSION.SDK_INT < 29) RadioState.Unsupported else RadioState.NoPermission
            listOf(Radio.WifiAware, Radio.WifiDirect).forEach { mesh.setState(it, state) }
            return
        }
        val aware = getSystemService(WifiAwareManager::class.java)
        broadcasts(this, WifiAwareManager.ACTION_WIFI_AWARE_STATE_CHANGED)
            .map { hasAware && aware?.isAvailable == true }.distinctUntilChanged()
            .collectLatest { available ->
                if (available) {
                    mesh.setState(Radio.WifiAware, RadioState.Searching)
                    mesh.setState(Radio.WifiDirect, RadioState.Off)
                    keepRunning(mesh, Radio.WifiAware) { AwareRadio(this, mesh).run() }
                } else {
                    mesh.setState(Radio.WifiAware, if (hasAware) RadioState.Unavailable else RadioState.Unsupported)
                    keepRunning(mesh, Radio.WifiDirect) { DirectRadio(this, mesh).run() }
                }
            }
    }

    /** One failing radio must not stop the others. */
    private suspend fun keepRunning(mesh: Mesh, radio: Radio, run: suspend () -> Unit) {
        while (true) {
            try {
                return run()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "$radio stopped, retrying: $e")
                mesh.setState(radio, RadioState.Unavailable)
                delay(30.seconds)
                mesh.setState(radio, RadioState.Searching)
            }
        }
    }

    private fun notification(devices: Int): Notification = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_mesh)
        .setContentTitle("Mesh is on")
        .setContentText(resources.getQuantityString(R.plurals.devices_connected, devices, devices))
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .setOngoing(true)
        .build()

    override fun onDestroy() {
        scope.cancel()
        val core = (application as NexusApplication).core
        core.radios.value = emptyMap()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, MeshService::class.java))
        fun stop(context: Context) = context.stopService(Intent(context, MeshService::class.java))
    }
}
