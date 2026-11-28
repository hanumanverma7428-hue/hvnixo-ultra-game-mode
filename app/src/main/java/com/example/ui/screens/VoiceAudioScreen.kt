package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.SoundProfile
import com.example.data.db.VoiceDspParams
import com.example.data.db.VoiceEffectPreset
import com.example.i18n.LocalHvnixoStrings
import com.example.ui.components.HvnixoCard
import com.example.ui.components.HvnixoSectionHeader
import com.example.ui.components.HvnixoToggleRow
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldSoft
import com.example.ui.viewmodel.HvnixoViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceAudioScreen(viewModel: HvnixoViewModel) {
    val strings = LocalHvnixoStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val perms by viewModel.permissions.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceStudioState.collectAsStateWithLifecycle()
    val audioFxState by viewModel.audioFxState.collectAsStateWithLifecycle()
    val gameProfiles by viewModel.gameProfiles.collectAsStateWithLifecycle()
    val customPresets by viewModel.customVoicePresets.collectAsStateWithLifecycle()
    val selectedTargetPkg by viewModel.selectedVoiceTargetPkg.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val targetGame = remember(selectedTargetPkg, gameProfiles) {
        selectedTargetPkg?.let { pkg -> gameProfiles.firstOrNull { it.packageName == pkg } }
    }

    val activeParams = remember(settings, targetGame) {
        if (targetGame != null) {
            VoiceDspParams(
                preset = targetGame.voicePreset,
                intensity = targetGame.voiceIntensity,
                pitchSemitones = targetGame.voicePitchSemitones,
                echoMix = targetGame.voiceEchoMix,
                reverbMix = targetGame.voiceReverbMix,
                modulation = targetGame.voiceModulation,
                wetDryMix = targetGame.voiceWetDryMix
            )
        } else {
            settings.toVoiceDspParams()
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
                Column {
                    Text(
                        text = strings.navVoiceAudio,
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            label = { Text(strings.voiceStudioTitle) },
                            leadingIcon = { Icon(Icons.Rounded.Mic, contentDescription = null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_voice_changer")
                        )
                        FilterChip(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            label = { Text("Sound & EQ") },
                            leadingIcon = { Icon(Icons.Rounded.Equalizer, contentDescription = null) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tab_sound_eq")
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                // Pre-Game / Per-Game Voice Profile Selector
                item {
                    HvnixoCard {
                        HvnixoSectionHeader(
                            title = "Pre-Game & Per-Game Voice Profile",
                            subtitle = if (targetGame == null) {
                                "Editing Global default (applies unless a game has its own voice preset)"
                            } else {
                                "Editing saved voice profile for ${targetGame.displayName}"
                            },
                            icon = Icons.Rounded.SportsEsports
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedTargetPkg == null,
                                onClick = { viewModel.selectVoiceTargetGame(null) },
                                label = { Text("Global Default") },
                                modifier = Modifier.testTag("voice_target_global")
                            )
                            gameProfiles.forEach { game ->
                                FilterChip(
                                    selected = selectedTargetPkg == game.packageName,
                                    onClick = { viewModel.selectVoiceTargetGame(game.packageName) },
                                    label = { Text(game.displayName) }
                                )
                            }
                        }
                    }
                }

                // Real-time Recording & 5-Second Auto-Preview Deck
                item {
                    HvnixoCard(highlighted = voiceState.isRecording || voiceState.isPlaying || voiceState.isLiveMonitoring) {
                        HvnixoSectionHeader(
                            title = "Voice Test & Real-Time Preview",
                            subtitle = "Record a 5-second test sample or loop playback to tune live DSP",
                            icon = Icons.Rounded.GraphicEq
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        if (!perms.recordAudioGranted) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.micPermissionRequired,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.testTag("grant_mic_button")
                                    ) {
                                        Text(strings.grantPermission)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        // Live Mic / Progress Bar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        voiceState.isQuick5SecRecording -> "Recording 5s Test Sample..."
                                        voiceState.isRecording -> "Recording Microphone..."
                                        voiceState.isLiveMonitoring -> "Live Mic DSP Monitor Active"
                                        voiceState.isPlaying && voiceState.isPlayingOriginal -> "Playing Original Dry Voice"
                                        voiceState.isPlaying -> "Previewing: ${activeParams.preset.displayName}"
                                        voiceState.hasRecordedSample -> "Sample Ready • Tap Preview or Compare"
                                        else -> "Record 5s sample to test Robot, Deep, Cartoon & more"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = if (voiceState.isQuick5SecRecording) {
                                        String.format(Locale.US, "%.1f / 5.0s", voiceState.recordedDurationSec)
                                    } else {
                                        String.format(Locale.US, "%.1fs", voiceState.recordedDurationSec)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = {
                                    if (voiceState.isQuick5SecRecording) voiceState.quickRecordProgress
                                    else voiceState.micLevel
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Recording buttons: 5s Test + Manual Start/Stop Rec
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (!perms.recordAudioGranted) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else if (voiceState.isRecording) {
                                        viewModel.stopVoiceRecording()
                                    } else {
                                        viewModel.startQuick5SecVoiceTest(activeParams)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (voiceState.isQuick5SecRecording) CrimsonAlert else MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .testTag("voice_5sec_test_button")
                            ) {
                                Icon(
                                    imageVector = if (voiceState.isQuick5SecRecording) Icons.Rounded.Stop else Icons.Rounded.Timer,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (voiceState.isQuick5SecRecording) "Stop 5s" else strings.record5SecTest)
                            }

                            OutlinedButton(
                                onClick = {
                                    if (!perms.recordAudioGranted) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else if (voiceState.isRecording) {
                                        viewModel.stopVoiceRecording()
                                    } else {
                                        viewModel.startVoiceRecording()
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .testTag("voice_record_button")
                            ) {
                                Icon(
                                    imageVector = if (voiceState.isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (voiceState.isRecording) "Stop" else "Rec")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Playback / Compare / Loop controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (voiceState.isPlaying && !voiceState.isPlayingOriginal) {
                                        viewModel.stopVoicePlayback()
                                    } else {
                                        viewModel.playVoiceWithParams(activeParams, compareOriginal = false)
                                    }
                                },
                                enabled = voiceState.hasRecordedSample && !voiceState.isRecording,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_play_processed_button")
                            ) {
                                Icon(
                                    imageVector = if (voiceState.isPlaying && !voiceState.isPlayingOriginal) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (voiceState.isPlaying && !voiceState.isPlayingOriginal) "Stop" else strings.playProcessed)
                            }

                            OutlinedButton(
                                onClick = {
                                    if (voiceState.isPlaying) {
                                        viewModel.toggleOriginalComparison(!voiceState.isPlayingOriginal)
                                    } else {
                                        viewModel.playVoiceWithParams(activeParams, compareOriginal = true)
                                    }
                                },
                                enabled = voiceState.hasRecordedSample && !voiceState.isRecording,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("voice_play_original_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (voiceState.isPlayingOriginal) "Modified" else strings.playOriginal)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = voiceState.isLooping,
                                onClick = { viewModel.setVoiceLooping(!voiceState.isLooping) },
                                label = { Text("Loop Live Tuning") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                            FilterChip(
                                selected = voiceState.isLiveMonitoring,
                                onClick = {
                                    if (!perms.recordAudioGranted) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.toggleLiveMicMonitor(activeParams)
                                    }
                                },
                                label = {
                                    Text(if (voiceState.isLiveMonitoring) "Stop Live Mic" else strings.liveMicPreview)
                                },
                                modifier = Modifier.testTag("toggle_live_mic_monitor")
                            )
                        }

                        if (voiceState.isLiveMonitoring) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldSoft
                            ) {
                                Text(
                                    text = "Live Mic Monitor active: use wired or Bluetooth headphones to prevent speaker feedback.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldActive,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // 8 Voice Preset Cards Grid
                item {
                    VoicePresetGridCard(
                        activeParams = activeParams,
                        isPlaying = voiceState.isPlaying,
                        isPlayingOriginal = voiceState.isPlayingOriginal,
                        onSelectPreset = { preset ->
                            viewModel.selectVoicePreset(preset, selectedTargetPkg)
                        },
                        onPreviewPreset = { preset ->
                            viewModel.selectVoicePreset(preset, selectedTargetPkg)
                            if (voiceState.hasRecordedSample) {
                                viewModel.playVoiceWithParams(
                                    com.example.data.db.defaultVoiceDspParams(preset),
                                    compareOriginal = false
                                )
                            } else if (!perms.recordAudioGranted) {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                viewModel.startQuick5SecVoiceTest(
                                    com.example.data.db.defaultVoiceDspParams(preset)
                                )
                            }
                        },
                        onStopPreview = { viewModel.stopVoicePlayback() },
                        onIntensityChanged = { newIntensity ->
                            viewModel.updateVoiceDspParams(selectedTargetPkg) {
                                it.copy(intensity = newIntensity)
                            }
                        }
                    )
                }

                // 6-Slider Real-Time Voice Customization Card
                item {
                    VoiceCustomizationCard(
                        params = activeParams,
                        reverbHwSupported = voiceState.reverbHardwareSupported,
                        resetToDefaultLabel = strings.resetToDefault,
                        saveCustomLabel = strings.saveCustomPreset,
                        onUpdateParams = { transform ->
                            viewModel.updateVoiceDspParams(selectedTargetPkg, transform)
                        },
                        onResetPresetDefault = {
                            viewModel.resetVoiceToPresetDefault(activeParams.preset, selectedTargetPkg)
                        },
                        onResetAllVoice = {
                            viewModel.resetAllVoiceSettings(selectedTargetPkg)
                        },
                        onSaveCustomPreset = { name ->
                            viewModel.saveCustomVoicePreset(name, activeParams)
                        }
                    )
                }

                // Saved Custom Voice Presets (Room)
                item {
                    CustomVoicePresetsCard(
                        presets = customPresets,
                        onApplyPreset = { custom ->
                            viewModel.applyCustomVoicePreset(custom, selectedTargetPkg)
                        },
                        onRenamePreset = { custom, newName ->
                            viewModel.renameCustomVoicePreset(custom, newName)
                        },
                        onDeletePreset = { id ->
                            viewModel.deleteCustomVoicePreset(id)
                        }
                    )
                }

                // Honest Compatibility Limitation Card
                item {
                    HvnixoCard(highlighted = true) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.voiceLimitationTitle,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = strings.voiceLimitationBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                // Voice Quality & Sound Effects (Section 6)
                item {
                    HvnixoCard {
                        HvnixoSectionHeader(
                            title = strings.audioQualityTitle,
                            subtitle = "Android Equalizer, BassBoost & Virtualizer DSP controls",
                            icon = Icons.Rounded.Equalizer
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Gaming Audio Presets",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SoundProfile.entries.forEach { profile ->
                                FilterChip(
                                    selected = settings.soundProfile == profile,
                                    onClick = { viewModel.selectSoundProfile(profile) },
                                    label = {
                                        Text(
                                            when (profile) {
                                                SoundProfile.BALANCED -> "Balanced"
                                                SoundProfile.FPS_FOOTSTEPS -> "FPS Footsteps"
                                                SoundProfile.BASS_BOOST -> "Bass Boost"
                                                SoundProfile.ESPORTS_VOICE -> "Voice Clarity"
                                            }
                                        )
                                    },
                                    modifier = Modifier.testTag("sound_profile_${profile.name}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "${strings.bassLabel}: ${(settings.audioBassLevel * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = settings.audioBassLevel,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(audioBassLevel = v) } }
                        )

                        Text(
                            text = "${strings.trebleLabel}: ${(settings.audioTrebleLevel * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = settings.audioTrebleLevel,
                            onValueChange = { v -> viewModel.updateSettings { it.copy(audioTrebleLevel = v) } }
                        )

                        HvnixoToggleRow(
                            title = strings.headphoneMode,
                            subtitle = "Activates Android Virtualizer spatial stage on wired/BT headsets",
                            checked = settings.headphoneSpatialMode,
                            onCheckedChange = { c ->
                                viewModel.updateSettings { it.copy(headphoneSpatialMode = c) }
                            },
                            icon = Icons.Rounded.Headphones,
                            testTag = "toggle_headphone_spatial"
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.previewAudioEffects() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("play_audio_preview_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (audioFxState.isPreviewPlaying) "Playing Cue..." else strings.playTestSound)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Device DSP Support • EQ: ${if (audioFxState.equalizerSupported) "Yes" else "Limited"} • BassBoost: ${if (audioFxState.bassBoostSupported) "Yes" else "Limited"} • Spatial: ${if (audioFxState.virtualizerSupported) "Yes" else "Limited"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
