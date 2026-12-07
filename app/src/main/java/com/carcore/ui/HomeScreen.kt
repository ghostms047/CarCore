package com.carcore.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcore.commands.CommandId
import com.carcore.commands.CommandOutcome
import com.carcore.commands.DevicePermissions
import com.carcore.core.AppEntry
import com.carcore.core.CarCoreRuntime
import com.carcore.core.NetworkInfo
import com.carcore.theme.ClockStyle
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

@Composable
fun HomeScreen(runtime: CarCoreRuntime) {
    val theme = LocalCarCoreTheme.current
    val serverStatus by runtime.serverStatus.collectAsState()
    var clock by remember { mutableStateOf(nowParts()) }
    val order = remember { runtime.prefs.homeWidgetOrder }
    val showMedia = remember { runtime.prefs.showMediaCard }
    val showShortcuts = remember { runtime.prefs.showShortcuts }

    LaunchedEffect(Unit) {
        while (true) {
            clock = nowParts()
            delay(5_000)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Left column: clock + status + weather slot
        Column(
            modifier = Modifier.weight(1.1f).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CarCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(26.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = clock.dateLine,
                        color = Color(theme.textSecondary),
                        fontSize = 16.sp,
                        letterSpacing = 0.6.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    if (theme.clockStyle == ClockStyle.ANALOG) {
                        AnalogClock(clock, modifier = Modifier.size(170.dp).padding(vertical = 12.dp))
                        Text(
                            text = clock.time,
                            color = Color(theme.textPrimary),
                            fontSize = 34.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = theme.font(),
                        )
                    } else {
                        Text(
                            text = clock.time,
                            color = Color(theme.textPrimary),
                            fontSize = if (theme.clockStyle == ClockStyle.DIGITAL_LARGE) 104.sp else 64.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = theme.font(),
                            letterSpacing = (-2).sp,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(serverStatus.running)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (serverStatus.running) "Remote ready on port ${serverStatus.port}"
                            else "Remote server stopped",
                            color = Color(theme.textSecondary),
                            fontSize = 14.sp,
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            text = "${runtime.pairing.devices().size} paired",
                            color = Color(theme.textSecondary),
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            if (order.contains("status")) {
                CarCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                        val ip = NetworkInfo.lanAddress()
                        StatusLine(
                            label = "Network",
                            value = ip ?: "Not connected",
                            active = ip != null,
                        )
                        StatusLine(
                            label = "Phone remote",
                            value = if (serverStatus.running) "${serverStatus.clientCount} connected" else "Offline",
                            active = serverStatus.running,
                        )
                        StatusLine(
                            label = "Input services",
                            value = inputServiceSummary(runtime),
                        )
                    }
                }
            }

            CarCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Weather", color = Color(theme.textPrimary), fontSize = 17.sp)
                        Text(
                            "No local provider configured",
                            color = Color(theme.textSecondary),
                            fontSize = 13.sp,
                        )
                    }
                    SecondaryButton("Set up", onClick = { AppNavigation.openSettings() })
                }
            }
        }

        // Right column: shortcuts, media, apps
        Column(
            modifier = Modifier.weight(1f).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (showShortcuts && order.contains("shortcuts")) {
                ShortcutCard(runtime, modifier = Modifier.fillMaxWidth())
            }
            if (showMedia && order.contains("media")) {
                MediaCard(runtime, modifier = Modifier.fillMaxWidth())
            }
            if (order.contains("apps")) {
                AppStrip(runtime, modifier = Modifier.weight(1f))
            }
        }
    }
}

private data class ClockParts(val time: String, val dateLine: String)

private fun nowParts(): ClockParts {
    val calendar = Calendar.getInstance()
    val time = String.format(
        Locale.US,
        "%02d:%02d",
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE),
    )
    val date = calendar.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.US) ?: ""
    val month = calendar.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.US) ?: ""
    val dateLine = "$date  •  ${calendar.get(Calendar.DAY_OF_MONTH)} $month"
    return ClockParts(time, dateLine)
}

