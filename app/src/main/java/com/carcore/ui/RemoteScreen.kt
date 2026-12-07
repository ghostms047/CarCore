package com.carcore.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcore.commands.PermissionScope
import com.carcore.core.CarCoreRuntime
import com.carcore.core.NetworkInfo
import com.carcore.remote.pairing.PairedDevice
import com.carcore.service.CarCoreAccessibilityService
import com.carcore.service.CarCoreImeService
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RemoteScreen(runtime: CarCoreRuntime) {
    val theme = LocalCarCoreTheme.current
    val status by runtime.serverStatus.collectAsState()
    var devices by remember { mutableStateOf(runtime.pairing.devices()) }
    var pairingCode by remember { mutableStateOf(status.pairingCode) }
    val ip = remember { NetworkInfo.lanAddress() }

    LaunchedEffect(Unit) {
        while (true) {
            devices = runtime.pairing.devices()
            pairingCode = runtime.serverStatus.value.pairingCode
            delay(2_000)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Remote", color = Color(theme.textPrimary), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Everything runs on this head unit over the local Wi-Fi network. No account or internet connection is required.",
            color = Color(theme.textSecondary),
            fontSize = 14.sp,
        )

        CarCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Local server", color = Color(theme.textPrimary), fontSize = 18.sp)
                        Text(
                            if (status.running) "Listening on port ${status.port}" else "Stopped",
                            color = Color(theme.textSecondary),
                            fontSize = 13.sp,
                        )
                    }
                    Switch(
                        checked = status.running,
                        onCheckedChange = { enabled ->
                            if (enabled) runtime.startServer() else runtime.stopServer()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(theme.onAccent),
                            checkedTrackColor = Color(theme.accent),
                        ),
                    )
                }
                Spacer(Modifier.height(12.dp))
                StatusLine("Address", ip?.let { "http://$it:${status.port}" } ?: "No LAN address", active = ip != null)
                StatusLine("Connected phones", "${status.clientCount}", active = status.clientCount > 0)
                StatusLine("Paired devices", "${devices.size}")
            }
        }

        CarCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                SectionTitle("Pair a phone")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = pairingCode ?: "— — — — — —",
                        color = Color(if (pairingCode != null) theme.accent else theme.textSecondary),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = theme.font(),
                        letterSpacing = 8.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(if (pairingCode == null) "New code" else "Refresh code") {
                            if (!runtime.serverStatus.value.running) runtime.startServer()
                            pairingCode = runtime.server.rotatePairingCode()
                        }
                        if (pairingCode != null) {
                            SecondaryButton("Cancel") {
                                runtime.server.cancelPairing()
                                pairingCode = null
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (pairingCode != null) {
                        "Enter this code in the CarCore remote page on your phone. It expires in 5 minutes."
                    } else {
                        "Generate a code when you want to connect a new phone."
                    },
                    color = Color(theme.textSecondary),
                    fontSize = 13.sp,
                )
                if (ip != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "On your phone open:  http://$ip:${status.port}",
                        color = Color(theme.textPrimary),
                        fontSize = 14.sp,
                        fontFamily = theme.font(),
                    )
                }
            }
        }

        CarCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                SectionTitle("Paired devices")
                if (devices.isEmpty()) {
                    Text(
                        "No phones paired yet.",
                        color = Color(theme.textSecondary),
                        fontSize = 14.sp,
                    )
                } else {
                    devices.forEach { device ->
                        DeviceRow(
                            device = device,
                            onRevoke = {
                                runtime.server.kickDevice(device.id)
                                devices = runtime.pairing.devices()
                            },
                            onToggleSystem = { allow ->
                                val scopes = device.permissions.scopes.toMutableSet()
                                if (allow) scopes.add(PermissionScope.SYSTEM) else scopes.remove(PermissionScope.SYSTEM)
                                runtime.pairing.setPermissions(
                                    device.id,
                                    com.carcore.commands.DevicePermissions(scopes),
                                )
                                devices = runtime.pairing.devices()
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }

        CarCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                SectionTitle("Input services")
                val accessibility = CarCoreAccessibilityService.isEnabled(runtime.context)
                val imeInstalled = CarCoreImeService.isInstalled(runtime.context)
                val imeActive = CarCoreImeService.isActive(runtime.context)
                StatusLine("Accessibility gestures", if (accessibility) "Enabled" else "Disabled", accessibility)
                StatusLine("CarCore Keyboard", if (imeActive) "Selected" else if (imeInstalled) "Installed, not selected" else "Not installed", imeInstalled)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("Accessibility settings") {
                        runtime.context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                    SecondaryButton("Keyboard settings") {
                        CarCoreImeService.openImeSettings(runtime.context)
                    }
                    SecondaryButton("Choose keyboard") {
                        CarCoreImeService.openImePicker(runtime.context)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Mouse mode uses accessibility gestures; the keyboard needs CarCore Keyboard selected on this unit.",
                    color = Color(theme.textSecondary),
                    fontSize = 12.sp,
                )
            }
        }

        CarCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                SectionTitle("TV remote")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "44 buttons",
                        color = Color(theme.accent),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        "Power, navigation, numeric pad, media and automotive controls. Every button maps to a validated command.",
                        color = Color(theme.textSecondary),
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: PairedDevice,
    onRevoke: () -> Unit,
    onToggleSystem: (Boolean) -> Unit,
) {
    val theme = LocalCarCoreTheme.current
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.US) }
    val allowSystem = device.permissions.allows(PermissionScope.SYSTEM)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(theme.cornerRadiusDp.dp))
            .background(Color(theme.surfaceElevated))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(device.name, color = Color(theme.textPrimary), fontSize = 16.sp)
            Text(
                "Paired ${timeFormat.format(Date(device.pairedAt))} • last seen ${timeFormat.format(Date(device.lastSeenAt))}",
                color = Color(theme.textSecondary),
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                device.permissions.toWireList().joinToString(" • "),
                color = Color(theme.accent),
                fontSize = 11.sp,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("System", color = Color(theme.textSecondary), fontSize = 11.sp)
            Switch(
                checked = allowSystem,
                onCheckedChange = onToggleSystem,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(theme.onAccent),
                    checkedTrackColor = Color(theme.accent),
                ),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "Revoke",
            color = Color(theme.warning),
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onRevoke).padding(8.dp),
        )
    }
}
