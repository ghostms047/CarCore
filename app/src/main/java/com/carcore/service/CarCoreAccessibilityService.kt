package com.carcore.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.PointF
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.carcore.remote.input.RemoteInputBridge

/**
 * Performs the actual input injection requested by a paired phone.
 *
 * Mouse and D-pad navigation use accessibility gestures / global actions, which
 * is the only unprivileged way for a normal Android app to drive the whole UI.
 * The service is never bound unless the user enables it in Android settings.
 */
class CarCoreAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        RemoteInputBridge.attachAccessibility(this)
        Log.i(TAG, "Accessibility input service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        RemoteInputBridge.detachAccessibility(this)
        super.onDestroy()
    }

    /** Full display size in pixels (gestures use absolute screen coordinates). */
    fun screenSize(): Pair<Float, Float> {
        val metrics = DisplayMetrics()
        val manager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        manager.defaultDisplay.getRealMetrics(metrics)
        return metrics.widthPixels.toFloat() to metrics.heightPixels.toFloat()
    }

    fun global(action: Int): Boolean = performGlobalAction(action)

    fun tap(x: Float, y: Float): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        val path = Path().apply { moveTo(x, y) }
        return dispatch(path, 60)
    }

    fun longPress(x: Float, y: Float, durationMs: Long): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        val path = Path().apply { moveTo(x, y) }
        return dispatch(path, durationMs)
    }

    fun swipe(fromX: Float, fromY: Float, toX: Float, toY: Float, durationMs: Long): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        val path = Path().apply {
            moveTo(fromX, fromY)
            lineTo(toX, toY)
        }
        return dispatch(path, durationMs)
    }

    private fun dispatch(path: Path, durationMs: Long): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs.coerceAtLeast(16))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return try {
            dispatchGesture(gesture, null, null)
        } catch (e: Exception) {
            Log.w(TAG, "Gesture dispatch failed: ${e.message}")
            false
        }
    }

    companion object {
        private const val TAG = "CarCoreAccess"

        // Values mirror AccessibilityService.GLOBAL_ACTION_* constants.
        const val GLOBAL_BACK = 1
        const val GLOBAL_HOME = 2
        const val GLOBAL_RECENTS = 3
        const val GLOBAL_NOTIFICATIONS = 4
        const val GLOBAL_QUICK_SETTINGS = 5
        const val GLOBAL_POWER_DIALOG = 6

        /** True when the user has enabled the CarCore accessibility service. */
        fun isEnabled(context: Context): Boolean {
            val expected = "${context.packageName}/${CarCoreAccessibilityService::class.java.name}"
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            while (splitter.hasNext()) {
                if (splitter.next().equals(expected, ignoreCase = true)) return true
            }
            return false
        }

        fun cursorHint(cursor: PointF): String = "%.0f%%, %.0f%%".format(cursor.x * 100, cursor.y * 100)
    }
}
