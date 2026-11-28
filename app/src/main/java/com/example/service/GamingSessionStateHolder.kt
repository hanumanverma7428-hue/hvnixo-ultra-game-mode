package com.example.service

import com.example.data.db.PerformanceProfile
import com.example.data.db.VoiceEffectPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveGamingSessionState(
    val isActive: Boolean = false,
    val beastModeActive: Boolean = false,
    val preBeastPerformanceProfile: PerformanceProfile? = null,
    val beastActivatedAtMs: Long = 0L,
    val sidebarStandbyActive: Boolean = false,
    val serviceRunning: Boolean = false,
    val startedAtMs: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val gamingCountdownRemainingSec: Long? = null,
    val activeGamePackage: String? = null,
    val activeGameName: String = "Universal Focus",
    val activePerformanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val activeVoicePreset: VoiceEffectPreset = VoiceEffectPreset.ROBOT,
    val esportsActive: Boolean = false,
    val blockedNotificationsCount: Int = 0,
    val peakTempC: Float = 0f,
    val startBatteryPct: Int = 0,
    val overlayShowing: Boolean = false,
    val assistantExpanded: Boolean = false,
    val touchShieldActive: Boolean = false,
    val fpsOverlayActive: Boolean = false,
    val telemetryHudActive: Boolean = false,
    val aimCrosshairActive: Boolean = false,
    val floatingMiniAppOpen: Boolean = false,
    val floatingMiniAppMinimized: Boolean = false,
    val floatingMiniAppName: String? = null,
    val activeFloatingPackages: List<String> = emptyList(),
    val isScreenRecording: Boolean = false,
    val lastPriorityNote: String? = null,
    val statusNotice: String? = null
)

object GamingSessionStateHolder {
    private val _state = MutableStateFlow(ActiveGamingSessionState())
    val state: StateFlow<ActiveGamingSessionState> = _state.asStateFlow()

    @Volatile
    var keepGameAssistantRunningCached: Boolean = false

    @Volatile
    var isAppInForeground: Boolean = false

    @Volatile
    var hasPlayedLaunchSplash: Boolean = false

    fun update(transform: (ActiveGamingSessionState) -> ActiveGamingSessionState) {
        _state.value = transform(_state.value)
    }

    fun incrementBlockedNotifications() {
        _state.value = _state.value.copy(
            blockedNotificationsCount = _state.value.blockedNotificationsCount + 1
        )
    }
}
