package com.carcore.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import com.carcore.core.CarCoreRuntime
import com.carcore.core.EventLog

/**
 * Foreground service holding the process alive while the local control server
 * runs. The server itself lives in [CarCoreRuntime]; this service only keeps the
 * process from being frozen and shows the pairing state in the notification.
 */
class CarCoreServerService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            try {
                CarCoreRuntime.require().server.stop()
            } catch (e: Exception) {
                EventLog.add("Server stop failed: ${e.javaClass.simpleName}: ${e.message}")
            }
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    NOTIFICATION_ID,
                    buildNotification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
                )
            } else {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
        } catch (e: Exception) {
            EventLog.add("startForeground failed: ${e.javaClass.simpleName}: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val runtime = CarCoreRuntime.require()
        val status = runtime.serverStatus.value
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("CarCore remote active")
            .setContentText("Port ${status.port} • ${status.clientCount} connected")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "CarCore remote server",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Keeps the local phone remote available"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        private const val CHANNEL_ID = "carcore_server"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.carcore.STOP_SERVER"

        fun start(context: Context) {
            val intent = Intent(context, CarCoreServerService::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            EventLog.add("Server service stop requested")
            context.stopService(Intent(context, CarCoreServerService::class.java))
        }
    }
}
