package org.nexus.app.calls

import org.nexus.app.mesh.CallPath
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.concurrent.thread

private val LOOPBACK: InetAddress = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
private const val MAX_DATAGRAM = 2_048
private const val BUFFER = 512 * 1024

/**
 * Passes call packets between WebRTC, which only talks to this phone itself, and one Wi-Fi link.
 * WebRTC refuses the addresses of Wi-Fi Aware and does not see Wi-Fi Direct. This way it needs
 * neither, media cannot take any other network, and changing links does not restart the call.
 * The packets are already encrypted.
 */
class MediaBridge : AutoCloseable {
    private class Outside(val path: CallPath, val socket: DatagramSocket)

    private val inside = DatagramSocket(0, LOOPBACK).apply { receiveBufferSize = BUFFER }

    @Volatile private var outside: Outside? = null

    @Volatile private var peerPort = 0

    /** WebRTC's own port. Packets from other apps on this phone are dropped. */
    @Volatile var webRtcPort = 0

    /** Where WebRTC should send. */
    val port get() = inside.localPort

    init {
        pump(inside) { packet ->
            val to = outside
            if (packet.address == LOOPBACK && packet.port == webRtcPort && to != null && peerPort != 0) {
                packet.socketAddress = InetSocketAddress(to.path.remote, peerPort)
                to.socket.send(packet)
            }
        }
    }

    /** Moves to this link. Returns our port on it, which the other phone needs. */
    fun open(path: CallPath): Int {
        val socket = DatagramSocket(null)
        try {
            path.network?.bindSocket(socket)
            socket.bind(InetSocketAddress(path.local, 0))
            socket.receiveBufferSize = BUFFER
        } catch (e: IOException) {
            socket.close()
            throw e
        }
        peerPort = 0
        val old = outside
        outside = Outside(path, socket)
        old?.socket?.close()
        pump(socket) { packet ->
            if (packet.address == path.remote && packet.port == peerPort && webRtcPort != 0) {
                packet.socketAddress = InetSocketAddress(LOOPBACK, webRtcPort)
                inside.send(packet)
            }
        }
        return socket.localPort
    }

    fun setPeerPort(port: Int) {
        peerPort = port
    }

    private fun pump(from: DatagramSocket, forward: (DatagramPacket) -> Unit) {
        thread(isDaemon = true, name = "nexus-media", priority = Thread.MAX_PRIORITY) {
            val packet = DatagramPacket(ByteArray(MAX_DATAGRAM), MAX_DATAGRAM)
            while (!from.isClosed) {
                try {
                    packet.length = MAX_DATAGRAM
                    from.receive(packet)
                    forward(packet)
                } catch (_: IOException) {
                    // A lost packet is normal; a lost link makes every send fail until the next one.
                }
            }
        }
    }

    override fun close() {
        inside.close()
        outside?.socket?.close()
    }
}
