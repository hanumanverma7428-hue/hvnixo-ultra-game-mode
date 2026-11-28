package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.i18n.LocalHvnixoStrings
import com.example.ui.components.HvnixoCard
import com.example.ui.components.PermissionStatusRow
import com.example.ui.viewmodel.HvnixoViewModel

@Composable
fun OnboardingScreen(
    viewModel: HvnixoViewModel,
    onFinished: () -> Unit
) {
    val strings = LocalHvnixoStrings.current
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    var step by remember { mutableIntStateOf(0) }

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
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Art Header
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hvnixo_hero),
                            contentDescription = "HVNIXO Ultra Game Mode",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.25f))
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "HVNIXO",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color(0xFF0B1220),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.tagline,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF1E293B)
                            )
                        }
                    }
                }

                // Step Indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Overview", "Permissions", "Transparency").forEachIndexed { idx, label ->
                        val active = step == idx
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            onClick = { step = idx }
                        ) {
                            Text(
                                text = "${idx + 1}. $label",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                                maxLines = 1
                            )
                        }
                    }
                }

                when (step) {
                    0 -> {
                        HvnixoCard {
                            Text(
                                text = "What HVNIXO Does",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OnboardingFeatureRow(
                                icon = Icons.Rounded.Layers,
                                title = "Floating Edge-Swipe Game Assistant",
                                desc = "Swipe inward from the left or right screen edge over supported games to toggle DND, brightness, rotation lock, and mistouch shield."
                            )
                            OnboardingFeatureRow(
                                icon = Icons.Rounded.NotificationsOff,
                                title = "Notification & Call Focus Restoration",
                                desc = "Silences distractions during gameplay and automatically restores your exact prior DND, brightness, and rotation settings when you exit."
                            )
                            OnboardingFeatureRow(
                                icon = Icons.Rounded.PlayCircle,
                                title = "Per-Game Profiles & Quick Activation",
                                desc = "Save custom settings per game (Free Fire, BGMI, CODM, Minecraft, or any installed app) and toggle via app, notification, or Quick Settings tile."
                            )
                        }
                    }

                    1 -> {
                        HvnixoCard {
                            Text(
                                text = "Permissions Setup (Optional & Safe)",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "You can grant only what you need or skip optional permissions. HVNIXO never crashes if a permission is declined.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            PermissionStatusRow(
                                title = "Floating Sidebar Overlay",
                                description = "Required only for the edge-swipe handle and Game Assistant over games.",
                                isGranted = perms.overlayGranted,
                                actionLabel = strings.grantPermission,
                                onActionClick = { viewModel.openOverlayPermission() },
                                testTag = "onboard_perm_overlay"
                            )
                            PermissionStatusRow(
                                title = "Do Not Disturb Policy Access",
                                description = "Allows silencing notifications/calls and restoring your original DND state.",
                                isGranted = perms.dndPolicyGranted,
                                actionLabel = strings.grantPermission,
                                onActionClick = { viewModel.openDndPermission() },
                                testTag = "onboard_perm_dnd"
                            )
                            PermissionStatusRow(
                                title = "Modify System Settings",
                                description = "Needed for Brightness Lock, Auto-Brightness toggle, and Rotation Lock.",
                                isGranted = perms.writeSettingsGranted,
                                actionLabel = strings.grantPermission,
                                onActionClick = { viewModel.openWriteSettingsPermission() },
                                testTag = "onboard_perm_write"
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                PermissionStatusRow(
                                    title = "Session Control Notification",
                                    description = "Shows quick Start/Stop & Assistant controls in your notification shade.",
                                    isGranted = perms.postNotificationsGranted,
                                    actionLabel = strings.grantPermission,
                                    onActionClick = {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    testTag = "onboard_perm_notif"
                                )
                            }
                            PermissionStatusRow(
                                title = "Microphone (Voice Studio)",
                                description = "Used only when you record & preview voice effects in Voice Changer Studio.",
                                isGranted = perms.recordAudioGranted,
                                actionLabel = strings.grantPermission,
                                onActionClick = {
                                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                testTag = "onboard_perm_mic"
                            )
                        }
                    }

                    else -> {
                        HvnixoCard(highlighted = true) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = strings.voiceLimitationTitle,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.voiceLimitationBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HvnixoCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Gaming Mode Activation & Hardware Honesty",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Start Gaming Mode anytime from the Dashboard, the persistent notification bar, the Quick Settings tile, or the edge-swipe sidebar. All performance and temperature readings come directly from real Android sensors without fake overclocking claims.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            viewModel.completeOnboarding()
                            onFinished()
                        },
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text(strings.onboardingSkipOptional)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (step > 0) {
                            OutlinedButton(
                                onClick = { step-- },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(strings.commonBack)
                            }
                        }
                        Button(
                            onClick = {
                                if (step < 2) {
                                    step++
                                } else {
                                    viewModel.completeOnboarding()
                                    onFinished()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("onboarding_primary_button")
                        ) {
                            Text(if (step < 2) strings.onboardingNext else strings.onboardingGetStarted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    desc: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
