package com.carcore.commands

/**
 * Permission group a command belongs to. Paired devices are granted or denied
 * whole groups, mirroring the permission list shown in the pairing UI.
 */
enum class PermissionScope(val wire: String) {
    MEDIA("media"),
    NAVIGATION("navigation"),
    APPS("apps"),
    THEMES("themes"),
    REMOTE("remote"),
    SYSTEM("system"),
}

/** Categories used purely for grouping buttons in the UI. */
enum class CommandCategory { SYSTEM, VOLUME, NAVIGATION, NUMERIC, MEDIA, AUTOMOTIVE }

/**
 * The full command registry of CarCore.
 *
 * Every button, keyboard action or mouse gesture resolves to one of these ids.
 * The wire name is the stable protocol identifier: never rename an existing
 * [wire] value without bumping [com.carcore.remote.protocol.Protocol.PROTOCOL_VERSION].
 */
enum class CommandId(
    val wire: String,
    val label: String,
    val category: CommandCategory,
    val scope: PermissionScope,
) {
    // --- System / power row -------------------------------------------------
    POWER("POWER", "Power", CommandCategory.SYSTEM, PermissionScope.SYSTEM),
    HOME("HOME", "Home", CommandCategory.SYSTEM, PermissionScope.SYSTEM),
    BACK("BACK", "Back", CommandCategory.SYSTEM, PermissionScope.SYSTEM),
    MENU("MENU", "Menu", CommandCategory.SYSTEM, PermissionScope.SYSTEM),
    EXIT("EXIT", "Exit", CommandCategory.SYSTEM, PermissionScope.SYSTEM),
    SOURCE("SOURCE", "Source", CommandCategory.SYSTEM, PermissionScope.SYSTEM),

    // --- Volume / channel ---------------------------------------------------
    VOL_UP("VOL_UP", "Vol +", CommandCategory.VOLUME, PermissionScope.MEDIA),
    VOL_DOWN("VOL_DOWN", "Vol -", CommandCategory.VOLUME, PermissionScope.MEDIA),
    MUTE("MUTE", "Mute", CommandCategory.VOLUME, PermissionScope.MEDIA),
    CH_UP("CH_UP", "Next", CommandCategory.VOLUME, PermissionScope.MEDIA),
    CH_DOWN("CH_DOWN", "Prev", CommandCategory.VOLUME, PermissionScope.MEDIA),
    CH_LAST("CH_LAST", "Restart", CommandCategory.VOLUME, PermissionScope.MEDIA),

    // --- Directional pad ----------------------------------------------------
    DPAD_UP("DPAD_UP", "Up", CommandCategory.NAVIGATION, PermissionScope.REMOTE),
    DPAD_DOWN("DPAD_DOWN", "Down", CommandCategory.NAVIGATION, PermissionScope.REMOTE),
    DPAD_LEFT("DPAD_LEFT", "Left", CommandCategory.NAVIGATION, PermissionScope.REMOTE),
    DPAD_RIGHT("DPAD_RIGHT", "Right", CommandCategory.NAVIGATION, PermissionScope.REMOTE),
    ENTER("ENTER", "OK", CommandCategory.NAVIGATION, PermissionScope.REMOTE),

    // --- Navigation helpers -------------------------------------------------
    INFO("INFO", "Info", CommandCategory.NAVIGATION, PermissionScope.REMOTE),
    GUIDE("GUIDE", "Guide", CommandCategory.NAVIGATION, PermissionScope.REMOTE),
    OPTIONS("OPTIONS", "Options", CommandCategory.NAVIGATION, PermissionScope.REMOTE),
    SETTINGS("SETTINGS", "Settings", CommandCategory.SYSTEM, PermissionScope.SYSTEM),
    APPS("APPS", "Apps", CommandCategory.AUTOMOTIVE, PermissionScope.APPS),

    // --- Numeric keypad -----------------------------------------------------
    KEY_0("KEY_0", "0", CommandCategory.NUMERIC, PermissionScope.MEDIA),
    KEY_1("KEY_1", "1", CommandCategory.NUMERIC, PermissionScope.MEDIA),
    KEY_2("KEY_2", "2", CommandCategory.NUMERIC, PermissionScope.MEDIA),
    KEY_3("KEY_3", "3", CommandCategory.NUMERIC, PermissionScope.MEDIA),
    KEY_4("KEY_4", "4", CommandCategory.NUMERIC, PermissionScope.MEDIA),
    KEY_5("KEY_5", "5", CommandCategory.NUMERIC, PermissionScope.MEDIA),
    KEY_6("KEY_6", "6", CommandCategory.NUMERIC, PermissionScope.MEDIA),
    KEY_7("KEY_7", "7", CommandCategory.NUMERIC, PermissionScope.MEDIA),
    KEY_8("KEY_8", "8", CommandCategory.NUMERIC, PermissionScope.MEDIA),
    KEY_9("KEY_9", "9", CommandCategory.NUMERIC, PermissionScope.MEDIA),

    // --- Media transport ----------------------------------------------------
    MEDIA_PLAY("MEDIA_PLAY", "Play", CommandCategory.MEDIA, PermissionScope.MEDIA),
    MEDIA_PAUSE("MEDIA_PAUSE", "Pause", CommandCategory.MEDIA, PermissionScope.MEDIA),
    MEDIA_STOP("MEDIA_STOP", "Stop", CommandCategory.MEDIA, PermissionScope.MEDIA),
    MEDIA_NEXT("MEDIA_NEXT", "Next track", CommandCategory.MEDIA, PermissionScope.MEDIA),
    MEDIA_PREVIOUS("MEDIA_PREVIOUS", "Prev track", CommandCategory.MEDIA, PermissionScope.MEDIA),
    MEDIA_SEEK_FORWARD("MEDIA_SEEK_FORWARD", "Seek +", CommandCategory.MEDIA, PermissionScope.MEDIA),
    MEDIA_SEEK_REWIND("MEDIA_SEEK_REWIND", "Seek -", CommandCategory.MEDIA, PermissionScope.MEDIA),
    MEDIA_PLAY_PAUSE("MEDIA_PLAY_PAUSE", "Play/Pause", CommandCategory.MEDIA, PermissionScope.MEDIA),

    // --- Automotive / system extras ----------------------------------------
    NAVIGATION("NAVIGATION", "Navigation", CommandCategory.AUTOMOTIVE, PermissionScope.NAVIGATION),
    PHONE("PHONE", "Phone", CommandCategory.AUTOMOTIVE, PermissionScope.APPS),
    NOTIFICATIONS("NOTIFICATIONS", "Notifications", CommandCategory.SYSTEM, PermissionScope.SYSTEM),
    VOICE("VOICE", "Voice", CommandCategory.AUTOMOTIVE, PermissionScope.APPS),
    ;

    companion object {
        private val byWire = entries.associateBy { it.wire }

        fun fromWire(value: String): CommandId? = byWire[value.uppercase()]
    }
}

/** Result of executing a command. */
sealed class CommandOutcome {
    data class Ok(val okMessage: String? = null) : CommandOutcome()
    data class Denied(val reason: String) : CommandOutcome()
    data class Unsupported(val reason: String) : CommandOutcome()
    data class Failed(val reason: String) : CommandOutcome()

    val wireStatus: String
        get() = when (this) {
            is Ok -> "ok"
            is Denied -> "denied"
            is Unsupported -> "unsupported"
            is Failed -> "failed"
        }

    val message: String?
        get() = when (this) {
            is Ok -> okMessage
            is Denied -> reason
            is Unsupported -> reason
            is Failed -> reason
        }
}
