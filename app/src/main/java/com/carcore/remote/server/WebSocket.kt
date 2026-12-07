package com.carcore.remote.server

import android.util.Log
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.net.SocketTimeoutException

/**
 * WebSocket implementation for the local server.
 *
 * Supports the parts of RFC 6455 CarCore needs: text frames, fragmentation,
 * ping/pong keep-alive and a clean close handshake. Server frames are never
 * masked; incoming client frames must be masked and are rejected otherwise.
 */
internal object WsOpcode {
    const val CONTINUATION = 0x0
    const val TEXT = 0x1
    const val BINARY = 0x2
    const val CLOSE = 0x8
    const val PING = 0x9
    const val PONG = 0xA
}

internal class WsFrame(val fin: Boolean, val opcode: Int, val payload: ByteArray)

internal object WsCodec {
    const val MAX_PAYLOAD_BYTES = 128 * 1024
    const val CLOSE_NORMAL = 1000
    const val CLOSE_PROTOCOL_ERROR = 1002
    const val CLOSE_TOO_BIG = 1009

    class ProtocolException(message: String) : Exception(message)

    /** @return null on a clean end of stream. */
    fun read(input: InputStream): WsFrame? {
        val header = readExactly(input, 2) ?: return null
        val first = header[0].toInt()
        val second = header[1].toInt()
        val fin = first and 0x80 != 0
        val opcode = first and 0x0F
        val masked = second and 0x80 != 0
        var length = (second and 0x7F).toLong()

        if (length == 126L) {
            val ext = readExactly(input, 2) ?: return null
            length = (((ext[0].toInt() and 0xFF) shl 8) or (ext[1].toInt() and 0xFF)).toLong()
        } else if (length == 127L) {
            val ext = readExactly(input, 8) ?: return null
            length = 0
            for (b in ext) length = (length shl 8) or (b.toLong() and 0xFF)
        }
        if (length < 0 || length > MAX_PAYLOAD_BYTES) throw ProtocolException("payload too large")
        if ((opcode and 0x8) != 0 && (length > 125)) throw ProtocolException("control frame too large")
        if (!masked) throw ProtocolException("client frames must be masked")

        val mask = readExactly(input, 4) ?: return null
        val payload = if (length == 0L) ByteArray(0) else readExactly(input, length.toInt()) ?: return null
        for (i in payload.indices) {
            payload[i] = (payload[i].toInt() xor (mask[i % 4].toInt() and 0xFF)).toByte()
        }
        return WsFrame(fin, opcode, payload)
    }

    fun encode(opcode: Int, payload: ByteArray, fin: Boolean = true): ByteArray {
        val header = ByteArrayOutputStream()
        header.write((if (fin) 0x80 else 0x00) or (opcode and 0x0F))
        when {
            payload.size < 126 -> header.write(payload.size)
            payload.size < 65536 -> {
                header.write(126)
                header.write((payload.size shr 8) and 0xFF)
                header.write(payload.size and 0xFF)
            }
            else -> {
                header.write(127)
                var len = payload.size.toLong()
                val bytes = ByteArray(8)
                for (i in 7 downTo 0) {
                    bytes[i] = (len and 0xFF).toByte()
                    len = len shr 8
                }
                header.write(bytes)
            }
        }
        header.write(payload)
        return header.toByteArray()
    }

    private fun readExactly(input: InputStream, count: Int): ByteArray? {
        val buffer = ByteArray(count)
        var read = 0
        while (read < count) {
            val n = input.read(buffer, read, count - read)
            if (n <= 0) return null
            read += n
        }
        return buffer
    }
}

/** Token bucket used to rate limit commands from one phone. */
internal class TokenBucket(
    private val capacity: Double = 60.0,
    private val refillPerSecond: Double = 30.0,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var tokens = capacity
    private var lastRefill = clock()

    @Synchronized
    fun tryConsume(cost: Double = 1.0): Boolean {
        val now = clock()
        tokens = minOf(capacity, tokens + (now - lastRefill) / 1000.0 * refillPerSecond)
        lastRefill = now
        if (tokens < cost) return false
        tokens -= cost
        return true
    }
}

