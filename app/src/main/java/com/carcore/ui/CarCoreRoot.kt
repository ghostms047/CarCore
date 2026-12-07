package com.carcore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcore.core.CarCoreRuntime
import com.carcore.theme.NavStyle

private data class NavItem(val screen: Screen, val glyph: String)

private val NAV_ITEMS = listOf(
    NavItem(Screen.HOME, "⌂"),
    NavItem(Screen.APPS, "▦"),
    NavItem(Screen.REMOTE, "⇄"),
    NavItem(Screen.SETTINGS, "⚙"),
    NavItem(Screen.DIAGNOSTICS, "◈"),
)

@Composable
fun CarCoreRoot(runtime: CarCoreRuntime) {
    val screen by AppNavigation.screen.collectAsState()
    BackHandler(enabled = screen != Screen.HOME) {
        AppNavigation.openHome()
    }

    CarCoreTheme(runtime) {
        val theme = LocalCarCoreTheme.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(theme.backgroundBrush()),
        ) {
            when (theme.wallpaper) {
                com.carcore.theme.WallpaperStyle.TRACK_LINES -> TrackLinesBackground()
                com.carcore.theme.WallpaperStyle.GRID -> GridBackground()
                com.carcore.theme.WallpaperStyle.STARS -> StarsBackground()
                com.carcore.theme.WallpaperStyle.MESH -> MeshBackground()
                else -> Unit
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (theme.navStyle != NavStyle.TABS) {
                    NavRail(current = screen)
                }
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (theme.navStyle == NavStyle.TABS) {
                        TabBar(current = screen)
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (screen) {
                            Screen.HOME -> HomeScreen(runtime)
                            Screen.APPS -> AppsScreen(runtime)
                            Screen.REMOTE -> RemoteScreen(runtime)
                            Screen.SETTINGS -> SettingsScreen(runtime)
                            Screen.DIAGNOSTICS -> DiagnosticsScreen(runtime)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavRail(current: Screen) {
    val theme = LocalCarCoreTheme.current
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(104.dp)
            .padding(vertical = 18.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "C",
            color = Color(theme.accent),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        NAV_ITEMS.forEach { item ->
            val selected = item.screen == current
            val shape = RoundedCornerShape(theme.cornerRadiusDp.dp)
            Column(
                modifier = Modifier
                    .clip(shape)
                    .background(if (selected) Color(theme.accent) else Color.Transparent)
                    .clickable { AppNavigation.go(item.screen) }
                    .padding(vertical = 14.dp)
                    .width(80.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = item.glyph,
                    fontSize = 26.sp,
                    color = Color(if (selected) theme.onAccent else theme.textSecondary),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.screen.title,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    color = Color(if (selected) theme.onAccent else theme.textSecondary),
                )
            }
        }
    }
}

@Composable
private fun TabBar(current: Screen) {
    val theme = LocalCarCoreTheme.current
    Row(
        modifier = Modifier
            .background(Brush.horizontalGradient(listOf(Color(theme.backgroundTop), Color(theme.backgroundBottom))))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NAV_ITEMS.forEach { item ->
            val selected = item.screen == current
            val shape = RoundedCornerShape(theme.cornerRadiusDp.dp)
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(if (selected) Color(theme.accent) else Color(theme.surface))
                    .clickable { AppNavigation.go(item.screen) }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.glyph,
                    fontSize = 18.sp,
                    color = Color(if (selected) theme.onAccent else theme.textSecondary),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = (if (theme.useUppercaseLabels) item.screen.title.uppercase() else item.screen.title),
                    fontSize = 14.sp,
                    color = Color(if (selected) theme.onAccent else theme.textSecondary),
                )
            }
        }
    }
}

/** Theme wallpapers, drawn with a Canvas so no assets are needed. */
@Composable
private fun TrackLinesBackground() {
    val theme = LocalCarCoreTheme.current
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
        val paint = Color(theme.accent).copy(alpha = 0.10f)
        val step = size.height / 9f
        var y = step
        while (y < size.height) {
            drawLine(
                color = paint,
                start = androidx.compose.ui.geometry.Offset(0f, y),
                end = androidx.compose.ui.geometry.Offset(size.width, y),
                strokeWidth = 2f,
            )
            y += step
        }
    }
}

@Composable
private fun GridBackground() {
    val theme = LocalCarCoreTheme.current
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
        val paint = Color(theme.accent).copy(alpha = 0.08f)
        val step = 48f
        var x = 0f
        while (x < size.width) {
            drawLine(paint, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 1.5f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(paint, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1.5f)
            y += step
        }
    }
}

@Composable
private fun StarsBackground() {
    val theme = LocalCarCoreTheme.current
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
        val random = java.util.Random(7)
        repeat(70) {
            val x = random.nextFloat() * size.width
            val y = random.nextFloat() * size.height
            val radius = 1.2f + random.nextFloat() * 1.8f
            drawCircle(
                color = Color(theme.textPrimary).copy(alpha = 0.30f + random.nextFloat() * 0.35f),
                radius = radius,
                center = androidx.compose.ui.geometry.Offset(x, y),
            )
        }
    }
}

@Composable
private fun MeshBackground() {
    val theme = LocalCarCoreTheme.current
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(theme.accent).copy(alpha = 0.16f), Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(size.width * 0.78f, -size.height * 0.1f),
                radius = size.width * 0.6f,
            ),
            radius = size.width * 0.6f,
            center = androidx.compose.ui.geometry.Offset(size.width * 0.78f, -size.height * 0.1f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(theme.accent).copy(alpha = 0.10f), Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(size.width * 0.1f, size.height * 1.05f),
                radius = size.width * 0.5f,
            ),
            radius = size.width * 0.5f,
            center = androidx.compose.ui.geometry.Offset(size.width * 0.1f, size.height * 1.05f),
        )
    }
}
