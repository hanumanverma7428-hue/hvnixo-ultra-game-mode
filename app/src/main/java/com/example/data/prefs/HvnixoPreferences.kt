package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.db.DisplayColorProfile
import com.example.data.db.PerformanceProfile
import com.example.data.db.SidebarSide
import com.example.data.db.SoundProfile
import com.example.data.db.VoiceDspParams
import com.example.data.db.VoiceEffectPreset
import com.example.i18n.AppLanguage
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.hvnixoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hvnixo_settings"
)

enum class SidebarNeonColor(val displayName: String, val hex: String, val secondaryHex: String) {
    BLUE("Neon Blue", "#1E88FF", "#00E5FF"),
    RED("Crimson Red", "#FF1E3C", "#FF6B6B"),
    PURPLE("Cyber Purple", "#A855F7", "#E879F9"),
    GREEN("Venom Green", "#10B981", "#34D399"),
    ORANGE("Solar Orange", "#FF7A18", "#FFB347")
}

enum class SidebarThemeStyle(val displayName: String, val bgHex: String, val surfaceHex: String) {
    BLACK_GLASS("Black Glass", "#E8080B12", "#FF121723"),
    CYBER_CARBON("Cyber Carbon", "#EE10141E", "#FF181F2F"),
    CRIMSON_STEALTH("Crimson Stealth", "#EC11080C", "#FF1E1016")
}

enum class MeterAnimationStyle(val displayName: String) {
    NEON_SWEEP("Neon Sweep"),
    SEGMENTED_REACTOR("Segmented Reactor"),
    PULSE_RING("Pulse Ring")
}

enum class BeastActivationEffect(val displayName: String) {
    RED_HEART_PULSE("Red Heart Beat"),
    CRIMSON_SHOCKWAVE("Crimson Shockwave"),
    STEALTH_EMBER("Stealth Ember")
}

enum class SidebarIconLayout(val displayName: String) {
    GRID_4X4("4×4 Tactical Grid"),
    COMPACT_3_COL("3-Col Compact"),
    LIST_ROWS("Action List")
}

enum class CustomShortcutAction(val displayName: String) {
    TOGGLE_AIM_CROSSHAIR("Aim Crosshair"),
    TOGGLE_FPS_COUNTER("FPS Counter"),
    TOGGLE_TELEMETRY_HUD("Telemetry HUD"),
    OPEN_APP_MANAGEMENT("App Management"),
    RUN_SMART_BOOST("Smart Boost"),
    LAUNCH_APP("Launch Selected App")
}

object SidebarShortcutCatalog {
    const val CALLS = "calls"
    const val BLOCK_NOTIFS = "block_notifs"
    const val BRIGHTNESS_LOCK = "brightness_lock"
    const val SCREEN_LOCK = "screen_lock"
    const val SCREENSHOT = "screenshot"
    const val SCREEN_RECORD = "screen_record"
    const val VOICE_CHANGER = "voice_changer"
    const val FLOATING_APPS = "floating_apps"
    const val FLOATING_BROWSER = "floating_browser"
    const val QUICK_LAUNCHER = "quick_launcher"
    const val NETWORK_MONITOR = "network_monitor"
    const val GAMING_TIMER = "gaming_timer"
    const val DND_MODE = "dnd_mode"
    const val BATTERY_MONITOR = "battery_monitor"
    const val PERF_MONITOR = "perf_monitor"
    const val CUSTOM_SHORTCUT = "custom_shortcut"

    val ORDERED_ALL: List<Pair<String, String>> = listOf(
        CALLS to "Call Guard",
        BLOCK_NOTIFS to "Block Alerts",
        BRIGHTNESS_LOCK to "Bright Lock",
        SCREEN_LOCK to "Screen Lock",
        SCREENSHOT to "Screenshot",
        SCREEN_RECORD to "Record",
        VOICE_CHANGER to "Voice FX",
        FLOATING_APPS to "Float Apps",
        FLOATING_BROWSER to "Browser",
        QUICK_LAUNCHER to "Quick Apps",
        NETWORK_MONITOR to "Net Monitor",
        GAMING_TIMER to "Timer",
        DND_MODE to "DND Mode",
        BATTERY_MONITOR to "Battery",
        PERF_MONITOR to "Perf HUD",
        CUSTOM_SHORTCUT to "Custom"
    )

    val DEFAULT_IDS: Set<String> = ORDERED_ALL.map { it.first }.toSet()
}

