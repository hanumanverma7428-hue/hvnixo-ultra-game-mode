package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.i18n.LocalHvnixoStrings
import com.example.system.CpuCoreTelemetry
import com.example.ui.components.CpuGpuPerformanceMeterCard
import com.example.ui.components.HvnixoCard
import com.example.ui.components.HvnixoSectionHeader
import com.example.ui.components.HvnixoToggleRow
import com.example.ui.components.TelemetryMiniStat
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.HvnixoBluePrimary
import com.example.ui.theme.HvnixoCyanAccent
import com.example.ui.viewmodel.HvnixoViewModel
import java.util.Locale
import kotlin.math.roundToInt

private val CpuSeriesColor = HvnixoBluePrimary
private val GpuSeriesColor = EmeraldActive
private val RamSeriesColor = Color(0xFF7C3AED)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TelemetryVisualizationScreen(
    viewModel: HvnixoViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val strings = LocalHvnixoStrings.current
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val realTimeFps by viewModel.realTimeFps.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val readiness by viewModel.readinessReport.collectAsStateWithLifecycle()

    var showCpu by remember { mutableStateOf(true) }
    var showGpu by remember { mutableStateOf(true) }
    var showRam by remember { mutableStateOf(true) }
    var inspectedIndex by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(Unit) {
        viewModel.startFpsMonitoring()
        viewModel.refreshTelemetryNow()
        onDispose {}
    }

    val cpuSeries = remember(telemetry.cpuHistoryPercent, telemetry.cpuLoadPercent) {
        if (telemetry.cpuHistoryPercent.isNotEmpty()) telemetry.cpuHistoryPercent else listOf(telemetry.cpuLoadPercent)
    }
    val gpuSeries = remember(telemetry.gpuHistoryPercent, telemetry.gpuMeterPercent) {
        if (telemetry.gpuHistoryPercent.isNotEmpty()) telemetry.gpuHistoryPercent else listOf(telemetry.gpuMeterPercent)
    }
    val ramSeries = remember(telemetry.ramHistoryPercent, telemetry.ramUsagePercent) {
        if (telemetry.ramHistoryPercent.isNotEmpty()) telemetry.ramHistoryPercent else listOf(telemetry.ramUsagePercent)
    }

    val sampleCount = maxOf(cpuSeries.size, gpuSeries.size, ramSeries.size).coerceAtLeast(1)
    val clampedInspectedIdx = inspectedIndex?.coerceIn(0, sampleCount - 1)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = strings.telemetryChartsTitle,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.telemetryChartsSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("telemetry_charts_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.commonBack
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldActive)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.livePollingActive,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.refreshTelemetryNow() },
                        modifier = Modifier.testTag("telemetry_charts_refresh")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = strings.refreshTelemetry
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Active Gaming Session + Floating Hardware Telemetry HUD Toggle
                item {
                    HvnixoCard(highlighted = activeSession.isActive) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (activeSession.isActive) EmeraldSoft else MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = if (activeSession.isActive) strings.gamingActive else strings.gamingStandby,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (activeSession.isActive) EmeraldActive else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                val mins = activeSession.elapsedSeconds / 60
                                val secs = activeSession.elapsedSeconds % 60
                                Text(
                                    text = if (activeSession.isActive) {
                                        "${activeSession.activeGameName} • ${String.format(Locale.US, "%02d:%02d", mins, secs)}"
                                    } else {
                                        "Live Hardware Monitor • Readiness ${readiness.score}/100"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (activeSession.isActive) {
                                        viewModel.stopGamingModeAndRestore()
                                    } else {
                                        viewModel.startUniversalGamingMode()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (activeSession.isActive) CrimsonAlert else MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("telemetry_session_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (activeSession.isActive) Icons.Rounded.Stop else Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (activeSession.isActive) "Stop" else "Start")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        HvnixoToggleRow(
                            title = "In-Game Floating Telemetry HUD",
                            subtitle = "Displays live CPU, GPU, RAM, Temp & FPS bar over running games",
                            checked = settings.telemetryHudEnabled,
                            onCheckedChange = { enabled -> viewModel.toggleTelemetryHud(enabled) },
                            icon = Icons.Rounded.PictureInPictureAlt,
                            testTag = "toggle_telemetry_hud_overlay"
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Readiness: ${readiness.score}/100 (${readiness.statusLabel})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Live KPI strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryMiniStat(
                            label = strings.cpuSeriesLabel,
                            value = "${telemetry.cpuLoadPercent}%",
                            accentColor = CpuSeriesColor,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniStat(
                            label = strings.gpuSeriesLabel,
                            value = "${telemetry.gpuMeterPercent}%",
                            accentColor = GpuSeriesColor,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniStat(
                            label = strings.ramSeriesLabel,
                            value = "${telemetry.ramUsagePercent}%",
                            accentColor = RamSeriesColor,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniStat(
                            label = strings.commonLiveFps,
                            value = "${realTimeFps.fps}",
                            accentColor = if (realTimeFps.fps >= realTimeFps.targetRefreshHz * 0.85f) EmeraldActive else HvnixoCyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Recharts-inspired Multi-Series Smooth Area / Spline Chart
                item {
                    HvnixoCard(highlighted = true) {
                        HvnixoSectionHeader(
                            title = strings.liveTelemetryStreams,
                            subtitle = strings.tapPointInspectHint,
                            icon = Icons.Rounded.Analytics
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SeriesFilterPill(
                                label = "${strings.cpuSeriesLabel} ${telemetry.cpuLoadPercent}%",
                                color = CpuSeriesColor,
                                selected = showCpu,
                                onClick = { showCpu = !showCpu },
                                testTag = "chart_filter_cpu"
                            )
                            SeriesFilterPill(
                                label = "${strings.gpuSeriesLabel} ${telemetry.gpuMeterPercent}%",
                                color = GpuSeriesColor,
                                selected = showGpu,
                                onClick = { showGpu = !showGpu },
                                testTag = "chart_filter_gpu"
                            )
                            SeriesFilterPill(
                                label = "${strings.ramSeriesLabel} ${telemetry.ramUsagePercent}%",
                                color = RamSeriesColor,
                                selected = showRam,
                                onClick = { showRam = !showRam },
                                testTag = "chart_filter_ram"
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (clampedInspectedIdx != null) {
                            val cpuV = cpuSeries.getOrElse(clampedInspectedIdx) { cpuSeries.last() }
                            val gpuV = gpuSeries.getOrElse(clampedInspectedIdx) { gpuSeries.last() }
                            val ramV = ramSeries.getOrElse(clampedInspectedIdx) { ramSeries.last() }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${clampedInspectedIdx + 1}/$sampleCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (showCpu) {
                                        Text(
                                            text = "CPU $cpuV%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CpuSeriesColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (showGpu) {
                                        Text(
                                            text = "GPU $gpuV%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = GpuSeriesColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (showRam) {
                                        Text(
                                            text = "RAM $ramV%",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = RamSeriesColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        MultiSeriesSplineAreaChart(
                            cpuSeries = cpuSeries,
                            gpuSeries = gpuSeries,
                            ramSeries = ramSeries,
                            showCpu = showCpu,
                            showGpu = showGpu,
                            showRam = showRam,
                            inspectedIndex = clampedInspectedIdx,
                            onInspectIndex = { inspectedIndex = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("telemetry_spline_chart")
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "0%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "50%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "100%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // D3-inspired Animated RAM Allocation Donut + CPU/GPU Radial Gauges
                item {
                    HvnixoCard {
                        HvnixoSectionHeader(
                            title = strings.ramBreakdownTitle,
                            subtitle = "${telemetry.usedRamMb} / ${telemetry.totalRamMb} MB",
                            icon = Icons.Rounded.DonutLarge
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            RamAllocationDonutChart(
                                usedPercent = telemetry.ramUsagePercent,
                                usedMb = telemetry.usedRamMb,
                                totalMb = telemetry.totalRamMb,
                                modifier = Modifier
                                    .size(138.dp)
                                    .testTag("ram_donut_chart")
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TelemetryMiniStat(
                                    label = strings.ramUsedLabel,
                                    value = "${telemetry.usedRamMb} MB (${telemetry.ramUsagePercent}%)",
                                    accentColor = RamSeriesColor,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                TelemetryMiniStat(
                                    label = strings.ramAvailableLabel,
                                    value = "${telemetry.availableRamMb} MB",
                                    accentColor = EmeraldActive,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Radial CPU & GPU Gauges
                item {
                    CpuGpuPerformanceMeterCard(
                        telemetry = telemetry,
                        compact = false
                    )
                }

                // Recharts-style Per-Core CPU Clock Spectrum Bar Chart
                item {
                    HvnixoCard {
                        HvnixoSectionHeader(
                            title = strings.cpuCoresClockTitle,
                            subtitle = "${telemetry.cpuCoreCount} Cores • ${telemetry.cpuAvgMhz?.let { "$it MHz avg" } ?: telemetry.cpuLoadSource}",
                            icon = Icons.Rounded.Memory
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        CpuCoreFrequencyBarChart(
                            cores = telemetry.cpuCores,
                            fallbackLoadPct = telemetry.cpuLoadPercent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(155.dp)
                                .testTag("cpu_core_bar_chart")
                        )
                    }
                }

                // Hardware Honesty Banner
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
            }
        }
    }
}

@Composable
private fun SeriesFilterPill(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (selected) color else color.copy(alpha = 0.35f))
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = color.copy(alpha = 0.14f),
            selectedLabelColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun MultiSeriesSplineAreaChart(
    cpuSeries: List<Int>,
    gpuSeries: List<Int>,
    ramSeries: List<Int>,
    showCpu: Boolean,
    showGpu: Boolean,
    showRam: Boolean,
    inspectedIndex: Int?,
    onInspectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    val count = maxOf(cpuSeries.size, gpuSeries.size, ramSeries.size).coerceAtLeast(1)

    Canvas(
        modifier = modifier
            .pointerInput(count) {
                detectTapGestures { offset ->
                    val idx = ((offset.x / size.width.coerceAtLeast(1)) * (count - 1).coerceAtLeast(1))
                        .roundToInt()
                        .coerceIn(0, count - 1)
                    onInspectIndex(if (inspectedIndex == idx) null else idx)
                }
            }
            .pointerInput(count) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val idx = ((offset.x / size.width.coerceAtLeast(1)) * (count - 1).coerceAtLeast(1))
                            .roundToInt()
                            .coerceIn(0, count - 1)
                        onInspectIndex(idx)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val idx = ((change.position.x / size.width.coerceAtLeast(1)) * (count - 1).coerceAtLeast(1))
                            .roundToInt()
                            .coerceIn(0, count - 1)
                        onInspectIndex(idx)
                    }
                )
            }
    ) {
        val padTop = 10.dp.toPx()
        val padBottom = 10.dp.toPx()
        val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

        // Horizontal dashed gridlines at 0%, 25%, 50%, 75%, 100%
        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
            val y = padTop + usableH * (1f - frac)
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (frac == 0f || frac == 1f) null else dashEffect
            )
        }

        fun buildPoints(values: List<Int>): List<Offset> {
            val padded = if (values.size < count) {
                List(count - values.size) { values.firstOrNull() ?: 0 } + values
            } else {
                values
            }
            if (padded.size == 1) {
                val y = padTop + usableH * (1f - (padded[0].coerceIn(0, 100) / 100f))
                return listOf(Offset(0f, y), Offset(size.width, y))
            }
            return padded.mapIndexed { idx, v ->
                val x = (idx.toFloat() / (padded.size - 1)) * size.width
                val y = padTop + usableH * (1f - (v.coerceIn(0, 100) / 100f))
                Offset(x, y)
            }
        }

        fun drawSplineSeries(values: List<Int>, color: Color) {
            val pts = buildPoints(values)
            if (pts.isEmpty()) return

            val linePath = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 0 until pts.lastIndex) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, padTop + usableH)
                lineTo(pts.first().x, padTop + usableH)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0.02f)),
                    startY = padTop,
                    endY = padTop + usableH
                )
            )
            drawPath(
                path = linePath,
                color = color,
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        if (showRam) drawSplineSeries(ramSeries, RamSeriesColor)
        if (showGpu) drawSplineSeries(gpuSeries, GpuSeriesColor)
        if (showCpu) drawSplineSeries(cpuSeries, CpuSeriesColor)

        if (inspectedIndex != null && count > 0) {
            val x = if (count == 1) size.width / 2f else (inspectedIndex.toFloat() / (count - 1)) * size.width
            drawLine(
                color = crosshairColor,
                start = Offset(x, padTop),
                end = Offset(x, padTop + usableH),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dashEffect
            )

            fun drawDot(values: List<Int>, color: Color) {
                val padded = if (values.size < count) {
                    List(count - values.size) { values.firstOrNull() ?: 0 } + values
                } else {
                    values
                }
                val v = padded.getOrNull(inspectedIndex) ?: return
                val y = padTop + usableH * (1f - (v.coerceIn(0, 100) / 100f))
                drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(x, y))
                drawCircle(color = color, radius = 4.dp.toPx(), center = Offset(x, y))
            }

            if (showRam) drawDot(ramSeries, RamSeriesColor)
            if (showGpu) drawDot(gpuSeries, GpuSeriesColor)
            if (showCpu) drawDot(cpuSeries, CpuSeriesColor)
        }
    }
}

@Composable
private fun RamAllocationDonutChart(
    usedPercent: Int,
    usedMb: Long,
    totalMb: Long,
    modifier: Modifier = Modifier
) {
    val clamped = usedPercent.coerceIn(0, 100)
    val animatedSweep by animateFloatAsState(
        targetValue = (clamped / 100f) * 360f,
        animationSpec = tween(durationMillis = 650),
        label = "ramDonutSweep"
    )
    val availableColor = EmeraldActive.copy(alpha = 0.25f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 18.dp.toPx()
            val pad = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(pad, pad)

            drawArc(
                color = availableColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(HvnixoBluePrimary, RamSeriesColor, HvnixoBluePrimary)
                ),
                startAngle = -90f,
                sweepAngle = animatedSweep.coerceAtLeast(6f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped%",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${usedMb}MB",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CpuCoreFrequencyBarChart(
    cores: List<CpuCoreTelemetry>,
    fallbackLoadPct: Int,
    modifier: Modifier = Modifier
) {
    val displayCores = remember(cores) {
        if (cores.isNotEmpty()) cores else List(4) { CpuCoreTelemetry(it, null, null) }
    }
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val topPad = 8.dp.toPx()
            val bottomPad = 4.dp.toPx()
            val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val count = displayCores.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.54f).coerceIn(10.dp.toPx(), 34.dp.toPx())

            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                val y = topPad + usableH * (1f - frac)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            displayCores.forEachIndexed { idx, core ->
                val ratio = when {
                    core.currentMhz != null && core.maxMhz != null && core.maxMhz > 0 ->
                        (core.currentMhz.toFloat() / core.maxMhz.toFloat()).coerceIn(0.08f, 1f)
                    core.currentMhz != null ->
                        (core.currentMhz / 3200f).coerceIn(0.12f, 1f)
                    else ->
                        (fallbackLoadPct / 100f).coerceIn(0.12f, 1f)
                }
                val xLeft = idx * slotW + (slotW - barW) / 2f
                val barH = usableH * ratio
                val barTop = topPad + usableH - barH

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(xLeft, topPad),
                    size = Size(barW, usableH),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )

                val barColor = when {
                    ratio >= 0.85f -> CrimsonAlert
                    ratio >= 0.60f -> HvnixoBluePrimary
                    else -> HvnixoCyanAccent
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(barColor, barColor.copy(alpha = 0.65f)),
                        startY = barTop,
                        endY = topPad + usableH
                    ),
                    topLeft = Offset(xLeft, barTop),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            displayCores.forEach { core ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "C${core.coreIndex}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = core.currentMhz?.let { "${it}" } ?: "ON",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
