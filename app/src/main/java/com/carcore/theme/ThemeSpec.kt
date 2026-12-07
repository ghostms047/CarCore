package com.carcore.theme

/** How the home clock is drawn. */
enum class ClockStyle { DIGITAL_LARGE, DIGITAL_COMPACT, ANALOG }

/** Visual shape of the launcher navigation. */
enum class NavStyle { RAIL, PILL, TABS }

/** Background treatment. All are drawn locally, no image downloads. */
enum class WallpaperStyle { SOLID, GRADIENT, TRACK_LINES, MESH, GRID, STARS }

/**
 * A complete visual description of CarCore. Screens never hardcode colours or
 * shapes: they read the active [ThemeSpec], so a new theme only needs a new
 * entry in [ThemeCatalog].
 */
data class ThemeSpec(
    val id: String,
    val name: String,
    val isDark: Boolean,
    val backgroundTop: Int,
    val backgroundBottom: Int,
    val surface: Int,
    val surfaceElevated: Int,
    val surfaceBorder: Int,
    val accent: Int,
    val onAccent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val warning: Int,
    val cornerRadiusDp: Float,
    val cardElevationDp: Float,
    val outlineThicknessDp: Float,
    val clockStyle: ClockStyle,
    val navStyle: NavStyle,
    val wallpaper: WallpaperStyle,
    /** Multiplier for animation durations; 0 disables transitions on weak units. */
    val animationScale: Float,
    /** Compose generic font family name: sans-serif, monospace, serif. */
    val fontFamily: String,
    val useUppercaseLabels: Boolean,
) {
    val isCustom: Boolean get() = id == ThemeCatalog.CUSTOM_ID
}

object ThemeCatalog {
    const val CUSTOM_ID = "custom"

    private fun color(hex: Long): Int = hex.toInt()

    val DARK_CARBON = ThemeSpec(
        id = "dark_carbon",
        name = "Dark Carbon",
        isDark = true,
        backgroundTop = color(0xFF0B0E13),
        backgroundBottom = color(0xFF14181F),
        surface = color(0xFF171C24),
        surfaceElevated = color(0xFF20262F),
        surfaceBorder = color(0xFF2C333D),
        accent = color(0xFF4FA3FF),
        onAccent = color(0xFF06131F),
        textPrimary = color(0xFFF2F5F8),
        textSecondary = color(0xFF9AA5B1),
        warning = color(0xFFFFB020),
        cornerRadiusDp = 18f,
        cardElevationDp = 6f,
        outlineThicknessDp = 1f,
        clockStyle = ClockStyle.DIGITAL_LARGE,
        navStyle = NavStyle.RAIL,
        wallpaper = WallpaperStyle.GRADIENT,
        animationScale = 1f,
        fontFamily = "sans-serif",
        useUppercaseLabels = false,
    )

    val RACING = ThemeSpec(
        id = "racing",
        name = "Racing",
        isDark = true,
        backgroundTop = color(0xFF08090B),
        backgroundBottom = color(0xFF121316),
        surface = color(0xFF15171B),
        surfaceElevated = color(0xFF1E2126),
        surfaceBorder = color(0xFF2A2D33),
        accent = color(0xFFFF3B30),
        onAccent = color(0xFF1A0000),
        textPrimary = color(0xFFFAFAFA),
        textSecondary = color(0xFF9B9EA3),
        warning = color(0xFFFFC400),
        cornerRadiusDp = 8f,
        cardElevationDp = 4f,
        outlineThicknessDp = 2f,
        clockStyle = ClockStyle.DIGITAL_COMPACT,
        navStyle = NavStyle.PILL,
        wallpaper = WallpaperStyle.TRACK_LINES,
        animationScale = 1.15f,
        fontFamily = "sans-serif",
        useUppercaseLabels = true,
    )

    val GLASS = ThemeSpec(
        id = "glass",
        name = "Glass",
        isDark = true,
        backgroundTop = color(0xFF10202E),
        backgroundBottom = color(0xFF1B3242),
        surface = color(0xFF1E3341),
        surfaceElevated = color(0xFF2A4456),
        surfaceBorder = color(0xFF3E5B70),
        accent = color(0xFF7FE7D4),
        onAccent = color(0xFF03201B),
        textPrimary = color(0xFFF0F7FA),
        textSecondary = color(0xFFA8C0CC),
        warning = color(0xFFFFC46B),
        cornerRadiusDp = 26f,
        cardElevationDp = 10f,
        outlineThicknessDp = 1.5f,
        clockStyle = ClockStyle.DIGITAL_LARGE,
        navStyle = NavStyle.RAIL,
        wallpaper = WallpaperStyle.MESH,
        animationScale = 1f,
        fontFamily = "sans-serif",
        useUppercaseLabels = false,
    )

