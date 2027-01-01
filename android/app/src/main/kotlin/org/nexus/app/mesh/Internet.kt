package org.nexus.app.mesh

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** This phone's own way to the internet, over mobile data or Wi-Fi. */
class Internet(context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private val capabilities = callbackFlow<NetworkCapabilities?> {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(capabilities)
            }

            override fun onLost(network: Network) {
                trySend(null)
            }
        }
        trySend(null)
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }

    /** True while Android has checked that the internet really answers. */
    val online = capabilities.map { it?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true }.distinctUntilChanged()

    /** True while there may be internet. After a change of network, the check takes a while, or fails although much works. */
    val connected = capabilities.map {
        it?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true && !it.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
    }.distinctUntilChanged()

    /** Blocks. Refuses everything that is not on the public internet, like the router at home. */
    fun connect(host: String, port: Int): Socket {
        val network = connectivity.activeNetwork ?: throw IOException("no internet")
        val own = connectivity.getLinkProperties(network)?.linkAddresses.orEmpty()
        // Checked after the lookup, and this address is the one used: a name can point anywhere.
        val address = network.getAllByName(host).firstOrNull { isPublic(it) && own.none { link -> link.covers(it) } }
            ?: throw IOException("not a public address")
        val socket = network.socketFactory.createSocket()
        try {
            socket.connect(InetSocketAddress(address, port), 10_000)
        } catch (e: IOException) {
            socket.close()
            throw e
        }
        return socket
    }
}

internal fun isPublic(address: InetAddress): Boolean {
    val b = address.address.map { it.toInt() and 0xff }
    if (address is Inet4Address) return when (b[0]) {
        0, 10, 127 -> false
        100 -> b[1] !in 64..127 // shared by mobile operators
        169 -> b[1] != 254
        172 -> b[1] !in 16..31
        192 -> !(b[1] == 168 || b[1] == 0 && (b[2] == 0 || b[2] == 2) || b[1] == 88 && b[2] == 99)
        198 -> !(b[1] == 18 || b[1] == 19 || b[1] == 51 && b[2] == 100)
        203 -> !(b[1] == 0 && b[2] == 113)
        else -> b[0] < 224 // above: groups and reserved
    }
    // Mobile networks without IPv4 wrap it in 64:ff9b::/96.
    val wrapped = listOf(0x00, 0x64, 0xff, 0x9b) + List(8) { 0 }
    if (b.take(12) == wrapped) return isPublic(InetAddress.getByAddress(address.address.copyOfRange(12, 16)))
    // Global addresses, without the old tunnels 2002::/16 and 2001::/32, which also wrap IPv4.
    return b[0] and 0xe0 == 0x20 && !(b[0] == 0x20 && (b[1] == 0x02 || b[1] == 0x01 && b[2] == 0 && b[3] == 0))
}
