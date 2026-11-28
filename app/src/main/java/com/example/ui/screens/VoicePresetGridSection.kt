package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face3
import androidx.compose.material.icons.rounded.Face6
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CustomVoicePresetEntity
import com.example.data.db.EIGHT_VOICE_PRESETS
import com.example.data.db.VoiceDspParams
import com.example.data.db.VoiceEffectPreset
import com.example.data.db.defaultVoiceDspParams
import com.example.ui.components.HvnixoCard
import com.example.ui.components.HvnixoSectionHeader
import kotlin.math.roundToInt

fun voicePresetIcon(preset: VoiceEffectPreset): ImageVector = when (preset) {
    VoiceEffectPreset.CHILD -> Icons.Rounded.ChildCare
    VoiceEffectPreset.FEMALE -> Icons.Rounded.Face3
    VoiceEffectPreset.MALE -> Icons.Rounded.Face6
    VoiceEffectPreset.ROBOT -> Icons.Rounded.SmartToy
    VoiceEffectPreset.CARTOON -> Icons.Rounded.AutoAwesome
    VoiceEffectPreset.DEEP -> Icons.Rounded.GraphicEq
    VoiceEffectPreset.ALIEN -> Icons.Rounded.RocketLaunch
    VoiceEffectPreset.HELIUM -> Icons.Rounded.BubbleChart
    else -> Icons.Rounded.Tune
}

