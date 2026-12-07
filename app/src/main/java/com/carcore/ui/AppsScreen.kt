package com.carcore.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carcore.core.AppEntry
import com.carcore.core.CarCoreRuntime

@Composable
fun AppsScreen(runtime: CarCoreRuntime) {
    val theme = LocalCarCoreTheme.current
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var favourites by remember { mutableStateOf(runtime.prefs.favouriteApps.toSet()) }

    LaunchedEffect(Unit) {
        apps = runtime.apps.load()
    }

    Column(modifier = Modifier.fillMaxSize().padding(28.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "All apps",
                color = Color(theme.textPrimary),
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${favourites.size} pinned",
                color = Color(theme.textSecondary),
                fontSize = 14.sp,
            )
        }
        Spacer(Modifier.height(18.dp))
        if (apps.isEmpty()) {
            Text("Loading apps…", color = Color(theme.textSecondary), fontSize = 16.sp)
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(148.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(apps) { app ->
                    val pinned = app.packageName in favourites
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(theme.cornerRadiusDp.dp))
                            .background(Color(theme.surface))
                            .clickable { runtime.apps.launch(app) }
                            .padding(14.dp),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(64.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (app.icon != null) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(52.dp),
                                )
                            } else {
                                Box(
                                    Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                                        .background(Color(theme.accent)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        app.label.take(1).uppercase(),
                                        color = Color(theme.onAccent),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp,
                                    )
                                }
                            }
                        }
                        Text(
                            text = app.label,
                            color = Color(theme.textPrimary),
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (pinned) "On home" else "Pin to home",
                                color = Color(if (pinned) theme.accent else theme.textSecondary),
                                fontSize = 11.sp,
                                modifier = Modifier.clickable {
                                    val updated = if (pinned) {
                                        favourites - app.packageName
                                    } else {
                                        (favourites + app.packageName).take(8).toSet()
                                    }
                                    favourites = updated
                                    runtime.prefs.favouriteApps = updated.toList()
                                },
                            )
                            Text("Open", color = Color(theme.accent), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
