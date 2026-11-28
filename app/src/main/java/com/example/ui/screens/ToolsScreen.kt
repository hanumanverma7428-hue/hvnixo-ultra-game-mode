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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.DisplayColorProfile
import com.example.data.db.SidebarSide
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.example.i18n.LocalHvnixoStrings
import com.example.service.ScreenCaptureActivity
import com.example.service.ScreenCaptureService
import com.example.ui.components.BeastSidebarCustomizationCard
import com.example.ui.components.EdgeSidebarInteractivePreview
import com.example.ui.components.FloatingAppsSectionCard
import com.example.ui.components.HvnixoCard
import com.example.ui.components.HvnixoSectionHeader
import com.example.ui.components.HvnixoToggleRow
import com.example.ui.components.InAppMistouchTestDialog
import com.example.ui.theme.CrimsonAlert
import com.example.ui.viewmodel.HvnixoViewModel
import kotlin.math.roundToInt

@Composable
fun ToolsScreen(
    viewModel: HvnixoViewModel,
    onOpenSettings: () -> Unit,
    onExitApp: () -> Unit
) {
    val strings = LocalHvnixoStrings.current
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val callExceptions by viewModel.callExceptions.collectAsStateWithLifecycle()
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val multitaskingCaps by viewModel.multitaskingCapabilities.collectAsStateWithLifecycle()
    val compatibilityPrompt by viewModel.floatingCompatibilityPrompt.collectAsStateWithLifecycle()
    val priorityReport by viewModel.smartPriorityReport.collectAsStateWithLifecycle()

    var showAddExceptionDialog by remember { mutableStateOf(false) }
    var showInAppMistouchTest by remember { mutableStateOf(false) }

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
                Text(
                    text = strings.toolsTitle,
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            // 1. Gaming Mode Activation Section (Section 14)
            item {
                HvnixoCard(highlighted = activeSession.isActive) {
                    HvnixoSectionHeader(
                        title = strings.gamingModeActivationTitleOrFallback(strings.gamingActivationSection),
                        subtitle = "Single-tap activation, notification bar & Quick Settings tile",
                        icon = Icons.Rounded.Tune
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tools_activation_toggle_button")
                        ) {
                            Text(if (activeSession.isActive) strings.stopGamingMode else strings.startGamingMode)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.requestAddQuickSettingsTile() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_qs_tile_button")
                        ) {
                            Icon(Icons.Rounded.Widgets, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addQuickSettingsTile, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel.pinGameModeHomeShortcut() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pin_home_shortcut_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.AddToHomeScreen, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.pinHomeShortcut, maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HvnixoToggleRow(
                        title = strings.showActivationBarShortcut,
                        subtitle = "Shows a 1-tap Game Mode ON/OFF switch above tabs inside HVNIXO",
                        checked = settings.showActivationNavShortcut,
                        onCheckedChange = { checked ->
                            viewModel.updateSettings { it.copy(showActivationNavShortcut = checked) }
                        },
                        testTag = "toggle_activation_nav_shortcut"
                    )
                    HvnixoToggleRow(
                        title = strings.notificationQuickControl,
                        subtitle = "Shows persistent session timer & instant Restore button",
                        checked = settings.notificationQuickControlEnabled,
                        onCheckedChange = { checked ->
                            viewModel.updateSettings { it.copy(notificationQuickControlEnabled = checked) }
                        }
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = strings.quickSettingsTileInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // 2. Edge Swipe Shortcut & Floating Game Assistant (Sections 2, 7, 15)
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = strings.edgeSidebarSection,
                        subtitle = when {
                            !perms.overlayGranted -> "Grant Display Over Other Apps permission to draw over games"
                            settings.sidebarEnabled && (activeSession.sidebarStandbyActive || activeSession.isActive) ->
                                strings.sidebarStandbyActiveLabel
                            settings.sidebarEnabled -> "Sidebar ready • Swiping opens only the compact overlay"
                            else -> "Floating edge sidebar disabled"
                        },
                        icon = Icons.Rounded.Layers
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    EdgeSidebarInteractivePreview(
                        side = settings.sidebarSide,
                        verticalBias = settings.sidebarVerticalBias,
                        sizeScale = settings.sidebarSizeScale,
                        opacity = settings.sidebarOpacity,
                        sensitivity = settings.sidebarSensitivity,
                        enabled = settings.sidebarEnabled,
                        onSwipeTriggered = {}
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    HvnixoToggleRow(
                        title = strings.enableSidebar,
                        subtitle = "Runs independently over games; swipe inward for quick panel (never opens main app)",
                        checked = settings.sidebarEnabled,
                        onCheckedChange = { checked -> viewModel.setSidebarEnabled(checked) },
                        testTag = "sidebar_enabled_toggle"
                    )
                    HvnixoToggleRow(
                        title = strings.keepAssistantRunningTitle,
                        subtitle = "OFF by default: closing HVNIXO stops overlays & services unless enabled",
                        checked = settings.keepGameAssistantRunning,
                        onCheckedChange = { checked -> viewModel.setKeepGameAssistantRunning(checked) },
                        testTag = "tools_keep_assistant_toggle"
                    )
                    HvnixoToggleRow(
                        title = strings.fpsOverlayTitle,
                        subtitle = "Draggable Choreographer FPS counter over apps & games",
                        checked = settings.fpsOverlayEnabled,
                        onCheckedChange = { checked -> viewModel.toggleFpsOverlay(checked) },
                        icon = Icons.Rounded.Speed,
                        testTag = "tools_fps_overlay_toggle"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = settings.sidebarSide == SidebarSide.LEFT,
                            onClick = { viewModel.setSidebarSide(SidebarSide.LEFT) },
                            label = { Text(strings.leftSide) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sidebar_left_chip")
                        )
                        FilterChip(
                            selected = settings.sidebarSide == SidebarSide.RIGHT,
                            onClick = { viewModel.setSidebarSide(SidebarSide.RIGHT) },
                            label = { Text(strings.rightSide) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sidebar_right_chip")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    SliderSettingRow(
                        label = strings.verticalPosition,
                        valueText = "${(settings.sidebarVerticalBias * 100).roundToInt()}%",
                        value = settings.sidebarVerticalBias,
                        valueRange = 0.15f..0.85f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(sidebarVerticalBias = v) } }
                    )
                    SliderSettingRow(
                        label = strings.handleSize,
                        valueText = "${(settings.sidebarSizeScale * 100).roundToInt()}%",
                        value = settings.sidebarSizeScale,
                        valueRange = 0.75f..1.45f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(sidebarSizeScale = v) } }
                    )
                    SliderSettingRow(
                        label = strings.transparency,
                        valueText = "${(settings.sidebarOpacity * 100).roundToInt()}%",
                        value = settings.sidebarOpacity,
                        valueRange = 0.30f..1.0f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(sidebarOpacity = v) } }
                    )
                    SliderSettingRow(
                        label = strings.swipeSensitivity,
                        valueText = "${(settings.sidebarSensitivity * 100).roundToInt()}%",
                        value = settings.sidebarSensitivity,
                        valueRange = 0.25f..1.0f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(sidebarSensitivity = v) } }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.toggleAssistantOverlay() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_assistant_overlay_button")
                        ) {
                            Text(if (perms.overlayGranted) strings.openAssistantOverlay else "Grant Overlay Access")
                        }
                        OutlinedButton(
                            onClick = { ScreenCaptureActivity.launchForScreenshot(context) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("tools_screenshot_button")
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = "Capture screenshot")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Shot")
                        }
                        OutlinedButton(
                            onClick = {
                                if (activeSession.isScreenRecording) {
                                    ScreenCaptureService.stopRecording(context)
                                } else {
                                    ScreenCaptureActivity.launchForRecording(context)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("tools_record_button")
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = "Screen record")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (activeSession.isScreenRecording) "Stop" else "Rec")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onExitApp,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tools_exit_stop_button")
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exitAndStopEverything)
                    }
                }
            }

            // 2A. Beast Mode, Smart Game Priority Engine & Sidebar Customization
            item {
                BeastSidebarCustomizationCard(
                    settings = settings,
                    activeSession = activeSession,
                    telemetry = telemetry,
                    priorityReport = priorityReport,
                    installedApps = installedApps,
                    onToggleBeastMode = { viewModel.toggleBeastMode() },
                    onRunPriorityOptimization = { viewModel.runSmartPriorityOptimization() },
                    onOpenAndroidAppManagement = { viewModel.openAndroidAppManagement() },
                    onSelectThemeStyle = { viewModel.setSidebarThemeStyle(it) },
                    onSelectNeonColor = { viewModel.setSidebarNeonColor(it) },
                    onSelectMeterStyle = { viewModel.setMeterAnimationStyle(it) },
                    onSelectBeastEffect = { viewModel.setBeastActivationEffect(it) },
                    onToggleHeartbeat = { enabled ->
                        viewModel.updateSettings { it.copy(sidebarHeartbeatEnabled = enabled) }
                    },
                    onAnimationIntensityChange = { intensity ->
                        viewModel.updateSettings { it.copy(sidebarAnimationIntensity = intensity) }
                    },
                    onActivationWidthChange = { width ->
                        viewModel.updateSettings { it.copy(sidebarActivationWidthScale = width) }
                    },
                    onSelectIconLayout = { viewModel.setSidebarIconLayout(it) },
                    onToggleShortcutVisibility = { viewModel.toggleSidebarShortcutVisibility(it) },
                    onSetCustomShortcut = { action, pkg, label ->
                        viewModel.setCustomShortcutTarget(action, pkg, label)
                    },
                    onToggleAutoRestoreOnExit = { enabled ->
                        viewModel.updateSettings { it.copy(autoRestoreProfileOnExit = enabled) }
                    }
                )
            }

            // 2B. Universal Native Floating Apps & Dual Window Mode
            item {
                FloatingAppsSectionCard(
                    settings = settings,
                    capabilities = multitaskingCaps,
                    installedApps = installedApps,
                    overlayGranted = perms.overlayGranted,
                    compatibilityPrompt = compatibilityPrompt,
                    loadIcon = { pkg -> viewModel.loadAppIcon(pkg) },
                    onToggleAppSelection = { pkg -> viewModel.toggleFloatingAppSelection(pkg) },
                    onLaunchFloatingApp = { pkg, name, mode ->
                        viewModel.launchFloatingApp(pkg, name, mode)
                    },
                    onOpenFloatingDock = { viewModel.openFloatingDock() },
                    onCloseAllFloating = { viewModel.closeAllFloatingWindows() },
                    onRescanApps = { viewModel.scanAndSyncInstalledGames() },
                    onTogglePreferSplitScreen = { pref ->
                        viewModel.setFloatingPreferSplitScreen(pref)
                    },
                    onOpacityChange = { alpha ->
                        viewModel.setFloatingWindowOpacity(alpha)
                    },
                    onResetBounds = { viewModel.resetFloatingWindowBounds() },
                    onOpenOverlayPermission = { viewModel.openOverlayPermission() },
                    onDismissCompatibilityPrompt = { viewModel.dismissFloatingCompatibilityPrompt() }
                )
            }

            // 2C. Offline Aim Crosshair Reticle & Floating Hardware HUD
            item {
                val styleNames = remember { listOf("Cross + Dot", "Tactical Circle", "Precision Dot") }
                val swatchHexes = remember { listOf("#00E5FF", "#10B981", "#EF4444", "#FACC15", "#FFFFFF") }
                HvnixoCard(modifier = Modifier.testTag("aim_crosshair_section_card")) {
                    HvnixoSectionHeader(
                        title = "Aim Crosshair & Telemetry HUD",
                        subtitle = "100% offline touch-passthrough FPS reticle & floating CPU/GPU bar",
                        icon = Icons.Rounded.CenterFocusStrong
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    HvnixoToggleRow(
                        title = "Floating Aim Crosshair Reticle",
                        subtitle = "Center overlay for FPS games (never blocks touch inputs)",
                        checked = settings.aimCrosshairEnabled,
                        onCheckedChange = { enabled -> viewModel.toggleAimCrosshair(enabled) },
                        icon = Icons.Rounded.CenterFocusStrong,
                        testTag = "toggle_aim_crosshair"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        styleNames.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = settings.aimCrosshairStyle == idx,
                                onClick = { viewModel.updateAimCrosshairStyle(idx) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("crosshair_style_$idx")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Color",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        swatchHexes.forEach { hex ->
                            val parsed = remember(hex) {
                                Color(android.graphics.Color.parseColor(hex))
                            }
                            val selected = settings.aimCrosshairColorHex.equals(hex, ignoreCase = true)
                            Surface(
                                shape = CircleShape,
                                color = parsed,
                                border = BorderStroke(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.updateAimCrosshairColor(hex) }
                            ) {}
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    SliderSettingRow(
                        label = "Crosshair Size",
                        valueText = "${settings.aimCrosshairSizeDp}dp",
                        value = settings.aimCrosshairSizeDp.toFloat(),
                        valueRange = 14f..44f,
                        onValueChange = { viewModel.updateAimCrosshairSize(it.roundToInt()) }
                    )
                    HvnixoToggleRow(
                        title = "In-Game Floating Telemetry HUD",
                        subtitle = "Live CPU%, GPU%, RAM%, Temp & FPS bar over running games",
                        checked = settings.telemetryHudEnabled,
                        onCheckedChange = { enabled -> viewModel.toggleTelemetryHud(enabled) },
                        icon = Icons.Rounded.PictureInPictureAlt,
                        testTag = "tools_telemetry_hud_toggle"
                    )
                }
            }

            // 3. Notification & Call Management (Sections 3, 8, 9)
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = strings.ultraGameModeSection,
                        subtitle = if (perms.dndPolicyGranted) "DND Policy Active • Auto-restores on stop" else "Grant DND Access in Settings for full OS filtering",
                        icon = Icons.Rounded.NotificationsOff
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    HvnixoToggleRow(
                        title = strings.blockNotifications,
                        subtitle = "Enables priority DND while Gaming Mode is active",
                        checked = settings.blockNotifications,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(blockNotifications = c) } },
                        testTag = "toggle_block_notifications"
                    )
                    HvnixoToggleRow(
                        title = strings.blockFloatingNotifications,
                        subtitle = "Suppresses heads-up popups & snoozes non-urgent alerts",
                        checked = settings.blockFloatingNotifications,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(blockFloatingNotifications = c) } },
                        testTag = "toggle_block_floating"
                    )
                    HvnixoToggleRow(
                        title = strings.hideNotificationPreviews,
                        subtitle = "Conceals alert banner previews during focus mode",
                        checked = settings.hideNotificationPreviews,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(hideNotificationPreviews = c) } }
                    )
                    HvnixoToggleRow(
                        title = strings.silenceCalls,
                        subtitle = "Mutes incoming call interruptions except configured exceptions",
                        checked = settings.silenceCalls,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(silenceCalls = c) } },
                        icon = Icons.Rounded.Call,
                        testTag = "toggle_silence_calls"
                    )
                    HvnixoToggleRow(
                        title = "Allow Repeat Callers",
                        subtitle = "Lets emergency callers ring through if they call twice in 15 mins",
                        checked = settings.allowRepeatCallers,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(allowRepeatCallers = c) } }
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${strings.callExceptionsTitle} (${callExceptions.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        TextButton(
                            onClick = { showAddExceptionDialog = true },
                            modifier = Modifier.testTag("add_call_exception_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.addContactException)
                        }
                    }

                    callExceptions.forEach { exc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exc.contactName, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    exc.phoneNumber,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.deleteCallException(exc.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove")
                            }
                        }
                    }

                    if (!perms.dndPolicyGranted) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Configure DND & Notification Permissions")
                        }
                    }
                }
            }

            // 4. Screen Mistouch Prevention (Section 10)
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = strings.mistouchProtection,
                        subtitle = "Blocks accidental edge taps, pocket touches & gesture slips",
                        icon = Icons.Rounded.TouchApp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    HvnixoToggleRow(
                        title = "Accidental & Pocket Touch Guard",
                        checked = settings.mistouchProtection,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(mistouchProtection = c) } }
                    )
                    HvnixoToggleRow(
                        title = strings.edgeTouchGuard,
                        checked = settings.edgeTouchGuard,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(edgeTouchGuard = c) } }
                    )
                    HvnixoToggleRow(
                        title = strings.threeFingerGuard,
                        subtitle = "Guides system gesture exclusion while playing (OEM support varies)",
                        checked = settings.threeFingerGuard,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(threeFingerGuard = c) } }
                    )
                    HvnixoToggleRow(
                        title = strings.lockNavGestures,
                        subtitle = "Enables immersive edge exclusion during active gameplay",
                        checked = settings.lockNavigationGestures,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(lockNavigationGestures = c) } },
                        icon = Icons.Rounded.Gesture
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showInAppMistouchTest = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_mistouch_shield_button")
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.testMistouchShield)
                        }
                        if (perms.overlayGranted) {
                            Button(
                                onClick = { viewModel.toggleTouchShieldOverlay() },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Overlay Lock")
                            }
                        }
                    }
                }
            }

            // 5. Display Optimization (Section 11)
            item {
                HvnixoCard {
                    HvnixoSectionHeader(
                        title = strings.displayOptimizationSection,
                        subtitle = "Panel: ${telemetry.displayRefreshHz}Hz (Supported: ${telemetry.supportedRefreshRatesHz.joinToString { "${it}Hz" }})",
                        icon = Icons.Rounded.BrightnessHigh
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    HvnixoToggleRow(
                        title = strings.brightnessLock,
                        subtitle = if (perms.writeSettingsGranted) "Locks brightness during active session & restores on exit" else "Requires Modify System Settings permission",
                        checked = settings.brightnessLockEnabled,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(brightnessLockEnabled = c) } },
                        testTag = "toggle_brightness_lock"
                    )
                    if (settings.brightnessLockEnabled) {
                        SliderSettingRow(
                            label = "Locked Brightness",
                            valueText = "${settings.lockedBrightnessPercent}%",
                            value = settings.lockedBrightnessPercent.toFloat(),
                            valueRange = 10f..100f,
                            onValueChange = { v ->
                                viewModel.updateSettings { it.copy(lockedBrightnessPercent = v.roundToInt()) }
                            }
                        )
                    }
                    HvnixoToggleRow(
                        title = strings.disableAutoBrightness,
                        checked = settings.disableAutoBrightness,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(disableAutoBrightness = c) } }
                    )
                    HvnixoToggleRow(
                        title = strings.lockRotation,
                        checked = settings.lockRotation,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(lockRotation = c) } },
                        icon = Icons.Rounded.ScreenLockRotation,
                        testTag = "toggle_rotation_lock"
                    )
                    HvnixoToggleRow(
                        title = strings.eyeComfort,
                        subtitle = "Reduces blue-light strain for long sessions",
                        checked = settings.eyeComfortEnabled,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(eyeComfortEnabled = c) } },
                        icon = Icons.Rounded.Visibility
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.colorProfile,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DisplayColorProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = settings.colorProfile == profile,
                                onClick = { viewModel.setDisplayColorProfile(profile) },
                                label = { Text(profile.name.replace("_", " "), maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddExceptionDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddExceptionDialog = false },
            title = { Text(strings.addContactException) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Contact Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addCallException(name, phone, allowRepeat = true)
                        showAddExceptionDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddExceptionDialog = false }) {
                    Text(strings.commonCancel)
                }
            }
        )
    }

    if (showInAppMistouchTest) {
        InAppMistouchTestDialog(onDismiss = { showInAppMistouchTest = false })
    }
}

private fun HvnixoStringsPlaceholderSafe(s: String): String = s

private fun com.example.i18n.HvnixoStrings.gamingModeActivationTitleOrFallback(value: String): String = value

@Composable
private fun SliderSettingRow(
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
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium
            )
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
