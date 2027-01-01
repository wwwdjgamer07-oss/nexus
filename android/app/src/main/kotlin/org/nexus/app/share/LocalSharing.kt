package org.nexus.app.share

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.net.wifi.WifiManager.LocalOnlyHotspotCallback
import android.net.wifi.WifiManager.LocalOnlyHotspotReservation
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nexus.app.mesh.TAG
import org.nexus.app.mesh.sameNetwork
import org.nexus.app.mesh.wifi
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.util.zip.ZipFile
import kotlin.time.Duration.Companion.seconds

private const val PORT = 8080

/** Names that phone makers give to Wi-Fi, hotspot and Wi-Fi Direct. Mobile data (`rmnet`, `ccmni`) must never match. */
private val LOCAL = Regex("(wlan|swlan|ap|softap|wifi|p2p).*")

enum class Reach { Hotspot, Wifi, Direct }

/** One address of this phone that people nearby can open. */
data class LocalAddress(val address: InetAddress, val prefix: Int, val reach: Reach)

/** Private IPv4 addresses only, so the page can never be reached from the internet. */
internal fun localAddresses(wifi: InetAddress?): Set<LocalAddress> = try {
    NetworkInterface.getNetworkInterfaces().asSequence()
        .filter { it.isUp && LOCAL.matches(it.name) }
        .flatMap { card -> card.interfaceAddresses.map { card.name to it } }
        .filter { (_, found) -> found.address is Inet4Address && found.address.isSiteLocalAddress }
        .map { (name, found) ->
            val reach = when {
                found.address == wifi -> Reach.Wifi
                name.startsWith("p2p") -> Reach.Direct
                else -> Reach.Hotspot
            }
            LocalAddress(found.address, found.networkPrefixLength.toInt(), reach)
        }.toSet()
} catch (_: IOException) {
    emptySet()
}

class LocalSharing(private val context: Context) {
    val room = GuestRoom()

    /** Null if this installation is in several files, which another phone could not install. */
    val apk = context.applicationInfo.run { if (splitSourceDirs.isNullOrEmpty()) File(sourceDir) else null }

    /** Where the page can be opened right now. */
    val urls = MutableStateFlow<Map<Reach, String>>(emptyMap())

    /** Serves the page on every local network until cancelled. */
    suspend fun run() = withContext(Dispatchers.IO) {
        val html = context.assets.open("guest.html").use { it.readBytes().decodeToString() }
        val page = html.replace("<!--APK-->", if (apk == null) "" else APK_LINK.format(room.code, processors(apk)))
        val server = ShareServer(room, page, apk)
        var wifi: InetAddress? = null
        val running = mutableMapOf<LocalAddress, Pair<Job, String>>()
        try {
            coroutineScope {
                launch { context.getSystemService(ConnectivityManager::class.java).wifi().collect { wifi = it?.own?.address } }
                while (true) {
                    val now = localAddresses(wifi)
                    (running.keys - now).forEach { running.remove(it)?.first?.cancelAndJoin() }
                    running.entries.removeAll { it.value.first.isCompleted }
                    for (local in now - running.keys) {
                        val socket = open(local.address) ?: continue
                        val job = launch {
                            try {
                                server.serve(socket) { sameNetwork(it.address, local.address.address, local.prefix) }
                            } catch (e: IOException) {
                                Log.w(TAG, "Sharing stopped on one network: $e")
                            }
                        }
                        running[local] = job to "http://${local.address.hostAddress}:${socket.localPort}/${room.code}"
                    }
                    urls.value = running.entries.associate { it.key.reach to it.value.second }
                    // Android does not announce the address of its own hotspot.
                    delay(1.seconds)
                }
            }
        } finally {
            urls.value = emptyMap()
        }
    }

    /** The usual port if it is free. Null if the network has just gone. */
    private fun open(address: InetAddress): ServerSocket? {
        for (port in listOf(PORT, 0)) {
            val socket = ServerSocket()
            try {
                socket.reuseAddress = true
                socket.bind(InetSocketAddress(address, port), 16)
                return socket
            } catch (_: IOException) {
                socket.close()
            }
        }
        return null
    }

    /** Smaller APKs work on one kind of processor only. */
    private fun processors(apk: File): String {
        val kinds = ZipFile(apk).use { zip -> zip.entries().asSequence().map { it.name.split('/') }.filter { it[0] == "lib" }.map { it[1] }.toSet() }
        return when (kinds.singleOrNull()) {
            null -> ""
            "arm64-v8a" -> ", with a 64-bit processor like most phones since 2017"
            else -> ", with a ${kinds.single()} processor only"
        }
    }

    private companion object {
        const val APK_LINK = "<a class=\"apk\" href=\"/%s/nexus.apk\">Download Nexus APK</a>" +
            "<p class=\"apk\">For Android 8 and newer%s. Your phone will ask before installing. Only install it if you trust the person sharing it.</p>"
    }
}

sealed interface Hotspot {
    data object Off : Hotspot
    data object Starting : Hotspot
    data class On(val ssid: String, val password: String) : Hotspot
    data class Failed(val reason: String) : Hotspot
}

private fun escaped(text: String) = text.replace(Regex("""([\\;,:"])"""), """\\$1""")

/** What phone cameras understand as "join this Wi-Fi". */
fun wifiQr(ssid: String, password: String) = "WIFI:T:WPA;S:${escaped(ssid)};P:${escaped(password)};;"

/** A hotspot without internet, with a name and password chosen by Android. It lasts while this is collected. */
@SuppressLint("MissingPermission") // The screen asks first, and a refusal is reported.
fun localHotspot(context: Context, instead: String = "turn on the hotspot in the phone's settings. This page works there too."): Flow<Hotspot> = callbackFlow {
    var held: LocalOnlyHotspotReservation? = null
    var closed = false
    val failed = Hotspot.Failed(
        (if (Build.VERSION.SDK_INT < 33) "Turn on Location and try again, or $instead" else instead.replaceFirstChar(Char::uppercase)),
    )
    trySend(Hotspot.Starting)
    val callback = object : LocalOnlyHotspotCallback() {
        override fun onStarted(reservation: LocalOnlyHotspotReservation) {
            if (closed) return reservation.close()
            held = reservation
            trySend(reservation.credentials() ?: failed)
        }

        override fun onStopped() {
            trySend(Hotspot.Failed("Android turned the hotspot off."))
        }

        override fun onFailed(reason: Int) {
            Log.w(TAG, "Hotspot failed: $reason")
            trySend(failed)
        }
    }
    try {
        context.applicationContext.getSystemService(WifiManager::class.java).startLocalOnlyHotspot(callback, Handler(Looper.getMainLooper()))
    } catch (e: Exception) { // no permission, or another app holds one
        Log.w(TAG, "Hotspot refused: $e")
        trySend(failed)
    }
    awaitClose {
        closed = true
        held?.close()
    }
}

private fun LocalOnlyHotspotReservation.credentials(): Hotspot.On? {
    @Suppress("DEPRECATION")
    val (ssid, password) = if (Build.VERSION.SDK_INT >= 30) softApConfiguration.run { ssid to passphrase }
    else wifiConfiguration.run { this?.SSID to this?.preSharedKey }
    return if (ssid != null && password != null) Hotspot.On(ssid, password) else null
}
