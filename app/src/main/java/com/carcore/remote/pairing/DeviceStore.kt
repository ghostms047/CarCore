package com.carcore.remote.pairing

import com.carcore.commands.DevicePermissions
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

/** A phone that successfully completed the local pairing handshake. */
data class PairedDevice(
    val id: String,
    val name: String,
    /** SHA-256 of the session token; the token itself is never stored. */
    val tokenHash: String,
    val permissions: DevicePermissions,
    val pairedAt: Long,
    var lastSeenAt: Long = pairedAt,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("permissions", JSONArray(permissions.toWireList()))
        .put("pairedAt", pairedAt)
        .put("lastSeenAt", lastSeenAt)

    companion object {
        fun fromJson(obj: JSONObject): PairedDevice? {
            val id = obj.optString("id").takeIf { it.isNotEmpty() } ?: return null
            val hash = obj.optString("tokenHash").takeIf { it.isNotEmpty() } ?: return null
            val perms = obj.optJSONArray("permissions")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotEmpty) }
            } ?: emptyList()
            return PairedDevice(
                id = id,
                name = obj.optString("name", "Phone"),
                tokenHash = hash,
                permissions = DevicePermissions.fromWire(perms),
                pairedAt = obj.optLong("pairedAt", 0L),
                lastSeenAt = obj.optLong("lastSeenAt", 0L),
            )
        }
    }
}

/** Persistence boundary for paired devices, swappable for tests. */
interface DeviceStore {
    fun all(): List<PairedDevice>
    fun findByTokenHash(hash: String): PairedDevice?
    fun findByDeviceId(deviceId: String): PairedDevice?
    fun upsert(device: PairedDevice)
    fun remove(deviceId: String)
    fun updateLastSeen(deviceId: String, time: Long)
}

class InMemoryDeviceStore : DeviceStore {
    private val devices = LinkedHashMap<String, PairedDevice>()

    @Synchronized
    override fun all(): List<PairedDevice> = devices.values.toList()

    @Synchronized
    override fun findByTokenHash(hash: String): PairedDevice? =
        devices.values.firstOrNull { it.tokenHash == hash }

    @Synchronized
    override fun findByDeviceId(deviceId: String): PairedDevice? = devices[deviceId]

    @Synchronized
    override fun upsert(device: PairedDevice) {
        devices[device.id] = device
    }

    @Synchronized
    override fun remove(deviceId: String) {
        devices.remove(deviceId)
    }

    @Synchronized
    override fun updateLastSeen(deviceId: String, time: Long) {
        devices[deviceId]?.lastSeenAt = time
    }
}

internal object Tokens {
    private val random = SecureRandom()

    fun newToken(): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun newDeviceId(): String {
        val bytes = ByteArray(8)
        random.nextBytes(bytes)
        return "dev_" + bytes.joinToString("") { "%02x".format(it) }
    }

    fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