@Composable
private fun AnalogClock(clock: ClockParts, modifier: Modifier = Modifier) {
    val theme = LocalCarCoreTheme.current
    val parts = clock.time.split(":")
    val hour = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f - 4f
        drawCircle(color = Color(theme.textPrimary).copy(alpha = 0.85f), radius = radius, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))
        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30 - 90).toDouble())
            val start = Offset(
                center.x + (radius - 12f) * kotlin.math.cos(angle).toFloat(),
                center.y + (radius - 12f) * kotlin.math.sin(angle).toFloat(),
            )
            val end = Offset(
                center.x + radius * kotlin.math.cos(angle).toFloat(),
                center.y + radius * kotlin.math.sin(angle).toFloat(),
            )
            drawLine(Color(theme.textSecondary), start, end, strokeWidth = 3f)
        }
        val hourAngle = Math.toRadians(((hour % 12) * 30 + minute * 0.5 - 90).toDouble())
        drawLine(
            color = Color(theme.textPrimary),
            start = center,
            end = Offset(
                center.x + radius * 0.5f * kotlin.math.cos(hourAngle).toFloat(),
                center.y + radius * 0.5f * kotlin.math.sin(hourAngle).toFloat(),
            ),
            strokeWidth = 7f,
        )
        val minuteAngle = Math.toRadians((minute * 6 - 90).toDouble())
        drawLine(
            color = Color(theme.accent),
            start = center,
            end = Offset(
                center.x + radius * 0.78f * kotlin.math.cos(minuteAngle).toFloat(),
                center.y + radius * 0.78f * kotlin.math.sin(minuteAngle).toFloat(),
            ),
            strokeWidth = 4f,
        )
        drawCircle(Color(theme.accent), radius = 6f, center = center)
    }
}

private fun inputServiceSummary(runtime: CarCoreRuntime): String {
    val accessibility = com.carcore.service.CarCoreAccessibilityService.isEnabled(runtime.context)
    val ime = com.carcore.service.CarCoreImeService.isInstalled(runtime.context)
    return when {
        accessibility && ime -> "Ready"
        accessibility -> "Keyboard off"
        ime -> "Gestures off"
        else -> "Setup needed"
    }
}

@Composable
private fun ShortcutCard(runtime: CarCoreRuntime, modifier: Modifier = Modifier) {
    val theme = LocalCarCoreTheme.current
    val favourites = remember { runtime.prefs.favouriteApps }
    CarCard(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            SectionTitle("Shortcuts")
            if (favourites.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Pin apps from the Apps screen",
                        color = Color(theme.textSecondary),
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton("Open apps", onClick = { AppNavigation.openApps() })
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    favourites.take(4).forEach { pkg ->
                        val app = runtime.apps.find(pkg)
                        ShortcutTile(
                            label = app?.label ?: pkg,
                            icon = app?.icon,
                            onClick = { runtime.apps.launchPackage(pkg) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutTile(label: String, icon: ImageBitmap?, onClick: () -> Unit) {
    val theme = LocalCarCoreTheme.current
    Column(
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(theme.cornerRadiusDp.dp))
            .background(Color(theme.surfaceElevated))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            androidx.compose.foundation.Image(
                bitmap = icon,
                contentDescription = label,
                modifier = Modifier.size(38.dp),
            )
        } else {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(theme.accent)),
                contentAlignment = Alignment.Center,
            ) {
                Text(label.take(1).uppercase(), color = Color(theme.onAccent), fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            color = Color(theme.textPrimary),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MediaCard(runtime: CarCoreRuntime, modifier: Modifier = Modifier) {
    val theme = LocalCarCoreTheme.current
    var lastResult by remember { mutableStateOf<String?>(null) }

    fun send(command: CommandId) {
        val outcome = runtime.remoteControl.dispatch(command, DevicePermissions.ALL)
        lastResult = if (outcome is CommandOutcome.Ok) null else outcome.message
    }

    CarCard(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            SectionTitle("Media")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MediaKey("⏮", "Previous") { send(CommandId.MEDIA_PREVIOUS) }
                MediaKey("▶❙❙", "Play pause") { send(CommandId.MEDIA_PLAY_PAUSE) }
                MediaKey("⏭", "Next") { send(CommandId.MEDIA_NEXT) }
                MediaKey("−", "Volume down") { send(CommandId.VOL_DOWN) }
                MediaKey("+", "Volume up") { send(CommandId.VOL_UP) }
            }
            lastResult?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = Color(theme.warning), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.MediaKey(
    glyph: String,
    label: String,
    onClick: () -> Unit,
) {
    val theme = LocalCarCoreTheme.current
    Box(
        modifier = Modifier
            .weight(1f)
            .height(58.dp)
            .clip(RoundedCornerShape(theme.cornerRadiusDp.dp))
            .background(Color(theme.surfaceElevated))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, fontSize = 20.sp, color = Color(theme.textPrimary))
    }
}

@Composable
private fun AppStrip(runtime: CarCoreRuntime, modifier: Modifier = Modifier) {
    val theme = LocalCarCoreTheme.current
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    LaunchedEffect(Unit) {
        apps = runtime.apps.load()
    }
    CarCard(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle("Apps", modifier = Modifier.padding(bottom = 0.dp))
                Text(
                    "See all",
                    color = Color(theme.accent),
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { AppNavigation.openApps() },
                )
            }
            Spacer(Modifier.height(12.dp))
            if (apps.isEmpty()) {
                Text("Loading apps…", color = Color(theme.textSecondary), fontSize = 14.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    apps.take(8).chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { app ->
                                ShortcutTile(
                                    label = app.label,
                                    icon = app.icon,
                                    onClick = { runtime.apps.launch(app) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
