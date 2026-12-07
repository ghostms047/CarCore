package com.carcore.remote.server

import android.util.Base64
import android.util.Log
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.SocketTimeoutException

/** Minimal, bounded HTTP/1.1 request parser for the local server. */
internal class HttpRequest(
    val method: String,
    val path: String,
    val query: Map<String, String>,
    val headers: Map<String, String>,
    val body: String,
) {
    fun header(name: String): String? = headers[name.lowercase()]

    /** Bearer token from the Authorization header, if any. */
    fun bearerToken(): String? {
        val value = header("authorization") ?: return null
        if (!value.startsWith("Bearer ", ignoreCase = true)) return null
        val token = value.substring(7).trim()
        return token.takeIf { it.isNotEmpty() }
    }

    companion object {
        const val MAX_HEADER_BYTES = 16 * 1024
        const val MAX_BODY_BYTES = 64 * 1024

        /** @return null when the connection did not carry a usable request. */
        fun read(input: InputStream): HttpRequest? {
            val raw = readHead(input) ?: return null
            val lines = raw.split("\r\n").filter { it.isNotEmpty() }
            if (lines.isEmpty()) return null
            val requestLine = lines.first().split(" ")
            if (requestLine.size < 2) return null
            val method = requestLine[0].uppercase()
            val target = requestLine[1]
            val path = target.substringBefore('?')
            val query = parseQuery(target.substringAfter('?', ""))
            val headers = HashMap<String, String>()
            for (line in lines.drop(1)) {
                val idx = line.indexOf(':')
                if (idx <= 0) continue
                headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
            }
            val length = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
            val body = if (length > 0) readFully(input, length).toString(Charsets.UTF_8) else ""
            return HttpRequest(method, path, query, headers, body)
        }

        private fun readHead(input: InputStream): String? {
            val out = ByteArrayOutputStream()
            var matched = 0
            val delimiter = byteArrayOf(13, 10, 13, 10)
            while (out.size() < MAX_HEADER_BYTES) {
                val b = try {
                    input.read()
                } catch (e: SocketTimeoutException) {
                    return null
                }
                if (b < 0) return null
                out.write(b)
                matched = if (b.toByte() == delimiter[matched]) matched + 1 else if (b.toByte() == delimiter[0]) 1 else 0
                if (matched == delimiter.size) {
                    val raw = out.toString("UTF-8")
                    return raw.removeSuffix("\r\n\r\n")
                }
            }
            return null
        }

        private fun readFully(input: InputStream, length: Int): ByteArray {
            val buffer = ByteArray(length)
            var read = 0
            while (read < length) {
                val n = input.read(buffer, read, length - read)
                if (n <= 0) break
                read += n
            }
            return if (read == length) buffer else buffer.copyOf(read)
        }

        private fun parseQuery(query: String): Map<String, String> {
            if (query.isEmpty()) return emptyMap()
            return query.split('&').mapNotNull { pair ->
                if (pair.isEmpty()) return@mapNotNull null
                val key = pair.substringBefore('=')
                val value = pair.substringAfter('=', "").replace('+', ' ')
                decode(key) to decode(value)
            }.toMap()
        }

        private fun decode(value: String): String =
            try {
                java.net.URLDecoder.decode(value, "UTF-8")
            } catch (e: Exception) {
                value
            }
    }
}

/** Helpers keeping the hand-written HTTP responses consistent. */
internal object Http {
    const val CORS = "Access-Control-Allow-Origin: *"

    fun response(
        status: Int,
        body: String,
        contentType: String = "application/json; charset=utf-8",
        extraHeaders: List<String> = emptyList(),
    ): ByteArray {
        val reason = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            429 -> "Too Many Requests"
            else -> "Error"
        }
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("$CORS\r\n")
            for (h in extraHeaders) append(h).append("\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)
        return head + bytes
    }

    fun log(message: String) = Log.d("CarCoreServer", message)

    fun webSocketHandshake(key: String): String {
        val accept = Base64.encodeToString(
            java.security.MessageDigest.getInstance("SHA-1")
                .digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.ISO_8859_1)),
            Base64.NO_WRAP,
        )
        return buildString {
            append("HTTP/1.1 101 Switching Protocols\r\n")
            append("Upgrade: websocket\r\n")
            append("Connection: Upgrade\r\n")
            append("Sec-WebSocket-Accept: $accept\r\n\r\n")
        }
    }
}

internal fun BufferedInputStream.readExactly(count: Int): ByteArray? {
    val buffer = ByteArray(count)
    var read = 0
    while (read < count) {
        val n = read(buffer, read, count - read)
        if (n <= 0) return null
        read += n
    }
    return buffer
}
