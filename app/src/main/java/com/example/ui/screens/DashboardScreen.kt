package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.db.GameProfileEntity
import com.example.i18n.LocalHvnixoStrings
import com.example.system.InstalledAppItem
import com.example.ui.components.CpuGpuPerformanceMeterCard
import com.example.ui.components.GameBoosterCard
import com.example.ui.components.GameIconBadge
import com.example.ui.components.HvnixoCard
import com.example.ui.components.HvnixoSectionHeader
import com.example.ui.components.TelemetryMiniStat
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldSoft
import com.example.ui.viewmodel.HvnixoViewModel
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: HvnixoViewModel,
    onOpenSettings: () -> Unit,
    onOpenGameProfile: (String) -> Unit,
    onOpenTools: () -> Unit,
    onOpenTelemetryCharts: () -> Unit,
    onOpenOfflineBot: () -> Unit,
    onExitApp: () -> Unit
) {
    val strings = LocalHvnixoStrings.current
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val realTimeFps by viewModel.realTimeFps.collectAsStateWithLifecycle()
    val boostReport by viewModel.boostReport.collectAsStateWithLifecycle()
    val games by viewModel.gameProfiles.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanningGames.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val readiness by viewModel.readinessReport.collectAsStateWithLifecycle()

    var showAddGameDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Brand Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HVNIXO",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Ultra Game Mode",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onExitApp,
                        modifier = Modifier.testTag("dashboard_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = strings.exitAndStopEverything,
                            tint = CrimsonAlert
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("dashboard_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = strings.settingsTitle,
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // Hero Session Control Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (activeSession.isActive) EmeraldActive.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    shadowElevation = 2.dp
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hvnixo_hero),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.White.copy(alpha = 0.35f))
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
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
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (activeSession.isActive) {
                                            activeSession.activeGameName
                                        } else {
                                            strings.tagline
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color(0xFF0B1220),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (activeSession.isActive) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0xFF0B1220)
                                    ) {
                                        val mins = activeSession.elapsedSeconds / 60
                                        val secs = activeSession.elapsedSeconds % 60
                                        Text(
                                            text = String.format(Locale.US, "%02d:%02d", mins, secs),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!activeSession.isActive) {
                                    Button(
                                        onClick = { viewModel.startUniversalGamingMode() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("start_gaming_mode_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        Icon(Icons.Rounded.Bolt, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.startGamingMode)
                                    }
                                } else {
                                    Button(
                                        onClick = { viewModel.stopGamingModeAndRestore() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("stop_gaming_mode_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CrimsonAlert
                                        )
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.stopGamingMode)
                                    }
                                }

                                FilledTonalButton(
                                    onClick = { viewModel.toggleAssistantOverlay() },
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("toggle_sidebar_quick_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Layers, contentDescription = "Floating Assistant")
                                }
                            }

                            AnimatedVisibility(visible = activeSession.isActive) {
                                Text(
                                    text = "${strings.restoreNotice} • Blocked alerts: ${activeSession.blockedNotificationsCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Real-time Quick Telemetry Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryMiniStat(
                        label = strings.commonTemp,
                        value = "${telemetry.batteryTempC}°C",
                        accentColor = if (telemetry.batteryTempC >= 41f) CrimsonAlert else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMiniStat(
                        label = strings.ramUsedLabel,
                        value = "${telemetry.ramUsagePercent}%",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMiniStat(
                        label = strings.commonBattery,
                        value = "${telemetry.batteryPercent}%",
                        accentColor = EmeraldActive,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMiniStat(
                        label = strings.commonLiveFps,
                        value = "${realTimeFps.fps} FPS",
                        accentColor = if (realTimeFps.fps >= realTimeFps.targetRefreshHz * 0.85f) EmeraldActive else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // CPU & GPU Performance Meter (Compact Live Gauges) + Live Charts CTA
            item {
                CpuGpuPerformanceMeterCard(
                    telemetry = telemetry,
                    compact = true
                )
            }

            item {
                FilledTonalButton(
                    onClick = onOpenTelemetryCharts,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dashboard_open_charts_button")
                ) {
                    Icon(Icons.Rounded.Analytics, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.openLiveCharts)
                }
            }

            // 100% Offline HVNIXO Expert Bot & Gaming Readiness Card
            item {
                HvnixoCard(
                    onClick = onOpenOfflineBot,
                    modifier = Modifier.testTag("dashboard_open_offline_bot_card")
                ) {
                    HvnixoSectionHeader(
                        title = "HVNIXO Offline Helper",
                        subtitle = "Direct Q&A & Live Readiness (${readiness.score}/100 • ${readiness.statusLabel})",
                        icon = Icons.Rounded.Terminal,
                        trailing = {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldSoft
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = EmeraldActive,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${readiness.score}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldActive,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    )
                }
            }

            // Game Booster Card
            item {
                GameBoosterCard(
                    boostReport = boostReport,
                    telemetry = telemetry,
                    autoBoostEnabled = settings.autoBoostOnGameLaunch,
                    onToggleAutoBoost = { enabled ->
                        viewModel.updateSettings { it.copy(autoBoostOnGameLaunch = enabled) }
                    },
                    onBoostNow = { viewModel.triggerGameBoost(reason = "Dashboard Boost") }
                )
            }

            // Gaming Mode Activation & Multitasking Hub Card (Section 14)
            item {
                HvnixoCard(onClick = onOpenTools) {
                    HvnixoSectionHeader(
                        title = strings.gamingActivationSection,
                        subtitle = "Sidebar • Floating Mini Apps • FPS Overlay • Quick Settings Tile",
                        icon = Icons.Rounded.NotificationsActive,
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sidebar: ${if (settings.sidebarEnabled) settings.sidebarSide.name else "Off"} • FPS Overlay: ${if (settings.fpsOverlayEnabled) "ON" else "OFF"} • Floating Apps: ${settings.floatingAppsPackages.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onExitApp,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exit_stop_everything_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exitAndStopEverything)
                    }
                }
            }

            // Detected & Added Games Header
            item {
                HvnixoSectionHeader(
                    title = strings.detectedGames,
                    subtitle = "${games.size} configured",
                    icon = Icons.Rounded.SportsEsports,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = { viewModel.scanAndSyncInstalledGames() },
                                modifier = Modifier.testTag("rescan_games_button")
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = strings.scanGames
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { showAddGameDialog = true },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("add_game_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.addGame)
                            }
                        }
                    }
                )
            }

            if (games.isEmpty()) {
                item {
                    HvnixoCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = strings.noGamesDetected,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { showAddGameDialog = true },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(strings.addGame)
                            }
                        }
                    }
                }
            } else {
                items(games, key = { it.packageName }) { profile ->
                    GameProfileCard(
                        profile = profile,
                        iconBitmap = remember(profile.packageName) {
                            viewModel.loadAppIcon(profile.packageName)
                        },
                        launchLabel = strings.launch,
                        settingsLabel = strings.profileSettings,
                        onLaunch = { viewModel.launchGameWithMode(profile) },
                        onConfigure = { onOpenGameProfile(profile.packageName) },
                        onRemove = { viewModel.removeGameProfile(profile.packageName) }
                    )
                }
            }
        }
    }

    if (showAddGameDialog) {
        AddInstalledGameDialog(
            apps = installedApps,
            existingPackages = games.map { it.packageName }.toSet(),
            loadIcon = { viewModel.loadAppIcon(it) },
            onAdd = { item ->
                viewModel.addManualGame(item)
                showAddGameDialog = false
            },
            onDismiss = { showAddGameDialog = false }
        )
    }
}

@Composable
private fun GameProfileCard(
    profile: GameProfileEntity,
    iconBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    launchLabel: String,
    settingsLabel: String,
    onLaunch: () -> Unit,
    onConfigure: () -> Unit,
    onRemove: () -> Unit
) {
    HvnixoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GameIconBadge(iconBitmap = iconBitmap, displayName = profile.displayName)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${profile.performanceProfile.name} • ${if (profile.esportsMode) "Esports Ready" else profile.categoryLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove ${profile.displayName}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onConfigure,
                modifier = Modifier
                    .weight(1f)
                    .testTag("game_profile_btn_${profile.packageName}"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(settingsLabel)
            }
            Button(
                onClick = onLaunch,
                modifier = Modifier
                    .weight(1f)
                    .testTag("launch_game_btn_${profile.packageName}"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(launchLabel)
            }
        }
    }
}

@Composable
private fun AddInstalledGameDialog(
    apps: List<InstalledAppItem>,
    existingPackages: Set<String>,
    loadIcon: (String) -> androidx.compose.ui.graphics.ImageBitmap?,
    onAdd: (InstalledAppItem) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, existingPackages, query) {
        apps.filter { app ->
            !existingPackages.contains(app.packageName) &&
                (query.isBlank() ||
                    app.displayName.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Game or App") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search installed apps...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    Text(
                        text = "No matching launchable apps found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered.take(80), key = { it.packageName }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onAdd(item) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GameIconBadge(
                                    iconBitmap = remember(item.packageName) { loadIcon(item.packageName) },
                                    displayName = item.displayName,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.categoryLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add ${item.displayName}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(LocalHvnixoStrings.current.commonClose)
            }
        }
    )
}
