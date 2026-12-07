package com.carcore

import android.app.Application
import com.carcore.core.CarCoreRuntime
import com.carcore.core.EventLog

class CarCoreApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CarCoreRuntime.init(this)
        EventLog.add("CarCore ${BuildConfig.VERSION_NAME} started")
    }
}
