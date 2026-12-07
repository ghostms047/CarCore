package com.carcore

import android.app.Application
import com.carcore.BuildConfig
import com.carcore.core.CarCoreRuntime
import com.carcore.core.CrashLogger
import com.carcore.core.EventLog

class CarCoreApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Record any startup crash to an app-private file before delegating to
        // the default handler; the app still crashes, this only preserves the
        // stack trace for diagnosis on a real device.
        CrashLogger.install(this)
        try {
            CarCoreRuntime.init(this)
            EventLog.add("CarCore ${BuildConfig.VERSION_NAME} started")
        } catch (e: Exception) {
            EventLog.add("Startup failed: ${e.javaClass.simpleName}: ${e.message}")
            throw e
        }
    }
}
