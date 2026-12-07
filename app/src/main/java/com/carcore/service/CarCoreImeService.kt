package com.carcore.service

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import com.carcore.remote.KeyboardKey
import com.carcore.remote.KeyboardModifier
import com.carcore.remote.input.RemoteInputBridge
import com.carcore.theme.ThemeSpec

/**
 * CarCore Keyboard: an invisible input method used to type into whichever app
 * has focus on the head unit. Text is committed through the input connection;
 * hardware-style keys are sent as KeyEvents, which is the only unprivileged path
 * for Enter/Tab/arrows outside CarCore itself.
 *
 * The on-screen input view is intentionally minimal; the phone is the keyboard.
 */
class CarCoreImeService : InputMethodService() {

    override fun onCreate() {
        super.onCreate()
        RemoteInputBridge.attachIme(this)
        Log.i(TAG, "CarCore keyboard bound")
    }

    override fun onDestroy() {
        RemoteInputBridge.detachIme(this)
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        return TextView(this).apply {
            text = "CarCore keyboard active — use your paired phone"
            textSize = 14f
            setPadding(24, 16, 24, 16)
            setTextColor(0xFF9AA5B1.toInt())
            setBackgroundColor(0xFF171C24.toInt())
        }
    }

    fun typeText(text: String): Boolean {
        val connection = currentInputConnection ?: return false
        connection.commitText(text, 1)
        return true
    }

    fun sendKey(key: KeyboardKey, modifiers: Set<KeyboardModifier>): Boolean {
        val connection = currentInputConnection ?: return false
        val meta = RemoteInputBridge.modifierMask(modifiers)
        return when (key) {
            KeyboardKey.BACKSPACE -> {
                val deleted = connection.deleteSurroundingText(1, 0)
                if (!deleted) sendKeyEvent(KeyEvent.KEYCODE_DEL, meta)
                true
            }

            KeyboardKey.ENTER -> {
                sendKeyEvent(KeyEvent.KEYCODE_ENTER, meta)
                true
            }

            KeyboardKey.TAB -> {
                sendKeyEvent(KeyEvent.KEYCODE_TAB, meta)
                true
            }

            KeyboardKey.ESCAPE -> {
                sendKeyEvent(KeyEvent.KEYCODE_ESCAPE, meta)
                true
            }

            KeyboardKey.DELETE -> {
                sendKeyEvent(KeyEvent.KEYCODE_FORWARD_DEL, meta)
                true
            }

            KeyboardKey.SPACE -> {
                sendKeyEvent(KeyEvent.KEYCODE_SPACE, meta)
                true
            }

            KeyboardKey.HOME -> {
                sendKeyEvent(KeyEvent.KEYCODE_MOVE_HOME, meta)
                true
            }

            KeyboardKey.END -> {
                sendKeyEvent(KeyEvent.KEYCODE_MOVE_END, meta)
                true
            }

            KeyboardKey.PAGE_UP -> {
                sendKeyEvent(KeyEvent.KEYCODE_PAGE_UP, meta)
                true
            }

            KeyboardKey.PAGE_DOWN -> {
                sendKeyEvent(KeyEvent.KEYCODE_PAGE_DOWN, meta)
                true
            }

            KeyboardKey.ARROW_UP -> {
                sendKeyEvent(KeyEvent.KEYCODE_DPAD_UP, meta)
                true
            }

            KeyboardKey.ARROW_DOWN -> {
                sendKeyEvent(KeyEvent.KEYCODE_DPAD_DOWN, meta)
                true
            }

            KeyboardKey.ARROW_LEFT -> {
                sendKeyEvent(KeyEvent.KEYCODE_DPAD_LEFT, meta)
                true
            }

            KeyboardKey.ARROW_RIGHT -> {
                sendKeyEvent(KeyEvent.KEYCODE_DPAD_RIGHT, meta)
                true
            }
        }
    }

    /** Sends a CarCore remote command key (menu, ok, digits). */
    fun sendKeyCode(code: Int, metaState: Int = 0): Boolean {
        if (currentInputConnection == null) return false
        sendKeyEvent(code, metaState)
        return true
    }

    private fun sendKeyEvent(code: Int, metaState: Int) {
        val connection = currentInputConnection ?: return
        val now = SystemClock.uptimeMillis()
        connection.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, metaState))
        connection.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, metaState))
    }

    companion object {
        private const val TAG = "CarCoreIme"

        /** True when CarCore Keyboard is the selected input method. */
        fun isActive(context: Context): Boolean {
            val selected = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD,
            ) ?: return false
            return selected.equals("${context.packageName}/${CarCoreImeService::class.java.name}", ignoreCase = true)
        }

        fun isInstalled(context: Context): Boolean {
            val manager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            return manager.enabledInputMethodList.any { info ->
                info.packageName == context.packageName &&
                    info.serviceName == CarCoreImeService::class.java.name
            }
        }

        fun openImeSettings(context: Context) {
            val intent = android.content.Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }

        fun openImePicker(context: Context) {
            val manager = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            manager.showInputMethodPicker()
        }

        fun hasNoLabel(name: String?): Boolean = TextUtils.isEmpty(name)
    }
}
