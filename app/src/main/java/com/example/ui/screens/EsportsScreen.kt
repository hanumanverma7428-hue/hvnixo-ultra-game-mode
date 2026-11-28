package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.PerformanceProfile
import com.example.i18n.LocalHvnixoStrings
import com.example.ui.components.HvnixoCard
import com.example.ui.components.HvnixoSectionHeader
import com.example.ui.components.HvnixoToggleRow
import com.example.ui.components.TelemetryMiniStat
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldActive
import com.example.ui.viewmodel.HvnixoViewModel

@Composable
fun EsportsScreen(
    viewModel: HvnixoViewModel,
    onOpenGameProfile: (String) -> Unit
) {
    val strings = LocalHvnixoStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val games by viewModel.gameProfiles.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = strings.esportsTitle,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = strings.esportsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Competitive Profile Master Card
            item {
                HvnixoCard(highlighted = settings.esportsModeEnabled) {
                    HvnixoToggleRow(
                        title = strings.competitiveProfile,
                        subtitle = "Enables maximum focus, touch guard & distraction suppression",
                        checked = settings.esportsModeEnabled,
                        onCheckedChange = { viewModel.toggleEsportsMode(it) },
                        icon = Icons.Rounded.SportsEsports,
                        testTag = "esports_master_toggle"
                    )
                    HvnixoToggleRow(
                        title = strings.prioritizeResponsiveness,
                        subtitle = "Minimizes background HUD animations and prioritizes foreground interaction",
                        checked = settings.prioritizeResponsiveness,
                        onCheckedChange = { checked ->
                            viewModel.updateSettings { it.copy(prioritizeResponsiveness = checked) }
                        },
                        icon = Icons.Rounded.Speed,
                        testTag = "esports_responsiveness_toggle"
                    )
                    HvnixoToggleRow(
                        title = strings.reduceDistractions,
                        subtitle = "Blocks heads-up banners & silences non-exception calls",
                        checked = settings.blockNotifications && settings.blockFloatingNotifications,
                        onCheckedChange = { checked ->
                            viewModel.updateSettings {
                                it.copy(
                                    blockNotifications = checked,
                                    blockFloatingNotifications = checked
                                )
                            }
                        },
                        icon = Icons.Rounded.NotificationsOff,
                        testTag = "esports_distraction_toggle"
                    )
                    HvnixoToggleRow(
                        title = strings.touchOptimization,
                        subtitle = "Activates edge palm guard & three-finger gesture lock",
                        checked = settings.mistouchProtection && settings.edgeTouchGuard,
                        onCheckedChange = { checked ->
                            viewModel.updateSettings {
                                it.copy(
                                    mistouchProtection = checked,
                                    edgeTouchGuard = checked,
                                    threeFingerGuard = checked
                                )
                            }
                        },
                        icon = Icons.Rounded.TouchApp,
                        testTag = "esports_touch_toggle"
                    )
                }
            }

            // Performance Profile Selector
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = "Performance Profile Selection",
                        subtitle = "Controls app-level thermal & session focus behavior",
                        icon = Icons.Rounded.Speed
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PerformanceProfile.entries.forEach { profile ->
                            val selected = settings.performanceProfile == profile
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setPerformanceProfile(profile) },
                                label = { Text(profile.name) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("esports_profile_${profile.name}")
                            )
                        }
                    }
                }
            }

            // Network Monitoring Card
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = strings.networkMonitor,
                        subtitle = "${telemetry.networkType} • Down ${telemetry.downstreamKbps / 1000} Mbps",
                        icon = Icons.Rounded.NetworkCheck
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryMiniStat(
                            label = "Transport",
                            value = telemetry.networkType,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniStat(
                            label = "TCP Ping",
                            value = telemetry.lastPingMs?.let { "${it} ms" } ?: "-- ms",
                            accentColor = when {
                                telemetry.lastPingMs == null -> MaterialTheme.colorScheme.primary
                                telemetry.lastPingMs!! < 65 -> EmeraldActive
                                telemetry.lastPingMs!! > 140 -> CrimsonAlert
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { viewModel.runLatencyPing() },
                        enabled = !telemetry.isPinging,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("esports_ping_button")
                    ) {
                        if (telemetry.isPinging) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(18.dp).width(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(strings.pingTest)
                    }
                }
            }

            // Battery & Thermal Monitoring Card
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = "Battery & Thermal Monitor",
                        subtitle = "Thermal Status: ${telemetry.thermalStatusLabel}",
                        icon = Icons.Rounded.BatteryChargingFull
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryMiniStat(
                            label = "Battery Temp",
                            value = "${telemetry.batteryTempC}°C",
                            accentColor = if (telemetry.batteryTempC >= 41f) CrimsonAlert else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniStat(
                            label = "Level",
                            value = "${telemetry.batteryPercent}%",
                            accentColor = EmeraldActive,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniStat(
                            label = "Voltage",
                            value = "${telemetry.batteryVoltageMv}mV",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Game-Specific Esports Config Shortcut
            if (games.isNotEmpty()) {
                item {
                    HvnixoCard {
                        HvnixoSectionHeader(
                            title = "Game-Specific Esports Profiles",
                            subtitle = "Tap a game to customize its competitive profile",
                            icon = Icons.Rounded.SportsEsports
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            games.take(5).forEach { game ->
                                OutlinedButton(
                                    onClick = { onOpenGameProfile(game.packageName) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${game.displayName} • ${if (game.esportsMode) "Esports ON" else "Standard"}",
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(strings.commonEdit)
                                }
                            }
                        }
                    }
                }
            }

            // OEM & Android Permissions Honesty Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "OEM & Android Permission Notes",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "• Hardware touch-sampling rate boosts (e.g. 240Hz/360Hz) and low-level CPU/GPU governor locking require device OEM kernel hooks.\n• Notification suppression requires Do Not Disturb Policy & Notification Listener access.\n• Floating Game Assistant & Mistouch Shield require Display Over Other Apps permission.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
