package com.carcore.storage

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small synchronous preference store. Deliberately SharedPreferences instead of
 * DataStore: values are tiny, reads happen on the UI thread at startup and this
 * keeps the launcher's cold start fast on weak hardware.
 */
class Prefs(context: Context) {
    private val prefs = context.getSharedPreferences("carcore", Context.MODE_PRIVATE)

    var themeId: String
        get() = prefs.getString(KEY_THEME, "dark_carbon") ?: "dark_carbon"
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var customAccent: Int
        get() = prefs.getInt(KEY_ACCENT, 0xFF4FA3FF.toInt())
        set(value) = prefs.edit().putInt(KEY_ACCENT, value).apply()

    var unitName: String
        get() = prefs.getString(KEY_UNIT_NAME, DEFAULT_UNIT_NAME) ?: DEFAULT_UNIT_NAME
        set(value) = prefs.edit().putString(KEY_UNIT_NAME, value.take(32)).apply()

    var serverPort: Int
        get() = prefs.getInt(KEY_PORT, 8787)
        set(value) = prefs.edit().putInt(KEY_PORT, value.coerceIn(1024, 65535)).apply()

    var serverAutostart: Boolean
        get() = prefs.getBoolean(KEY_AUTOSTART, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTOSTART, value).apply()

    var reduceAnimations: Boolean
        get() = prefs.getBoolean(KEY_REDUCE_ANIM, false)
        set(value) = prefs.edit().putBoolean(KEY_REDUCE_ANIM, value).apply()

    var showMediaCard: Boolean
        get() = prefs.getBoolean(KEY_SHOW_MEDIA, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_MEDIA, value).apply()

    var showShortcuts: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SHORTCUTS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_SHORTCUTS, value).apply()

    var homeWidgetOrder: List<String>
        get() = readOrder()
        set(value) = prefs.edit()
            .putString(KEY_WIDGET_ORDER, JSONArray(value).toString())
            .apply()

    /** Package used by the remote NAVIGATION button; empty = system chooser. */
    var navigationPackage: String
        get() = prefs.getString(KEY_NAV_PACKAGE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_NAV_PACKAGE, value).apply()

    var pairedDevicesJson: String
        get() = prefs.getString(KEY_DEVICES, "[]") ?: "[]"
        set(value) = prefs.edit().putString(KEY_DEVICES, value).apply()

    /** Favourite app packages shown on the home screen. */
    var favouriteApps: List<String>
        get() = prefs.getStringSet(KEY_FAVOURITES, emptySet())?.toList() ?: emptyList()
        set(value) = prefs.edit().putStringSet(KEY_FAVOURITES, value.toSet()).apply()

    private fun readOrder(): List<String> {
        val raw = prefs.getString(KEY_WIDGET_ORDER, null) ?: return DEFAULT_WIDGET_ORDER
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotEmpty) }
                .ifEmpty { DEFAULT_WIDGET_ORDER }
        } catch (e: Exception) {
            DEFAULT_WIDGET_ORDER
        }
    }

    fun exportSnapshot(): JSONObject = JSONObject()
        .put("themeId", themeId)
        .put("unitName", unitName)
        .put("port", serverPort)
        .put("autostart", serverAutostart)
        .put("reduceAnimations", reduceAnimations)
        .put("pairedDevices", pairedDevicesJson)

    companion object {
        const val DEFAULT_UNIT_NAME = "CARCORE"
        val DEFAULT_WIDGET_ORDER = listOf("clock", "status", "shortcuts", "media", "apps")
        private const val KEY_THEME = "theme_id"
        private const val KEY_ACCENT = "custom_accent"
        private const val KEY_UNIT_NAME = "unit_name"
        private const val KEY_PORT = "server_port"
        private const val KEY_AUTOSTART = "server_autostart"
        private const val KEY_REDUCE_ANIM = "reduce_animations"
        private const val KEY_SHOW_MEDIA = "show_media"
        private const val KEY_SHOW_SHORTCUTS = "show_shortcuts"
        private const val KEY_WIDGET_ORDER = "widget_order"
        private const val KEY_NAV_PACKAGE = "navigation_package"
        private const val KEY_DEVICES = "paired_devices"
        private const val KEY_FAVOURITES = "favourite_apps"
    }
}