data class GlobalSettingsState(
    val onboardingCompleted: Boolean = false,
    val languageSelected: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val esportsModeEnabled: Boolean = false,
    val prioritizeResponsiveness: Boolean = true,
    val blockNotifications: Boolean = true,
    val blockFloatingNotifications: Boolean = true,
    val hideNotificationPreviews: Boolean = true,
    val silenceCalls: Boolean = false,
    val allowRepeatCallers: Boolean = true,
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
    val sidebarEnabled: Boolean = true,
    val sidebarSide: SidebarSide = SidebarSide.LEFT,
    val sidebarVerticalBias: Float = 0.35f,
    val sidebarSizeScale: Float = 1.0f,
    val sidebarOpacity: Float = 0.88f,
    val sidebarSensitivity: Float = 0.65f,
    val sidebarThemeStyle: SidebarThemeStyle = SidebarThemeStyle.BLACK_GLASS,
    val sidebarNeonColor: SidebarNeonColor = SidebarNeonColor.BLUE,
    val meterAnimationStyle: MeterAnimationStyle = MeterAnimationStyle.NEON_SWEEP,
    val beastActivationEffect: BeastActivationEffect = BeastActivationEffect.RED_HEART_PULSE,
    val sidebarHeartbeatEnabled: Boolean = true,
    val sidebarAnimationIntensity: Float = 0.85f,
    val sidebarIconLayout: SidebarIconLayout = SidebarIconLayout.GRID_4X4,
    val sidebarActivationWidthScale: Float = 1.0f,
    val enabledSidebarShortcuts: Set<String> = SidebarShortcutCatalog.DEFAULT_IDS,
    val customShortcutAction: CustomShortcutAction = CustomShortcutAction.TOGGLE_AIM_CROSSHAIR,
    val customShortcutPackage: String? = null,
    val customShortcutLabel: String = "Crosshair",
    val autoRestoreProfileOnExit: Boolean = true,
    val gamingSessionTimerAlertMinutes: Int = 45,
    val notificationQuickControlEnabled: Boolean = true,
    val autoDetectForegroundGames: Boolean = true,
    val autoBoostOnGameLaunch: Boolean = true,
    val showActivationNavShortcut: Boolean = true,
    val voicePreset: VoiceEffectPreset = VoiceEffectPreset.ROBOT,
    val voiceIntensity: Float = 0.88f,
    val voicePitchSemitones: Float = -0.5f,
    val voiceEchoMix: Float = 0.12f,
    val voiceReverbMix: Float = 0.22f,
    val voiceModulation: Float = 0.85f,
    val voiceWetDryMix: Float = 0.95f,
    val voiceRobotRateHz: Float = 42f,
    val soundProfile: SoundProfile = SoundProfile.BALANCED,
    val audioBassLevel: Float = 0.35f,
    val audioTrebleLevel: Float = 0.45f,
    val headphoneSpatialMode: Boolean = false,
    val keepGameAssistantRunning: Boolean = false,
    val fpsOverlayEnabled: Boolean = false,
    val fpsOverlayX: Int = 24,
    val fpsOverlayY: Int = 72,
    val floatingAppsInitialized: Boolean = false,
    val floatingAppsPackages: Set<String> = emptySet(),
    val recentFloatingPackages: List<String> = emptyList(),
    val floatingWindowWidthDp: Int = 300,
    val floatingWindowHeightDp: Int = 390,
    val floatingWindowX: Int = 36,
    val floatingWindowY: Int = 120,
    val floatingWindowOpacity: Float = 0.94f,
    val floatingPreferSplitScreen: Boolean = false,
    val telemetryHudEnabled: Boolean = false,
    val aimCrosshairEnabled: Boolean = false,
    val aimCrosshairStyle: Int = 0,
    val aimCrosshairColorHex: String = "#00E5FF",
    val aimCrosshairSizeDp: Int = 22
) {
    fun toVoiceDspParams(): VoiceDspParams = VoiceDspParams(
        preset = voicePreset,
        intensity = voiceIntensity,
        pitchSemitones = voicePitchSemitones,
        echoMix = voiceEchoMix,
        reverbMix = voiceReverbMix,
        modulation = voiceModulation,
        wetDryMix = voiceWetDryMix
    )
}

data class SystemRestoreSnapshot(
    val hasSnapshot: Boolean = false,
    val originalInterruptionFilter: Int = -1,
    val originalRingerMode: Int = -1,
    val originalBrightness: Int = -1,
    val originalBrightnessMode: Int = -1,
    val originalAutoRotate: Int = -1
)