@Composable
fun VoicePresetGridCard(
    activeParams: VoiceDspParams,
    isPlaying: Boolean,
    isPlayingOriginal: Boolean,
    onSelectPreset: (VoiceEffectPreset) -> Unit,
    onPreviewPreset: (VoiceEffectPreset) -> Unit,
    onStopPreview: () -> Unit,
    onIntensityChanged: (Float) -> Unit
) {
    HvnixoCard {
        HvnixoSectionHeader(
            title = "8 Studio Voice Presets",
            subtitle = "Tap a card to select, or tap Preview for instant audio DSP test",
            icon = Icons.Rounded.Tune,
            trailing = {
                if (activeParams.preset == VoiceEffectPreset.ORIGINAL) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Bypass",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        )
        Spacer(modifier = Modifier.height(10.dp))

        val rows = EIGHT_VOICE_PRESETS.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { preset ->
                        val selected = activeParams.preset == preset
                        val isThisPlaying = selected && isPlaying && !isPlayingOriginal
                        val scale by animateFloatAsState(
                            targetValue = if (selected) 1.015f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "presetCardScale"
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                            label = "presetBorder"
                        )
                        val bgColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            label = "presetBg"
                        )

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .scale(scale)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectPreset(preset) }
                                .testTag("voice_preset_${preset.name}"),
                            shape = RoundedCornerShape(18.dp),
                            color = bgColor,
                            border = BorderStroke(if (selected) 1.8.dp else 1.dp, borderColor),
                            tonalElevation = if (selected) 2.dp else 0.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.primaryContainer
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = voicePresetIcon(preset),
                                            contentDescription = preset.displayName,
                                            tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Column {
                                    Text(
                                        text = preset.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = preset.shortSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                val displayedIntensity = if (selected) {
                                    activeParams.intensity
                                } else {
                                    defaultVoiceDspParams(preset).intensity
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Intensity",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${(displayedIntensity * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (selected) {
                                        Slider(
                                            value = activeParams.intensity,
                                            onValueChange = onIntensityChanged,
                                            valueRange = 0f..1f,
                                            modifier = Modifier.height(26.dp)
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            progress = { displayedIntensity },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                }

                                FilledTonalButton(
                                    onClick = {
                                        if (isThisPlaying) onStopPreview() else onPreviewPreset(preset)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                        horizontal = 10.dp,
                                        vertical = 6.dp
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                        .testTag("preview_preset_${preset.name}")
                                ) {
                                    Icon(
                                        imageVector = if (isThisPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isThisPlaying) "Stop" else "Preview",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceCustomizationCard(
    params: VoiceDspParams,
    reverbHwSupported: Boolean,
    resetToDefaultLabel: String,
    saveCustomLabel: String,
    onUpdateParams: ((VoiceDspParams) -> VoiceDspParams) -> Unit,
    onResetPresetDefault: () -> Unit,
    onResetAllVoice: () -> Unit,
    onSaveCustomPreset: (String) -> Unit
) {
    var showSaveDialog by remember { mutableStateOf(false) }

    HvnixoCard {
        HvnixoSectionHeader(
            title = "Voice Customization",
            subtitle = "Real-time sliders • Changes apply live during playback & mic monitor",
            icon = Icons.Rounded.Tune
        )
        Spacer(modifier = Modifier.height(8.dp))

        VoiceSliderRow(
            label = "Pitch Shift",
            valueText = "${if (params.pitchSemitones > 0f) "+" else ""}${String.format(java.util.Locale.US, "%.1f", params.pitchSemitones)} st",
            value = params.pitchSemitones,
            valueRange = -12f..12f,
            onValueChange = { v -> onUpdateParams { it.copy(pitchSemitones = v) } }
        )
        VoiceSliderRow(
            label = "Effect Intensity",
            valueText = "${(params.intensity * 100).roundToInt()}%",
            value = params.intensity,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdateParams { it.copy(intensity = v) } }
        )
        VoiceSliderRow(
            label = "Echo Delay Mix",
            valueText = "${(params.echoMix * 100).roundToInt()}%",
            value = params.echoMix,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdateParams { it.copy(echoMix = v) } }
        )
        VoiceSliderRow(
            label = if (reverbHwSupported) "Reverb Room (PCM + HW Ready)" else "Reverb Room (PCM Tank)",
            valueText = "${(params.reverbMix * 100).roundToInt()}%",
            value = params.reverbMix,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdateParams { it.copy(reverbMix = v) } }
        )
        VoiceSliderRow(
            label = "Voice Modulation",
            valueText = "${(params.modulation * 100).roundToInt()}%",
            value = params.modulation,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdateParams { it.copy(modulation = v) } }
        )
        VoiceSliderRow(
            label = "Wet / Dry Mix",
            valueText = "${(params.wetDryMix * 100).roundToInt()}%",
            value = params.wetDryMix,
            valueRange = 0f..1f,
            onValueChange = { v -> onUpdateParams { it.copy(wetDryMix = v) } }
        )

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { showSaveDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_custom_voice_preset_button")
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(saveCustomLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onResetPresetDefault,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("reset_voice_default_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(resetToDefaultLabel, maxLines = 1)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(
            onClick = onResetAllVoice,
            modifier = Modifier
                .align(Alignment.End)
                .testTag("reset_all_voice_settings_button")
        ) {
            Text("Reset All Voice Settings")
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("${params.preset.displayName} Mix") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Voice Preset") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomPreset(name)
                        showSaveDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun CustomVoicePresetsCard(
    presets: List<CustomVoicePresetEntity>,
    onApplyPreset: (CustomVoicePresetEntity) -> Unit,
    onRenamePreset: (CustomVoicePresetEntity, String) -> Unit,
    onDeletePreset: (Long) -> Unit
) {
    var renamingTarget by remember { mutableStateOf<CustomVoicePresetEntity?>(null) }

    HvnixoCard {
        HvnixoSectionHeader(
            title = "Saved Custom Presets (${presets.size})",
            subtitle = "Apply, rename, or delete your personal voice configurations",
            icon = Icons.Rounded.BookmarkAdd
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (presets.isEmpty()) {
            Text(
                text = "No custom presets saved yet. Adjust sliders above and tap Save Custom Preset.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${preset.basePreset.displayName} • Pitch ${String.format(java.util.Locale.US, "%.1f", preset.pitchSemitones)}st • Int ${(preset.intensity * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { onApplyPreset(preset) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(34.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                            ) {
                                Text("Apply", style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(onClick = { renamingTarget = preset }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Rename ${preset.name}")
                            }
                            IconButton(onClick = { onDeletePreset(preset.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${preset.name}")
                            }
                        }
                    }
                }
            }
        }
    }

    renamingTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renamingTarget = null },
            title = { Text("Rename Custom Preset") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenamePreset(target, newName)
                        renamingTarget = null
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renamingTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VoiceSliderRow(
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
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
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
