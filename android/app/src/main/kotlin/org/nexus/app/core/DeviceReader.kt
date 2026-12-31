package org.nexus.app.core

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

private const val MB = 1024L * 1024L

/** New readings whenever the battery level or the phone's heat changes. */
fun deviceReadings(context: Context): Flow<DeviceReadings> = callbackFlow {
    val power = context.getSystemService(PowerManager::class.java)
    var battery: Intent? = null
    // Heat is only reported from Android 10 on; older phones go by battery alone.
    fun update() {
        val throttled = Build.VERSION.SDK_INT >= 29 && power.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        trySend(read(context, battery, throttled))
    }

    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            battery = intent
            update()
        }
    }
    battery = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    update()
    if (Build.VERSION.SDK_INT >= 29) {
        val listener = PowerManager.OnThermalStatusChangedListener { update() }
        // Main thread, like the receiver, so `battery` has one writer and reader at a time.
        power.addThermalStatusListener(context.mainExecutor, listener)
        awaitClose {
            power.removeThermalStatusListener(listener)
            context.unregisterReceiver(receiver)
        }
    } else {
        awaitClose { context.unregisterReceiver(receiver) }
    }
}.conflate().distinctUntilChanged()

private fun read(context: Context, battery: Intent?, throttled: Boolean): DeviceReadings {
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val packages = context.packageManager
    return DeviceReadings(
        ramMb = (memory.totalMem / MB).toInt(),
        freeStorageMb = StatFs(context.filesDir.path).availableBytes / MB,
        cpuCores = Runtime.getRuntime().availableProcessors(),
        hasWifiAware = packages.hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE),
        // The constant needs API 28; older phones simply do not report the feature.
        hasStrongbox = packages.hasSystemFeature("android.hardware.strongbox_keystore"),
        // Unknown level: assume full rather than pausing features for no reason.
        batteryPct = if (level >= 0 && scale > 0) level * 100 / scale else 100,
        throttled = throttled,
    )
}
