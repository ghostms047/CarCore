package com.carcore.remote.server

import android.util.Log
import com.carcore.commands.CommandId
import com.carcore.commands.CommandOutcome
import com.carcore.commands.CommandRegistry
import com.carcore.commands.TvRemoteLayout
import com.carcore.remote.KeyboardEvent
import com.carcore.remote.KeyboardKey
import com.carcore.remote.KeyboardModifier
import com.carcore.remote.MouseAction
import com.carcore.remote.MouseEvent
import com.carcore.remote.RemoteControl
import com.carcore.remote.pairing.PairingManager
import com.carcore.remote.protocol.ClientMessage
import com.carcore.remote.protocol.Protocol
import com.carcore.remote.protocol.ProtocolCodec
import com.carcore.remote.protocol.ServerMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** Snapshot of the local server, rendered by the remote and diagnostics screens. */
data class ServerStatus(
    val running: Boolean = false,
    val port: Int = CarCoreServer.DEFAULT_PORT,
    val clientCount: Int = 0,
    val pairingCode: String? = null,
    val lastCommand: String? = null,
    val lastResult: String? = null,
    val lastError: String? = null,
    val startedAt: Long = 0L,
)

/**
 * CarCore's local, offline-first control server.
 *
 * The unit listens on a LAN socket; the phone talks HTTP for pairing and a single
 * WebSocket for commands and input. No cloud service is involved at any point.
 */