class HvnixoPreferences(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LANGUAGE_SELECTED = booleanPreferencesKey("language_selected")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PERFORMANCE_PROFILE = stringPreferencesKey("performance_profile")
        val ESPORTS_MODE = booleanPreferencesKey("esports_mode")
        val PRIORITIZE_RESPONSIVENESS = booleanPreferencesKey("prioritize_responsiveness")
        val BLOCK_NOTIFICATIONS = booleanPreferencesKey("block_notifications")
        val BLOCK_FLOATING_NOTIFICATIONS = booleanPreferencesKey("block_floating_notifications")
        val HIDE_NOTIFICATION_PREVIEWS = booleanPreferencesKey("hide_notification_previews")
        val SILENCE_CALLS = booleanPreferencesKey("silence_calls")
        val ALLOW_REPEAT_CALLERS = booleanPreferencesKey("allow_repeat_callers")
        val BRIGHTNESS_LOCK = booleanPreferencesKey("brightness_lock")
        val BRIGHTNESS_PERCENT = intPreferencesKey("brightness_percent")
        val DISABLE_AUTO_BRIGHTNESS = booleanPreferencesKey("disable_auto_brightness")
        val LOCK_ROTATION = booleanPreferencesKey("lock_rotation")
        val LOCK_NAV_GESTURES = booleanPreferencesKey("lock_nav_gestures")
        val MISTOUCH_PROTECTION = booleanPreferencesKey("mistouch_protection")
        val EDGE_TOUCH_GUARD = booleanPreferencesKey("edge_touch_guard")
        val THREE_FINGER_GUARD = booleanPreferencesKey("three_finger_guard")
        val EYE_COMFORT = booleanPreferencesKey("eye_comfort")
        val COLOR_PROFILE = stringPreferencesKey("color_profile")
        val SIDEBAR_ENABLED = booleanPreferencesKey("sidebar_enabled")
        val SIDEBAR_SIDE = stringPreferencesKey("sidebar_side")
        val SIDEBAR_VERTICAL_BIAS = floatPreferencesKey("sidebar_vertical_bias")
        val SIDEBAR_SIZE_SCALE = floatPreferencesKey("sidebar_size_scale")
        val SIDEBAR_OPACITY = floatPreferencesKey("sidebar_opacity")
        val SIDEBAR_SENSITIVITY = floatPreferencesKey("sidebar_sensitivity")
        val SIDEBAR_THEME_STYLE = stringPreferencesKey("sidebar_theme_style")
        val SIDEBAR_NEON_COLOR = stringPreferencesKey("sidebar_neon_color")
        val METER_ANIM_STYLE = stringPreferencesKey("meter_anim_style")
        val BEAST_ACTIVATION_EFFECT = stringPreferencesKey("beast_activation_effect")
        val SIDEBAR_HEARTBEAT_ENABLED = booleanPreferencesKey("sidebar_heartbeat_enabled")
        val SIDEBAR_ANIM_INTENSITY = floatPreferencesKey("sidebar_anim_intensity")
        val SIDEBAR_ICON_LAYOUT = stringPreferencesKey("sidebar_icon_layout")
        val SIDEBAR_ACTIVATION_WIDTH_SCALE = floatPreferencesKey("sidebar_activation_width_scale")
        val ENABLED_SIDEBAR_SHORTCUTS = stringSetPreferencesKey("enabled_sidebar_shortcuts")
        val CUSTOM_SHORTCUT_ACTION = stringPreferencesKey("custom_shortcut_action")
        val CUSTOM_SHORTCUT_PACKAGE = stringPreferencesKey("custom_shortcut_package")
        val CUSTOM_SHORTCUT_LABEL = stringPreferencesKey("custom_shortcut_label")
        val AUTO_RESTORE_PROFILE_ON_EXIT = booleanPreferencesKey("auto_restore_profile_on_exit")
        val GAMING_TIMER_ALERT_MINUTES = intPreferencesKey("gaming_timer_alert_minutes")
        val NOTIFICATION_QUICK_CONTROL = booleanPreferencesKey("notification_quick_control")
        val AUTO_DETECT_GAMES = booleanPreferencesKey("auto_detect_games")
        val AUTO_BOOST_ON_LAUNCH = booleanPreferencesKey("auto_boost_on_launch")
        val SHOW_ACTIVATION_NAV_SHORTCUT = booleanPreferencesKey("show_activation_nav_shortcut")
        val VOICE_PRESET = stringPreferencesKey("voice_preset")
        val VOICE_INTENSITY = floatPreferencesKey("voice_intensity")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_ECHO = floatPreferencesKey("voice_echo")
        val VOICE_REVERB = floatPreferencesKey("voice_reverb")
        val VOICE_MODULATION = floatPreferencesKey("voice_modulation")
        val VOICE_WET_DRY = floatPreferencesKey("voice_wet_dry")
        val VOICE_ROBOT_HZ = floatPreferencesKey("voice_robot_hz")
        val SOUND_PROFILE = stringPreferencesKey("sound_profile")
        val AUDIO_BASS = floatPreferencesKey("audio_bass")
        val AUDIO_TREBLE = floatPreferencesKey("audio_treble")
        val HEADPHONE_SPATIAL = booleanPreferencesKey("headphone_spatial")
        val KEEP_GAME_ASSISTANT_RUNNING = booleanPreferencesKey("keep_game_assistant_running")
        val FPS_OVERLAY_ENABLED = booleanPreferencesKey("fps_overlay_enabled")
        val FPS_OVERLAY_X = intPreferencesKey("fps_overlay_x")
        val FPS_OVERLAY_Y = intPreferencesKey("fps_overlay_y")
        val FLOATING_APPS_INITIALIZED = booleanPreferencesKey("floating_apps_initialized")
        val FLOATING_APPS_PACKAGES = stringSetPreferencesKey("floating_apps_packages")
        val RECENT_FLOATING_PACKAGES = stringPreferencesKey("recent_floating_packages")
        val FLOATING_WINDOW_WIDTH_DP = intPreferencesKey("floating_window_width_dp")
        val FLOATING_WINDOW_HEIGHT_DP = intPreferencesKey("floating_window_height_dp")
        val FLOATING_WINDOW_X = intPreferencesKey("floating_window_x")
        val FLOATING_WINDOW_Y = intPreferencesKey("floating_window_y")
        val FLOATING_WINDOW_OPACITY = floatPreferencesKey("floating_window_opacity")
        val FLOATING_PREFER_SPLIT_SCREEN = booleanPreferencesKey("floating_prefer_split_screen")
        val TELEMETRY_HUD_ENABLED = booleanPreferencesKey("telemetry_hud_enabled")
        val AIM_CROSSHAIR_ENABLED = booleanPreferencesKey("aim_crosshair_enabled")
        val AIM_CROSSHAIR_STYLE = intPreferencesKey("aim_crosshair_style")
        val AIM_CROSSHAIR_COLOR = stringPreferencesKey("aim_crosshair_color")
        val AIM_CROSSHAIR_SIZE_DP = intPreferencesKey("aim_crosshair_size_dp")

        // Snapshot keys
        val SNAP_ACTIVE = booleanPreferencesKey("snap_active")
        val SNAP_DND_FILTER = intPreferencesKey("snap_dnd_filter")
        val SNAP_RINGER_MODE = intPreferencesKey("snap_ringer_mode")
        val SNAP_BRIGHTNESS = intPreferencesKey("snap_brightness")
        val SNAP_BRIGHTNESS_MODE = intPreferencesKey("snap_brightness_mode")
        val SNAP_AUTO_ROTATE = intPreferencesKey("snap_auto_rotate")
    }

    val settingsFlow: Flow<GlobalSettingsState> = context.hvnixoDataStore.data.map { prefs ->
        val onboardingDone = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        GlobalSettingsState(
            onboardingCompleted = onboardingDone,
            languageSelected = prefs[Keys.LANGUAGE_SELECTED] ?: onboardingDone,
            language = prefs[Keys.LANGUAGE]?.let { code ->
                AppLanguage.fromCode(code)
            } ?: AppLanguage.ENGLISH,
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                runCatching { AppThemeMode.valueOf(name) }.getOrNull()
            } ?: AppThemeMode.LIGHT,
            performanceProfile = prefs[Keys.PERFORMANCE_PROFILE]?.let {
                runCatching { PerformanceProfile.valueOf(it) }.getOrNull()
            } ?: PerformanceProfile.BALANCED,
            esportsModeEnabled = prefs[Keys.ESPORTS_MODE] ?: false,
            prioritizeResponsiveness = prefs[Keys.PRIORITIZE_RESPONSIVENESS] ?: true,
            blockNotifications = prefs[Keys.BLOCK_NOTIFICATIONS] ?: true,
            blockFloatingNotifications = prefs[Keys.BLOCK_FLOATING_NOTIFICATIONS] ?: true,
            hideNotificationPreviews = prefs[Keys.HIDE_NOTIFICATION_PREVIEWS] ?: true,
            silenceCalls = prefs[Keys.SILENCE_CALLS] ?: false,
            allowRepeatCallers = prefs[Keys.ALLOW_REPEAT_CALLERS] ?: true,
            brightnessLockEnabled = prefs[Keys.BRIGHTNESS_LOCK] ?: false,
            lockedBrightnessPercent = prefs[Keys.BRIGHTNESS_PERCENT] ?: 75,
            disableAutoBrightness = prefs[Keys.DISABLE_AUTO_BRIGHTNESS] ?: true,
            lockRotation = prefs[Keys.LOCK_ROTATION] ?: true,
            lockNavigationGestures = prefs[Keys.LOCK_NAV_GESTURES] ?: true,
            mistouchProtection = prefs[Keys.MISTOUCH_PROTECTION] ?: true,
            edgeTouchGuard = prefs[Keys.EDGE_TOUCH_GUARD] ?: true,
            threeFingerGuard = prefs[Keys.THREE_FINGER_GUARD] ?: true,
            eyeComfortEnabled = prefs[Keys.EYE_COMFORT] ?: false,
            colorProfile = prefs[Keys.COLOR_PROFILE]?.let {
                runCatching { DisplayColorProfile.valueOf(it) }.getOrNull()
            } ?: DisplayColorProfile.STANDARD,
            sidebarEnabled = prefs[Keys.SIDEBAR_ENABLED] ?: true,
            sidebarSide = prefs[Keys.SIDEBAR_SIDE]?.let {
                runCatching { SidebarSide.valueOf(it) }.getOrNull()
            } ?: SidebarSide.LEFT,
            sidebarVerticalBias = prefs[Keys.SIDEBAR_VERTICAL_BIAS] ?: 0.35f,
            sidebarSizeScale = prefs[Keys.SIDEBAR_SIZE_SCALE] ?: 1.0f,
            sidebarOpacity = prefs[Keys.SIDEBAR_OPACITY] ?: 0.88f,
            sidebarSensitivity = prefs[Keys.SIDEBAR_SENSITIVITY] ?: 0.65f,
            sidebarThemeStyle = prefs[Keys.SIDEBAR_THEME_STYLE]?.let {
                runCatching { SidebarThemeStyle.valueOf(it) }.getOrNull()
            } ?: SidebarThemeStyle.BLACK_GLASS,
            sidebarNeonColor = prefs[Keys.SIDEBAR_NEON_COLOR]?.let {
                runCatching { SidebarNeonColor.valueOf(it) }.getOrNull()
            } ?: SidebarNeonColor.BLUE,
            meterAnimationStyle = prefs[Keys.METER_ANIM_STYLE]?.let {
                runCatching { MeterAnimationStyle.valueOf(it) }.getOrNull()
            } ?: MeterAnimationStyle.NEON_SWEEP,
            beastActivationEffect = prefs[Keys.BEAST_ACTIVATION_EFFECT]?.let {
                runCatching { BeastActivationEffect.valueOf(it) }.getOrNull()
            } ?: BeastActivationEffect.RED_HEART_PULSE,
            sidebarHeartbeatEnabled = prefs[Keys.SIDEBAR_HEARTBEAT_ENABLED] ?: true,
            sidebarAnimationIntensity = prefs[Keys.SIDEBAR_ANIM_INTENSITY] ?: 0.85f,
            sidebarIconLayout = prefs[Keys.SIDEBAR_ICON_LAYOUT]?.let {
                runCatching { SidebarIconLayout.valueOf(it) }.getOrNull()
            } ?: SidebarIconLayout.GRID_4X4,
            sidebarActivationWidthScale = prefs[Keys.SIDEBAR_ACTIVATION_WIDTH_SCALE] ?: 1.0f,
            enabledSidebarShortcuts = prefs[Keys.ENABLED_SIDEBAR_SHORTCUTS]
                ?: SidebarShortcutCatalog.DEFAULT_IDS,
            customShortcutAction = prefs[Keys.CUSTOM_SHORTCUT_ACTION]?.let {
                runCatching { CustomShortcutAction.valueOf(it) }.getOrNull()
            } ?: CustomShortcutAction.TOGGLE_AIM_CROSSHAIR,
            customShortcutPackage = prefs[Keys.CUSTOM_SHORTCUT_PACKAGE]?.takeIf { it.isNotBlank() },
            customShortcutLabel = prefs[Keys.CUSTOM_SHORTCUT_LABEL]?.takeIf { it.isNotBlank() } ?: "Crosshair",
            autoRestoreProfileOnExit = prefs[Keys.AUTO_RESTORE_PROFILE_ON_EXIT] ?: true,
            gamingSessionTimerAlertMinutes = (prefs[Keys.GAMING_TIMER_ALERT_MINUTES] ?: 45).coerceIn(10, 180),
            notificationQuickControlEnabled = prefs[Keys.NOTIFICATION_QUICK_CONTROL] ?: true,
            autoDetectForegroundGames = prefs[Keys.AUTO_DETECT_GAMES] ?: true,
            autoBoostOnGameLaunch = prefs[Keys.AUTO_BOOST_ON_LAUNCH] ?: true,
            showActivationNavShortcut = prefs[Keys.SHOW_ACTIVATION_NAV_SHORTCUT] ?: true,
            voicePreset = prefs[Keys.VOICE_PRESET]?.let {
                runCatching { VoiceEffectPreset.valueOf(it) }.getOrNull()
            } ?: VoiceEffectPreset.ROBOT,
            voiceIntensity = prefs[Keys.VOICE_INTENSITY] ?: 0.88f,
            voicePitchSemitones = prefs[Keys.VOICE_PITCH] ?: -0.5f,
            voiceEchoMix = prefs[Keys.VOICE_ECHO] ?: 0.12f,
            voiceReverbMix = prefs[Keys.VOICE_REVERB] ?: 0.22f,
            voiceModulation = prefs[Keys.VOICE_MODULATION] ?: 0.85f,
            voiceWetDryMix = prefs[Keys.VOICE_WET_DRY] ?: 0.95f,
            voiceRobotRateHz = prefs[Keys.VOICE_ROBOT_HZ] ?: 42f,
            soundProfile = prefs[Keys.SOUND_PROFILE]?.let {
                runCatching { SoundProfile.valueOf(it) }.getOrNull()
            } ?: SoundProfile.BALANCED,
            audioBassLevel = prefs[Keys.AUDIO_BASS] ?: 0.35f,
            audioTrebleLevel = prefs[Keys.AUDIO_TREBLE] ?: 0.45f,
            headphoneSpatialMode = prefs[Keys.HEADPHONE_SPATIAL] ?: false,
            keepGameAssistantRunning = prefs[Keys.KEEP_GAME_ASSISTANT_RUNNING] ?: false,
            fpsOverlayEnabled = prefs[Keys.FPS_OVERLAY_ENABLED] ?: false,
            fpsOverlayX = prefs[Keys.FPS_OVERLAY_X] ?: 24,
            fpsOverlayY = prefs[Keys.FPS_OVERLAY_Y] ?: 72,
            floatingAppsInitialized = prefs[Keys.FLOATING_APPS_INITIALIZED] ?: false,
            floatingAppsPackages = prefs[Keys.FLOATING_APPS_PACKAGES] ?: emptySet(),
            recentFloatingPackages = prefs[Keys.RECENT_FLOATING_PACKAGES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList(),
            floatingWindowWidthDp = prefs[Keys.FLOATING_WINDOW_WIDTH_DP] ?: 300,
            floatingWindowHeightDp = prefs[Keys.FLOATING_WINDOW_HEIGHT_DP] ?: 390,
            floatingWindowX = prefs[Keys.FLOATING_WINDOW_X] ?: 36,
            floatingWindowY = prefs[Keys.FLOATING_WINDOW_Y] ?: 120,
            floatingWindowOpacity = prefs[Keys.FLOATING_WINDOW_OPACITY] ?: 0.94f,
            floatingPreferSplitScreen = prefs[Keys.FLOATING_PREFER_SPLIT_SCREEN] ?: false,
            telemetryHudEnabled = prefs[Keys.TELEMETRY_HUD_ENABLED] ?: false,
            aimCrosshairEnabled = prefs[Keys.AIM_CROSSHAIR_ENABLED] ?: false,
            aimCrosshairStyle = (prefs[Keys.AIM_CROSSHAIR_STYLE] ?: 0).coerceIn(0, 2),
            aimCrosshairColorHex = prefs[Keys.AIM_CROSSHAIR_COLOR] ?: "#00E5FF",
            aimCrosshairSizeDp = (prefs[Keys.AIM_CROSSHAIR_SIZE_DP] ?: 22).coerceIn(14, 44)
        )
    }

    suspend fun getSettingsOnce(): GlobalSettingsState = settingsFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.hvnixoDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun updateSettings(transform: (GlobalSettingsState) -> GlobalSettingsState) {
        val current = getSettingsOnce()
        val updated = transform(current)
        context.hvnixoDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            prefs[Keys.LANGUAGE_SELECTED] = updated.languageSelected
            prefs[Keys.LANGUAGE] = updated.language.code
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.PERFORMANCE_PROFILE] = updated.performanceProfile.name
            prefs[Keys.ESPORTS_MODE] = updated.esportsModeEnabled
            prefs[Keys.PRIORITIZE_RESPONSIVENESS] = updated.prioritizeResponsiveness
            prefs[Keys.BLOCK_NOTIFICATIONS] = updated.blockNotifications
            prefs[Keys.BLOCK_FLOATING_NOTIFICATIONS] = updated.blockFloatingNotifications
            prefs[Keys.HIDE_NOTIFICATION_PREVIEWS] = updated.hideNotificationPreviews
            prefs[Keys.SILENCE_CALLS] = updated.silenceCalls
            prefs[Keys.ALLOW_REPEAT_CALLERS] = updated.allowRepeatCallers
            prefs[Keys.BRIGHTNESS_LOCK] = updated.brightnessLockEnabled
            prefs[Keys.BRIGHTNESS_PERCENT] = updated.lockedBrightnessPercent.coerceIn(5, 100)
            prefs[Keys.DISABLE_AUTO_BRIGHTNESS] = updated.disableAutoBrightness
            prefs[Keys.LOCK_ROTATION] = updated.lockRotation
            prefs[Keys.LOCK_NAV_GESTURES] = updated.lockNavigationGestures
            prefs[Keys.MISTOUCH_PROTECTION] = updated.mistouchProtection
            prefs[Keys.EDGE_TOUCH_GUARD] = updated.edgeTouchGuard
            prefs[Keys.THREE_FINGER_GUARD] = updated.threeFingerGuard
            prefs[Keys.EYE_COMFORT] = updated.eyeComfortEnabled
            prefs[Keys.COLOR_PROFILE] = updated.colorProfile.name
            prefs[Keys.SIDEBAR_ENABLED] = updated.sidebarEnabled
            prefs[Keys.SIDEBAR_SIDE] = updated.sidebarSide.name
            prefs[Keys.SIDEBAR_VERTICAL_BIAS] = updated.sidebarVerticalBias.coerceIn(0.12f, 0.85f)
            prefs[Keys.SIDEBAR_SIZE_SCALE] = updated.sidebarSizeScale.coerceIn(0.75f, 1.45f)
            prefs[Keys.SIDEBAR_OPACITY] = updated.sidebarOpacity.coerceIn(0.25f, 1.0f)
            prefs[Keys.SIDEBAR_SENSITIVITY] = updated.sidebarSensitivity.coerceIn(0.2f, 1.0f)
            prefs[Keys.SIDEBAR_THEME_STYLE] = updated.sidebarThemeStyle.name
            prefs[Keys.SIDEBAR_NEON_COLOR] = updated.sidebarNeonColor.name
            prefs[Keys.METER_ANIM_STYLE] = updated.meterAnimationStyle.name
            prefs[Keys.BEAST_ACTIVATION_EFFECT] = updated.beastActivationEffect.name
            prefs[Keys.SIDEBAR_HEARTBEAT_ENABLED] = updated.sidebarHeartbeatEnabled
            prefs[Keys.SIDEBAR_ANIM_INTENSITY] = updated.sidebarAnimationIntensity.coerceIn(0f, 1f)
            prefs[Keys.SIDEBAR_ICON_LAYOUT] = updated.sidebarIconLayout.name
            prefs[Keys.SIDEBAR_ACTIVATION_WIDTH_SCALE] = updated.sidebarActivationWidthScale.coerceIn(0.7f, 1.6f)
            prefs[Keys.ENABLED_SIDEBAR_SHORTCUTS] = updated.enabledSidebarShortcuts
            prefs[Keys.CUSTOM_SHORTCUT_ACTION] = updated.customShortcutAction.name
            if (updated.customShortcutPackage.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_SHORTCUT_PACKAGE)
            } else {
                prefs[Keys.CUSTOM_SHORTCUT_PACKAGE] = updated.customShortcutPackage
            }
            prefs[Keys.CUSTOM_SHORTCUT_LABEL] = updated.customShortcutLabel
            prefs[Keys.AUTO_RESTORE_PROFILE_ON_EXIT] = updated.autoRestoreProfileOnExit
            prefs[Keys.GAMING_TIMER_ALERT_MINUTES] = updated.gamingSessionTimerAlertMinutes.coerceIn(10, 180)
            prefs[Keys.NOTIFICATION_QUICK_CONTROL] = updated.notificationQuickControlEnabled
            prefs[Keys.AUTO_DETECT_GAMES] = updated.autoDetectForegroundGames
            prefs[Keys.AUTO_BOOST_ON_LAUNCH] = updated.autoBoostOnGameLaunch
            prefs[Keys.SHOW_ACTIVATION_NAV_SHORTCUT] = updated.showActivationNavShortcut
            prefs[Keys.VOICE_PRESET] = updated.voicePreset.name
            prefs[Keys.VOICE_INTENSITY] = updated.voiceIntensity.coerceIn(0f, 1f)
            prefs[Keys.VOICE_PITCH] = updated.voicePitchSemitones.coerceIn(-12f, 12f)
            prefs[Keys.VOICE_ECHO] = updated.voiceEchoMix.coerceIn(0f, 1f)
            prefs[Keys.VOICE_REVERB] = updated.voiceReverbMix.coerceIn(0f, 1f)
            prefs[Keys.VOICE_MODULATION] = updated.voiceModulation.coerceIn(0f, 1f)
            prefs[Keys.VOICE_WET_DRY] = updated.voiceWetDryMix.coerceIn(0f, 1f)
            prefs[Keys.VOICE_ROBOT_HZ] = updated.voiceRobotRateHz
            prefs[Keys.SOUND_PROFILE] = updated.soundProfile.name
            prefs[Keys.AUDIO_BASS] = updated.audioBassLevel
            prefs[Keys.AUDIO_TREBLE] = updated.audioTrebleLevel
            prefs[Keys.HEADPHONE_SPATIAL] = updated.headphoneSpatialMode
            prefs[Keys.KEEP_GAME_ASSISTANT_RUNNING] = updated.keepGameAssistantRunning
            prefs[Keys.FPS_OVERLAY_ENABLED] = updated.fpsOverlayEnabled
            prefs[Keys.FPS_OVERLAY_X] = updated.fpsOverlayX
            prefs[Keys.FPS_OVERLAY_Y] = updated.fpsOverlayY
            prefs[Keys.FLOATING_APPS_INITIALIZED] = updated.floatingAppsInitialized
            prefs[Keys.FLOATING_APPS_PACKAGES] = updated.floatingAppsPackages
            prefs[Keys.RECENT_FLOATING_PACKAGES] = updated.recentFloatingPackages.take(12).joinToString(",")
            prefs[Keys.FLOATING_WINDOW_WIDTH_DP] = updated.floatingWindowWidthDp.coerceIn(220, 620)
            prefs[Keys.FLOATING_WINDOW_HEIGHT_DP] = updated.floatingWindowHeightDp.coerceIn(240, 780)
            prefs[Keys.FLOATING_WINDOW_X] = updated.floatingWindowX
            prefs[Keys.FLOATING_WINDOW_Y] = updated.floatingWindowY
            prefs[Keys.FLOATING_WINDOW_OPACITY] = updated.floatingWindowOpacity.coerceIn(0.35f, 1.0f)
            prefs[Keys.FLOATING_PREFER_SPLIT_SCREEN] = updated.floatingPreferSplitScreen
            prefs[Keys.TELEMETRY_HUD_ENABLED] = updated.telemetryHudEnabled
            prefs[Keys.AIM_CROSSHAIR_ENABLED] = updated.aimCrosshairEnabled
            prefs[Keys.AIM_CROSSHAIR_STYLE] = updated.aimCrosshairStyle.coerceIn(0, 2)
            prefs[Keys.AIM_CROSSHAIR_COLOR] = updated.aimCrosshairColorHex
            prefs[Keys.AIM_CROSSHAIR_SIZE_DP] = updated.aimCrosshairSizeDp.coerceIn(14, 44)
        }
    }

    suspend fun saveSystemRestoreSnapshot(snapshot: SystemRestoreSnapshot) {
        context.hvnixoDataStore.edit { prefs ->
            prefs[Keys.SNAP_ACTIVE] = snapshot.hasSnapshot
            prefs[Keys.SNAP_DND_FILTER] = snapshot.originalInterruptionFilter
            prefs[Keys.SNAP_RINGER_MODE] = snapshot.originalRingerMode
            prefs[Keys.SNAP_BRIGHTNESS] = snapshot.originalBrightness
            prefs[Keys.SNAP_BRIGHTNESS_MODE] = snapshot.originalBrightnessMode
            prefs[Keys.SNAP_AUTO_ROTATE] = snapshot.originalAutoRotate
        }
    }

    suspend fun getSystemRestoreSnapshot(): SystemRestoreSnapshot {
        val prefs = context.hvnixoDataStore.data.first()
        return SystemRestoreSnapshot(
            hasSnapshot = prefs[Keys.SNAP_ACTIVE] ?: false,
            originalInterruptionFilter = prefs[Keys.SNAP_DND_FILTER] ?: -1,
            originalRingerMode = prefs[Keys.SNAP_RINGER_MODE] ?: -1,
            originalBrightness = prefs[Keys.SNAP_BRIGHTNESS] ?: -1,
            originalBrightnessMode = prefs[Keys.SNAP_BRIGHTNESS_MODE] ?: -1,
            originalAutoRotate = prefs[Keys.SNAP_AUTO_ROTATE] ?: -1
        )
    }

    suspend fun clearSystemRestoreSnapshot() {
        context.hvnixoDataStore.edit { prefs ->
            prefs[Keys.SNAP_ACTIVE] = false
            prefs.remove(Keys.SNAP_DND_FILTER)
            prefs.remove(Keys.SNAP_RINGER_MODE)
            prefs.remove(Keys.SNAP_BRIGHTNESS)
            prefs.remove(Keys.SNAP_BRIGHTNESS_MODE)
            prefs.remove(Keys.SNAP_AUTO_ROTATE)
        }
    }

    suspend fun resetAllKeepingOnboarding() {
        val currentOnboarding = getSettingsOnce().onboardingCompleted
        context.hvnixoDataStore.edit { prefs ->
            prefs.clear()
            prefs[Keys.ONBOARDING_COMPLETED] = currentOnboarding
        }
    }
}
