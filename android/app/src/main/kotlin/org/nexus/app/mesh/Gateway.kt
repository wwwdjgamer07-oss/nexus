package org.nexus.app.mesh

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.nexus.app.core.NexusCoreRepository
import org.nexus.app.core.ffi.TunnelFrame
import org.nexus.app.core.ffi.TunnelKind
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URL
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds

/** For each friend. Generous for messages and web pages, not for video. */
const val GATEWAY_BYTES_PER_DAY = 50_000_000L
private const val BYTES_PER_SECOND = 256_000
private const val MAX_STREAMS = 8
private const val CHUNK = 16 * 1024
private const val SAVE_EVERY = 256_000

/** Instead of a host: the stream carries requests to the DHT, one answer each. */
private const val DHT_TARGET = "dht"

/** About what one request costs the gateway, as the DHT asks dozens of computers. */
private const val DHT_BYTES = 20_000
private val DHT_TIMEOUT = 60.seconds

/** Fixed, because people type it into other apps. */
const val PROXY_PORT = 47_822
private const val IDLE_MS = 5 * 60_000
private val OPEN_TIMEOUT = 30.seconds

data class SharingState(
    val sharing: Boolean = false,
    /** This phone has internet to share. */
    val online: Boolean = false,
    /** Friends using it right now. */
    val users: Int = 0,
    val bytesToday: Long = 0,
)

/**
 * Passes TCP connections of friends on to the internet, and uses a friend's internet the same way.
 * They travel inside the encrypted link to a friend, so the gateway opens no port at all. Rust lets in
 * friends only. Only port 443 is allowed, so the content is TLS and the gateway cannot read it.
 */
