package com.carcore.remote

import com.carcore.commands.CommandId
import com.carcore.commands.CommandOutcome
import com.carcore.commands.DevicePermissions

/** Mouse gestures sent by the phone touchpad. */
enum class MouseAction(val wire: String) {
    MOVE("move"),
    CLICK("click"),
    RIGHT_CLICK("right_click"),
    DOUBLE_CLICK("double_click"),
    LONG_PRESS("long_press"),
    SCROLL("scroll"),
    DRAG("drag"),
    ;

    companion object {
        fun fromWire(value: String): MouseAction? = entries.firstOrNull { it.wire == value.lowercase() }
    }
}

data class MouseEvent(
    val action: MouseAction,
    /** Relative movement in normalised units, -1..1 of the screen edge per event. */
    val dx: Double = 0.0,
    val dy: Double = 0.0,
    /** Scroll clicks, positive is forward. */
    val amount: Int = 0,
    /** Optional absolute normalised target, 0..1. */
    val x: Double? = null,
    val y: Double? = null,
)

/** Keyboard event names used on the wire. */
enum class KeyboardKey(val wire: String) {
    ENTER("ENTER"),
    BACKSPACE("BACKSPACE"),
    TAB("TAB"),
    ESCAPE("ESCAPE"),
    DELETE("DELETE"),
    SPACE("SPACE"),
    HOME("HOME"),
    END("END"),
    PAGE_UP("PAGE_UP"),
    PAGE_DOWN("PAGE_DOWN"),
    ARROW_UP("ARROW_UP"),
    ARROW_DOWN("ARROW_DOWN"),
    ARROW_LEFT("ARROW_LEFT"),
    ARROW_RIGHT("ARROW_RIGHT"),
    ;

    companion object {
        fun fromWire(value: String): KeyboardKey? =
            entries.firstOrNull { it.wire == value.uppercase() }
    }
}

enum class KeyboardModifier { SHIFT, CTRL, ALT }

data class KeyboardEvent(
    val key: KeyboardKey? = null,
    val text: String? = null,
    val modifiers: Set<KeyboardModifier> = emptySet(),
)

/**
 * Everything the local server needs from the Android side. Implemented by
 * [com.carcore.remote.input.AndroidRemoteControl]; faked in unit tests.
 */
interface RemoteControl {
    /** Authorises and runs [command] for the given paired device. */
    fun dispatch(command: CommandId, permissions: DevicePermissions): CommandOutcome

    fun mouse(event: MouseEvent): CommandOutcome

    fun keyboard(event: KeyboardEvent): CommandOutcome
}
