package org.nexus.app.mesh

import android.net.Network
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.MutableStateFlow
import org.nexus.app.core.Radio
import java.io.DataInputStream
import java.io.IOException
import java.net.Socket
import kotlin.concurrent.thread

/** Packets over TCP: two length bytes, then the packet. Used by all Wi-Fi radios. */
class SocketPipe(
    private val socket: Socket,
    override val radio: Radio,
    override val initiator: Boolean,
    network: Network? = null,
) : Pipe {
    override val callPath = CallPath(network, socket.localAddress, socket.inetAddress)
    override val maxPacket = 16_384
    override val packets = Channel<ByteArray>(16)

    /** Wi-Fi reports no signal strength per peer. */
    override val rssi = MutableStateFlow<Int?>(null)

    init {
        socket.tcpNoDelay = true
        // A plain thread: a blocked read cannot be cancelled, only ended by closing the socket.
        thread(isDaemon = true, name = "nexus-socket") {
            try {
                val input = DataInputStream(socket.getInputStream().buffered())
                while (true) {
                    val packet = ByteArray(input.readUnsignedShort())
                    if (packet.size > maxPacket) throw IOException("packet too large")
                    input.readFully(packet)
                    if (packets.trySendBlocking(packet).isFailure) break
                }
            } catch (_: IOException) {
            } finally {
                close()
            }
        }
    }

    override suspend fun send(packet: ByteArray) =
        socket.getOutputStream().write(byteArrayOf((packet.size shr 8).toByte(), packet.size.toByte()) + packet)

    override fun close() {
        packets.close()
        try {
            socket.close()
        } catch (_: IOException) {
        }
    }
}