class Gateway(
    private val scope: CoroutineScope,
    private val core: NexusCoreRepository,
    private val mesh: Mesh,
    online: Flow<Boolean>,
    /** What the user chose. Kept by the caller. */
    val sharing: MutableStateFlow<Boolean>,
    private val openDht: () -> Dht = ::OwnDht,
    private val connect: (host: String, port: Int) -> Socket,
) {
    /** One TCP connection. [toGateway] is the direction in which this phone sends. */
    private data class Key(val pipe: Pipe, val stream: UInt, val toGateway: Boolean)

    private class Stream(val key: Key, val peerId: String) {
        /** The other side waits for an ACK after each piece, so one place is enough. */
        val incoming = Channel<ByteArray>(1)
        val acks = Channel<Unit>(1)

        @Volatile var socket: Socket? = null

        /** What has arrived is still passed on. */
        fun end() {
            incoming.close()
            acks.close()
        }

        fun close() {
            end()
            socket?.let { quietly { it.close() } }
        }
    }

    private class Budget {
        val lock = Mutex()
        var day = 0L
        var used = 0L
        var unsaved = 0
        var nextAt = 0L
    }

    private val streams = ConcurrentHashMap<Key, Stream>()
    private val budgets = ConcurrentHashMap<String, Budget>()
    private val nextStream = AtomicInteger()

    /** Reads block here, so they must not use up the threads of the mesh. */
    private val io = Dispatchers.IO.limitedParallelism(64)
    private val users = MutableStateFlow(0)
    private val bytesToday = MutableStateFlow(0L)

    val state: StateFlow<SharingState> =
        combine(sharing, online, users, bytesToday, ::SharingState).stateIn(scope, SharingStarted.Eagerly, SharingState())

    init {
        scope.launch(io) { for (message in mesh.tunnels) receive(message) }
        scope.launch(io) { mesh.linkChanges.collect { streams.values.filterNot { mesh.isOpen(it.key.pipe) }.forEach { it.close() } } }
        scope.launch(io) {
            combine(sharing, online, core.device) { on, net, device -> (on && net) to (device?.paused == true) }.collect { (on, paused) ->
                core.setGateway(on) // Rust pauses it while saving power
                if (!on || paused) streams.values.filterNot { it.key.toGateway }.forEach { it.close() }
                bytesToday.value = core.gatewayUse(today())
            }
        }
    }

    private fun send(key: Key, kind: TunnelKind, data: ByteArray = ByteArray(0)) =
        mesh.sendTunnel(key.pipe, TunnelFrame(key.stream, key.toGateway, kind, data))

    /** Must not wait: everybody's traffic comes through here. */
    private fun receive(message: TunnelMessage) {
        val frame = message.frame
        val key = Key(message.pipe, frame.stream, !frame.toGateway)
        val stream = streams[key]
        when (frame.kind) {
            TunnelKind.OPEN -> when {
                !frame.toGateway || stream != null -> Unit
                streams.values.count { it.peerId == message.peerId && !it.key.toGateway } >= MAX_STREAMS -> send(key, TunnelKind.CLOSE)
                else -> {
                    val opened = Stream(key, message.peerId)
                    streams[key] = opened
                    countUsers()
                    scope.launch(io) { serve(opened, frame.data.decodeToString()) }
                }
            }
            TunnelKind.DATA -> if (stream == null || stream.incoming.trySend(frame.data).isFailure) {
                stream?.close()
                send(key, TunnelKind.CLOSE)
            }
            TunnelKind.ACK -> stream?.acks?.trySend(Unit)
            TunnelKind.CLOSE -> stream?.end()
        }
    }

    private fun countUsers() {
        users.value = streams.values.filterNot { it.key.toGateway }.distinctBy { it.peerId }.size
    }

    /** As the gateway. */
    private suspend fun serve(stream: Stream, target: String) {
        val budget = budgets.getOrPut(stream.peerId) { Budget() }
        try {
            if (target == DHT_TARGET) return serveDht(stream, budget)
            val (host, port) = parseTarget(target) ?: return
            if (!allow(budget, stream.peerId, 0)) return
            val socket = connect(host, port)
            stream.socket = socket
            // The friend may have given up during the lookup.
            if (!mesh.isOpen(stream.key.pipe) || !send(stream.key, TunnelKind.ACK)) return
            carry(stream, socket, socket.getInputStream()) { allow(budget, stream.peerId, it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.i(TAG, "Gateway connection failed: ${e.javaClass.simpleName}") // no addresses in the log
        } finally {
            finish(stream)
            countUsers()
            budget.lock.withLock { save(budget, stream.peerId) }
        }
    }

    /** Requests are sealed, signed and the same for everybody: nothing here could be read or changed. Rust checks them. */
    private suspend fun serveDht(stream: Stream, budget: Budget) {
        if (!allow(budget, stream.peerId, 0) || !send(stream.key, TunnelKind.ACK)) return
        openDht().use { dht ->
            while (true) {
                val request = withTimeoutOrNull(DHT_TIMEOUT) { stream.incoming.receiveCatching().getOrNull() } ?: break
                if (!allow(budget, stream.peerId, DHT_BYTES)) break
                val answer = dht.perform(request)?.let { byteArrayOf(1) + it } ?: byteArrayOf(0)
                if (!send(stream.key, TunnelKind.DATA, answer)) break
            }
        }
    }

    private fun finish(stream: Stream) {
        send(stream.key, TunnelKind.CLOSE)
        streams.remove(stream.key, stream)
        stream.close()
    }

    /** Passes bytes both ways until one side is done. */
    private suspend fun carry(stream: Stream, socket: Socket, input: InputStream, allow: suspend (Int) -> Boolean) = coroutineScope {
        socket.soTimeout = IDLE_MS
        val output: OutputStream = socket.getOutputStream()
        launch {
            val buffer = ByteArray(CHUNK)
            try {
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0 || !allow(count) || !send(stream.key, TunnelKind.DATA, buffer.copyOf(count))) break
                    stream.acks.receiveCatching().getOrNull() ?: break
                }
            } catch (_: IOException) {
            }
            stream.end()
        }
        try {
            for (data in stream.incoming) {
                if (!allow(data.size)) break
                output.write(data)
                if (!send(stream.key, TunnelKind.ACK)) break
            }
        } catch (_: IOException) {
        } finally {
            stream.close() // also ends the blocked read above
        }
    }

    /** Waits as long as the speed limit says. False once the day's share is used up. */
    private suspend fun allow(budget: Budget, peerId: String, bytes: Int): Boolean {
        val wait = budget.lock.withLock {
            val today = today()
            if (budget.day != today) {
                budget.used = core.addGatewayUse(peerId, today, 0)
                budget.day = today
                budget.unsaved = 0
                bytesToday.value = core.gatewayUse(today)
            }
            if (budget.used + bytes > GATEWAY_BYTES_PER_DAY || budget.used >= GATEWAY_BYTES_PER_DAY) return false
            budget.used += bytes
            budget.unsaved += bytes
            bytesToday.update { it + bytes }
            if (budget.unsaved >= SAVE_EVERY) save(budget, peerId)
            val now = System.nanoTime() / 1_000_000
            val start = maxOf(now, budget.nextAt)
            budget.nextAt = start + bytes * 1_000L / BYTES_PER_SECOND
            start - now
        }
        delay(wait)
        return true
    }

    private suspend fun save(budget: Budget, peerId: String) {
        if (budget.unsaved == 0) return
        core.addGatewayUse(peerId, budget.day, budget.unsaved)
        budget.unsaved = 0
    }

    private fun today() = LocalDate.now().toEpochDay()

    // ---- The phone without internet ----

    private var proxy: ServerSocket? = null // guarded by this

    /** Other apps on this phone can use the friend's internet through 127.0.0.1. */
    val using = MutableStateFlow(false)

    /** Returns why it failed, or null. */
    @Synchronized
    fun use(on: Boolean): String? {
        if (on == using.value) return null
        proxy?.let { quietly { it.close() } }
        proxy = null
        if (on) {
            // On this address nobody but this phone can connect.
            val server = try {
                ServerSocket(PROXY_PORT, MAX_STREAMS, LOOPBACK)
            } catch (_: IOException) {
                return "Another app uses port $PROXY_PORT."
            }
            proxy = server
            scope.launch(io) { accept(server) }
        } else {
            streams.values.filter { it.key.toGateway }.forEach { it.close() }
        }
        using.value = on
        return null
    }

    private fun accept(server: ServerSocket) {
        while (true) {
            val client = try {
                server.accept()
            } catch (_: SocketException) {
                return // switched off
            }
            scope.launch(io) {
                try {
                    client.use { tunnel(it) }
                } catch (e: IOException) {
                    Log.i(TAG, "Connection through the gateway ended: ${e.javaClass.simpleName}")
                }
            }
        }
    }

    /** To the friend who shares internet. The caller finishes it. */
    private fun newStream(): Stream? {
        val peerId = core.mesh.value?.gateway?.takeIf { it.usable }?.id
        val pipe = peerId?.let(mesh::pipe) ?: return null
        return Stream(Key(pipe, nextStream.getAndIncrement().toUInt(), true), peerId).also { streams[it.key] = it }
    }

    private suspend fun open(stream: Stream, target: String) = send(stream.key, TunnelKind.OPEN, target.toByteArray()) &&
        withTimeoutOrNull(OPEN_TIMEOUT) { stream.acks.receiveCatching().getOrNull() } != null

    /** The DHT over a friend's internet. Opens with the first request. */
    fun friendsDht() = object : Dht {
        private val stream = lazy { newStream() }
        private var ready = false

        override fun perform(request: ByteArray): ByteArray? = runBlocking {
            val stream = stream.value ?: return@runBlocking null
            if (!ready && !open(stream, DHT_TARGET)) return@runBlocking null
            ready = true
            if (!send(stream.key, TunnelKind.DATA, request)) return@runBlocking null
            val answer = withTimeoutOrNull(DHT_TIMEOUT) { stream.incoming.receiveCatching().getOrNull() }
            answer?.takeIf { it.isNotEmpty() && it[0] == 1.toByte() }?.drop(1)?.toByteArray()
        }

        override fun close() {
            if (stream.isInitialized()) stream.value?.let(::finish)
        }
    }

    private suspend fun tunnel(client: Socket) {
        fun answer(line: String) = client.getOutputStream().write("HTTP/1.1 $line\r\n\r\n".toByteArray())
        client.soTimeout = 10_000
        val input = client.getInputStream().buffered()
        val target = connectTarget(readHead(input)) ?: return answer("403 Only HTTPS")
        val stream = newStream() ?: return answer("503 No gateway in reach")
        stream.socket = client
        try {
            if (!open(stream, target)) return answer("502 The gateway cannot connect")
            answer("200 Connected")
            carry(stream, client, input) { true }
        } finally {
            finish(stream)
        }
    }

    /** True if a web page can be reached through the friend's phone. */
    suspend fun check(): Boolean = withContext(io) {
        val proxy = Proxy(Proxy.Type.HTTP, InetSocketAddress(LOOPBACK, PROXY_PORT))
        val request = URL("https://example.com/").openConnection(proxy) as HttpURLConnection
        try {
            request.requestMethod = "HEAD"
            request.connectTimeout = 30_000
            request.readTimeout = 30_000
            request.responseCode > 0 // any answer came over TLS, even a refusal
        } catch (e: IOException) {
            Log.w(TAG, "Gateway check failed: $e")
            false
        } finally {
            request.disconnect()
        }
    }
}

private val LOOPBACK = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))

/** Up to the empty line. Throws if there is none within 8 kB. */
private fun readHead(input: InputStream): String {
    val head = StringBuilder()
    while (!head.endsWith("\r\n\r\n")) {
        val next = input.read()
        if (next < 0 || head.length >= 8_192) throw IOException("not a request")
        head.append(next.toChar())
    }
    return head.toString()
}

/** From `CONNECT example.org:443 HTTP/1.1`, or null. */
internal fun connectTarget(head: String): String? {
    val words = head.lineSequence().first().split(' ')
    return words.getOrNull(1)?.takeIf { words.size == 3 && words[0] == "CONNECT" && parseTarget(it) != null }
}

private val HOST = Regex("[A-Za-z0-9]([A-Za-z0-9.-]{0,251}[A-Za-z0-9])?")

/** Host and port, if a gateway may connect there. */
internal fun parseTarget(target: String): Pair<String, Int>? {
    val host = target.substringBeforeLast(':', "")
    return if (HOST.matches(host) && target.endsWith(":443")) host to 443 else null
}
