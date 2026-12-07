package com.carcore.remote.server

import com.carcore.commands.CommandId
import com.carcore.commands.CommandOutcome
import com.carcore.commands.CommandRegistry
import com.carcore.commands.DevicePermissions
import com.carcore.commands.PermissionScope
import com.carcore.remote.KeyboardEvent
import com.carcore.remote.MouseEvent
import com.carcore.remote.RemoteControl
import com.carcore.remote.pairing.InMemoryDeviceStore
import com.carcore.remote.pairing.PairingManager
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL

/**
 * End-to-end test of the local server: real sockets, real HTTP, real WebSocket
 * framing. Runs entirely on the JVM (loopback), no Android device required.
 */
class CarCoreServerTest {

    private lateinit var pairing: PairingManager
    private lateinit var server: CarCoreServer
    private lateinit var control: FakeControl
    private var port = 0

    private class FakeControl : RemoteControl {
        val executed = mutableListOf<String>()

        override fun dispatch(command: CommandId, permissions: DevicePermissions): CommandOutcome {
            CommandRegistry.authorize(command, permissions)?.let { return it }
            executed += command.wire
            return CommandOutcome.Ok()
        }

        override fun mouse(event: MouseEvent): CommandOutcome {
            executed += "mouse.${event.action.wire}"
            return CommandOutcome.Ok()
        }

        override fun keyboard(event: KeyboardEvent): CommandOutcome {
            executed += "keyboard"
            return CommandOutcome.Ok()
        }
    }

    @Before
    fun setUp() {
        pairing = PairingManager(
            store = InMemoryDeviceStore(),
            codeFactory = { "424242" },
            tokenFactory = { "a".repeat(64) },
            deviceIdFactory = { "dev_test" },
        )
        control = FakeControl()
        server = CarCoreServer(
            pairing = pairing,
            control = control,
            unitName = { "CARCORE-TEST" },
            themeId = { "dark_carbon" },
            remotePage = { "<html><body>remote</body></html>" },
        )
        assertTrue(server.start(0))
        port = server.status.value.port
        assertTrue(port > 0)
    }

    @After
    fun tearDown() {
        server.stop()
    }

    private fun get(path: String): Pair<Int, String> {
        val connection = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        val code = connection.responseCode
        val stream = if (code < 400) connection.inputStream else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return code to body
    }

    private fun post(path: String, body: String): Pair<Int, String> {
        val connection = URL("http://127.0.0.1:$port$path").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        connection.setRequestProperty("Content-Type", "application/json")
        connection.outputStream.use { it.write(body.toByteArray()) }
        val code = connection.responseCode
        val stream = if (code < 400) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        return code to text
    }

    private fun pair(): String {
        pairing.beginPairing()
        val (code, body) = post("/api/pair", """{"code":"424242","deviceName":"Test Phone"}""")
        assertEquals(200, code)
        val token = JSONObject(body).getString("token")
        assertEquals(64, token.length)
        return token
    }

    private fun auth(token: String): Client {
        val client = Client()
        client.connect(port)
        client.send("""{"type":"hello","token":"$token","deviceId":"dev_test"}""")
        assertEquals("ready", client.next("ready").getString("type"))
        return client
    }

    @Test
    fun `info endpoint describes the unit`() {
        val (code, body) = get("/api/info")
        assertEquals(200, code)
        val json = JSONObject(body)
        assertEquals("CARCORE-TEST", json.getString("name"))
        assertEquals(1, json.getInt("protocol"))
        assertEquals("/ws", json.getString("remotePath"))
    }

    @Test
    fun `remote button endpoint returns the 44 buttons`() {
        val (code, body) = get("/api/remote-buttons")
        assertEquals(200, code)
        val json = JSONObject(body)
        assertEquals(44, json.getInt("count"))
        assertEquals(44, json.getJSONArray("buttons").length())
        assertEquals(4, json.getInt("columns"))
        assertEquals(200, get("/").first)
    }

    @Test
    fun `unknown endpoint is a 404`() {
        assertEquals(404, get("/nope").first)
    }

    @Test
    fun `wrong pairing code is rejected`() {
        pairing.beginPairing()
        val (code, _) = post("/api/pair", """{"code":"000000","deviceName":"Phone"}""")
        assertEquals(403, code)
        assertEquals(0, pairing.devices().size)
    }

    @Test
    fun `pair then send a command over websocket`() {
        val token = pair()
        val client = auth(token)
        client.send("""{"type":"command","id":"r1","command":"VOL_UP"}""")
        val result = client.next("result")
        assertEquals("result", result.getString("type"))
        assertEquals("ok", result.getString("status"))
        assertEquals("r1", result.getString("id"))
        assertTrue(control.executed.contains("VOL_UP"))
        client.close()
    }

    @Test
    fun `system command is denied for default permissions`() {
        val client = auth(pair())
        client.send("""{"type":"command","id":"p1","command":"POWER"}""")
        val result = client.next("result")
        assertEquals("denied", result.getString("status"))
        assertTrue(!control.executed.contains("POWER"))
        client.close()
    }

    @Test
    fun `system command works after granting the permission`() {
        val token = pair()
        pairing.setPermissions(
            "dev_test",
            DevicePermissions(DevicePermissions.DEFAULT.scopes + PermissionScope.SYSTEM),
        )
        val client = auth(token)
        client.send("""{"type":"command","id":"p1","command":"POWER"}""")
        assertEquals("ok", client.next("result").getString("status"))
        client.close()
    }

