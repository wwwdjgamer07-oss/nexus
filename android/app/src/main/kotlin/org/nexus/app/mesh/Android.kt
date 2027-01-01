package org.nexus.app.mesh

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.security.SecureRandom

/** Bluetooth cannot run without these. */
val requiredPermissions = if (Build.VERSION.SDK_INT >= 31) {
    listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT)
} else {
    listOf(Manifest.permission.ACCESS_FINE_LOCATION)
}

/** Without this the mesh works over Bluetooth only. */
val wifiPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES else Manifest.permission.ACCESS_FINE_LOCATION

/** Android 12 only offers precise location together with approximate. */
val askedPermissions = buildSet {
    addAll(requiredPermissions)
    add(wifiPermission)
    if (wifiPermission == Manifest.permission.ACCESS_FINE_LOCATION) add(Manifest.permission.ACCESS_COARSE_LOCATION)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}

fun Context.granted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

private fun Context.open(action: String) {
    try {
        startActivity(Intent(action))
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "No screen for $action: ${e.message}")
    } catch (e: SecurityException) {
        Log.w(TAG, "Not allowed to open $action: ${e.message}")
    }
}

/** Apps may not switch radios on themselves. Android asks the user. */
fun Context.askForBluetooth() {
    val allowed = Build.VERSION.SDK_INT < 31 || granted(Manifest.permission.BLUETOOTH_CONNECT)
    open(if (allowed) BluetoothAdapter.ACTION_REQUEST_ENABLE else Settings.ACTION_BLUETOOTH_SETTINGS)
}

fun Context.askForWifi() = open(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS)

fun Context.wifiOn() = getSystemService(WifiManager::class.java)?.isWifiEnabled == true

fun Context.bluetoothOn() = getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true

/** Emits once at the start (null), then on every matching system broadcast. */
fun broadcasts(context: Context, vararg actions: String): Flow<Intent?> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(intent)
        }
    }
    // Only the system may send these actions, so no export flag is needed.
    context.registerReceiver(receiver, IntentFilter().apply { actions.forEach(::addAction) })
    trySend(null)
    awaitClose { context.unregisterReceiver(receiver) }
}

/** Decides who connects to whom. Random, and unrelated to the user's identity. */
fun newToken() = ByteArray(8).also(SecureRandom()::nextBytes).toHexString()
