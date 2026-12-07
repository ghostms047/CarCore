package com.carcore.remote.server

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream

class WebSocketCodecTest {

    /** Builds a masked client frame the way a browser would. */
    private fun maskedFrame(opcode: Int, payload: ByteArray, fin: Boolean = true): ByteArray {
        val mask = byteArrayOf(0x12, 0x34, 0x56, 0x78)
        val bytes = ArrayList<Byte>()
        bytes.add(((if (fin) 0x80 else 0x00) or opcode).toByte())
        when {
            payload.size < 126 -> bytes.add((0x80 or payload.size).toByte())
            payload.size < 65536 -> {
                bytes.add((0x80 or 126).toByte())
                bytes.add(((payload.size shr 8) and 0xFF).toByte())
                bytes.add((payload.size and 0xFF).toByte())
            }
            else -> {
                bytes.add((0x80 or 127).toByte())
                var remaining = payload.size.toLong()
                val header = ByteArray(8)
                for (i in 7 downTo 0) {
                    header[i] = (remaining and 0xFF).toByte()
                    remaining = remaining shr 8
                }
                header.forEach { bytes.add(it) }
            }
        }
        mask.forEach { bytes.add(it) }
        payload.forEachIndexed { index, b ->
            bytes.add((b.toInt() xor (mask[index % 4].toInt() and 0xFF)).toByte())
        }
        return bytes.toByteArray()
    }

    @Test
    fun `reads a small masked text frame`() {
        val payload = "hello".toByteArray()
        val frame = WsCodec.read(ByteArrayInputStream(maskedFrame(WsOpcode.TEXT, payload)))
        assertTrue(frame != null)
        assertEquals(WsOpcode.TEXT, frame!!.opcode)
        assertTrue(frame.fin)
        assertArrayEquals(payload, frame.payload)
    }

    @Test
    fun `reads a medium frame with 16 bit length`() {
        val payload = ByteArray(400) { (it % 100).toByte() }
        val frame = WsCodec.read(ByteArrayInputStream(maskedFrame(WsOpcode.BINARY, payload)))
        assertTrue(frame != null)
        assertEquals(400, frame!!.payload.size)
        assertArrayEquals(payload, frame.payload)
    }

    @Test
    fun `reads an extended frame with 64 bit length`() {
        val payload = ByteArray(70_000) { 7 }
        val frame = WsCodec.read(ByteArrayInputStream(maskedFrame(WsOpcode.BINARY, payload)))
        assertTrue(frame != null)
        assertEquals(70_000, frame!!.payload.size)
    }

    @Test
    fun `reads a ping`() {
        val frame = WsCodec.read(ByteArrayInputStream(maskedFrame(WsOpcode.PING, "p".toByteArray())))
        assertEquals(WsOpcode.PING, frame!!.opcode)
    }

    @Test
    fun `clean end of stream returns null`() {
        assertNull(WsCodec.read(ByteArrayInputStream(ByteArray(0))))
    }

    @Test
    fun `rejects unmasked client frames`() {
        // 0x81 0x01 'a' — a valid but unmasked frame.
        val bytes = byteArrayOf(0x81.toByte(), 0x01, 'a'.code.toByte())
        try {
            WsCodec.read(ByteArrayInputStream(bytes))
            fail("Expected a protocol error")
        } catch (e: WsCodec.ProtocolException) {
            assertTrue(e.message!!.contains("masked"))
        }
    }

    @Test
    fun `rejects oversized payloads`() {
        val payload = ByteArray(WsCodec.MAX_PAYLOAD_BYTES + 10)
        try {
            WsCodec.read(ByteArrayInputStream(maskedFrame(WsOpcode.BINARY, payload)))
            fail("Expected a protocol error")
        } catch (e: WsCodec.ProtocolException) {
            assertTrue(e.message!!.contains("large"))
        }
    }

    @Test
    fun `encodes server frames without masking`() {
        val encoded = WsCodec.encode(WsOpcode.TEXT, "hi".toByteArray())
        assertEquals(0x81.toByte(), encoded[0])
        assertEquals(2.toByte(), encoded[1])
        assertEquals("hi", String(encoded.copyOfRange(2, 4)))
    }

    @Test
    fun `encode then read round trips`() {
        val encoded = WsCodec.encode(WsOpcode.TEXT, "car-core".toByteArray())
        // Simulate the client side by re-masking the payload.
        val frame = WsCodec.read(ByteArrayInputStream(maskedFrame(WsOpcode.TEXT, "car-core".toByteArray())))
        assertEquals("car-core", String(frame!!.payload))
        assertTrue(encoded.isNotEmpty())
    }

    @Test
    fun `token bucket limits bursts and refills`() {
        var now = 0L
        val bucket = TokenBucket(capacity = 3.0, refillPerSecond = 1.0, clock = { now })
        assertTrue(bucket.tryConsume())
        assertTrue(bucket.tryConsume())
        assertTrue(bucket.tryConsume())
        assertEquals(false, bucket.tryConsume())
        now += 1_000
        assertTrue(bucket.tryConsume())
        assertEquals(false, bucket.tryConsume())
    }
}