    @Test
    fun `unknown command is rejected`() {
        val client = auth(pair())
        client.send("""{"type":"command","id":"x1","command":"FORMAT_C"}""")
        val result = client.next("result")
        assertEquals("denied", result.getString("status"))
        assertEquals("FORMAT_C", result.getString("command"))
        client.close()
    }

    @Test
    fun `commands without authentication are refused`() {
        val client = Client()
        client.connect(port)
        client.send("""{"type":"command","id":"a1","command":"VOL_UP"}""")
        assertEquals("error", client.next("error").getString("type"))
        assertTrue(!control.executed.contains("VOL_UP"))
        client.close()
    }

    @Test
    fun `revoked device is disconnected`() {
        val token = pair()
        pairing.revoke("dev_test")
        val client = Client()
        client.connect(port)
        client.send("""{"type":"hello","token":"$token"}""")
        assertEquals("error", client.next("error").getString("type"))
        assertEquals(4001, client.awaitClose())
    }

    @Test
    fun `keyboard events are executed`() {
        val client = auth(pair())
        client.send("""{"type":"keyboard","key":"ENTER"}""")
        client.send("""{"type":"command","id":"k1","command":"VOL_DOWN"}""")
        client.next("result")
        assertTrue(control.executed.contains("keyboard"))
        assertTrue(control.executed.contains("VOL_DOWN"))
        client.close()
    }

    @Test
    fun `ping is answered with pong`() {
        val client = auth(pair())
        client.send("""{"type":"ping","t":1234}""")
        val pong = client.next("pong")
        assertEquals("pong", pong.getString("type"))
        assertEquals(1234L, pong.getLong("t"))
        client.close()
    }

    /** Minimal WebSocket client: masked text frames out, unmasked frames in. */
    private class Client {
        private lateinit var socket: Socket
        private lateinit var input: InputStream
        private lateinit var output: OutputStream

        var closeCode = -1
            private set

        fun connect(port: Int) {
            socket = Socket("127.0.0.1", port)
            socket.soTimeout = 5_000
            input = socket.getInputStream()
            output = socket.getOutputStream()
            val request = buildString {
                append("GET /ws HTTP/1.1\r\n")
                append("Host: 127.0.0.1:$port\r\n")
                append("Upgrade: websocket\r\n")
                append("Connection: Upgrade\r\n")
                append("Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n")
                append("Sec-WebSocket-Version: 13\r\n\r\n")
            }
            output.write(request.toByteArray())
            output.flush()
            val headers = StringBuilder()
            while (!headers.endsWith("\r\n\r\n")) {
                val byte = input.read()
                require(byte >= 0) { "Server closed during handshake" }
                headers.append(byte.toChar())
            }
            require(headers.contains(" 101 ")) { "Handshake failed: $headers" }
        }

        fun send(text: String) {
            val payload = text.toByteArray()
            require(payload.size < 126)
            val frame = ByteArrayOutputStream()
            frame.write(0x81)
            frame.write(0x80 or payload.size)
            frame.write(byteArrayOf(0, 0, 0, 0))
            frame.write(payload)
            output.write(frame.toByteArray())
            output.flush()
        }

        private fun readByte(): Int {
            val value = input.read()
            require(value >= 0) { "Socket closed" }
            return value
        }

        private fun readFrame(): Pair<Int, ByteArray> {
            val first = readByte()
            val second = readByte()
            val opcode = first and 0x0F
            var length = second and 0x7F
            if (length == 126) {
                length = (readByte() shl 8) or readByte()
            } else if (length == 127) {
                var extended = 0L
                repeat(8) { extended = (extended shl 8) or readByte().toLong() }
                length = extended.toInt()
            }
            val payload = ByteArray(length) { readByte().toByte() }
            return opcode to payload
        }

        fun next(expectedType: String? = null): JSONObject {
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                val (opcode, payload) = readFrame()
                when (opcode) {
                    0x1 -> {
                        val message = JSONObject(String(payload))
                        // Status broadcasts can arrive at any time; skip them
                        // unless the test asked for one explicitly.
                        if (expectedType == null || message.optString("type") == expectedType) {
                            return message
                        }
                    }
                    0x8 -> {
                        closeCode = if (payload.size >= 2) {
                            ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)
                        } else {
                            1005
                        }
                        error("Closed with $closeCode")
                    }

                    else -> Unit
                }
            }
            error("No message received")
        }

        fun awaitClose(): Int {
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                val frame = try {
                    readFrame()
                } catch (e: SocketTimeoutException) {
                    break
                } catch (e: Exception) {
                    break
                }
                if (frame.first == 0x8) {
                    closeCode = if (frame.second.size >= 2) {
                        ((frame.second[0].toInt() and 0xFF) shl 8) or (frame.second[1].toInt() and 0xFF)
                    } else {
                        1005
                    }
                    break
                }
            }
            return closeCode
        }

        fun close() {
            try {
                output.write(byteArrayOf(0x88.toByte(), 0x80.toByte(), 0, 0, 0, 0))
                output.flush()
            } catch (ignored: Exception) {
            }
            try {
                socket.close()
            } catch (ignored: Exception) {
            }
        }
    }
}
