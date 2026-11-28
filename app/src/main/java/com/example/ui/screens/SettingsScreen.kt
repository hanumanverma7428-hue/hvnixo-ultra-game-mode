package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.i18n.LocalHvnixoStrings
import com.example.ui.components.HvnixoCard
import com.example.ui.components.HvnixoSectionHeader
import com.example.ui.components.HvnixoToggleRow
import com.example.ui.components.PermissionStatusRow
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CrimsonAlert
import com.example.ui.viewmodel.HvnixoViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: HvnixoViewModel,
    onBack: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onExitApp: () -> Unit
) {
    BackHandler { onBack() }

    val strings = LocalHvnixoStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    var showResetConfirm by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissions() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissions() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.commonBack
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
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Permissions Manager
                item {
                    HvnixoCard {
                        HvnixoSectionHeader(
                            title = strings.permissionsManager,
                            subtitle = "All permissions are optional; features degrade safely if denied",
                            icon = Icons.Rounded.Security
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        PermissionStatusRow(
                            title = "Display Over Other Apps (Overlay)",
                            description = "Floating edge swipe handle, Game Assistant & Mistouch Lock Shield.",
                            isGranted = perms.overlayGranted,
                            actionLabel = strings.openSettings,
                            onActionClick = { viewModel.openOverlayPermission() },
                            testTag = "perm_overlay_row"
                        )
                        PermissionStatusRow(
                            title = "Do Not Disturb Policy Access",
                            description = "Silences notifications/calls and restores your prior DND mode.",
                            isGranted = perms.dndPolicyGranted,
                            actionLabel = strings.openSettings,
                            onActionClick = { viewModel.openDndPermission() },
                            testTag = "perm_dnd_row"
                        )
                        PermissionStatusRow(
                            title = "Notification Listener Guard",
                            description = "Snoozes non-urgent alerts while Gaming Mode is active.",
                            isGranted = perms.notificationListenerGranted,
                            actionLabel = strings.openSettings,
                            onActionClick = { viewModel.openNotificationListenerPermission() },
                            testTag = "perm_listener_row"
                        )
                        PermissionStatusRow(
                            title = "Modify System Settings",
                            description = "Controls Brightness Lock, Auto-Brightness, and Rotation Lock.",
                            isGranted = perms.writeSettingsGranted,
                            actionLabel = strings.openSettings,
                            onActionClick = { viewModel.openWriteSettingsPermission() },
                            testTag = "perm_write_row"
                        )
                        PermissionStatusRow(
                            title = "Microphone (Voice Changer Studio)",
                            description = "Records local voice samples for DSP preview.",
                            isGranted = perms.recordAudioGranted,
                            actionLabel = strings.grantPermission,
                            onActionClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            testTag = "perm_mic_row"
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            PermissionStatusRow(
                                title = "Post Notifications",
                                description = "Persistent Gaming Mode quick control notification.",
                                isGranted = perms.postNotificationsGranted,
                                actionLabel = strings.grantPermission,
                                onActionClick = {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                testTag = "perm_post_notif_row"
                            )
                        }
                        PermissionStatusRow(
                            title = "Usage Access (Optional Auto-Detect)",
                            description = "Detects when a configured game launches to apply its profile automatically.",
                            isGranted = perms.usageStatsGranted,
                            actionLabel = strings.openSettings,
                            onActionClick = { viewModel.openUsageStatsPermission() },
                            testTag = "perm_usage_row"
                        )
                    }
                }

                // Background Operation Configuration
                item {
                    HvnixoCard {
                        HvnixoSectionHeader(
                            title = strings.backgroundOptimization,
                            subtitle = "Prevent Android battery saver from killing the active Gaming Session",
                            icon = Icons.Rounded.BatterySaver
                        )
                        HvnixoToggleRow(
                            title = "Auto-apply profile on game launch",
                            subtitle = "Requires Usage Access permission",
                            checked = settings.autoDetectForegroundGames,
                            onCheckedChange = { c ->
                                viewModel.updateSettings { it.copy(autoDetectForegroundGames = c) }
                            }
                        )
                        HvnixoToggleRow(
                            title = strings.keepAssistantRunningTitle,
                            subtitle = "OFF by default: closing HVNIXO stops all overlays, mic DSP & foreground services",
                            checked = settings.keepGameAssistantRunning,
                            onCheckedChange = { c -> viewModel.setKeepGameAssistantRunning(c) },
                            testTag = "settings_keep_assistant_toggle"
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { viewModel.openBatteryOptimizationSettings() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Android Battery Optimization Settings")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onExitApp,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_exit_stop_button")
                        ) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                            Text(strings.exitAndStopEverything)
                        }
                    }
                }

                // Language Selection (30 Languages in Native Script)
                item {
                    HvnixoCard(onClick = onOpenLanguagePicker) {
                        HvnixoSectionHeader(
                            title = strings.languageLabel,
                            subtitle = "${settings.language.nativeName} (${settings.language.englishName})",
                            icon = Icons.Rounded.Language
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenLanguagePicker,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_open_language_picker")
                        ) {
                            Text(
                                text = strings.selectLanguageAction,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null
                            )
                        }
                    }
                }

                // Theme Selection
                item {
                    HvnixoCard {
                        HvnixoSectionHeader(
                            title = strings.themeLabel,
                            subtitle = "Clean White Light mode is recommended",
                            icon = Icons.Rounded.Palette
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    label = { Text(mode.name) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_${mode.name}")
                                )
                            }
                        }
                    }
                }

                // Reset & About HVNIXO
                item {
                    HvnixoCard {
                        HvnixoSectionHeader(
                            title = strings.aboutHvnixo,
                            subtitle = "HVNIXO Ultra Game Mode v1.0 • Stay Focused. Play Better.",
                            icon = Icons.Rounded.Info
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Built with native Android Kotlin, Jetpack Compose, Room, DataStore, AudioTrack/AudioRecord DSP, Quick Settings TileService, and WindowManager Edge Sidebar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showResetConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_settings_button")
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                            Text(strings.resetSettings)
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(strings.resetDialogTitle) },
            text = {
                Text(strings.resetDialogBody)
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetAllSettings()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) {
                    Text(strings.commonReset)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(strings.commonCancel)
                }
            }
        )
    }
}
