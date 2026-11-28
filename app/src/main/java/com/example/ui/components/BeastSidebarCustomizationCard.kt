package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.prefs.BeastActivationEffect
import com.example.data.prefs.CustomShortcutAction
import com.example.data.prefs.GlobalSettingsState
import com.example.data.prefs.MeterAnimationStyle
import com.example.data.prefs.SidebarIconLayout
import com.example.data.prefs.SidebarNeonColor
import com.example.data.prefs.SidebarShortcutCatalog
import com.example.data.prefs.SidebarThemeStyle
import com.example.service.ActiveGamingSessionState
import com.example.system.DeviceTelemetrySnapshot
import com.example.system.InstalledAppItem
import com.example.system.SmartPriorityReport
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldActive
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BeastSidebarCustomizationCard(
    settings: GlobalSettingsState,
    activeSession: ActiveGamingSessionState,
    telemetry: DeviceTelemetrySnapshot,
    priorityReport: SmartPriorityReport,
    installedApps: List<InstalledAppItem>,
    onToggleBeastMode: () -> Unit,
    onRunPriorityOptimization: () -> Unit,
    onOpenAndroidAppManagement: () -> Unit,
    onSelectThemeStyle: (SidebarThemeStyle) -> Unit,
    onSelectNeonColor: (SidebarNeonColor) -> Unit,
    onSelectMeterStyle: (MeterAnimationStyle) -> Unit,
    onSelectBeastEffect: (BeastActivationEffect) -> Unit,
    onToggleHeartbeat: (Boolean) -> Unit,
    onAnimationIntensityChange: (Float) -> Unit,
    onActivationWidthChange: (Float) -> Unit,
    onSelectIconLayout: (SidebarIconLayout) -> Unit,
    onToggleShortcutVisibility: (String) -> Unit,
    onSetCustomShortcut: (CustomShortcutAction, String?, String) -> Unit,
    onToggleAutoRestoreOnExit: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomAppPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Beast Mode & Smart Game Priority Engine Card
        HvnixoCard(
            highlighted = activeSession.beastModeActive,
            modifier = Modifier.testTag("beast_mode_priority_card")
        ) {
            HvnixoSectionHeader(
                title = if (activeSession.beastModeActive) {
                    "♥ BEAST MODE ACTIVATED"
                } else {
                    "HVNIXO Beast Mode & Priority Engine"
                },
                subtitle = priorityReport.statusSummary,
                icon = if (activeSession.beastModeActive) Icons.Rounded.Favorite else Icons.Rounded.Bolt
            )
            Spacer(modifier = Modifier.height(10.dp))

            val cpuLabel = telemetry.cpuLoadActualPercent?.let { "$it%" } ?: "N/A (OS)"
            val gpuLabel = telemetry.gpuLoadActualPercent?.let { "$it%" } ?: "N/A"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryMiniStat(
                    label = "CPU Actual",
                    value = cpuLabel,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMiniStat(
                    label = "GPU Actual",
                    value = gpuLabel,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMiniStat(
                    label = "Free RAM",
                    value = "${telemetry.availableRamMb}MB",
                    accentColor = if (telemetry.isLowMemory) CrimsonAlert else EmeraldActive,
                    modifier = Modifier.weight(1f)
                )
            }

            if (priorityReport.thermalWarning != null || priorityReport.lowBatteryWarning != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberWarning.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            priorityReport.thermalWarning?.let {
                                Text(it, style = MaterialTheme.typography.labelMedium, color = AmberWarning)
                            }
                            priorityReport.lowBatteryWarning?.let {
                                Text(it, style = MaterialTheme.typography.labelMedium, color = CrimsonAlert)
                            }
                        }
                    }
                }
            }

            if (priorityReport.protectionRecommendations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = priorityReport.protectionRecommendations.first(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onToggleBeastMode,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeSession.beastModeActive) CrimsonAlert else MaterialTheme.colorScheme.primary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("toggle_beast_mode_button")
            ) {
                Icon(
                    imageVector = if (activeSession.beastModeActive) Icons.Rounded.Favorite else Icons.Rounded.Bolt,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (activeSession.beastModeActive) {
                        "DEACTIVATE BEAST MODE"
                    } else {
                        "ACTIVATE BEAST MODE"
                    },
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRunPriorityOptimization,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("run_priority_trim_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Priority Trim", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenAndroidAppManagement,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_android_app_mgmt_button")
                ) {
                    Icon(Icons.Rounded.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("App Mgmt", maxLines = 1)
                }
            }
        }

        // 2. Beast Sidebar Appearance, Neon & Layout Customization Card
        HvnixoCard(modifier = Modifier.testTag("beast_sidebar_customization_card")) {
            HvnixoSectionHeader(
                title = "Beast Sidebar Customization",
                subtitle = "Black glass theme, neon accents, meters, heartbeat & 16-shortcut grid",
                icon = Icons.Rounded.Palette
            )
            Spacer(modifier = Modifier.height(10.dp))

            Text("Sidebar Theme", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SidebarThemeStyle.entries.forEach { style ->
                    FilterChip(
                        selected = settings.sidebarThemeStyle == style,
                        onClick = { onSelectThemeStyle(style) },
                        label = { Text(style.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sidebar_theme_${style.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Neon Accent Color", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SidebarNeonColor.entries.forEach { neon ->
                    val parsed = remember(neon.hex) { Color(android.graphics.Color.parseColor(neon.hex)) }
                    val selected = settings.sidebarNeonColor == neon
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectNeonColor(neon) }
                            .padding(vertical = 4.dp)
                            .testTag("sidebar_neon_${neon.name}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = parsed,
                            border = BorderStroke(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.size(28.dp)
                        ) {}
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = neon.displayName.substringAfter(" "),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("CPU / GPU Meter Style", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MeterAnimationStyle.entries.forEach { style ->
                    FilterChip(
                        selected = settings.meterAnimationStyle == style,
                        onClick = { onSelectMeterStyle(style) },
                        label = { Text(style.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("meter_style_${style.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Beast Activation Effect", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BeastActivationEffect.entries.forEach { effect ->
                    FilterChip(
                        selected = settings.beastActivationEffect == effect,
                        onClick = { onSelectBeastEffect(effect) },
                        label = { Text(effect.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("beast_effect_${effect.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            HvnixoToggleRow(
                title = "Heartbeat Emblem & Particle Pulse",
                subtitle = "Animates glowing red heart and floating particles during Beast Mode",
                checked = settings.sidebarHeartbeatEnabled,
                onCheckedChange = onToggleHeartbeat,
                testTag = "toggle_sidebar_heartbeat"
            )
            HvnixoToggleRow(
                title = "Auto-Restore Profile on Exit",
                subtitle = "Reverts back to your pre-Beast performance profile when stopping",
                checked = settings.autoRestoreProfileOnExit,
                onCheckedChange = onToggleAutoRestoreOnExit,
                testTag = "toggle_auto_restore_profile"
            )

            BeastSliderRow(
                label = "Animation Intensity",
                valueText = "${(settings.sidebarAnimationIntensity * 100).roundToInt()}%",
                value = settings.sidebarAnimationIntensity,
                valueRange = 0f..1f,
                onValueChange = onAnimationIntensityChange
            )
            BeastSliderRow(
                label = "Edge Handle Hitbox Width",
                valueText = "${(settings.sidebarActivationWidthScale * 100).roundToInt()}%",
                value = settings.sidebarActivationWidthScale,
                valueRange = 0.7f..1.8f,
                onValueChange = onActivationWidthChange
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text("Icon Arrangement", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SidebarIconLayout.entries.forEach { layout ->
                    FilterChip(
                        selected = settings.sidebarIconLayout == layout,
                        onClick = { onSelectIconLayout(layout) },
                        label = { Text(layout.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sidebar_layout_${layout.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Visible Shortcuts (${settings.enabledSidebarShortcuts.size}/${SidebarShortcutCatalog.ORDERED_ALL.size})",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SidebarShortcutCatalog.ORDERED_ALL.forEach { (id, label) ->
                    val enabled = settings.enabledSidebarShortcuts.contains(id)
                    FilterChip(
                        selected = enabled,
                        onClick = { onToggleShortcutVisibility(id) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("shortcut_vis_$id")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HvnixoSectionHeader(
                title = "Custom Shortcut Tile",
                subtitle = "Current: ${settings.customShortcutLabel} (${settings.customShortcutAction.displayName})",
                icon = Icons.Rounded.Tune
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CustomShortcutAction.entries.forEach { action ->
                    FilterChip(
                        selected = settings.customShortcutAction == action,
                        onClick = {
                            if (action == CustomShortcutAction.LAUNCH_APP) {
                                showCustomAppPicker = true
                            } else {
                                onSetCustomShortcut(action, null, action.displayName)
                            }
                        },
                        label = { Text(action.displayName) },
                        modifier = Modifier.testTag("custom_action_${action.name}")
                    )
                }
            }
        }
    }

    if (showCustomAppPicker) {
        AlertDialog(
            onDismissRequest = { showCustomAppPicker = false },
            title = { Text("Choose Custom Shortcut App") },
            text = {
                Box(modifier = Modifier.heightIn(max = 360.dp)) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(installedApps, key = { it.packageName }) { app ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSetCustomShortcut(
                                            CustomShortcutAction.LAUNCH_APP,
                                            app.packageName,
                                            app.displayName
                                        )
                                        showCustomAppPicker = false
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(app.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomAppPicker = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun BeastSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}
