package org.nexus.app.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.StatFs

private const val MB = 1024L * 1024L

/** Real hardware values, in the shape `DeviceProfile::new` expects. */
fun readDeviceProfile(context: Context): DeviceProfile {
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val packages = context.packageManager
    return DeviceProfile(
        ramMb = (memory.totalMem / MB).toInt(),
        freeStorageMb = StatFs(context.filesDir.path).availableBytes / MB,
        cpuCores = Runtime.getRuntime().availableProcessors(),
        hasWifiAware = packages.hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE),
        // The constant needs API 28; older phones simply do not report the feature.
        hasStrongbox = packages.hasSystemFeature("android.hardware.strongbox_keystore"),
        // Unknown level: assume full rather than pausing features for no reason.
        batteryPct = if (level >= 0 && scale > 0) level * 100 / scale else 100,
    )
}
