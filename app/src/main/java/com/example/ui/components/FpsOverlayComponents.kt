package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.system.RealTimeFpsData
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldSoft
import java.util.Locale

@Composable
fun RealTimeFpsOverlayCard(
    fpsData: RealTimeFpsData,
    floatingOverlayEnabled: Boolean,
    overlayPermissionGranted: Boolean,
    onToggleFloatingOverlay: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val (statusLabel, badgeBg, badgeFg) = when {
        fpsData.fps >= (fpsData.targetRefreshHz * 0.88f) ->
            Triple("Smooth", EmeraldSoft, EmeraldActive)
        fpsData.fps >= (fpsData.targetRefreshHz * 0.58f) ->
            Triple("Moderate", AmberSoft, AmberWarning)
        else ->
            Triple("Frame Drop", CrimsonSoft, CrimsonAlert)
    }

    HvnixoCard(
        highlighted = floatingOverlayEnabled,
        modifier = modifier.testTag("realtime_fps_card")
    ) {
        HvnixoSectionHeader(
            title = "Real-Time FPS Overlay",
            subtitle = "Choreographer frame callback • ${fpsData.targetRefreshHz}Hz display target",
            icon = Icons.Rounded.Speed,
            trailing = {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = badgeFg,
                            modifier = Modifier.size(8.dp)
                        ) {}
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${fpsData.fps} FPS • $statusLabel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryMiniStat(
                label = "Frame Time",
                value = String.format(Locale.US, "%.1f ms", fpsData.frameTimeMs),
                modifier = Modifier.weight(1f)
            )
            TelemetryMiniStat(
                label = "Min / Max",
                value = "${fpsData.minFps} / ${fpsData.maxFps}",
                modifier = Modifier.weight(1f)
            )
            TelemetryMiniStat(
                label = "Sampler",
                value = if (fpsData.samplingActive) "Active" else "Idle",
                accentColor = if (fpsData.samplingActive) EmeraldActive else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }

        if (fpsData.historyFps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            FpsHistoryBars(
                historyFps = fpsData.historyFps,
                targetHz = fpsData.targetRefreshHz,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        HvnixoToggleRow(
            title = "Floating System-Wide FPS Pill",
            subtitle = if (overlayPermissionGranted) {
                "Shows a draggable Choreographer FPS meter over any app or game"
            } else {
                "Requires Display Over Other Apps permission"
            },
            checked = floatingOverlayEnabled,
            onCheckedChange = onToggleFloatingOverlay,
            testTag = "toggle_floating_fps_overlay"
        )

        Text(
            text = "Note: Uses Android Choreographer.FrameCallback cadence cleanly; per-game external GPU frame counters require OEM system privileges.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FpsHistoryBars(
    historyFps: List<Int>,
    targetHz: Int,
    modifier: Modifier = Modifier
) {
    val barPrimary = MaterialTheme.colorScheme.primary
    val trackBg = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier = modifier) {
        drawRoundRect(
            color = trackBg,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(12f, 12f)
        )
        val count = historyFps.size.coerceAtLeast(1)
        val gap = 4f
        val barW = ((size.width - gap * (count + 1)) / count).coerceAtLeast(4f)
        val ceiling = targetHz.coerceAtLeast(60).toFloat()

        historyFps.forEachIndexed { idx, fps ->
            val ratio = (fps / ceiling).coerceIn(0.08f, 1f)
            val barH = (size.height - 12f) * ratio
            val x = gap + idx * (barW + gap)
            val y = size.height - 6f - barH
            val barColor = when {
                fps >= ceiling * 0.85f -> EmeraldActive
                fps >= ceiling * 0.55f -> barPrimary
                else -> CrimsonAlert
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}