/**
 * One authenticated WebSocket connection. Reads runs on its own thread; [send]
 * is thread safe so the command executor may push status updates.
 */
internal class WebSocketConnection(
    private val socket: Socket,
    private val input: BufferedInputStream,
    val clientAddress: String,
    private val onOpen: () -> Unit,
) {
    private val output: OutputStream = socket.getOutputStream()
    private val bucket = TokenBucket()
    private val closedOnce = java.util.concurrent.atomic.AtomicBoolean(false)

    @Volatile
    private var open = true

    /** Set once the session is authenticated; guarded by the server's flow. */
    @Volatile
    var device: com.carcore.remote.pairing.PairedDevice? = null

    /** Invoked exactly once when the socket is gone. */
    @Volatile
    var onClosed: (() -> Unit)? = null

    fun start(onText: (String) -> Unit) {
        onOpen()
        try {
            var fragmented: ByteArrayOutputStream? = null
            var fragmentedOpcode = WsOpcode.TEXT
            while (open) {
                val frame = WsCodec.read(input) ?: break
                when (frame.opcode) {
                    WsOpcode.PING -> sendFrame(WsOpcode.PONG, frame.payload)
                    WsOpcode.PONG -> Unit
                    WsOpcode.CLOSE -> {
                        sendFrame(WsOpcode.CLOSE, frame.payload.take(2).toByteArray())
                        break
                    }

                    WsOpcode.TEXT, WsOpcode.BINARY -> {
                        if (!frame.fin) {
                            fragmented = ByteArrayOutputStream()
                            fragmentedOpcode = frame.opcode
                            fragmented.write(frame.payload)
                        } else {
                            val text = String(frame.payload, Charsets.UTF_8)
                            if (frame.opcode == WsOpcode.TEXT) dispatch(text, onText)
                        }
                    }

                    WsOpcode.CONTINUATION -> {
                        val buffer = fragmented ?: throw WsCodec.ProtocolException("unexpected continuation")
                        if (buffer.size() + frame.payload.size > WsCodec.MAX_PAYLOAD_BYTES) {
                            throw WsCodec.ProtocolException("fragmented message too large")
                        }
                        buffer.write(frame.payload)
                        if (frame.fin) {
                            val text = buffer.toString("UTF-8")
                            fragmented = null
                            if (fragmentedOpcode == WsOpcode.TEXT) dispatch(text, onText)
                        }
                    }

                    else -> throw WsCodec.ProtocolException("unsupported opcode ${frame.opcode}")
                }
            }
        } catch (e: WsCodec.ProtocolException) {
            Log.w("CarCoreWs", "Protocol error: ${e.message}")
            close(WsCodec.CLOSE_PROTOCOL_ERROR)
        } catch (e: SocketTimeoutException) {
            Log.d("CarCoreWs", "Client idle timeout")
        } catch (e: Exception) {
            Log.d("CarCoreWs", "Connection ended: ${e.message}")
        } finally {
            shutdown()
        }
    }

    private fun dispatch(text: String, onText: (String) -> Unit) {
        if (!bucket.tryConsume()) {
            Log.w("CarCoreWs", "Rate limit exceeded for $clientAddress")
            return
        }
        onText(text)
    }

    @Synchronized
    fun send(text: String): Boolean = sendFrame(WsOpcode.TEXT, text.toByteArray(Charsets.UTF_8))

    @Synchronized
    private fun sendFrame(opcode: Int, payload: ByteArray): Boolean {
        if (!open) return false
        return try {
            output.write(WsCodec.encode(opcode, payload))
            output.flush()
            true
        } catch (e: Exception) {
            open = false
            false
        }
    }

    fun close(code: Int = WsCodec.CLOSE_NORMAL) {
        val payload = byteArrayOf(((code shr 8) and 0xFF).toByte(), (code and 0xFF).toByte())
        sendFrame(WsOpcode.CLOSE, payload)
        open = false
        shutdown()
    }

    private fun shutdown() {
        if (!closedOnce.compareAndSet(false, true)) return
        open = false
        try {
            socket.close()
        } catch (ignored: Exception) {
        }
        onClosed?.invoke()
    }
}