class CarCoreServer(
    private val pairing: PairingManager,
    private val control: RemoteControl,
    private val unitName: () -> String,
    private val themeId: () -> String,
    private val remotePage: () -> String,
    val port: Int = DEFAULT_PORT,
) {
    private val _status = MutableStateFlow(ServerStatus(port = port))
    val status: StateFlow<ServerStatus> = _status.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null

    @Volatile
    private var running = false

    private val connections = CopyOnWriteArrayList<WebSocketConnection>()
    private val httpRequestsInFlight = AtomicInteger(0)

    fun start(portOverride: Int? = null): Boolean {
        if (running) return true
        val targetPort = portOverride ?: port
        return try {
            val socket = ServerSocket()
            socket.reuseAddress = true
            socket.bind(InetSocketAddress("0.0.0.0", targetPort))
            serverSocket = socket
            running = true
            _status.update {
                it.copy(running = true, port = socket.localPort, startedAt = System.currentTimeMillis())
            }
            acceptThread = thread(name = "carcore-accept", isDaemon = true) { acceptLoop(socket) }
            true
        } catch (e: Exception) {
            Http.log("Server start failed: ${e.message}")
            _status.update { it.copy(running = false, lastError = e.message) }
            false
        }
    }

    fun stop() {
        running = false
        try {
            serverSocket?.close()
        } catch (ignored: Exception) {
        }
        serverSocket = null
        connections.forEach { it.close() }
        connections.clear()
        _status.update { it.copy(running = false, clientCount = 0, pairingCode = null) }
    }

    fun rotatePairingCode(): String {
        val code = pairing.beginPairing()
        _status.update { it.copy(pairingCode = code) }
        return code
    }

    fun cancelPairing() {
        pairing.cancelPairing()
        _status.update { it.copy(pairingCode = null) }
    }

    fun kickDevice(deviceId: String) {
        pairing.revoke(deviceId)
        connections.filter { it.device?.id == deviceId }.forEach { it.close(4003) }
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running) {
            val client = try {
                socket.accept()
            } catch (e: Exception) {
                if (running) Log.w("CarCoreServer", "accept failed: ${e.message}")
                break
            }
            thread(name = "carcore-conn", isDaemon = true) {
                handleClient(client)
            }
        }
        _status.update { it.copy(running = false) }
    }

    private fun handleClient(socket: Socket) {
        if (httpRequestsInFlight.get() > MAX_CONCURRENT_HTTP) {
            socket.close()
            return
        }
        httpRequestsInFlight.incrementAndGet()
        try {
            socket.soTimeout = READ_TIMEOUT_MS
            socket.tcpNoDelay = true
            val input = BufferedInputStream(socket.getInputStream())
            val request = HttpRequest.read(input) ?: run {
                socket.close()
                return
            }
            if (request.header("upgrade")?.equals("websocket", ignoreCase = true) == true) {
                upgradeToWebSocket(socket, input, request)
                return
            }
            routeHttp(socket, request)
        } catch (e: Exception) {
            Log.d("CarCoreServer", "Client error: ${e.message}")
            try {
                socket.close()
            } catch (ignored: Exception) {
            }
        } finally {
            httpRequestsInFlight.decrementAndGet()
        }
    }

    private fun upgradeToWebSocket(socket: Socket, input: BufferedInputStream, request: HttpRequest) {
        if (request.path != Protocol.PATH_WS) {
            socket.write(Http.response(404, errorJson("unknown_path", "Unknown endpoint")))
            socket.close()
            return
        }
        val key = request.header("sec-websocket-key")
        if (key.isNullOrBlank()) {
            socket.write(Http.response(400, errorJson("bad_handshake", "Missing Sec-WebSocket-Key")))
            socket.close()
            return
        }
        socket.getOutputStream().write(Http.webSocketHandshake(key).toByteArray(Charsets.ISO_8859_1))
        socket.getOutputStream().flush()
        socket.soTimeout = WEBSOCKET_IDLE_TIMEOUT_MS
        socket.keepAlive = true

        val connection = WebSocketConnection(
            socket = socket,
            input = input,
            clientAddress = socket.inetAddress?.hostAddress ?: "unknown",
            onOpen = {
                _status.update { it.copy(clientCount = connections.size) }
            },
        )
        connection.onClosed = {
            connections.remove(connection)
            _status.update { it.copy(clientCount = connections.size) }
        }
        connections.add(connection)
        _status.update { it.copy(clientCount = connections.size) }
        connection.start { text -> onWebSocketText(connection, text) }
    }

    private fun onWebSocketText(connection: WebSocketConnection, raw: String) {
        when (val message = ProtocolCodec.parse(raw)) {
            is ClientMessage.Hello -> {
                val device = pairing.authenticate(message.token)
                if (device == null) {
                    connection.send(ServerMessage.Error("unauthorized", "Unknown or revoked session").json.toString())
                    connection.close(4001)
                    return
                }
                connection.device = device
                connection.send(
                    ServerMessage.Ready(
                        unitName = unitName(),
                        deviceId = device.id,
                        deviceName = device.name,
                        permissions = device.permissions.toWireList(),
                        theme = themeId(),
                    ).json.toString(),
                )
                publishStatus(null)
            }

            is ClientMessage.Pair -> {
                when (val result = pairing.pair(message.code, message.deviceName, message.deviceId)) {
                    is PairingManager.PairResult.Success -> {
                        connection.device = result.device
                        _status.update { it.copy(pairingCode = null) }
                        connection.send(
                            ServerMessage.Paired(
                                token = result.token,
                                deviceId = result.device.id,
                                deviceName = result.device.name,
                                permissions = result.device.permissions.toWireList(),
                            ).json.toString(),
                        )
                    }

                    is PairingManager.PairResult.Rejected -> {
                        connection.send(ServerMessage.Error("pairing_rejected", result.reason).json.toString())
                    }
                }
            }

            is ClientMessage.Command -> {
                val device = requireDevice(connection) ?: return
                val command = CommandId.fromWire(message.command)
                if (command == null) {
                    reject(connection, message.requestId, message.command, CommandOutcome.Denied("Unknown command"))
                    return
                }
                val outcome = control.dispatch(command, device.permissions)
                report(message.requestId, command.wire, outcome)
                connection.send(
                    ServerMessage.Result(message.requestId, command.wire, outcome.wireStatus, outcome.message)
                        .json.toString(),
                )
            }

            is ClientMessage.Mouse -> {
                val device = requireDevice(connection) ?: return
                if (!device.permissions.allows(com.carcore.commands.PermissionScope.REMOTE)) {
                    return
                }
                val action = MouseAction.fromWire(message.action)
                if (action == null) {
                    report(null, "mouse", CommandOutcome.Denied("Unknown mouse action"))
                    return
                }
                val outcome = control.mouse(
                    MouseEvent(
                        action = action,
                        dx = message.dx ?: 0.0,
                        dy = message.dy ?: 0.0,
                        amount = (message.amount ?: 0).coerceIn(-5, 5),
                        x = message.x?.coerceIn(0.0, 1.0),
                        y = message.y?.coerceIn(0.0, 1.0),
                    ),
                )
                if (action != MouseAction.MOVE) report(null, "mouse.${action.wire}", outcome)
            }

            is ClientMessage.Keyboard -> {
                val device = requireDevice(connection) ?: return
                if (!device.permissions.allows(com.carcore.commands.PermissionScope.REMOTE)) {
                    return
                }
                val modifiers = message.modifiers.mapNotNull { wire ->
                    KeyboardModifier.entries.firstOrNull { it.name.equals(wire, ignoreCase = true) }
                }.toSet()
                val key = message.key?.let(KeyboardKey::fromWire)
                val text = message.text?.take(512)
                if (key == null && text.isNullOrEmpty()) {
                    report(null, "keyboard", CommandOutcome.Denied("Empty keyboard event"))
                    return
                }
                val outcome = control.keyboard(KeyboardEvent(key, text, modifiers))
                report(null, "keyboard.${key?.wire ?: "text"}", outcome)
            }

            is ClientMessage.Ping -> connection.send(ServerMessage.Pong(message.time).json.toString())

            is ClientMessage.StatusRequest -> publishStatus(message.requestId)

            is ClientMessage.Unknown -> connection.send(
                ServerMessage.Error("unknown_message", "Unsupported message type").json.toString(),
            )

            ClientMessage.Malformed -> connection.send(
                ServerMessage.Error("malformed", "Message was not valid JSON").json.toString(),
            )
        }
    }

    private fun requireDevice(
        connection: WebSocketConnection,
    ): com.carcore.remote.pairing.PairedDevice? {
        val device = connection.device
        if (device == null) {
            connection.send(ServerMessage.Error("unauthorized", "Pair this phone first").json.toString())
        }
        return device
    }

    private fun reject(connection: WebSocketConnection, requestId: String, command: String, outcome: CommandOutcome) {
        report(requestId, command, outcome)
        connection.send(
            ServerMessage.Result(requestId, command, outcome.wireStatus, outcome.message).json.toString(),
        )
    }

    private fun report(requestId: String?, command: String, outcome: CommandOutcome) {
        _status.update {
            it.copy(
                lastCommand = command,
                lastResult = outcome.wireStatus,
                lastError = if (outcome is CommandOutcome.Failed) outcome.reason else it.lastError,
            )
        }
    }

    private fun publishStatus(requestId: String?) {
        val deviceNames = pairing.devices().map { it.name }
        val payload = JSONObject()
            .put("unitName", unitName())
            .put("clients", _status.value.clientCount)
            .put("pairedDevices", JSONArray(deviceNames))
            .put("pairingOpen", pairing.isPairingOpen())
            .put("theme", themeId())
        // Only authenticated sessions may see unit and device information.
        connections.filter { it.device != null }
            .forEach { it.send(ServerMessage.Status(requestId, payload).json.toString()) }
    }

    private fun routeHttp(socket: Socket, request: HttpRequest) {
        when {
            request.method == "GET" && (request.path == "/" || request.path == "/index.html") -> {
                val page = remotePage()
                if (page.isEmpty()) {
                    socket.write(Http.response(404, errorJson("no_page", "Remote page unavailable")))
                } else {
                    socket.write(Http.response(200, page, "text/html; charset=utf-8"))
                }
            }

            request.method == "GET" && request.path == Protocol.PATH_INFO -> {
                val info = JSONObject()
                    .put("name", unitName())
                    .put("protocol", Protocol.VERSION)
                    .put("pairingOpen", pairing.isPairingOpen())
                    .put("pairedDevices", pairing.devices().size)
                    .put("remotePath", Protocol.PATH_WS)
                socket.write(Http.response(200, info.toString()))
            }

            request.method == "POST" && request.path == Protocol.PATH_PAIR -> {
                val body = try {
                    JSONObject(request.body)
                } catch (e: Exception) {
                    null
                }
                if (body == null) {
                    socket.write(Http.response(400, errorJson("malformed", "Expected a JSON body")))
                    return
                }
                when (
                    val result = pairing.pair(
                        code = body.optString("code"),
                        deviceName = body.optString("deviceName", "Phone"),
                        requestedDeviceId = body.optString("deviceId").takeIf { it.isNotEmpty() },
                    )
                ) {
                    is PairingManager.PairResult.Success -> {
                        _status.update { it.copy(pairingCode = null) }
                        val json = JSONObject()
                            .put("protocol", Protocol.VERSION)
                            .put("token", result.token)
                            .put("deviceId", result.device.id)
                            .put("deviceName", result.device.name)
                            .put("permissions", JSONArray(result.device.permissions.toWireList()))
                        socket.write(Http.response(200, json.toString()))
                    }

                    is PairingManager.PairResult.Rejected -> {
                        socket.write(Http.response(403, errorJson("pairing_rejected", result.reason)))
                    }
                }
            }

            request.method == "GET" && request.path == Protocol.PATH_STATUS -> {
                val device = pairing.authenticate(request.bearerToken() ?: "")
                if (device == null) {
                    socket.write(Http.response(401, errorJson("unauthorized", "Pair this phone first")))
                    return
                }
                val json = JSONObject()
                    .put("unitName", unitName())
                    .put("protocol", Protocol.VERSION)
                    .put("clients", _status.value.clientCount)
                    .put("pairedDevices", pairing.devices().size)
                    .put("theme", themeId())
                    .put("uptimeMs", System.currentTimeMillis() - _status.value.startedAt)
                socket.write(Http.response(200, json.toString()))
            }

            request.method == "GET" && request.path == Protocol.PATH_BUTTONS -> {
                val buttons = JSONArray()
                TvRemoteLayout.BUTTONS.forEach { button ->
                    buttons.put(
                        JSONObject()
                            .put("id", button.id)
                            .put("command", button.command.wire)
                            .put("glyph", button.glyph)
                            .put("label", button.label)
                            .put("span", button.span)
                            .put("scope", button.command.scope.wire),
                    )
                }
                val json = JSONObject()
                    .put("columns", TvRemoteLayout.COLUMNS)
                    .put("count", buttons.length())
                    .put("permissions", JSONArray(TvRemoteLayout.BUTTONS.map { it.command.scope.wire }.distinct()))
                    .put("buttons", buttons)
                socket.write(Http.response(200, json.toString()))
            }

            else -> socket.write(Http.response(404, errorJson("not_found", "Unknown endpoint")))
        }
    }

    private fun errorJson(code: String, message: String): String =
        JSONObject().put("type", "error").put("code", code).put("message", message).toString()

    private fun Socket.write(bytes: ByteArray) {
        getOutputStream().write(bytes)
        getOutputStream().flush()
    }

    companion object {
        const val DEFAULT_PORT = 8787
        const val READ_TIMEOUT_MS = 10_000
        const val WEBSOCKET_IDLE_TIMEOUT_MS = 90_000
        const val MAX_CONCURRENT_HTTP = 8
    }
}
