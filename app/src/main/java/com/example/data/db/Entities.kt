package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PerformanceProfile {
    BALANCED,
    PERFORMANCE,
    BATTERY
}

enum class DisplayColorProfile {
    STANDARD,
    VIVID,
    FPS_SHARP,
    CINEMA
}

enum class SoundProfile {
    BALANCED,
    FPS_FOOTSTEPS,
    BASS_BOOST,
    ESPORTS_VOICE
}

enum class VoiceEffectPreset(
    val displayName: String,
    val shortSubtitle: String
) {
    ORIGINAL("Original", "Natural dry mic voice"),
    CHILD("Child Voice", "Playful higher pitch & bright tone"),
    FEMALE("Female Voice", "Smooth elevated pitch & warmth"),
    MALE("Male Voice", "Rich lower pitch & chest depth"),
    ROBOT("Robot Voice", "Metallic modulation & resonance"),
    CARTOON("Cartoon Voice", "Animated lively pitch & chirp"),
    DEEP("Deep Voice", "Low cinematic baritone bass"),
    ALIEN("Alien Voice", "Sci-fi dual modulation & echo"),
    HELIUM("Helium Voice", "Ultra-high humorous shift"),
    ECHO("Echo Arena", "Spacious arena reflection"),
    CUSTOM("Custom Mix", "User-tuned studio parameters")
}

val EIGHT_VOICE_PRESETS: List<VoiceEffectPreset> = listOf(
    VoiceEffectPreset.CHILD,
    VoiceEffectPreset.FEMALE,
    VoiceEffectPreset.MALE,
    VoiceEffectPreset.ROBOT,
    VoiceEffectPreset.CARTOON,
    VoiceEffectPreset.DEEP,
    VoiceEffectPreset.ALIEN,
    VoiceEffectPreset.HELIUM
)

data class VoiceDspParams(
    val preset: VoiceEffectPreset = VoiceEffectPreset.ROBOT,
    val intensity: Float = 0.85f,
    val pitchSemitones: Float = -0.5f,
    val echoMix: Float = 0.12f,
    val reverbMix: Float = 0.22f,
    val modulation: Float = 0.85f,
    val wetDryMix: Float = 0.95f
)

fun defaultVoiceDspParams(preset: VoiceEffectPreset): VoiceDspParams {
    return when (preset) {
        VoiceEffectPreset.ORIGINAL -> VoiceDspParams(
            preset = preset,
            intensity = 0f,
            pitchSemitones = 0f,
            echoMix = 0f,
            reverbMix = 0f,
            modulation = 0f,
            wetDryMix = 0f
        )
        VoiceEffectPreset.CHILD -> VoiceDspParams(
            preset = preset,
            intensity = 0.85f,
            pitchSemitones = 5.4f,
            echoMix = 0.05f,
            reverbMix = 0.10f,
            modulation = 0.16f,
            wetDryMix = 0.95f
        )
        VoiceEffectPreset.FEMALE -> VoiceDspParams(
            preset = preset,
            intensity = 0.80f,
            pitchSemitones = 3.6f,
            echoMix = 0.06f,
            reverbMix = 0.14f,
            modulation = 0.08f,
            wetDryMix = 0.92f
        )
        VoiceEffectPreset.MALE -> VoiceDspParams(
            preset = preset,
            intensity = 0.80f,
            pitchSemitones = -3.2f,
            echoMix = 0.08f,
            reverbMix = 0.16f,
            modulation = 0.08f,
            wetDryMix = 0.92f
        )
        VoiceEffectPreset.ROBOT -> VoiceDspParams(
            preset = preset,
            intensity = 0.88f,
            pitchSemitones = -0.5f,
            echoMix = 0.12f,
            reverbMix = 0.22f,
            modulation = 0.85f,
            wetDryMix = 0.95f
        )
        VoiceEffectPreset.CARTOON -> VoiceDspParams(
            preset = preset,
            intensity = 0.90f,
            pitchSemitones = 6.5f,
            echoMix = 0.08f,
            reverbMix = 0.10f,
            modulation = 0.52f,
            wetDryMix = 0.96f
        )
        VoiceEffectPreset.DEEP -> VoiceDspParams(
            preset = preset,
            intensity = 0.88f,
            pitchSemitones = -6.0f,
            echoMix = 0.12f,
            reverbMix = 0.28f,
            modulation = 0.14f,
            wetDryMix = 0.96f
        )
        VoiceEffectPreset.ALIEN -> VoiceDspParams(
            preset = preset,
            intensity = 0.92f,
            pitchSemitones = 1.6f,
            echoMix = 0.46f,
            reverbMix = 0.56f,
            modulation = 0.82f,
            wetDryMix = 0.96f
        )
        VoiceEffectPreset.HELIUM -> VoiceDspParams(
            preset = preset,
            intensity = 0.92f,
            pitchSemitones = 8.6f,
            echoMix = 0.05f,
            reverbMix = 0.08f,
            modulation = 0.22f,
            wetDryMix = 0.98f
        )
        VoiceEffectPreset.ECHO -> VoiceDspParams(
            preset = preset,
            intensity = 0.80f,
            pitchSemitones = 0f,
            echoMix = 0.62f,
            reverbMix = 0.55f,
            modulation = 0.10f,
            wetDryMix = 0.88f
        )
        VoiceEffectPreset.CUSTOM -> VoiceDspParams(
            preset = preset,
            intensity = 0.80f,
            pitchSemitones = 0f,
            echoMix = 0.20f,
            reverbMix = 0.20f,
            modulation = 0.30f,
            wetDryMix = 0.90f
        )
    }
}

