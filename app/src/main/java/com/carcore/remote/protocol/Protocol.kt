package com.carcore.remote.protocol

import org.json.JSONArray
import org.json.JSONObject

/**
 * CarCore local protocol (LAN only).
 *
 * Transport:
 *  - HTTP for discovery/info, pairing and status.
 *  - A single WebSocket per paired phone for commands, input and live status.
 *
 * Every message is a JSON object with a `type` field. See `docs/PROTOCOL.md`
 * for the full reference. Bump [PROTOCOL_VERSION] on any breaking change.
 */
object Protocol {
    const val VERSION = 1

    const val PATH_INFO = "/api/info"
    const val PATH_PAIR = "/api/pair"
    const val PATH_STATUS = "/api/status"
    const val PATH_BUTTONS = "/api/remote-buttons"
    const val PATH_WS = "/ws"
}

/** Messages received from a phone. */
sealed class ClientMessage {
    data class Hello(val token: String, val deviceId: String) : ClientMessage()
    data class Pair(val code: String, val deviceName: String, val deviceId: String) : ClientMessage()
    data class Command(val requestId: String, val command: String) : ClientMessage()
    data class Mouse(
        val action: String,
        val dx: Double?,
        val dy: Double?,
        val amount: Int?,
        val x: Double?,
        val y: Double?,
    ) : ClientMessage()

    data class Keyboard(
        val key: String?,
        val text: String?,
        val modifiers: List<String>,
    ) : ClientMessage()

    data class Ping(val time: Long) : ClientMessage()
    data class StatusRequest(val requestId: String) : ClientMessage()
    data class Unknown(val type: String) : ClientMessage()

    object Malformed : ClientMessage()
}

/** Messages sent to a phone. */
sealed class ServerMessage {
    abstract val json: JSONObject

    data class Ready(
        val unitName: String,
        val deviceId: String,
        val deviceName: String,
        val permissions: List<String>,
        val theme: String,
    ) : ServerMessage() {
        override val json: JSONObject = JSONObject()
            .put("type", "ready")
            .put("protocol", Protocol.VERSION)
            .put("unitName", unitName)
            .put("deviceId", deviceId)
            .put("deviceName", deviceName)
            .put("permissions", JSONArray(permissions))
            .put("theme", theme)
    }

    data class Paired(
        val token: String,
        val deviceId: String,
        val deviceName: String,
        val permissions: List<String>,
    ) : ServerMessage() {
        override val json: JSONObject = JSONObject()
            .put("type", "paired")
            .put("protocol", Protocol.VERSION)
            .put("token", token)
            .put("deviceId", deviceId)
            .put("deviceName", deviceName)
            .put("permissions", JSONArray(permissions))
    }

    data class Result(
        val requestId: String,
        val command: String,
        val status: String,
        val message: String?,
    ) : ServerMessage() {
        override val json: JSONObject = JSONObject()
            .put("type", "result")
            .put("id", requestId)
            .put("command", command)
            .put("status", status)
            .apply { if (message != null) put("message", message) }
    }

    data class Status(
        val requestId: String?,
        val payload: JSONObject,
    ) : ServerMessage() {
        override val json: JSONObject = JSONObject()
            .put("type", "status")
            .apply { if (requestId != null) put("id", requestId) }
            .put("server", payload)
    }

    data class Pong(val time: Long) : ServerMessage() {
        override val json: JSONObject = JSONObject().put("type", "pong").put("t", time)
    }

    data class Error(val code: String, val message: String) : ServerMessage() {
        override val json: JSONObject = JSONObject()
            .put("type", "error")
            .put("code", code)
            .put("message", message)
    }

    data class ThemeChanged(val themeId: String) : ServerMessage() {
        override val json: JSONObject = JSONObject().put("type", "theme").put("theme", themeId)
    }
}

object ProtocolCodec {

    fun parse(raw: String): ClientMessage {
        val obj = try {
            JSONObject(raw)
        } catch (e: Exception) {
            return ClientMessage.Malformed
        }
        val type = obj.optString("type", "")
        return when (type) {
            "hello" -> ClientMessage.Hello(
                token = obj.optString("token"),
                deviceId = obj.optString("deviceId"),
            )

            "pair" -> ClientMessage.Pair(
                code = obj.optString("code"),
                deviceName = obj.optString("deviceName").take(64),
                deviceId = obj.optString("deviceId").take(64),
            )

            "command" -> ClientMessage.Command(
                requestId = obj.optString("id"),
                command = obj.optString("command"),
            )

            "mouse" -> ClientMessage.Mouse(
                action = obj.optString("action"),
                dx = obj.optDoubleOrNull("dx"),
                dy = obj.optDoubleOrNull("dy"),
                amount = obj.optIntOrNull("amount"),
                x = obj.optDoubleOrNull("x"),
                y = obj.optDoubleOrNull("y"),
            )

            "keyboard" -> ClientMessage.Keyboard(
                key = obj.optString("key").takeIf { it.isNotEmpty() },
                text = obj.optString("text").takeIf { it.isNotEmpty() },
                modifiers = obj.optJSONArray("modifiers")
                    ?.let { arr -> (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotEmpty) } }
                    ?: emptyList(),
            )

            "ping" -> ClientMessage.Ping(obj.optLong("t", 0L))
            "status" -> ClientMessage.StatusRequest(obj.optString("id"))
            else -> ClientMessage.Unknown(type)
        }
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key, Double.NaN).takeUnless { it.isNaN() } else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null
}
