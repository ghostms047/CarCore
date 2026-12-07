package com.carcore.remote.pairing

import com.carcore.storage.Prefs
import org.json.JSONArray
import org.json.JSONObject

/**
 * SharedPreferences backed device store. The set of paired phones is tiny, so a
 * single JSON document is written on every mutation. Token hashes only.
 */
class PrefsDeviceStore(private val prefs: Prefs) : DeviceStore {

    private val lock = Any()

    private fun load(): MutableMap<String, PairedDevice> {
        val map = LinkedHashMap<String, PairedDevice>()
        try {
            val array = JSONArray(prefs.pairedDevicesJson)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                PairedDevice.fromJson(obj)?.let { map[it.id] = it }
            }
        } catch (e: Exception) {
            // Corrupt payload: start clean rather than crashing the launcher.
        }
        return map
    }

    private fun save(devices: Map<String, PairedDevice>) {
        val array = JSONArray()
        devices.values.forEach { device ->
            array.put(
                device.toJson().put("tokenHash", device.tokenHash),
            )
        }
        prefs.pairedDevicesJson = array.toString()
    }

    override fun all(): List<PairedDevice> = synchronized(lock) { load().values.toList() }

    override fun findByTokenHash(hash: String): PairedDevice? =
        synchronized(lock) { load().values.firstOrNull { it.tokenHash == hash } }

    override fun findByDeviceId(deviceId: String): PairedDevice? =
        synchronized(lock) { load()[deviceId] }

    override fun upsert(device: PairedDevice) = synchronized(lock) {
        val devices = load()
        devices[device.id] = device
        save(devices)
    }

    override fun remove(deviceId: String) = synchronized(lock) {
        val devices = load()
        devices.remove(deviceId)
        save(devices)
    }

    override fun updateLastSeen(deviceId: String, time: Long) {
        synchronized(lock) {
            val devices = load()
            val device = devices[deviceId] ?: return
            device.lastSeenAt = time
            save(devices)
        }
    }
}
