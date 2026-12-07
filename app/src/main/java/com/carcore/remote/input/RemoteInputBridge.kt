package com.carcore.remote.input

import android.content.Context
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import com.carcore.remote.KeyboardEvent
import com.carcore.remote.KeyboardKey
import com.carcore.remote.KeyboardModifier
import com.carcore.remote.MouseAction
import com.carcore.remote.MouseEvent
import com.carcore.service.CarCoreAccessibilityService
import com.carcore.service.CarCoreImeService

/**
 * Process-wide bridge between the network side and the Android input services.
 *
 * Both services register themselves here when bound. All injection is a no-op
 * when the matching service is not enabled, so the command executor can report
 * a precise, honest error instead of silently pretending to work.
 */
object RemoteInputBridge {

    private const val STEP = 0.06f

    @Volatile
    private var accessibility: CarCoreAccessibilityService? = null

    @Volatile
    private var ime: CarCoreImeService? = null

    private var cursor = PointF(0.5f, 0.5f)
    private val main = Handler(Looper.getMainLooper())

    fun attachAccessibility(service: CarCoreAccessibilityService) {
        accessibility = service
    }

    fun detachAccessibility(service: CarCoreAccessibilityService) {
        if (accessibility === service) accessibility = null
    }

    fun attachIme(service: CarCoreImeService) {
        ime = service
    }

    fun detachIme(service: CarCoreImeService) {
        if (ime === service) ime = null
    }

    fun hasAccessibility(): Boolean = accessibility != null
    fun hasIme(): Boolean = ime != null

    fun currentCursor(): PointF = PointF(cursor.x, cursor.y)

    fun handleMouse(event: MouseEvent): Boolean {
        val service = accessibility ?: return false
        val screen = service.screenSize()
        when (event.action) {
            MouseAction.MOVE -> {
                cursor.x = (cursor.x + (event.dx.toFloat() * STEP)).coerceIn(0.03f, 0.97f)
                cursor.y = (cursor.y + (event.dy.toFloat() * STEP)).coerceIn(0.03f, 0.97f)
                event.x?.let { cursor.x = it.toFloat().coerceIn(0.0f, 1.0f) }
                event.y?.let { cursor.y = it.toFloat().coerceIn(0.0f, 1.0f) }
                return true
            }

            MouseAction.CLICK -> return tap(service, screen)
            MouseAction.DOUBLE_CLICK -> {
                tap(service, screen)
                post { service.tap(cursor.x * screen.first, cursor.y * screen.second) }
                return true
            }

            MouseAction.RIGHT_CLICK, MouseAction.LONG_PRESS -> {
                post { service.longPress(cursor.x * screen.first, cursor.y * screen.second, 520) }
                return true
            }

            MouseAction.SCROLL -> {
                val amount = if (event.amount == 0) 1 else event.amount
                val x = cursor.x * screen.first
                val y = cursor.y * screen.second
                val distance = screen.second * 0.25f * amount.coerceIn(-3, 3)
                // Swiping up scrolls content down, matching a touchpad.
                post {
                    service.swipe(x, y, x, (y - distance).coerceIn(10f, screen.second - 10f), 180)
                }
                return true
            }

            MouseAction.DRAG -> {
                val oldX = cursor.x
                val oldY = cursor.y
                cursor.x = (cursor.x + (event.dx.toFloat() * STEP)).coerceIn(0.03f, 0.97f)
                cursor.y = (cursor.y + (event.dy.toFloat() * STEP)).coerceIn(0.03f, 0.97f)
                event.x?.let { cursor.x = it.toFloat().coerceIn(0.0f, 1.0f) }
                event.y?.let { cursor.y = it.toFloat().coerceIn(0.0f, 1.0f) }
                post {
                    service.swipe(
                        oldX * screen.first,
                        oldY * screen.second,
                        cursor.x * screen.first,
                        cursor.y * screen.second,
                        220,
                    )
                }
                return true
            }
        }
    }

    private fun tap(service: CarCoreAccessibilityService, screen: Pair<Float, Float>): Boolean {
        post { service.tap(cursor.x * screen.first, cursor.y * screen.second) }
        return true
    }

    fun handleKeyboard(event: KeyboardEvent): Boolean {
        val service = ime ?: return false
        if (event.text != null) {
            return service.typeText(event.text)
        }
        val key = event.key ?: return false
        // HOME works even when no text field is focused, so prefer the global
        // action; every other key is delivered through the input method.
        if (key == KeyboardKey.HOME) {
            val acc = accessibility
            if (acc != null) {
                post { acc.global(CarCoreAccessibilityService.GLOBAL_HOME) }
                return true
            }
        }
        return service.sendKey(key, event.modifiers)
    }

    fun sendKeyCode(keyCode: Int): Boolean {
        val service = ime ?: return false
        return service.sendKeyCode(keyCode)
    }

    fun globalAction(action: Int): Boolean {
        val service = accessibility ?: return false
        post { service.global(action) }
        return true
    }

    private fun post(block: () -> Unit) {
        main.post(block)
    }

    fun modifierMask(modifiers: Set<KeyboardModifier>): Int {
        var mask = 0
        if (KeyboardModifier.SHIFT in modifiers) mask = mask or android.view.KeyEvent.META_SHIFT_ON
        if (KeyboardModifier.CTRL in modifiers) mask = mask or android.view.KeyEvent.META_CTRL_ON
        if (KeyboardModifier.ALT in modifiers) mask = mask or android.view.KeyEvent.META_ALT_ON
        return mask
    }
}
