package com.carcore.core

import android.content.Context
import android.content.Intent
import com.carcore.BuildConfig
import com.carcore.remote.input.AndroidRemoteControl
import com.carcore.remote.pairing.PairingManager
import com.carcore.remote.pairing.PrefsDeviceStore
import com.carcore.remote.server.CarCoreServer
import com.carcore.remote.server.ServerStatus
import com.carcore.service.CarCoreServerService
import com.carcore.storage.Prefs
import com.carcore.theme.ThemeManager
import kotlinx.coroutines.flow.StateFlow

/**
 * Single wiring point for the whole process: preferences, theme, pairing, the
 * remote executor and the local server. Created once by [com.carcore.CarCoreApp].
 */
class CarCoreRuntime private constructor(val context: Context) {

    val prefs = Prefs(context)
    val theme = ThemeManager(prefs)
    val deviceStore = PrefsDeviceStore(prefs)
    val pairing = PairingManager(
        store = deviceStore,
        onAudit = { EventLog.add(it) },
    )
    val apps = AppRepository(context)

    val remoteControl = AndroidRemoteControl(context, prefs) { command, status, message ->
        EventLog.add("cmd $command -> $status${message?.let { " ($it)" } ?: ""}")
    }

    val server = CarCoreServer(
        pairing = pairing,
        control = remoteControl,
        unitName = { prefs.unitName },
        themeId = { theme.current().id },
        remotePage = { AssetPage.remote(context) },
        port = prefs.serverPort,
    )

    val serverStatus: StateFlow<ServerStatus> get() = server.status

    /** Starts the local server, moves the service to the foreground. */
    fun startServer(): Boolean {
        val started = server.start(prefs.serverPort)
        if (started) {
            EventLog.add("Server listening on ${server.status.value.port}")
            CarCoreServerService.start(context)
        } else {
            EventLog.add("Server failed to start on port ${prefs.serverPort}")
        }
        return started
    }

    fun stopServer() {
        server.stop()
        pairing.cancelPairing()
        CarCoreServerService.stop(context)
        EventLog.add("Server stopped")
    }

    fun restartServer(): Boolean {
        server.stop()
        return startServer()
    }

    fun versionName(): String = BuildConfig.VERSION_NAME

    companion object {
        @Volatile
        private var instance: CarCoreRuntime? = null

        fun init(context: Context): CarCoreRuntime = synchronized(this) {
            instance ?: CarCoreRuntime(context.applicationContext).also {
                instance = it
                if (it.prefs.serverAutostart) {
                    it.startServer()
                }
            }
        }

        fun get(context: Context): CarCoreRuntime = init(context)

        /** Only valid after [init]; screens run behind MainActivity. */
        fun require(): CarCoreRuntime = instance
            ?: error("CarCoreRuntime used before CarCoreApp.onCreate")
    }
}

/** Reads small static pages shipped in assets. */
object AssetPage {
    fun remote(context: Context): String = try {
        context.assets.open("remote/index.html").bufferedReader().use { it.readText() }
    } catch (e: Exception) {
        EventLog.add("Remote page missing from assets")
        ""
    }

    fun startServiceIntent(context: Context, action: String): Intent =
        Intent(context, CarCoreServerService::class.java).setAction(action)
}