enum class SidebarSide {
    LEFT,
    RIGHT
}

@Entity(tableName = "game_profiles")
data class GameProfileEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val categoryLabel: String = "Game",
    val isAutoDetected: Boolean = true,
    val isManuallyAdded: Boolean = false,
    val isPinned: Boolean = true,
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val esportsMode: Boolean = false,
    val blockNotifications: Boolean = true,
    val blockFloatingNotifications: Boolean = true,
    val hideNotificationPreviews: Boolean = true,
    val silenceCalls: Boolean = false,
    val brightnessLockEnabled: Boolean = false,
    val lockedBrightnessPercent: Int = 75,
    val disableAutoBrightness: Boolean = true,
    val lockRotation: Boolean = true,
    val lockNavigationGestures: Boolean = true,
    val mistouchProtection: Boolean = true,
    val edgeTouchGuard: Boolean = true,
    val threeFingerGuard: Boolean = true,
    val eyeComfortEnabled: Boolean = false,
    val colorProfile: DisplayColorProfile = DisplayColorProfile.STANDARD,
    val soundProfile: SoundProfile = SoundProfile.BALANCED,
    val headphoneMode: Boolean = false,
    val voicePreset: VoiceEffectPreset = VoiceEffectPreset.ORIGINAL,
    val voiceIntensity: Float = 0.80f,
    val voicePitchSemitones: Float = 0f,
    val voiceEchoMix: Float = 0.15f,
    val voiceReverbMix: Float = 0.15f,
    val voiceModulation: Float = 0.30f,
    val voiceWetDryMix: Float = 0.90f,
    val lastPlayedAt: Long = 0L,
    val totalPlayTimeMs: Long = 0L
)

@Entity(tableName = "custom_voice_presets")
data class CustomVoicePresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val basePreset: VoiceEffectPreset = VoiceEffectPreset.CUSTOM,
    val intensity: Float = 0.80f,
    val pitchSemitones: Float = 0f,
    val echoMix: Float = 0.20f,
    val reverbMix: Float = 0.20f,
    val modulation: Float = 0.30f,
    val wetDryMix: Float = 0.90f,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_exceptions")
data class CallExceptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contactName: String,
    val phoneNumber: String,
    val allowRepeatCallers: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "session_logs")
data class SessionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gamePackageName: String?,
    val gameName: String,
    val startedAt: Long,
    val endedAt: Long,
    val durationMs: Long,
    val peakTempC: Float,
    val startBatteryPct: Int,
    val endBatteryPct: Int,
    val esportsUsed: Boolean
)
