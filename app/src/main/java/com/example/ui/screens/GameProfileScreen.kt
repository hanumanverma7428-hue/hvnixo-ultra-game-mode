package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.DisplayColorProfile
import com.example.data.db.EIGHT_VOICE_PRESETS
import com.example.data.db.GameProfileEntity
import com.example.data.db.PerformanceProfile
import com.example.data.db.SoundProfile
import com.example.data.db.VoiceEffectPreset
import com.example.data.db.defaultVoiceDspParams
import com.example.i18n.LocalHvnixoStrings
import com.example.ui.components.GameIconBadge
import com.example.ui.components.HvnixoCard
import com.example.ui.components.HvnixoToggleRow
import com.example.ui.viewmodel.HvnixoViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GameProfileScreen(
    packageName: String,
    viewModel: HvnixoViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val strings = LocalHvnixoStrings.current
    val profileFlow = remember(packageName) { viewModel.observeGameProfile(packageName) }
    val profile by profileFlow.collectAsStateWithLifecycle(initialValue = null)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(profile?.displayName ?: strings.profileSettings) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("game_profile_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.commonBack
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val current = profile
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Game profile not found.")
            }
            return@Scaffold
        }

        fun update(transform: (GameProfileEntity) -> GameProfileEntity) {
            viewModel.saveGameProfile(transform(current))
        }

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
                item {
                    HvnixoCard(highlighted = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GameIconBadge(
                                iconBitmap = remember(current.packageName) {
                                    viewModel.loadAppIcon(current.packageName)
                                },
                                displayName = current.displayName
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(current.displayName, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = current.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { viewModel.launchGameWithMode(current) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("profile_launch_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.launch)
                            }
                        }
                    }
                }

                item {
                    HvnixoCard {
                        Text("Performance & Esports", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PerformanceProfile.entries.forEach { mode ->
                                FilterChip(
                                    selected = current.performanceProfile == mode,
                                    onClick = { update { it.copy(performanceProfile = mode) } },
                                    label = { Text(mode.name) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        HvnixoToggleRow(
                            title = "Esports Competitive Mode",
                            checked = current.esportsMode,
                            onCheckedChange = { c -> update { it.copy(esportsMode = c) } }
                        )
                    }
                }

                item {
                    HvnixoCard {
                        Text("Notifications & Calls", style = MaterialTheme.typography.titleMedium)
                        HvnixoToggleRow(
                            title = "Block Notifications (DND)",
                            checked = current.blockNotifications,
                            onCheckedChange = { c -> update { it.copy(blockNotifications = c) } }
                        )
                        HvnixoToggleRow(
                            title = "Suppress Floating Heads-Up",
                            checked = current.blockFloatingNotifications,
                            onCheckedChange = { c -> update { it.copy(blockFloatingNotifications = c) } }
                        )
                        HvnixoToggleRow(
                            title = "Mute Incoming Calls",
                            checked = current.silenceCalls,
                            onCheckedChange = { c -> update { it.copy(silenceCalls = c) } }
                        )
                    }
                }

                item {
                    HvnixoCard {
                        Text("Display & Mistouch Protection", style = MaterialTheme.typography.titleMedium)
                        HvnixoToggleRow(
                            title = "Lock Brightness",
                            checked = current.brightnessLockEnabled,
                            onCheckedChange = { c -> update { it.copy(brightnessLockEnabled = c) } }
                        )
                        if (current.brightnessLockEnabled) {
                            Text("Brightness: ${current.lockedBrightnessPercent}%")
                            Slider(
                                value = current.lockedBrightnessPercent.toFloat(),
                                onValueChange = { v ->
                                    update { it.copy(lockedBrightnessPercent = v.roundToInt()) }
                                },
                                valueRange = 10f..100f
                            )
                        }
                        HvnixoToggleRow(
                            title = "Prevent Screen Rotation",
                            checked = current.lockRotation,
                            onCheckedChange = { c -> update { it.copy(lockRotation = c) } }
                        )
                        HvnixoToggleRow(
                            title = "Mistouch & Edge Guard",
                            checked = current.mistouchProtection,
                            onCheckedChange = { c ->
                                update {
                                    it.copy(mistouchProtection = c, edgeTouchGuard = c)
                                }
                            }
                        )
                        HvnixoToggleRow(
                            title = "Eye Comfort Mode",
                            checked = current.eyeComfortEnabled,
                            onCheckedChange = { c -> update { it.copy(eyeComfortEnabled = c) } }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Color Profile", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DisplayColorProfile.entries.forEach { cp ->
                                FilterChip(
                                    selected = current.colorProfile == cp,
                                    onClick = { update { it.copy(colorProfile = cp) } },
                                    label = { Text(cp.name.replace("_", " "), maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item {
                    HvnixoCard {
                        Text("Audio Profile", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SoundProfile.entries.forEach { sp ->
                                FilterChip(
                                    selected = current.soundProfile == sp,
                                    onClick = { update { it.copy(soundProfile = sp) } },
                                    label = { Text(sp.name.replace("_", " "), maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        HvnixoToggleRow(
                            title = "Headphone Spatial Mode",
                            checked = current.headphoneMode,
                            onCheckedChange = { c -> update { it.copy(headphoneMode = c) } }
                        )
                    }
                }

                item {
                    HvnixoCard {
                        Text("Per-Game Voice Changer Profile", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Automatically loads when launching ${current.displayName} or opening the in-game Voice Assistant.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = current.voicePreset == VoiceEffectPreset.ORIGINAL,
                                onClick = {
                                    val d = defaultVoiceDspParams(VoiceEffectPreset.ORIGINAL)
                                    update {
                                        it.copy(
                                            voicePreset = d.preset,
                                            voiceIntensity = d.intensity,
                                            voicePitchSemitones = d.pitchSemitones,
                                            voiceEchoMix = d.echoMix,
                                            voiceReverbMix = d.reverbMix,
                                            voiceModulation = d.modulation,
                                            voiceWetDryMix = d.wetDryMix
                                        )
                                    }
                                },
                                label = { Text("Original") }
                            )
                            EIGHT_VOICE_PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = current.voicePreset == preset,
                                    onClick = {
                                        val d = defaultVoiceDspParams(preset)
                                        update {
                                            it.copy(
                                                voicePreset = d.preset,
                                                voiceIntensity = d.intensity,
                                                voicePitchSemitones = d.pitchSemitones,
                                                voiceEchoMix = d.echoMix,
                                                voiceReverbMix = d.reverbMix,
                                                voiceModulation = d.modulation,
                                                voiceWetDryMix = d.wetDryMix
                                            )
                                        }
                                    },
                                    label = { Text(preset.displayName) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Effect Intensity (${(current.voiceIntensity * 100).roundToInt()}%)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = current.voiceIntensity,
                            onValueChange = { v -> update { it.copy(voiceIntensity = v) } },
                            valueRange = 0f..1f
                        )
                        Text(
                            text = "Pitch (${current.voicePitchSemitones.roundToInt()} st)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = current.voicePitchSemitones,
                            onValueChange = { v -> update { it.copy(voicePitchSemitones = v) } },
                            valueRange = -12f..12f
                        )
                    }
                }
            }
        }
    }
}
