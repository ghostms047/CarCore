package com.carcore.core

import android.content.Context
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Debug-only crash recorder. Installs an uncaught-exception handler that writes
 * the full stack trace to an app-private file (external files dir, readable via
 * `adb pull` without root) before delegating to the default handler, so the
 * application still crashes normally. This never swallows exceptions.
 */
object CrashLogger {

    private const val TAG = "CarCoreCrash"
    private const val FILE_NAME = "carcore_crash.log"

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                write(appContext, thread, throwable)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to write crash log", e)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun write(context: Context, thread: Thread, throwable: Throwable) {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val file = File(dir, FILE_NAME)
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val body = buildString {
            appendLine("=== CarCore crash ===")
            appendLine("time=${System.currentTimeMillis()}")
            appendLine("thread=${thread.name}")
            appendLine(sw.toString())
            appendLine()
        }
        file.appendText(body)
        Log.e(TAG, body)
    }

    fun crashFile(context: Context): File? {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        val file = File(dir, FILE_NAME)
        return if (file.exists()) file else null
    }
}