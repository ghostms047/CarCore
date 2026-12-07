package com.carcore.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcore.BuildConfig
import com.carcore.core.CarCoreRuntime
import com.carcore.storage.Prefs
import com.carcore.theme.ThemeCatalog

private val ACCENT_CHOICES = listOf(
    0xFF4FA3FF.toInt(), 0xFFFF3B30.toInt(), 0xFF7FE7D4.toInt(), 0xFFD8B36A.toInt(),
    0xFF9C8BFF.toInt(), 0xFF5BFF9B.toInt(), 0xFF20C4B8.toInt(), 0xFFFF8A3D.toInt(),
)

@Composable
fun SettingsScreen(runtime: CarCoreRuntime) {
    val theme = LocalCarCoreTheme.current
    val activeTheme by runtime.theme.theme.collectAsState()
    var unitName by remember { mutableStateOf(runtime.prefs.unitName) }
    var portText by remember { mutableStateOf(runtime.prefs.serverPort.toString()) }
    var reduceAnimations by remember { mutableStateOf(runtime.prefs.reduceAnimations) }
    var showMedia by remember { mutableStateOf(runtime.prefs.showMediaCard) }
    var showShortcuts by remember { mutableStateOf(runtime.prefs.showShortcuts) }
    var autostart by remember { mutableStateOf(runtime.prefs.serverAutostart) }
    var widgetOrder by remember { mutableStateOf(runtime.prefs.homeWidgetOrder) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", color = Color(theme.textPrimary), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)

        CarCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                SectionTitle("Appearance")
                ThemeCatalog.ALL.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { spec ->
                            Box(Modifier.weight(1f)) {
                                ThemeSwatch(
                                    theme = spec,
                                    selected = activeTheme.id == spec.id,
                                    onSelect = { runtime.theme.select(spec.id) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Box(Modifier.weight(1f, fill = false)) {
                    ThemeSwatch(
                        theme = ThemeCatalog.custom(runtime.prefs.customAccent),
                        selected = activeTheme.id == ThemeCatalog.CUSTOM_ID,
                        onSelect = { runtime.theme.select(ThemeCatalog.CUSTOM_ID) },
                    )
                }
                Spacer(Modifier.height(16.dp))
                SectionTitle("Custom accent")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ACCENT_CHOICES.forEach { color ->
                        val selected = runtime.prefs.customAccent == color
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(color))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = Color(if (selected) theme.textPrimary else theme.surfaceBorder),
                                    shape = RoundedCornerShape(50),
                                )
                                .clickable {
                                    runtime.theme.setCustomAccent(color)
                                    if (runtime.prefs.themeId != ThemeCatalog.CUSTOM_ID) {
                                        runtime.theme.select(ThemeCatalog.CUSTOM_ID)
                                    }
                                },
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                ToggleRow(
                    label = "Reduce animations",
                    description = "Snappier transitions on weak hardware",
                    checked = reduceAnimations,
                    onCheckedChange = {
                        reduceAnimations = it
                        runtime.theme.setReduceAnimations(it)
                    },
                )
            }
        }

        CarCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                SectionTitle("Home layout")
                ToggleRow(
                    label = "Media controls",
                    description = "Show the media widget on Home",
                    checked = showMedia,
                    onCheckedChange = {
                        showMedia = it
                        runtime.prefs.showMediaCard = it
                    },
                )
                ToggleRow(
                    label = "Shortcuts",
                    description = "Show pinned app shortcuts",
                    checked = showShortcuts,
                    onCheckedChange = {
                        showShortcuts = it
                        runtime.prefs.showShortcuts = it
                    },
                )
                Spacer(Modifier.height(10.dp))
                Text("Widget order", color = Color(theme.textSecondary), fontSize = 13.sp)
                widgetOrder.forEachIndexed { index, widget ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            widget.replaceFirstChar { it.uppercase() },
                            color = Color(theme.textPrimary),
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton("↑") {
                            if (index > 0) {
                                widgetOrder = widgetOrder.toMutableList().apply {
                                    val item = removeAt(index)
                                    add(index - 1, item)
                                }
                                runtime.prefs.homeWidgetOrder = widgetOrder
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        SecondaryButton("↓") {
                            if (index < widgetOrder.lastIndex) {
                                widgetOrder = widgetOrder.toMutableList().apply {
                                    val item = removeAt(index)
                                    add(index + 1, item)
                                }
                                runtime.prefs.homeWidgetOrder = widgetOrder
                            }
                        }
                    }
                }
            }
        }

        CarCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                SectionTitle("Remote server")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = unitName,
                        onValueChange = { if (it.length <= 24) unitName = it },
                        label = { Text("Unit name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { input -> portText = input.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(140.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrimaryButton("Apply") {
                        runtime.prefs.unitName = unitName.ifBlank { Prefs.DEFAULT_UNIT_NAME }
                        val newPort = portText.toIntOrNull()?.coerceIn(1024, 65535)
                        if (newPort == null) {
                            statusMessage = "Port must be between 1024 and 65535"
                        } else {
                            runtime.prefs.serverPort = newPort
                            val restarted = runtime.restartServer()
                            statusMessage = if (restarted) {
                                "Server listening on port ${runtime.serverStatus.value.port}"
                            } else {
                                "Could not bind port $newPort"
                            }
                        }
                    }
                    SecondaryButton("Restart server") {
                        statusMessage = if (runtime.restartServer()) "Server restarted" else "Restart failed"
                    }
                }
                statusMessage?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = Color(theme.accent), fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                ToggleRow(
                    label = "Start remote on boot",
                    description = "Keep the local server available after restart",
                    checked = autostart,
                    onCheckedChange = {
                        autostart = it
                        runtime.prefs.serverAutostart = it
                    },
                )
            }
        }

        CarCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                SectionTitle("System")
                StatusLine("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                StatusLine("Package", BuildConfig.APPLICATION_ID)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("Set as home") {
                        runtime.context.startActivity(
                            Intent(Settings.ACTION_HOME_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                    SecondaryButton("Android settings") {
                        runtime.context.startActivity(
                            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                    SecondaryButton("Diagnostics") { AppNavigation.openDiagnostics() }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val theme = LocalCarCoreTheme.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Color(theme.textPrimary), fontSize = 15.sp)
            Text(description, color = Color(theme.textSecondary), fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(theme.onAccent),
                checkedTrackColor = Color(theme.accent),
            ),
        )
    }
}
