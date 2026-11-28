package com.example.ui.viewmodel

import android.app.Application
import android.app.StatusBarManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.HvnixoApplication
import com.example.R
import com.example.assistant.HvnixoOfflineAssistant
import com.example.assistant.OfflineBotAction
import com.example.assistant.OfflineBotChatMessage
import com.example.assistant.OfflineBotContext
import com.example.assistant.OfflineReadinessReport
import com.example.data.db.CallExceptionEntity
import com.example.data.db.CustomVoicePresetEntity
import com.example.data.db.DisplayColorProfile
import com.example.data.db.GameProfileEntity
import com.example.data.db.PerformanceProfile
import com.example.data.db.SessionLogEntity
import com.example.data.db.SidebarSide
import com.example.data.db.SoundProfile
import com.example.data.db.VoiceDspParams
import com.example.data.db.VoiceEffectPreset
import com.example.data.db.defaultVoiceDspParams
import com.example.data.prefs.BeastActivationEffect
import com.example.data.prefs.CustomShortcutAction
import com.example.data.prefs.GlobalSettingsState
import com.example.data.prefs.MeterAnimationStyle
import com.example.data.prefs.SidebarIconLayout
import com.example.data.prefs.SidebarNeonColor
import com.example.data.prefs.SidebarThemeStyle
import com.example.i18n.AppLanguage
import com.example.i18n.LocaleContextHelper
import com.example.service.ActiveGamingSessionState
import com.example.service.GameModeShortcutActivity
import com.example.service.GameModeTileService
import com.example.service.GamingSessionService
import com.example.service.GamingSessionStateHolder
import com.example.service.HvnixoLifecycleController
import com.example.system.AudioFxCapabilityState
import com.example.system.DeviceTelemetrySnapshot
import com.example.system.FloatingLaunchOutcome
import com.example.system.FloatingWindowBoundsConfig
import com.example.system.GameBoostReport
import com.example.system.InstalledAppItem
import com.example.system.MultitaskingCapabilityReport
import com.example.system.NativeLaunchMode
import com.example.system.PermissionHelper
import com.example.system.PermissionStatusSnapshot
import com.example.system.RealTimeFpsData
import com.example.system.SmartGamePriorityEngine
import com.example.system.SmartPriorityReport
import com.example.system.VoiceStudioState
import com.example.ui.navigation.Routes
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

class HvnixoViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as HvnixoApplication
    private val repository = app.repository
    private val gameDetector = app.gameDetector
    private val telemetryMonitor = app.telemetryMonitor
    private val gameBooster = app.gameBoosterEngine
    private val voiceEngine = app.voiceChangerEngine
    private val audioEnhancer = app.audioEnhancerManager
    private val floatingAppsManager = app.floatingAppsManager
    private val smartPriorityEngine = app.smartGamePriorityEngine

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    val settings: StateFlow<GlobalSettingsState> = repository.settingsFlow
        .onEach { _settingsLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, GlobalSettingsState())

    private fun locCtx() = LocaleContextHelper.localizedContext(app, settings.value.language)

    val gameProfiles: StateFlow<List<GameProfileEntity>> = repository.gameProfilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customVoicePresets: StateFlow<List<CustomVoicePresetEntity>> = repository.customVoicePresetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callExceptions: StateFlow<List<CallExceptionEntity>> = repository.callExceptionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSessions: StateFlow<List<SessionLogEntity>> = repository.recentSessionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val telemetry: StateFlow<DeviceTelemetrySnapshot> = telemetryMonitor.telemetry

    val realTimeFps: StateFlow<RealTimeFpsData> = telemetryMonitor.realTimeFps

    val boostReport: StateFlow<GameBoostReport> = gameBooster.report

    val smartPriorityReport: StateFlow<SmartPriorityReport> = smartPriorityEngine.report

    val activeSession: StateFlow<ActiveGamingSessionState> = GamingSessionStateHolder.state

    val voiceStudioState: StateFlow<VoiceStudioState> = voiceEngine.state

    val audioFxState: StateFlow<AudioFxCapabilityState> = audioEnhancer.state

    private val _multitaskingCapabilities = MutableStateFlow(floatingAppsManager.inspectCapabilities())
    val multitaskingCapabilities: StateFlow<MultitaskingCapabilityReport> = _multitaskingCapabilities.asStateFlow()

    private val _selectedVoiceTargetPkg = MutableStateFlow<String?>(null)
    val selectedVoiceTargetPkg: StateFlow<String?> = _selectedVoiceTargetPkg.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionHelper.inspectAll(app))
    val permissions: StateFlow<PermissionStatusSnapshot> = _permissions.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppItem>> = _installedApps.asStateFlow()

    private val _isScanningGames = MutableStateFlow(false)
    val isScanningGames: StateFlow<Boolean> = _isScanningGames.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    private val _floatingCompatibilityPrompt = MutableStateFlow<FloatingLaunchOutcome.UnsupportedFallback?>(null)
    val floatingCompatibilityPrompt: StateFlow<FloatingLaunchOutcome.UnsupportedFallback?> =
        _floatingCompatibilityPrompt.asStateFlow()

    private val botMsgId = AtomicLong(1L)
    private val _offlineBotMessages = MutableStateFlow(
        listOf(
            OfflineBotChatMessage(
                id = botMsgId.getAndIncrement(),
                isUser = false,
                text = "HVNIXO Offline Helper ready (no internet, no AI). Ask about CPU/GPU/RAM, Floating Apps, Voice Changer, Sidebar, Crosshair, or Permissions."
            )
        )
    )
    val offlineBotMessages: StateFlow<List<OfflineBotChatMessage>> = _offlineBotMessages.asStateFlow()

    private val _readinessReport = MutableStateFlow(
        HvnixoOfflineAssistant.computeReadiness(buildOfflineBotContext())
    )
    val readinessReport: StateFlow<OfflineReadinessReport> = _readinessReport.asStateFlow()

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val pkg = intent?.data?.schemeSpecificPart
            gameDetector.invalidatePackageCache(pkg)
            scanAndSyncInstalledGames()
        }
    }

    init {
        app.startTelemetryIfNeeded()
        telemetryMonitor.startFpsSampling()
        refreshPermissions()
        scanAndSyncInstalledGames()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        runCatching {
            ContextCompat.registerReceiver(app, packageReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }

        viewModelScope.launch {
            telemetryMonitor.telemetry.collectLatest {
                refreshReadiness()
            }
        }

        viewModelScope.launch {
            val saved = repository.getSettingsOnce()
            GamingSessionStateHolder.keepGameAssistantRunningCached = saved.keepGameAssistantRunning
            voiceEngine.updateLiveDspParams(saved.toVoiceDspParams())
            GamingSessionStateHolder.update { it.copy(activeVoicePreset = saved.voicePreset) }
            if (PermissionHelper.hasOverlayPermission(app)) {
                if (saved.fpsOverlayEnabled) GamingSessionService.setFpsOverlayEnabled(app, true)
                if (saved.telemetryHudEnabled) GamingSessionService.setTelemetryHudEnabled(app, true)
                if (saved.aimCrosshairEnabled) GamingSessionService.setAimCrosshairEnabled(app, true)
            }
            refreshReadiness()
        }
    }

    fun refreshPermissions() {
        _permissions.value = PermissionHelper.inspectAll(app)
        _multitaskingCapabilities.value = floatingAppsManager.inspectCapabilities()
        refreshReadiness()
        syncSidebarService()
    }

    fun syncSidebarService() {
        viewModelScope.launch {
            val current = repository.getSettingsOnce()
            GamingSessionStateHolder.keepGameAssistantRunningCached = current.keepGameAssistantRunning
            val hasOverlay = PermissionHelper.hasOverlayPermission(app)
            val shouldKeepService = hasOverlay &&
                (current.sidebarEnabled || current.fpsOverlayEnabled || current.telemetryHudEnabled || current.aimCrosshairEnabled) &&
                (GamingSessionStateHolder.isAppInForeground || current.keepGameAssistantRunning || GamingSessionStateHolder.state.value.isActive)

            if (shouldKeepService) {
                if (current.sidebarEnabled) {
                    GamingSessionService.ensureSidebarRunning(app)
                }
                if (current.fpsOverlayEnabled) {
                    GamingSessionService.setFpsOverlayEnabled(app, true)
                }
                if (current.telemetryHudEnabled) {
                    GamingSessionService.setTelemetryHudEnabled(app, true)
                }
                if (current.aimCrosshairEnabled) {
                    GamingSessionService.setAimCrosshairEnabled(app, true)
                }
            } else {
                GamingSessionService.stopSidebarIfIdle(app)
            }
        }
    }

    fun clearUiMessage() {
        _uiMessage.value = null
    }

    fun startFpsMonitoring() {
        telemetryMonitor.startFpsSampling()
    }

    fun stopFpsMonitoring() {
        telemetryMonitor.stopFpsSampling()
    }

    fun refreshTelemetryNow() {
        viewModelScope.launch {
            telemetryMonitor.refreshNow()
        }
    }

    fun runLatencyPing() {
        viewModelScope.launch {
            telemetryMonitor.runLatencyPing()
        }
    }

    fun scanAndSyncInstalledGames() {
        if (_isScanningGames.value) return
        viewModelScope.launch {
            _isScanningGames.value = true
            val scanned = gameDetector.scanLaunchableApps()
            _installedApps.value = scanned
            val existing = repository.getAllGameProfilesOnce().associateBy { it.packageName }
            for (item in scanned) {
                if (item.isDetectedGame && !existing.containsKey(item.packageName)) {
                    repository.insertGameProfileIfAbsent(
                        gameDetector.defaultProfileForApp(item, manuallyAdded = false)
                    )
                }
            }
            val currentSettings = repository.getSettingsOnce()
            if (!currentSettings.floatingAppsInitialized) {
                val defaults = floatingAppsManager.pickDefaultFloatingPackages(scanned)
                repository.updateSettings {
                    it.copy(floatingAppsInitialized = true, floatingAppsPackages = defaults)
                }
            }
            _isScanningGames.value = false
        }
    }

    fun addManualGame(item: InstalledAppItem) {
        viewModelScope.launch {
            val profile = gameDetector.defaultProfileForApp(item, manuallyAdded = true)
            repository.upsertGameProfile(profile)
            _uiMessage.value = "${item.displayName} • ${locCtx().getString(R.string.msg_game_added)}"
        }
    }

    fun removeGameProfile(packageName: String) {
        viewModelScope.launch {
            repository.deleteGameProfile(packageName)
        }
    }

    fun triggerGameBoost(reason: String = "Manual Boost", targetPkg: String? = null) {
        viewModelScope.launch {
            val res = gameBooster.runBoost(reason = reason, targetGamePackage = targetPkg)
            val ctx = locCtx()
            _uiMessage.value = if (res.ramFreedMb > 0L) {
                "${ctx.getString(R.string.msg_boost_complete)} (+${res.ramFreedMb} MB, ${res.processesSignaledCount})"
            } else {
                "${ctx.getString(R.string.msg_boost_complete)} (${res.processesSignaledCount})"
            }
        }
    }

    fun launchGameWithMode(profile: GameProfileEntity) {
        viewModelScope.launch {
            if (settings.value.autoBoostOnGameLaunch) {
                gameBooster.runBoost(
                    reason = "Game Launch: ${profile.displayName}",
                    targetGamePackage = profile.packageName
                )
            }
            GamingSessionService.startSession(app, profile.packageName, profile.displayName)
            val launched = gameDetector.launchPackage(profile.packageName)
            if (!launched) {
                _uiMessage.value = "${locCtx().getString(R.string.err_launch_failed)}: ${profile.displayName}"
            }
        }
    }

    fun startUniversalGamingMode() {
        GamingSessionService.startSession(app, null, null)
    }

    fun stopGamingModeAndRestore() {
        GamingSessionService.stopSession(app)
    }

    fun toggleAssistantOverlay() {
        if (!PermissionHelper.hasOverlayPermission(app)) {
            _uiMessage.value = locCtx().getString(R.string.err_overlay_assistant)
            PermissionHelper.openOverlaySettings(app)
            return
        }
        if (!activeSession.value.isActive && !activeSession.value.sidebarStandbyActive) {
            GamingSessionService.ensureSidebarRunning(app)
        }
        GamingSessionService.toggleAssistantPanel(app)
    }

    fun setSidebarEnabled(enabled: Boolean) {
        if (enabled && !PermissionHelper.hasOverlayPermission(app)) {
            updateSettings { it.copy(sidebarEnabled = true) }
            _uiMessage.value = locCtx().getString(R.string.err_overlay_sidebar)
            PermissionHelper.openOverlaySettings(app)
        } else {
            updateSettings { it.copy(sidebarEnabled = enabled) }
        }
    }

    fun toggleBeastMode() {
        setBeastMode(!activeSession.value.beastModeActive)
    }

    fun setBeastMode(enabled: Boolean) {
        GamingSessionService.setBeastMode(app, enabled)
    }

    fun runSmartPriorityOptimization() {
        viewModelScope.launch {
            val s = activeSession.value
            val report = smartPriorityEngine.runPriorityOptimization(
                activeGamePackage = s.activeGamePackage,
                activeGameName = s.activeGameName,
                beastModeActive = s.beastModeActive
            )
            GamingSessionStateHolder.update { it.copy(lastPriorityNote = report.statusSummary) }
            _uiMessage.value = report.statusSummary
        }
    }

    fun openAndroidAppManagement() {
        val opened = SmartGamePriorityEngine.openAndroidAppManagementSettings(app)
        if (!opened) {
            _uiMessage.value = "Open Android Settings > Apps to manage background apps"
        }
    }

    fun setSidebarThemeStyle(style: SidebarThemeStyle) {
        updateSettings { it.copy(sidebarThemeStyle = style) }
    }

    fun setSidebarNeonColor(color: SidebarNeonColor) {
        updateSettings { it.copy(sidebarNeonColor = color) }
    }

    fun setMeterAnimationStyle(style: MeterAnimationStyle) {
        updateSettings { it.copy(meterAnimationStyle = style) }
    }

    fun setBeastActivationEffect(effect: BeastActivationEffect) {
        updateSettings { it.copy(beastActivationEffect = effect) }
    }

    fun setSidebarIconLayout(layout: SidebarIconLayout) {
        updateSettings { it.copy(sidebarIconLayout = layout) }
    }

    fun toggleSidebarShortcutVisibility(shortcutId: String) {
        updateSettings { s ->
            val next = s.enabledSidebarShortcuts.toMutableSet()
            if (next.contains(shortcutId)) {
                if (next.size > 1) next.remove(shortcutId)
            } else {
                next.add(shortcutId)
            }
            s.copy(enabledSidebarShortcuts = next)
        }
    }

    fun setCustomShortcutTarget(
        action: CustomShortcutAction,
        appPackage: String?,
        label: String
    ) {
        updateSettings {
            it.copy(
                customShortcutAction = action,
                customShortcutPackage = appPackage,
                customShortcutLabel = label.ifBlank { action.displayName }
            )
        }
    }

    fun requestAddQuickSettingsTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = app.getSystemService(StatusBarManager::class.java)
            if (sbm == null) {
                _uiMessage.value = "Quick Settings manager unavailable on this device"
                return
            }
            sbm.requestAddTileService(
                ComponentName(app, GameModeTileService::class.java),
                "Game Mode",
                Icon.createWithResource(app, R.drawable.ic_tile_gamepad),
                app.mainExecutor
            ) { resultCode ->
                _uiMessage.value = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                        "HVNIXO Game Mode tile added to Quick Settings"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                        "HVNIXO Game Mode tile is already in Quick Settings"
                    else ->
                        "Add \"Game Mode\" from Android Quick Settings edit panel"
                }
            }
        } else {
            _uiMessage.value = "Swipe down Quick Settings, tap Edit, and add \"Game Mode\""
        }
    }

    fun pinGameModeHomeShortcut() {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(app)) {
            _uiMessage.value = "Your launcher does not support pinned shortcuts; use Quick Settings tile or navigation bar shortcut"
            return
        }
        val toggleIntent = Intent(app, GameModeShortcutActivity::class.java).apply {
            action = "com.example.hvnixo.ACTION_TOGGLE_GAME_MODE_SHORTCUT"
        }
        val shortcut = ShortcutInfoCompat.Builder(app, "hvnixo_toggle_game_mode")
            .setShortLabel("Game Mode")
            .setLongLabel("Toggle HVNIXO Game Mode")
            .setIcon(IconCompat.createWithResource(app, R.mipmap.ic_launcher))
            .setIntent(toggleIntent)
            .build()

        val accepted = ShortcutManagerCompat.requestPinShortcut(app, shortcut, null)
        _uiMessage.value = if (accepted) {
            "Home Screen Game Mode toggle shortcut requested"
        } else {
            "Could not create pinned shortcut on current launcher"
        }
    }

    fun toggleTouchShieldOverlay() {
        if (!PermissionHelper.hasOverlayPermission(app)) {
            PermissionHelper.openOverlaySettings(app)
            return
        }
        if (!activeSession.value.isActive && !activeSession.value.sidebarStandbyActive) {
            GamingSessionService.ensureSidebarRunning(app)
        }
        GamingSessionService.toggleTouchShield(app)
    }

    fun loadAppIcon(packageName: String): ImageBitmap? = gameDetector.loadAppIcon(packageName)

    fun observeGameProfile(packageName: String) = repository.observeGameProfile(packageName)

    fun saveGameProfile(profile: GameProfileEntity) {
        viewModelScope.launch {
            repository.upsertGameProfile(profile)
            _uiMessage.value = "${locCtx().getString(R.string.msg_profile_saved)}: ${profile.displayName}"
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.setOnboardingCompleted(true)
        }
    }

    fun updateSettings(transform: (GlobalSettingsState) -> GlobalSettingsState) {
        viewModelScope.launch {
            repository.updateSettings(transform)
            val updated = repository.getSettingsOnce()
            GamingSessionStateHolder.keepGameAssistantRunningCached = updated.keepGameAssistantRunning
            val hasOverlay = PermissionHelper.hasOverlayPermission(app)
            if (hasOverlay && updated.sidebarEnabled) {
                GamingSessionService.ensureSidebarRunning(app)
            } else if (!updated.fpsOverlayEnabled &&
                !updated.telemetryHudEnabled &&
                !updated.aimCrosshairEnabled &&
                !GamingSessionStateHolder.state.value.floatingMiniAppOpen
            ) {
                GamingSessionService.stopSidebarIfIdle(app)
            }
            GamingSessionService.refreshOverlay(app)
            refreshReadiness()
        }
    }

    fun setKeepGameAssistantRunning(enabled: Boolean) {
        GamingSessionStateHolder.keepGameAssistantRunningCached = enabled
        updateSettings { it.copy(keepGameAssistantRunning = enabled) }
        _uiMessage.value = locCtx().getString(
            if (enabled) R.string.msg_keep_running_on else R.string.msg_keep_running_off
        )
    }

    fun toggleFpsOverlay(enabled: Boolean) {
        if (enabled && !PermissionHelper.hasOverlayPermission(app)) {
            _uiMessage.value = locCtx().getString(R.string.err_overlay_fps)
            PermissionHelper.openOverlaySettings(app)
            return
        }
        viewModelScope.launch {
            repository.updateSettings { it.copy(fpsOverlayEnabled = enabled) }
            GamingSessionService.setFpsOverlayEnabled(app, enabled)
        }
    }

    fun toggleTelemetryHud(enabled: Boolean) {
        if (enabled && !PermissionHelper.hasOverlayPermission(app)) {
            _uiMessage.value = locCtx().getString(R.string.err_overlay_fps)
            PermissionHelper.openOverlaySettings(app)
            return
        }
        viewModelScope.launch {
            repository.updateSettings { it.copy(telemetryHudEnabled = enabled) }
            GamingSessionService.setTelemetryHudEnabled(app, enabled)
        }
    }

    fun toggleAimCrosshair(enabled: Boolean) {
        if (enabled && !PermissionHelper.hasOverlayPermission(app)) {
            _uiMessage.value = locCtx().getString(R.string.err_overlay_assistant)
            PermissionHelper.openOverlaySettings(app)
            return
        }
        viewModelScope.launch {
            repository.updateSettings { it.copy(aimCrosshairEnabled = enabled) }
            GamingSessionService.setAimCrosshairEnabled(app, enabled)
        }
    }

    fun updateAimCrosshairStyle(style: Int) {
        updateSettings { it.copy(aimCrosshairStyle = style.coerceIn(0, 2)) }
    }

    fun updateAimCrosshairColor(hex: String) {
        updateSettings { it.copy(aimCrosshairColorHex = hex) }
    }

    fun updateAimCrosshairSize(sizeDp: Int) {
        updateSettings { it.copy(aimCrosshairSizeDp = sizeDp.coerceIn(14, 44)) }
    }

    fun toggleFloatingAppSelection(packageName: String) {
        updateSettings { s ->
            val next = s.floatingAppsPackages.toMutableSet()
            if (next.contains(packageName)) next.remove(packageName) else next.add(packageName)
            s.copy(floatingAppsInitialized = true, floatingAppsPackages = next)
        }
    }

    fun setFloatingPreferSplitScreen(enabled: Boolean) {
        updateSettings { it.copy(floatingPreferSplitScreen = enabled) }
    }

    fun setFloatingWindowOpacity(opacity: Float) {
        updateSettings { it.copy(floatingWindowOpacity = opacity.coerceIn(0.35f, 1.0f)) }
    }

    fun resetFloatingWindowBounds() {
        updateSettings {
            it.copy(
                floatingWindowX = 36,
                floatingWindowY = 120,
                floatingWindowWidthDp = 300,
                floatingWindowHeightDp = 390,
                floatingWindowOpacity = 0.94f
            )
        }
        _uiMessage.value = locCtx().getString(R.string.msg_floating_bounds_reset)
    }

    fun dismissFloatingCompatibilityPrompt() {
        _floatingCompatibilityPrompt.value = null
    }

    fun openFloatingDock(focusAppName: String? = null, focusPackageName: String? = null) {
        if (!PermissionHelper.hasOverlayPermission(app)) {
            _uiMessage.value = locCtx().getString(R.string.err_overlay_mini_window)
            PermissionHelper.openOverlaySettings(app)
            return
        }
        GamingSessionService.openFloatingDock(app, focusAppName, focusPackageName)
    }

    fun closeAllFloatingWindows() {
        GamingSessionService.closeAllFloatingWindows(app)
        _uiMessage.value = "Closed all floating windows"
    }

    private fun recordRecentFloatingPackage(packageName: String) {
        viewModelScope.launch {
            repository.updateSettings { s ->
                val updated = (listOf(packageName) + s.recentFloatingPackages.filterNot { it == packageName }).take(12)
                s.copy(recentFloatingPackages = updated)
            }
        }
        GamingSessionStateHolder.update { st ->
            st.copy(activeFloatingPackages = (listOf(packageName) + st.activeFloatingPackages.filterNot { it == packageName }).take(8))
        }
    }

    fun launchFloatingApp(
        packageName: String,
        displayName: String,
        mode: NativeLaunchMode = if (settings.value.floatingPreferSplitScreen) {
            NativeLaunchMode.SPLIT_SCREEN
        } else {
            NativeLaunchMode.AUTO_FLOATING
        }
    ) {
        val s = settings.value
        val bounds = FloatingWindowBoundsConfig(
            xDp = s.floatingWindowX,
            yDp = s.floatingWindowY,
            widthDp = s.floatingWindowWidthDp,
            heightDp = s.floatingWindowHeightDp,
            opacity = s.floatingWindowOpacity,
            preferSplitScreen = s.floatingPreferSplitScreen
        )
        when (val outcome = floatingAppsManager.launchApp(packageName, displayName, bounds, mode)) {
            is FloatingLaunchOutcome.LaunchedFreeform -> {
                _floatingCompatibilityPrompt.value = null
                recordRecentFloatingPackage(packageName)
                _uiMessage.value = outcome.note
                if (PermissionHelper.hasOverlayPermission(app)) {
                    GamingSessionService.openFloatingDock(app, displayName, packageName)
                }
            }
            is FloatingLaunchOutcome.LaunchedSplitScreen -> {
                _floatingCompatibilityPrompt.value = null
                recordRecentFloatingPackage(packageName)
                _uiMessage.value = outcome.note
            }
            is FloatingLaunchOutcome.LaunchedFullScreen -> {
                _floatingCompatibilityPrompt.value = null
                recordRecentFloatingPackage(packageName)
                _uiMessage.value = outcome.note
            }
            is FloatingLaunchOutcome.NotInstalled -> {
                _floatingCompatibilityPrompt.value = null
                _uiMessage.value = outcome.reason
            }
            is FloatingLaunchOutcome.UnsupportedFallback -> {
                _floatingCompatibilityPrompt.value = outcome
                _uiMessage.value = outcome.reason
            }
        }
    }

    fun launchFloatingSplitScreen(packageName: String, displayName: String) {
        launchFloatingApp(packageName, displayName, NativeLaunchMode.SPLIT_SCREEN)
    }

    fun launchFloatingFullScreen(packageName: String, displayName: String) {
        launchFloatingApp(packageName, displayName, NativeLaunchMode.FULL_SCREEN)
    }

    // 100% Offline Expert Bot & Readiness Diagnostics
    private fun buildOfflineBotContext(): OfflineBotContext = OfflineBotContext(
        telemetry = telemetry.value,
        realTimeFps = realTimeFps.value,
        session = activeSession.value,
        permissions = permissions.value,
        multitaskingCaps = multitaskingCapabilities.value,
        settings = settings.value,
        boostReport = boostReport.value,
        installedAppsCount = installedApps.value.size,
        configuredGamesCount = gameProfiles.value.size
    )

    fun refreshReadiness() {
        _readinessReport.value = HvnixoOfflineAssistant.computeReadiness(buildOfflineBotContext())
    }

    fun askOfflineBot(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        val userMsg = OfflineBotChatMessage(
            id = botMsgId.getAndIncrement(),
            isUser = true,
            text = trimmed
        )
        val reply = HvnixoOfflineAssistant.answerQuestion(trimmed, buildOfflineBotContext())
        val botMsg = OfflineBotChatMessage(
            id = botMsgId.getAndIncrement(),
            isUser = false,
            text = reply.answer,
            action = reply.action,
            actionLabel = reply.actionLabel
        )
        _offlineBotMessages.value = (_offlineBotMessages.value + userMsg + botMsg).takeLast(40)
    }

    fun clearOfflineBotHistory() {
        _offlineBotMessages.value = listOf(
            OfflineBotChatMessage(
                id = botMsgId.getAndIncrement(),
                isUser = false,
                text = "Cleared. Ask anything about HVNIXO (100% offline)."
            )
        )
    }

    fun executeOfflineBotAction(action: OfflineBotAction, onNavigate: (String) -> Unit) {
        when (action) {
            OfflineBotAction.RUN_BOOST -> triggerGameBoost(reason = "Offline Bot Boost")
            OfflineBotAction.OPEN_TELEMETRY_CHARTS -> onNavigate(Routes.TELEMETRY_CHARTS)
            OfflineBotAction.OPEN_TOOLS -> onNavigate(Routes.TOOLS)
            OfflineBotAction.OPEN_VOICE_AUDIO -> onNavigate(Routes.VOICE_AUDIO)
            OfflineBotAction.OPEN_SETTINGS -> onNavigate(Routes.SETTINGS)
            OfflineBotAction.GRANT_OVERLAY -> openOverlayPermission()
            OfflineBotAction.TOGGLE_SIDEBAR -> toggleAssistantOverlay()
            OfflineBotAction.START_OR_STOP_GAME_MODE -> {
                if (activeSession.value.isActive) stopGamingModeAndRestore() else startUniversalGamingMode()
            }
        }
    }

    fun exitAppAndStopEverything(onFinishActivity: () -> Unit) {
        HvnixoLifecycleController.stopEverything(app)
        onFinishActivity()
    }

    fun setLanguage(
        language: AppLanguage,
        markSelected: Boolean = true,
        syncSystem: Boolean = true
    ) {
        updateSettings {
            it.copy(
                language = language,
                languageSelected = if (markSelected) true else it.languageSelected
            )
        }
        if (syncSystem) {
            LocaleContextHelper.syncSystemAppLocaleIfSupported(app, language)
        }
        GamingSessionService.refreshOverlay(app)
    }

    fun confirmLanguageSelection(language: AppLanguage) {
        setLanguage(language = language, markSelected = true, syncSystem = true)
    }

    fun setThemeMode(mode: AppThemeMode) {
        updateSettings { it.copy(themeMode = mode) }
    }

    fun setPerformanceProfile(profile: PerformanceProfile) {
        updateSettings { it.copy(performanceProfile = profile) }
    }

    fun toggleEsportsMode(enabled: Boolean) {
        updateSettings {
            it.copy(
                esportsModeEnabled = enabled,
                performanceProfile = if (enabled) PerformanceProfile.PERFORMANCE else it.performanceProfile,
                prioritizeResponsiveness = if (enabled) true else it.prioritizeResponsiveness,
                blockNotifications = if (enabled) true else it.blockNotifications,
                blockFloatingNotifications = if (enabled) true else it.blockFloatingNotifications,
                mistouchProtection = if (enabled) true else it.mistouchProtection
            )
        }
    }

    fun setSidebarSide(side: SidebarSide) {
        updateSettings { it.copy(sidebarSide = side) }
    }

    fun setDisplayColorProfile(profile: DisplayColorProfile) {
        updateSettings { it.copy(colorProfile = profile) }
    }

    fun addCallException(name: String, phone: String, allowRepeat: Boolean) {
        if (name.isBlank() || phone.isBlank()) return
        viewModelScope.launch {
            repository.addCallException(name, phone, allowRepeat)
        }
    }

    fun deleteCallException(id: Long) {
        viewModelScope.launch {
            repository.removeCallException(id)
        }
    }

    // Voice Changer Actions
    fun selectVoiceTargetGame(packageName: String?) {
        _selectedVoiceTargetPkg.value = packageName
        viewModelScope.launch {
            val params = if (packageName == null) {
                repository.getSettingsOnce().toVoiceDspParams()
            } else {
                val g = repository.getGameProfileOnce(packageName)
                if (g != null) {
                    VoiceDspParams(
                        preset = g.voicePreset,
                        intensity = g.voiceIntensity,
                        pitchSemitones = g.voicePitchSemitones,
                        echoMix = g.voiceEchoMix,
                        reverbMix = g.voiceReverbMix,
                        modulation = g.voiceModulation,
                        wetDryMix = g.voiceWetDryMix
                    )
                } else {
                    repository.getSettingsOnce().toVoiceDspParams()
                }
            }
            voiceEngine.updateLiveDspParams(params)
        }
    }

    fun startQuick5SecVoiceTest(params: VoiceDspParams) {
        refreshPermissions()
        if (!permissions.value.recordAudioGranted) {
            _uiMessage.value = locCtx().getString(R.string.err_mic_5s_required)
            return
        }
        voiceEngine.updateLiveDspParams(params)
        voiceEngine.startQuick5SecTest(onCompleteAutoPlay = true)
    }

    fun startVoiceRecording() {
        refreshPermissions()
        if (!permissions.value.recordAudioGranted) {
            _uiMessage.value = locCtx().getString(R.string.err_mic_required)
            return
        }
        voiceEngine.startRecording()
    }

    fun stopVoiceRecording() {
        voiceEngine.stopRecording()
    }

    fun playVoiceWithParams(params: VoiceDspParams, compareOriginal: Boolean = false) {
        voiceEngine.playSample(params = params, compareOriginal = compareOriginal)
    }

    fun toggleOriginalComparison(compareOriginal: Boolean) {
        voiceEngine.setCompareOriginal(compareOriginal)
    }

    fun setVoiceLooping(loop: Boolean) {
        voiceEngine.setLooping(loop)
    }

    fun stopVoicePlayback() {
        voiceEngine.stopPlayback()
    }

    fun toggleLiveMicMonitor(params: VoiceDspParams) {
        if (voiceEngine.state.value.isLiveMonitoring) {
            voiceEngine.stopLiveMonitor()
            return
        }
        refreshPermissions()
        if (!permissions.value.recordAudioGranted) {
            _uiMessage.value = locCtx().getString(R.string.err_mic_live_required)
            return
        }
        voiceEngine.updateLiveDspParams(params)
        voiceEngine.startLiveMonitor(params)
    }

    fun stopLiveMicMonitor() {
        voiceEngine.stopLiveMonitor()
    }

    fun selectVoicePreset(preset: VoiceEffectPreset, targetPackage: String? = _selectedVoiceTargetPkg.value) {
        val defaults = defaultVoiceDspParams(preset)
        updateVoiceDspParams(targetPackage) { defaults }
    }

    fun updateVoiceDspParams(
        targetPackage: String? = _selectedVoiceTargetPkg.value,
        transform: (VoiceDspParams) -> VoiceDspParams
    ) {
        viewModelScope.launch {
            if (targetPackage == null) {
                val current = repository.getSettingsOnce().toVoiceDspParams()
                val next = transform(current)
                voiceEngine.updateLiveDspParams(next)
                GamingSessionStateHolder.update { it.copy(activeVoicePreset = next.preset) }
                updateSettings {
                    it.copy(
                        voicePreset = next.preset,
                        voiceIntensity = next.intensity,
                        voicePitchSemitones = next.pitchSemitones,
                        voiceEchoMix = next.echoMix,
                        voiceReverbMix = next.reverbMix,
                        voiceModulation = next.modulation,
                        voiceWetDryMix = next.wetDryMix
                    )
                }
            } else {
                val existing = repository.getGameProfileOnce(targetPackage) ?: return@launch
                val current = VoiceDspParams(
                    preset = existing.voicePreset,
                    intensity = existing.voiceIntensity,
                    pitchSemitones = existing.voicePitchSemitones,
                    echoMix = existing.voiceEchoMix,
                    reverbMix = existing.voiceReverbMix,
                    modulation = existing.voiceModulation,
                    wetDryMix = existing.voiceWetDryMix
                )
                val next = transform(current)
                voiceEngine.updateLiveDspParams(next)
                repository.upsertGameProfile(
                    existing.copy(
                        voicePreset = next.preset,
                        voiceIntensity = next.intensity,
                        voicePitchSemitones = next.pitchSemitones,
                        voiceEchoMix = next.echoMix,
                        voiceReverbMix = next.reverbMix,
                        voiceModulation = next.modulation,
                        voiceWetDryMix = next.wetDryMix
                    )
                )
                if (activeSession.value.activeGamePackage == targetPackage) {
                    GamingSessionStateHolder.update { it.copy(activeVoicePreset = next.preset) }
                }
            }
        }
    }

    fun resetVoiceToPresetDefault(preset: VoiceEffectPreset, targetPackage: String? = _selectedVoiceTargetPkg.value) {
        val defaults = defaultVoiceDspParams(preset)
        updateVoiceDspParams(targetPackage) { defaults }
        _uiMessage.value = "Reset ${preset.displayName} controls to default"
    }

    fun resetAllVoiceSettings(targetPackage: String? = _selectedVoiceTargetPkg.value) {
        val defaults = defaultVoiceDspParams(VoiceEffectPreset.ORIGINAL)
        updateVoiceDspParams(targetPackage) { defaults }
        _uiMessage.value = "All voice controls reset"
    }

    fun saveCustomVoicePreset(name: String, params: VoiceDspParams) {
        viewModelScope.launch {
            repository.saveCustomVoicePreset(name, params)
            _uiMessage.value = "Saved custom preset \"${name.trim().ifEmpty { "Custom Preset" }}\""
        }
    }

    fun applyCustomVoicePreset(custom: CustomVoicePresetEntity, targetPackage: String? = _selectedVoiceTargetPkg.value) {
        val params = VoiceDspParams(
            preset = custom.basePreset,
            intensity = custom.intensity,
            pitchSemitones = custom.pitchSemitones,
            echoMix = custom.echoMix,
            reverbMix = custom.reverbMix,
            modulation = custom.modulation,
            wetDryMix = custom.wetDryMix
        )
        updateVoiceDspParams(targetPackage) { params }
        _uiMessage.value = "Applied custom preset \"${custom.name}\""
    }

    fun renameCustomVoicePreset(custom: CustomVoicePresetEntity, newName: String) {
        viewModelScope.launch {
            repository.renameCustomVoicePreset(custom, newName)
            _uiMessage.value = "Renamed preset to \"$newName\""
        }
    }

    fun deleteCustomVoicePreset(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomVoicePreset(id)
            _uiMessage.value = "Custom voice preset deleted"
        }
    }

    // Audio Quality & EQ Actions
    fun selectSoundProfile(profile: SoundProfile) {
        val (bass, treble) = when (profile) {
            SoundProfile.BALANCED -> 0.40f to 0.45f
            SoundProfile.FPS_FOOTSTEPS -> 0.30f to 0.85f
            SoundProfile.BASS_BOOST -> 0.90f to 0.45f
            SoundProfile.ESPORTS_VOICE -> 0.25f to 0.75f
        }
        updateSettings {
            it.copy(
                soundProfile = profile,
                audioBassLevel = bass,
                audioTrebleLevel = treble
            )
        }
    }

    fun previewAudioEffects() {
        val s = settings.value
        audioEnhancer.playGamingAudioPreview(
            profile = s.soundProfile,
            bassLevel = s.audioBassLevel,
            trebleLevel = s.audioTrebleLevel,
            headphoneSpatial = s.headphoneSpatialMode
        )
    }

    fun resetAllSettings() {
        viewModelScope.launch {
            voiceEngine.release()
            if (activeSession.value.isActive) {
                GamingSessionService.stopSession(app)
            }
            repository.resetAllSettings()
            _uiMessage.value = locCtx().getString(R.string.msg_settings_reset)
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { app.unregisterReceiver(packageReceiver) }
        voiceEngine.release()
        if (!GamingSessionStateHolder.keepGameAssistantRunningCached &&
            !GamingSessionStateHolder.state.value.serviceRunning
        ) {
            telemetryMonitor.releaseAll()
        }
    }

    // Permission Intent Launchers
    fun openOverlayPermission() = PermissionHelper.openOverlaySettings(app)
    fun openDndPermission() = PermissionHelper.openDndPolicySettings(app)
    fun openNotificationListenerPermission() = PermissionHelper.openNotificationListenerSettings(app)
    fun openWriteSettingsPermission() = PermissionHelper.openWriteSettings(app)
    fun openUsageStatsPermission() = PermissionHelper.openUsageStatsSettings(app)
    fun openBatteryOptimizationSettings() = PermissionHelper.openBatteryOptimizationSettings(app)
}
