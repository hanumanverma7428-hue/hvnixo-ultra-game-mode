package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.PerformanceProfile
import com.example.i18n.LocalHvnixoStrings
import com.example.ui.components.HvnixoCard
import com.example.ui.components.HvnixoSectionHeader
import com.example.ui.components.TelemetryMiniStat
import com.example.ui.theme.CrimsonAlert
import com.example.ui.components.CpuGpuPerformanceMeterCard
import com.example.ui.components.GameBoosterCard
import com.example.ui.components.RealTimeFpsOverlayCard
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.HvnixoBluePrimary
import com.example.ui.viewmodel.HvnixoViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerformanceScreen(
    viewModel: HvnixoViewModel,
    onOpenTelemetryCharts: () -> Unit = {}
) {
    val strings = LocalHvnixoStrings.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val realTimeFps by viewModel.realTimeFps.collectAsStateWithLifecycle()
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val boostReport by viewModel.boostReport.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sessions by viewModel.recentSessions.collectAsStateWithLifecycle()

    DisposableEffect(settings.fpsOverlayEnabled) {
        viewModel.startFpsMonitoring()
        onDispose {
            if (!settings.fpsOverlayEnabled) {
                viewModel.stopFpsMonitoring()
            }
        }
    }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.telemetryTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.refreshTelemetryNow() },
                        modifier = Modifier.testTag("refresh_telemetry_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = strings.refreshTelemetry)
                    }
                }
            }

            // Recharts / D3-inspired Interactive Hardware Telemetry Charts CTA
            item {
                Button(
                    onClick = onOpenTelemetryCharts,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("performance_open_charts_button")
                ) {
                    Icon(Icons.Rounded.Analytics, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.openLiveCharts)
                }
            }

            // Real-Time Choreographer FPS Overlay & Telemetry
            item {
                RealTimeFpsOverlayCard(
                    fpsData = realTimeFps,
                    floatingOverlayEnabled = settings.fpsOverlayEnabled,
                    overlayPermissionGranted = perms.overlayGranted,
                    onToggleFloatingOverlay = { enabled -> viewModel.toggleFpsOverlay(enabled) }
                )
            }

            // Full CPU & GPU Performance Meter
            item {
                CpuGpuPerformanceMeterCard(
                    telemetry = telemetry,
                    compact = false
                )
            }

            // Game Booster Control Card
            item {
                GameBoosterCard(
                    boostReport = boostReport,
                    telemetry = telemetry,
                    autoBoostEnabled = settings.autoBoostOnGameLaunch,
                    onToggleAutoBoost = { enabled ->
                        viewModel.updateSettings { it.copy(autoBoostOnGameLaunch = enabled) }
                    },
                    onBoostNow = { viewModel.triggerGameBoost(reason = "Monitor Boost") },
                    onOpenAppManagement = { viewModel.openAndroidAppManagement() }
                )
            }

            // Performance Profile Selector
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = "Performance Profile",
                        subtitle = "Active mode: ${settings.performanceProfile.name}",
                        icon = Icons.Rounded.Speed
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PerformanceProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = settings.performanceProfile == profile,
                                onClick = { viewModel.setPerformanceProfile(profile) },
                                label = { Text(profile.name) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("perf_profile_${profile.name}")
                            )
                        }
                    }
                }
            }

            // Temperature & Thermal Chart
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = "Thermal & Battery Temperature",
                        subtitle = "Status: ${telemetry.thermalStatusLabel}",
                        icon = Icons.Rounded.Thermostat,
                        trailing = {
                            Text(
                                text = "${telemetry.batteryTempC}°C",
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (telemetry.batteryTempC >= 41f) CrimsonAlert else MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    TemperatureSparkline(
                        temps = telemetry.tempHistoryC,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryMiniStat(
                            label = strings.commonBattery,
                            value = "${telemetry.batteryPercent}%",
                            accentColor = EmeraldActive,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniStat(
                            label = "Voltage",
                            value = "${telemetry.batteryVoltageMv}mV",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniStat(
                            label = "Draw",
                            value = telemetry.batteryCurrentMa?.let { "${it}mA" } ?: "OS N/A",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // RAM & FPS Monitor
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = "RAM & Display Frame Cadence",
                        subtitle = "${strings.ramAvailableLabel}: ${telemetry.availableRamMb} MB / ${telemetry.totalRamMb} MB",
                        icon = Icons.Rounded.Memory
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (telemetry.ramUsagePercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryMiniStat(
                            label = strings.ramUsedLabel,
                            value = "${telemetry.usedRamMb} MB (${telemetry.ramUsagePercent}%)",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniStat(
                            label = "Panel / UI FPS",
                            value = "${telemetry.displayRefreshHz}Hz / ${telemetry.currentUiFps}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // CPU Cores & Frequencies
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = "CPU Cores (${telemetry.cpuCoreCount} Threads)",
                        subtitle = if (telemetry.cpuFreqReadable) {
                            "Live sysfs core frequencies"
                        } else {
                            "Core clock nodes restricted by Android SELinux on this device"
                        },
                        icon = Icons.Rounded.BatteryStd
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        telemetry.cpuCores.forEach { core ->
                            TelemetryMiniStat(
                                label = "CPU ${core.coreIndex}",
                                value = core.currentMhz?.let { "${it} MHz" } ?: "Active",
                                modifier = Modifier.width(102.dp)
                            )
                        }
                    }
                }
            }

            // Honest Hardware Limitation Notice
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
                        Text(
                            text = strings.hardwareLimitationNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Recent Session History
            if (sessions.isNotEmpty()) {
                item {
                    HvnixoSectionHeader(
                        title = "Recent Gaming Sessions",
                        icon = Icons.Rounded.History
                    )
                }
                items(sessions, key = { it.id }) { log ->
                    HvnixoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.gameName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Duration: ${log.durationMs / 1000}s • Peak ${log.peakTempC}°C • Bat ${log.startBatteryPct}%→${log.endBatteryPct}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (log.esportsUsed) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "Esports",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemperatureSparkline(
    temps: List<Float>,
    modifier: Modifier = Modifier
) {
    val lineColor = HvnixoBluePrimary
    val gridColor = MaterialTheme.colorScheme.outline

    Canvas(modifier = modifier) {
        drawLine(
            color = gridColor,
            start = Offset(0f, size.height * 0.5f),
            end = Offset(size.width, size.height * 0.5f),
            strokeWidth = 1f
        )
        if (temps.size < 2) {
            drawLine(
                color = lineColor,
                start = Offset(0f, size.height * 0.6f),
                end = Offset(size.width, size.height * 0.6f),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
            return@Canvas
        }
        val minT = (temps.minOrNull() ?: 25f) - 2f
        val maxT = (temps.maxOrNull() ?: 45f) + 2f
        val span = (maxT - minT).coerceAtLeast(2f)

        val path = Path()
        temps.forEachIndexed { idx, temp ->
            val x = (idx.toFloat() / (temps.size - 1)) * size.width
            val y = size.height - (((temp - minT) / span) * size.height * 0.85f + size.height * 0.08f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 5f, cap = StrokeCap.Round)
        )
    }
}
