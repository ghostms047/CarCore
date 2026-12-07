package com.carcore.remote.protocol

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolCodecTest {

    @Test
    fun `parses hello`() {
        val message = ProtocolCodec.parse("""{"type":"hello","token":"abc","deviceId":"dev_1"}""")
        assertTrue(message is ClientMessage.Hello)
        message as ClientMessage.Hello
        assertEquals("abc", message.token)
        assertEquals("dev_1", message.deviceId)
    }

    @Test
    fun `parses command`() {
        val message = ProtocolCodec.parse("""{"type":"command","id":"r1","command":"VOL_UP"}""")
        message as ClientMessage.Command
        assertEquals("r1", message.requestId)
        assertEquals("VOL_UP", message.command)
    }

    @Test
    fun `parses mouse with missing fields`() {
        val message = ProtocolCodec.parse("""{"type":"mouse","action":"click"}""")
        message as ClientMessage.Mouse
        assertEquals("click", message.action)
        assertNull(message.dx)
        assertNull(message.amount)
    }

    @Test
    fun `parses keyboard text and modifiers`() {
        val message = ProtocolCodec.parse(
            """{"type":"keyboard","text":"hello","modifiers":["SHIFT","bogus"]}""",
        )
        message as ClientMessage.Keyboard
        assertEquals("hello", message.text)
        assertEquals(listOf("SHIFT", "bogus"), message.modifiers)
    }

    @Test
    fun `unknown type is reported`() {
        val message = ProtocolCodec.parse("""{"type":"teleport"}""")
        assertTrue(message is ClientMessage.Unknown)
        assertEquals("teleport", (message as ClientMessage.Unknown).type)
    }

    @Test
    fun `malformed json does not throw`() {
        assertTrue(ProtocolCodec.parse("{not json") is ClientMessage.Malformed)
        assertTrue(ProtocolCodec.parse("[]") is ClientMessage.Malformed)
        assertTrue(ProtocolCodec.parse("") is ClientMessage.Malformed)
    }

    @Test
    fun `result message serialises protocol fields`() {
        val json = JSONObject(
            ServerMessage.Result("r1", "VOL_UP", "ok", null).json.toString(),
        )
        assertEquals("result", json.getString("type"))
        assertEquals("r1", json.getString("id"))
        assertEquals("VOL_UP", json.getString("command"))
        assertEquals("ok", json.getString("status"))
        assertTrue(!json.has("message"))
    }

    @Test
    fun `ready message carries permissions and theme`() {
        val json = JSONObject(
            ServerMessage.Ready(
                unitName = "CARCORE",
                deviceId = "dev_1",
                deviceName = "Phone",
                permissions = listOf("media"),
                theme = "dark_carbon",
            ).json.toString(),
        )
        assertEquals("ready", json.getString("type"))
        assertEquals(Protocol.VERSION, json.getInt("protocol"))
        assertEquals("dark_carbon", json.getString("theme"))
        assertEquals(1, json.getJSONArray("permissions").length())
    }
}
