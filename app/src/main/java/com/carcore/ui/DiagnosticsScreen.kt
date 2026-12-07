package com.carcore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcore.BuildConfig
import com.carcore.core.CarCoreRuntime
import com.carcore.core.EventLog
import com.carcore.core.NetworkInfo
import com.carcore.remote.input.RemoteInputBridge
import com.carcore.service.CarCoreAccessibilityService
import com.carcore.service.CarCoreImeService
import kotlinx.coroutines.delay

@Composable
fun DiagnosticsScreen(runtime: CarCoreRuntime) {
    val theme = LocalCarCoreTheme.current
    val status by runtime.serverStatus.collectAsState()
    val log by EventLog.entries.collectAsState()
    var ip by remember { mutableStateOf(NetworkInfo.lanAddress()) }
    var accessibility by remember { mutableStateOf(CarCoreAccessibilityService.isEnabled(runtime.context)) }
    var ime by remember { mutableStateOf(CarCoreImeService.isActive(runtime.context)) }
    var devices by remember { mutableStateOf(runtime.pairing.devices()) }

    LaunchedEffect(Unit) {
        while (true) {
            ip = NetworkInfo.lanAddress()
            accessibility = CarCoreAccessibilityService.isEnabled(runtime.context)
            ime = CarCoreImeService.isActive(runtime.context)
            devices = runtime.pairing.devices()
            delay(2_000)
        }
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Diagnostics", color = Color(theme.textPrimary), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)

            CarCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    SectionTitle("Server")
                    StatusLine("State", if (status.running) "Running" else "Stopped", status.running)
                    StatusLine("Port", "${status.port}")
                    StatusLine("Local IP", ip ?: "none", ip != null)
                    StatusLine("WebSocket clients", "${status.clientCount}", status.clientCount > 0)
                    StatusLine("Pairing open", if (status.pairingCode != null) "Yes" else "No")
                    StatusLine("Paired devices", "${devices.size}")
                }
            }

            CarCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    SectionTitle("Last activity")
                    StatusLine("Last command", status.lastCommand ?: "—")
                    StatusLine("Last result", status.lastResult ?: "—")
                    StatusLine("Last error", status.lastError ?: "none")
                }
            }

            CarCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    SectionTitle("Input services")
                    StatusLine("Accessibility bound", if (RemoteInputBridge.hasAccessibility()) "Yes" else "No", RemoteInputBridge.hasAccessibility())
                    StatusLine("Accessibility enabled", if (accessibility) "Yes" else "No", accessibility)
                    StatusLine("Keyboard bound", if (RemoteInputBridge.hasIme()) "Yes" else "No", RemoteInputBridge.hasIme())
                    StatusLine("Keyboard selected", if (ime) "Yes" else "No", ime)
                }
            }

            CarCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    SectionTitle("Build")
                    StatusLine("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    StatusLine("Protocol", "v${com.carcore.remote.protocol.Protocol.VERSION}")
                    StatusLine("SDK", "min 23 / target 34")
                    StatusLine("TV remote buttons", "${com.carcore.commands.TvRemoteLayout.BUTTONS.size}")
                }
            }
        }

        CarCard(modifier = Modifier.weight(1f).fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionTitle("Event log", modifier = Modifier.padding(bottom = 0.dp))
                    SecondaryButton("Clear") { EventLog.clear() }
                }
                Spacer(Modifier.height(10.dp))
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    if (log.isEmpty()) {
                        Text("No events yet", color = Color(theme.textSecondary), fontSize = 13.sp)
                    }
                    log.forEach { line ->
                        Text(
                            text = line,
                            color = Color(theme.textSecondary),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(theme.surfaceElevated).copy(alpha = 0.5f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}
