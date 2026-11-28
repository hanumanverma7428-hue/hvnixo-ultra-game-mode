package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalHvnixoStrings
import com.example.system.DeviceTelemetrySnapshot
import com.example.system.GameBoostReport
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.HvnixoBluePrimary
import com.example.ui.theme.HvnixoCyanAccent
import java.util.Locale

@Composable
fun CpuGpuPerformanceMeterCard(
    telemetry: DeviceTelemetrySnapshot,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val strings = LocalHvnixoStrings.current

    HvnixoCard(modifier = modifier) {
        HvnixoSectionHeader(
            title = strings.cpuGpuMeterTitle,
            subtitle = "${telemetry.cpuCoreCount} Cores • ${telemetry.gpuRenderer}",
            icon = Icons.Rounded.Speed,
            trailing = {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${telemetry.currentUiFps} FPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ArcPerformanceGauge(
                title = strings.cpuPerformance,
                percent = telemetry.cpuLoadActualPercent,
                primaryDetail = telemetry.cpuAvgMhz?.let { "$it MHz avg" }
                    ?: "${telemetry.cpuCoreCount} Threads",
                secondaryDetail = if (telemetry.cpuLoadActualPercent == null) {
                    "OS Restricted"
                } else {
                    telemetry.cpuGovernor ?: telemetry.cpuLoadSource
                },
                gaugeSizeDp = if (compact) 104 else 124,
                modifier = Modifier
                    .weight(1f)
                    .testTag("cpu_meter_gauge")
            )

            ArcPerformanceGauge(
                title = strings.gpuPerformance,
                percent = telemetry.gpuLoadActualPercent,
                primaryDetail = telemetry.gpuClockMhz?.let { "$it MHz" }
                    ?: String.format(Locale.US, "%.1f ms/frame", telemetry.frameTimeMs),
                secondaryDetail = if (telemetry.gpuLoadActualPercent == null) {
                    "Unsupported on OS"
                } else {
                    telemetry.gpuMeterSource
                },
                gaugeSizeDp = if (compact) 104 else 124,
                modifier = Modifier
                    .weight(1f)
                    .testTag("gpu_meter_gauge")
            )
        }

        if (!compact) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryMiniStat(
                    label = "GPU Renderer",
                    value = telemetry.gpuRenderer,
                    modifier = Modifier.weight(1.4f)
                )
                TelemetryMiniStat(
                    label = "Thermal Headroom",
                    value = telemetry.thermalHeadroomPct?.let { "$it%" } ?: telemetry.thermalStatusLabel,
                    accentColor = if (telemetry.thermalSeverityLevel >= 2) AmberWarning else EmeraldActive,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ArcPerformanceGauge(
    title: String,
    percent: Int?,
    primaryDetail: String,
    secondaryDetail: String,
    gaugeSizeDp: Int,
    modifier: Modifier = Modifier
) {
    val clamped = (percent ?: 0).coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = if (percent == null) 0f else (clamped / 100f) * 240f,
        animationSpec = tween(durationMillis = 550),
        label = "gaugeSweep"
    )
    val accent = when {
        percent == null -> MaterialTheme.colorScheme.onSurfaceVariant
        clamped >= 85 -> CrimsonAlert
        clamped >= 65 -> AmberWarning
        else -> HvnixoBluePrimary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(gaugeSizeDp.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val strokePx = 11.dp.toPx()
                    val pad = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    val topLeft = Offset(pad, pad)

                    drawArc(
                        color = trackColor,
                        startAngle = 150f,
                        sweepAngle = 240f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    if (percent != null) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(HvnixoCyanAccent, accent, accent)
                            ),
                            startAngle = 150f,
                            sweepAngle = animatedSweep.coerceAtLeast(4f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = percent?.let { "$clamped%" } ?: "N/A",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = primaryDetail,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondaryDetail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GameBoosterCard(
    boostReport: GameBoostReport,
    telemetry: DeviceTelemetrySnapshot,
    autoBoostEnabled: Boolean,
    onToggleAutoBoost: (Boolean) -> Unit,
    onBoostNow: () -> Unit,
    onOpenAppManagement: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalHvnixoStrings.current

    HvnixoCard(
        modifier = modifier,
        highlighted = boostReport.totalBoostsCount > 0 || boostReport.isBoosting
    ) {
        HvnixoSectionHeader(
            title = strings.gameBoosterTitle,
            subtitle = strings.gameBoosterSubtitle,
            icon = Icons.Rounded.RocketLaunch
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Live RAM Meter Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "RAM: ${telemetry.usedRamMb} / ${telemetry.totalRamMb} MB",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Text(
                    text = "${telemetry.availableRamMb} MB Free",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldActive
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (telemetry.ramUsagePercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )
        }

        if (boostReport.totalBoostsCount > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryMiniStat(
                    label = strings.ramFreedLabel,
                    value = "+${boostReport.ramFreedMb} MB",
                    accentColor = EmeraldActive,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMiniStat(
                    label = strings.processesTrimmedLabel,
                    value = "${boostReport.processesSignaledCount} apps",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Last boost: ${boostReport.lastBoostReason} (${boostReport.ramBeforeAvailableMb}MB → ${boostReport.ramAfterAvailableMb}MB free)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        HvnixoToggleRow(
            title = strings.autoBoostOnLaunch,
            subtitle = "Runs background process cleanup automatically when launching any game",
            checked = autoBoostEnabled,
            onCheckedChange = onToggleAutoBoost,
            testTag = "toggle_auto_boost_launch"
        )

        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = onBoostNow,
            enabled = !boostReport.isBoosting,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("boost_now_button")
        ) {
            if (boostReport.isBoosting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.boostingLabel)
            } else {
                Icon(Icons.Rounded.RocketLaunch, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.boostNow)
            }
        }
        if (onOpenAppManagement != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenAppManagement,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("booster_open_app_mgmt_button")
            ) {
                Icon(Icons.Rounded.ManageAccounts, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Android App Management")
            }
        }
    }
}
