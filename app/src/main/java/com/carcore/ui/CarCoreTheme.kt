package com.carcore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcore.core.CarCoreRuntime
import com.carcore.theme.ThemeSpec
import com.carcore.theme.WallpaperStyle

val LocalCarCoreTheme = staticCompositionLocalOf { com.carcore.theme.ThemeCatalog.DARK_CARBON }

fun ThemeSpec.colorScheme() = if (isDark) {
    darkColorScheme(
        primary = Color(accent),
        onPrimary = Color(onAccent),
        background = Color(backgroundTop),
        onBackground = Color(textPrimary),
        surface = Color(surface),
        onSurface = Color(textPrimary),
        surfaceVariant = Color(surfaceElevated),
        onSurfaceVariant = Color(textSecondary),
        outline = Color(surfaceBorder),
        error = Color(0xFFFF5449),
    )
} else {
    lightColorScheme(
        primary = Color(accent),
        onPrimary = Color(onAccent),
        background = Color(backgroundTop),
        onBackground = Color(textPrimary),
        surface = Color(surface),
        onSurface = Color(textPrimary),
        surfaceVariant = Color(surfaceElevated),
        onSurfaceVariant = Color(textSecondary),
        outline = Color(surfaceBorder),
        error = Color(0xFFB3261E),
    )
}

fun ThemeSpec.font(): FontFamily = when (fontFamily) {
    "monospace" -> FontFamily.Monospace
    "serif" -> FontFamily.Serif
    else -> FontFamily.SansSerif
}

fun ThemeSpec.backgroundBrush(): Brush = when (wallpaper) {
    WallpaperStyle.SOLID -> Brush.verticalGradient(listOf(Color(backgroundTop), Color(backgroundTop)))
    WallpaperStyle.GRADIENT, WallpaperStyle.TRACK_LINES, WallpaperStyle.MESH, WallpaperStyle.GRID, WallpaperStyle.STARS ->
        Brush.verticalGradient(listOf(Color(backgroundTop), Color(backgroundBottom)))
}

val ThemeSpec.shape get() = RoundedCornerShape(cornerRadiusDp.dp)

@Composable
fun CarCoreTheme(runtime: CarCoreRuntime, content: @Composable () -> Unit) {
    val spec by runtime.theme.theme.collectAsState()
    MaterialTheme(
        colorScheme = spec.colorScheme(),
        typography = Typography(),
    ) {
        CompositionLocalProvider(LocalCarCoreTheme provides spec, content = content)
    }
}

/** Elevated surface card used across the launcher. */
@Composable
fun CarCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    emphasized: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val theme = LocalCarCoreTheme.current
    val base = if (emphasized) theme.surfaceElevated else theme.surface
    val shape = RoundedCornerShape(theme.cornerRadiusDp.dp)
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(base))
            .border(theme.outlineThicknessDp.dp, Color(theme.surfaceBorder), shape)
            .then(clickModifier),
        content = content,
    )
}

@Composable
fun StatusDot(active: Boolean, modifier: Modifier = Modifier) {
    val theme = LocalCarCoreTheme.current
    Box(
        modifier = modifier
            .size(10.dp)
            .clip(RoundedCornerShape(50))
            .background(if (active) Color(0xFF43D17A) else Color(theme.warning)),
    )
}

@Composable
fun StatusLine(label: String, value: String, active: Boolean? = null) {
    val theme = LocalCarCoreTheme.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (active != null) {
                StatusDot(active)
                androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
            }
            Text(
                text = label,
                color = Color(theme.textSecondary),
                fontSize = 15.sp,
            )
        }
        Text(
            text = value,
            color = Color(theme.textPrimary),
            fontSize = 15.sp,
            fontFamily = theme.font(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val theme = LocalCarCoreTheme.current
    Text(
        text = if (theme.useUppercaseLabels) text.uppercase() else text,
        color = Color(theme.textSecondary),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp,
        modifier = modifier.padding(bottom = 10.dp),
    )
}

/** Large, high contrast primary action button. */
@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val theme = LocalCarCoreTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(theme.cornerRadiusDp.dp))
            .background(Color(if (enabled) theme.accent else theme.surfaceElevated))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Color(if (enabled) theme.onAccent else theme.textSecondary),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val theme = LocalCarCoreTheme.current
    val shape = RoundedCornerShape(theme.cornerRadiusDp.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(theme.surfaceElevated))
            .border(theme.outlineThicknessDp.dp, Color(theme.surfaceBorder), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = text, color = Color(theme.textPrimary), fontSize = 15.sp)
    }
}

@Composable
fun ThemeSwatch(theme: ThemeSpec, selected: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(theme.cornerRadiusDp.dp)
    Column(
        modifier = Modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(theme.backgroundTop), Color(theme.backgroundBottom))))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) Color(theme.accent) else Color(theme.surfaceBorder),
                shape = shape,
            )
            .clickable(onClick = onSelect)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(14.dp).clip(RoundedCornerShape(50)).background(Color(theme.accent)),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
            Text(
                text = theme.name,
                color = Color(theme.textPrimary),
                fontSize = 14.sp,
                fontFamily = theme.font(),
            )
        }
        androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(theme.cornerRadiusDp.dp))
                .background(Color(theme.surface)),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = "96.4  •  FM",
                color = Color(theme.textSecondary),
                fontSize = 11.sp,
                fontFamily = theme.font(),
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
