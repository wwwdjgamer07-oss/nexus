package org.nexus.app.share

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import kotlin.time.Duration.Companion.seconds

private const val MAX_HEADER = 8 * 1024
private const val MAX_BODY = 8 * 1024
private const val MAX_TEXT = 2_000
private const val MAX_NAME = 32
private const val MAX_MESSAGES = 200
private const val MAX_CONNECTIONS = 24
/** Leaves connections free for the chat. */
private const val MAX_DOWNLOADS = 6
private val REQUEST_LIMIT = 10.seconds

class GuestMessage(val id: Int, val name: String, val text: String, val host: Boolean)

/** The chat with browser guests. Only in memory, and separate from the real chats: the server never sees those. */
class GuestRoom {
    /** Part of the address, so that others on the same network cannot walk in. No look-alike characters. */
    val code = SecureRandom().let { random -> String(CharArray(8) { ALPHABET[random.nextInt(ALPHABET.length)] }) }
    private val _messages = MutableStateFlow<List<GuestMessage>>(emptyList())
    val messages = _messages.asStateFlow()

    /** False if there is nothing to post. */
    fun post(name: String, text: String, host: Boolean = false): Boolean {
        val clean = text.trim().take(MAX_TEXT)
        if (clean.isEmpty()) return false
        val who = name.filterNot(Char::isISOControl).trim().take(MAX_NAME).ifEmpty { "Guest" }
        _messages.update { (it + GuestMessage((it.lastOrNull()?.id ?: 0) + 1, who, clean, host)).takeLast(MAX_MESSAGES) }
        return true
    }

    private companion object {
        const val ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"
    }
}

/**
 * A tiny web server for one page, its chat and the APK. It answers only addresses that [serve] was told to allow,
 * and only below the room's secret code.
 */
class ShareServer(private val room: GuestRoom, private val page: String, private val apk: File?) {
    private val connections = Semaphore(MAX_CONNECTIONS)
    private val downloads = Semaphore(MAX_DOWNLOADS)

    /** Runs until cancelled, then closes everything. Blocks its thread, so call it on Dispatchers.IO. */
    suspend fun serve(server: ServerSocket, allowed: (InetAddress) -> Boolean) = coroutineScope {
        // A blocked accept() cannot be cancelled, only ended by closing the socket.
        launch(start = CoroutineStart.UNDISPATCHED) { closing(server) { awaitCancellation() } }
        while (true) {
            val socket = try {
                server.accept()
            } catch (e: IOException) {
                ensureActive()
                throw e
            }
            if (!allowed(socket.inetAddress) || !connections.tryAcquire()) {
                socket.close()
                continue
            }
            launch {
                try {
                    answer(socket)
                } catch (_: IOException) {
                    // Guests come and go.
                } finally {
                    connections.release()
                }
            }.invokeOnCompletion { socket.close() }
        }
    }

    private inline fun closing(it: AutoCloseable, block: () -> Unit) = try {
        block()
    } finally {
        it.close()
    }

    private suspend fun answer(socket: Socket) = coroutineScope {
        val complete = CompletableDeferred<Unit>()
        val guard = launch(start = CoroutineStart.UNDISPATCHED) {
            closing(socket) { if (withTimeoutOrNull(REQUEST_LIMIT) { complete.await() } != null) awaitCancellation() }
        }
        try {
            val request = read(socket.getInputStream().buffered())
            complete.complete(Unit)
            if (request == null) socket.reply(400) else respond(socket, request)
        } finally {
            guard.cancel()
        }
    }

    private class Request(val method: String, val path: String, val query: Map<String, String>, val body: String)

    /** Null if it is malformed or too large. */
    private fun read(input: InputStream): Request? {
        val header = StringBuilder()
        while (!header.endsWith("\r\n\r\n")) {
            val byte = input.read()
            if (byte < 0 || header.length >= MAX_HEADER) return null
            header.append(byte.toChar())
        }
        val lines = header.lines()
        val (method, target) = lines[0].split(' ').takeIf { it.size == 3 } ?: return null
        val length = lines.find { it.startsWith("content-length:", ignoreCase = true) }
            ?.substringAfter(':')?.trim()?.let { it.toIntOrNull() ?: return null } ?: 0
        if (length !in 0..MAX_BODY) return null
        val body = ByteArray(length)
        var at = 0
        while (at < length) {
            val n = input.read(body, at, length - at)
            if (n < 0) return null
            at += n
        }
        val query = try {
            target.substringAfter('?', "").split('&').associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8") }
        } catch (_: IllegalArgumentException) {
            return null
        }
        return Request(method, target.substringBefore('?').removeSuffix("/"), query, body.decodeToString())
    }

    private fun respond(socket: Socket, request: Request) {
        val home = "/${room.code}"
        when (request.method to request.path) {
            "GET" to home -> socket.reply(200, "text/html; charset=utf-8", page.toByteArray())
            "GET" to "$home/messages" -> {
                val after = request.query["after"]?.toIntOrNull() ?: 0
                socket.reply(200, "application/json", json(room.messages.value.filter { it.id > after }).toByteArray())
            }
            "POST" to "$home/messages" -> socket.reply(if (room.post(request.query["name"].orEmpty(), request.body)) 204 else 400)
            "GET" to "$home/nexus.apk" -> when {
                apk == null -> socket.reply(404)
                !downloads.tryAcquire() -> socket.reply(503)
                else -> try {
                    socket.head(200, "application/vnd.android.package-archive", apk.length(), "Content-Disposition: attachment; filename=\"nexus.apk\"\r\n")
                    apk.inputStream().use { it.copyTo(socket.getOutputStream(), 64 * 1024) }
                } finally {
                    downloads.release()
                }
            }
            else -> socket.reply(404, "text/plain", "Scan the QR code again.".toByteArray())
        }
    }

    private fun Socket.reply(status: Int, type: String = "text/plain", body: ByteArray = ByteArray(0)) {
        head(status, type, body.size.toLong())
        getOutputStream().write(body)
    }

    private fun Socket.head(status: Int, type: String, length: Long, extra: String = "") = getOutputStream().write(
        (
            "HTTP/1.1 $status Nexus\r\nContent-Type: $type\r\n" + (if (status == 204) "" else "Content-Length: $length\r\n") +
                "Connection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\n" +
                "Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'\r\n" +
                "$extra\r\n"
            ).toByteArray(),
    )
}

internal fun json(messages: List<GuestMessage>) = messages.joinToString(",", "[", "]") {
    """{"id":${it.id},"name":${quoted(it.name)},"text":${quoted(it.text)},"host":${it.host}}"""
}

private fun quoted(text: String) = buildString {
    append('"')
    for (c in text) if (c == '"' || c == '\\' || c < ' ') append("\\u%04x".format(c.code)) else append(c)
    append('"')
}
