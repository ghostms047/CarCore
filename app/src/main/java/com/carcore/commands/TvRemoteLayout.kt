package com.carcore.commands

/**
 * Physical layout of the TV-style remote.
 *
 * [BUTTONS] is the ONLY definition of the remote keypad. It contains exactly
 * 44 buttons; the on-device preview, the phone web remote and the unit tests all
 * read from this list. Do not add or remove entries without updating the spec
 * and `PROJECT_CC_STATUS.txt`.
 */
object TvRemoteLayout {

    const val EXPECTED_BUTTON_COUNT = 44

    /** Grid width used by the web remote renderer. */
    const val COLUMNS = 4

    data class Button(
        val id: String,
        val command: CommandId,
        val glyph: String,
        val label: String,
        /** Relative width (in grid columns) used when rendering. */
        val span: Int = 1,
    )

    val BUTTONS: List<Button> = listOf(
        // Row 1 — system row (6 buttons across two 4-column rows)
        Button("power", CommandId.POWER, "⏻", "Power"),
        Button("home", CommandId.HOME, "⌂", "Home"),
        Button("back", CommandId.BACK, "↩", "Back"),
        Button("menu", CommandId.MENU, "☰", "Menu"),
        Button("exit", CommandId.EXIT, "⏏", "Exit"),
        Button("source", CommandId.SOURCE, "⇄", "Source"),

        // Volume / channel
        Button("vol_up", CommandId.VOL_UP, "+", "Vol +"),
        Button("vol_down", CommandId.VOL_DOWN, "−", "Vol −"),
        Button("mute", CommandId.MUTE, "ⓧ", "Mute"),
        Button("ch_up", CommandId.CH_UP, "▲", "Next"),
        Button("ch_down", CommandId.CH_DOWN, "▼", "Prev"),
        Button("ch_last", CommandId.CH_LAST, "↺", "Restart"),

        // Directional pad
        Button("dpad_up", CommandId.DPAD_UP, "↑", "Up"),
        Button("dpad_left", CommandId.DPAD_LEFT, "←", "Left"),
        Button("dpad_right", CommandId.DPAD_RIGHT, "→", "Right"),
        Button("dpad_down", CommandId.DPAD_DOWN, "↓", "Down"),
        Button("enter", CommandId.ENTER, "OK", "Enter", span = 2),

        // Navigation helpers
        Button("info", CommandId.INFO, "i", "Info"),
        Button("guide", CommandId.GUIDE, "⌸", "Guide"),
        Button("options", CommandId.OPTIONS, "⋯", "Options"),
        Button("settings", CommandId.SETTINGS, "⚙", "Settings"),
        Button("apps", CommandId.APPS, "▦", "Apps"),

        // Numeric keypad
        Button("key_1", CommandId.KEY_1, "1", "1"),
        Button("key_2", CommandId.KEY_2, "2", "2"),
        Button("key_3", CommandId.KEY_3, "3", "3"),
        Button("key_4", CommandId.KEY_4, "4", "4"),
        Button("key_5", CommandId.KEY_5, "5", "5"),
        Button("key_6", CommandId.KEY_6, "6", "6"),
        Button("key_7", CommandId.KEY_7, "7", "7"),
        Button("key_8", CommandId.KEY_8, "8", "8"),
        Button("key_9", CommandId.KEY_9, "9", "9"),
        Button("key_0", CommandId.KEY_0, "0", "0"),

        // Media transport
        Button("play", CommandId.MEDIA_PLAY, "▶", "Play"),
        Button("pause", CommandId.MEDIA_PAUSE, "❙❙", "Pause"),
        Button("stop", CommandId.MEDIA_STOP, "■", "Stop"),
        Button("next", CommandId.MEDIA_NEXT, "⏭", "Next"),
        Button("previous", CommandId.MEDIA_PREVIOUS, "⏮", "Prev"),
        Button("seek_forward", CommandId.MEDIA_SEEK_FORWARD, "⏩", "Seek +"),
        Button("seek_rewind", CommandId.MEDIA_SEEK_REWIND, "⏪", "Seek −"),
        Button("play_pause", CommandId.MEDIA_PLAY_PAUSE, "▶❙❙", "Play/Pause", span = 2),

        // Automotive extras
        Button("navigation", CommandId.NAVIGATION, "➤", "Navi"),
        Button("phone", CommandId.PHONE, "✆", "Phone"),
        Button("notifications", CommandId.NOTIFICATIONS, "🔔", "Alerts"),
        Button("voice", CommandId.VOICE, "🎙", "Voice"),
    )

    init {
        require(BUTTONS.size == EXPECTED_BUTTON_COUNT) {
            "TV remote layout must contain exactly $EXPECTED_BUTTON_COUNT buttons, found ${BUTTONS.size}"
        }
        require(BUTTONS.map { it.id }.toSet().size == BUTTONS.size) { "Duplicate remote button id" }
    }
}