    val CLASSIC = ThemeSpec(
        id = "classic",
        name = "Classic",
        isDark = true,
        backgroundTop = color(0xFF14100C),
        backgroundBottom = color(0xFF1F1912),
        surface = color(0xFF241D16),
        surfaceElevated = color(0xFF2F261D),
        surfaceBorder = color(0xFF413528),
        accent = color(0xFFD8B36A),
        onAccent = color(0xFF1B1408),
        textPrimary = color(0xFFF4EEE2),
        textSecondary = color(0xFFB9AC96),
        warning = color(0xFFE9A92F),
        cornerRadiusDp = 4f,
        cardElevationDp = 2f,
        outlineThicknessDp = 1f,
        clockStyle = ClockStyle.ANALOG,
        navStyle = NavStyle.TABS,
        wallpaper = WallpaperStyle.SOLID,
        animationScale = 0.9f,
        fontFamily = "serif",
        useUppercaseLabels = true,
    )

    val MINIMAL = ThemeSpec(
        id = "minimal",
        name = "Minimal",
        isDark = false,
        backgroundTop = color(0xFFF7F8FA),
        backgroundBottom = color(0xFFECEEF2),
        surface = color(0xFFFFFFFF),
        surfaceElevated = color(0xFFFFFFFF),
        surfaceBorder = color(0xFFDDE1E7),
        accent = color(0xFF1F6FEB),
        onAccent = color(0xFFFFFFFF),
        textPrimary = color(0xFF12161C),
        textSecondary = color(0xFF5A636E),
        warning = color(0xFFB26B00),
        cornerRadiusDp = 14f,
        cardElevationDp = 1f,
        outlineThicknessDp = 1f,
        clockStyle = ClockStyle.DIGITAL_COMPACT,
        navStyle = NavStyle.PILL,
        wallpaper = WallpaperStyle.SOLID,
        animationScale = 0.8f,
        fontFamily = "sans-serif",
        useUppercaseLabels = false,
    )

    val RETRO = ThemeSpec(
        id = "retro",
        name = "Retro",
        isDark = true,
        backgroundTop = color(0xFF0E1A14),
        backgroundBottom = color(0xFF12241B),
        surface = color(0xFF12261C),
        surfaceElevated = color(0xFF193324),
        surfaceBorder = color(0xFF24503A),
        accent = color(0xFF5BFF9B),
        onAccent = color(0xFF04170D),
        textPrimary = color(0xFFD9FFE8),
        textSecondary = color(0xFF7FB99A),
        warning = color(0xFFFFD166),
        cornerRadiusDp = 0f,
        cardElevationDp = 0f,
        outlineThicknessDp = 2f,
        clockStyle = ClockStyle.DIGITAL_COMPACT,
        navStyle = NavStyle.TABS,
        wallpaper = WallpaperStyle.GRID,
        animationScale = 0.5f,
        fontFamily = "monospace",
        useUppercaseLabels = true,
    )

    val SPACE = ThemeSpec(
        id = "space",
        name = "Space",
        isDark = true,
        backgroundTop = color(0xFF05060F),
        backgroundBottom = color(0xFF0E1230),
        surface = color(0xFF111633),
        surfaceElevated = color(0xFF1A2148),
        surfaceBorder = color(0xFF2A3466),
        accent = color(0xFF9C8BFF),
        onAccent = color(0xFF0A0724),
        textPrimary = color(0xFFEDEBFF),
        textSecondary = color(0xFF9C9BC4),
        warning = color(0xFFFFC46B),
        cornerRadiusDp = 22f,
        cardElevationDp = 8f,
        outlineThicknessDp = 1f,
        clockStyle = ClockStyle.DIGITAL_LARGE,
        navStyle = NavStyle.RAIL,
        wallpaper = WallpaperStyle.STARS,
        animationScale = 1.2f,
        fontFamily = "sans-serif",
        useUppercaseLabels = false,
    )

    val PERSIAN = ThemeSpec(
        id = "persian",
        name = "Persian",
        isDark = true,
        backgroundTop = color(0xFF0C1B24),
        backgroundBottom = color(0xFF122C33),
        surface = color(0xFF10313A),
        surfaceElevated = color(0xFF173F4A),
        surfaceBorder = color(0xFF2A5D6B),
        accent = color(0xFF20C4B8),
        onAccent = color(0xFF00211E),
        textPrimary = color(0xFFF1FAF8),
        textSecondary = color(0xFFA3C4C3),
        warning = color(0xFFE8B54C),
        cornerRadiusDp = 16f,
        cardElevationDp = 5f,
        outlineThicknessDp = 1f,
        clockStyle = ClockStyle.DIGITAL_LARGE,
        navStyle = NavStyle.PILL,
        wallpaper = WallpaperStyle.MESH,
        animationScale = 1f,
        fontFamily = "serif",
        useUppercaseLabels = false,
    )

    val ALL: List<ThemeSpec> = listOf(
        DARK_CARBON, RACING, GLASS, CLASSIC, MINIMAL, RETRO, SPACE, PERSIAN,
    )

    /** Custom theme: Dark Carbon layout with a user chosen accent. */
    fun custom(accent: Int): ThemeSpec = DARK_CARBON.copy(
        id = CUSTOM_ID,
        name = "Custom",
        accent = accent,
        onAccent = color(0xFF06131F),
    )

    fun byId(id: String, customAccent: Int): ThemeSpec =
        if (id == CUSTOM_ID) custom(customAccent) else ALL.firstOrNull { it.id == id } ?: DARK_CARBON
}
