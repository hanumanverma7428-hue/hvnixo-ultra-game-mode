package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.HvnixoApplication
import com.example.MainActivity
import com.example.R
import com.example.data.db.EIGHT_VOICE_PRESETS
import com.example.data.db.SessionLogEntity
import com.example.data.db.SidebarSide
import com.example.data.db.VoiceDspParams
import com.example.data.db.VoiceEffectPreset
import com.example.data.db.defaultVoiceDspParams
import com.example.data.prefs.GlobalSettingsState
import com.example.i18n.LocaleContextHelper
import com.example.system.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class GamingSessionService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var panelTelemetryJob: Job? = null
    private var settingsObserverJob: Job? = null
    private var windowManager: WindowManager? = null

    private var edgeHandleView: View? = null
    private var assistantBackdropView: View? = null
    private var touchShieldView: View? = null

    private var currentSettings = GlobalSettingsState()
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var fpsOverlayController: FpsOverlayController
    private lateinit var telemetryHudOverlayController: TelemetryHudOverlayController
    private lateinit var aimCrosshairOverlayController: AimCrosshairOverlayController
    private lateinit var floatingMiniWindowController: FloatingMiniWindowController

    private fun locCtx(): Context =
        LocaleContextHelper.localizedContext(this, currentSettings.language)

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        fpsOverlayController = FpsOverlayController(this, windowManager, serviceScope)
        telemetryHudOverlayController = TelemetryHudOverlayController(this, windowManager, serviceScope)
        aimCrosshairOverlayController = AimCrosshairOverlayController(this, windowManager)
        floatingMiniWindowController = FloatingMiniWindowController(this, windowManager, serviceScope) { updatedBounds ->
            val app = applicationContext as HvnixoApplication
            serviceScope.launch(Dispatchers.IO) {
                app.repository.updateSettings {
                    it.copy(
                        floatingWindowWidthDp = updatedBounds.widthDp,
                        floatingWindowHeightDp = updatedBounds.heightDp,
                        floatingWindowX = updatedBounds.xDp,
                        floatingWindowY = updatedBounds.yDp,
                        floatingWindowOpacity = updatedBounds.opacity
                    )
                }
            }
        }
        ensureNotificationChannel()
        observeSettingsContinuously()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_SIDEBAR -> startSidebarStandby()
            ACTION_START -> {
                val gamePkg = intent.getStringExtra(EXTRA_GAME_PKG)
                val gameName = intent.getStringExtra(EXTRA_GAME_NAME)
                startGamingSession(gamePkg, gameName)
            }
            ACTION_STOP -> stopGamingSessionAndMaybeKeepSidebar()
            ACTION_STOP_ALL -> stopCompletely()
            ACTION_REFRESH_OVERLAY -> serviceScope.launch { refreshOverlayFromSettings() }
            ACTION_TOGGLE_ASSISTANT -> toggleAssistantInternal()
            ACTION_TOGGLE_TOUCH_SHIELD -> toggleTouchShieldInternal()
            ACTION_SET_FPS_OVERLAY -> {
                val enabled = intent.getBooleanExtra(EXTRA_FPS_ENABLED, false)
                handleSetFpsOverlay(enabled)
            }
            ACTION_SET_TELEMETRY_HUD -> {
                val enabled = intent.getBooleanExtra(EXTRA_HUD_ENABLED, false)
                handleSetTelemetryHud(enabled)
            }
            ACTION_SET_AIM_CROSSHAIR -> {
                val enabled = intent.getBooleanExtra(EXTRA_CROSSHAIR_ENABLED, false)
                handleSetAimCrosshair(enabled)
            }
            ACTION_OPEN_FLOATING_DOCK -> {
                val appName = intent.getStringExtra(EXTRA_MINI_APP_NAME)
                val pkg = intent.getStringExtra(EXTRA_MINI_APP_PKG)
                handleOpenFloatingDock(appName, pkg)
            }
            ACTION_CLOSE_ALL_FLOATING -> {
                if (::floatingMiniWindowController.isInitialized) {
                    floatingMiniWindowController.closeCompletely()
                }
                val s = GamingSessionStateHolder.state.value
                if (!s.isActive && !currentSettings.sidebarEnabled &&
                    !currentSettings.fpsOverlayEnabled && !currentSettings.telemetryHudEnabled &&
                    !currentSettings.aimCrosshairEnabled
                ) {
                    stopCompletely()
                }
            }
            ACTION_TOGGLE_BEAST_MODE -> toggleBeastModeInternal()
            ACTION_SET_BEAST_MODE -> {
                val enabled = intent.getBooleanExtra(EXTRA_BEAST_ENABLED, false)
                setBeastModeInternal(enabled)
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val app = applicationContext as HvnixoApplication
        serviceScope.launch(Dispatchers.IO) {
            val keep = runCatching { app.repository.getSettingsOnce().keepGameAssistantRunning }
                .getOrDefault(GamingSessionStateHolder.keepGameAssistantRunningCached)
            GamingSessionStateHolder.keepGameAssistantRunningCached = keep
            if (!keep) {
                launch(Dispatchers.Main) {
                    HvnixoLifecycleController.stopEverything(applicationContext)
                }
            }
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        removeAllOverlays()
        timerJob?.cancel()
        panelTelemetryJob?.cancel()
        settingsObserverJob?.cancel()
        GamingSessionStateHolder.update {
            it.copy(
                serviceRunning = false,
                overlayShowing = false,
                sidebarStandbyActive = false,
                assistantExpanded = false,
                touchShieldActive = false,
                fpsOverlayActive = false,
                telemetryHudActive = false,
                aimCrosshairActive = false,
                floatingMiniAppOpen = false,
                floatingMiniAppMinimized = false,
                floatingMiniAppName = null,
                activeFloatingPackages = emptyList()
            )
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeSettingsContinuously() {
        val app = applicationContext as HvnixoApplication
        settingsObserverJob?.cancel()
        settingsObserverJob = serviceScope.launch {
            app.repository.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                GamingSessionStateHolder.keepGameAssistantRunningCached = settings.keepGameAssistantRunning
                val s = GamingSessionStateHolder.state.value
                if (s.isActive || s.sidebarStandbyActive || s.serviceRunning ||
                    settings.fpsOverlayEnabled || settings.telemetryHudEnabled || settings.aimCrosshairEnabled
                ) {
                    syncEdgeHandleOverlay(settings)
                    syncFpsOverlayFromSettings(settings)
                    syncExtraOverlaysFromSettings(settings)
                }
            }
        }
    }

    private fun startSidebarStandby() {
        if (!Settings.canDrawOverlays(this)) {
            stopCompletely()
            return
        }
        val app = applicationContext as HvnixoApplication
        app.startTelemetryIfNeeded()
        val lctx = locCtx()
        startForeground(
            NOTIFICATION_ID,
            buildNotification(
                title = lctx.getString(R.string.notif_assistant_title),
                body = lctx.getString(R.string.notif_assistant_body),
                isActive = GamingSessionStateHolder.state.value.isActive
            )
        )
        GamingSessionStateHolder.update { it.copy(serviceRunning = true) }
        serviceScope.launch(Dispatchers.IO) {
            val settings = app.repository.getSettingsOnce()
            currentSettings = settings
            GamingSessionStateHolder.keepGameAssistantRunningCached = settings.keepGameAssistantRunning
            if (!settings.sidebarEnabled &&
                !settings.fpsOverlayEnabled &&
                !settings.telemetryHudEnabled &&
                !settings.aimCrosshairEnabled &&
                !floatingMiniWindowController.isOpen
            ) {
                launch(Dispatchers.Main) { stopCompletely() }
                return@launch
            }
            GamingSessionStateHolder.update {
                it.copy(
                    serviceRunning = true,
                    sidebarStandbyActive = settings.sidebarEnabled
                )
            }
            launch(Dispatchers.Main) {
                syncEdgeHandleOverlay(settings)
                syncFpsOverlayFromSettings(settings)
                syncExtraOverlaysFromSettings(settings)
                val updatedLctx = locCtx()
                if (!GamingSessionStateHolder.state.value.isActive) {
                    updateNotification(
                        title = updatedLctx.getString(R.string.notif_assistant_title),
                        body = updatedLctx.getString(R.string.notif_assistant_body),
                        isActive = false
                    )
                }
            }
        }
    }

    private fun startGamingSession(gamePkg: String?, gameName: String?) {
        val app = applicationContext as HvnixoApplication
        app.startTelemetryIfNeeded()
        val lctx = locCtx()
        startForeground(
            NOTIFICATION_ID,
            buildNotification(
                title = lctx.getString(R.string.app_title),
                body = lctx.getString(R.string.notif_starting_opt),
                isActive = true
            )
        )
        GamingSessionStateHolder.update { it.copy(serviceRunning = true) }

        serviceScope.launch(Dispatchers.IO) {
            val settings = app.repository.getSettingsOnce()
            currentSettings = settings

            val profile = gamePkg?.let { app.repository.getGameProfileOnce(it) }
            val effectiveSettings = if (profile != null) {
                settings.copy(
                    performanceProfile = profile.performanceProfile,
                    esportsModeEnabled = profile.esportsMode,
                    blockNotifications = profile.blockNotifications,
                    blockFloatingNotifications = profile.blockFloatingNotifications,
                    hideNotificationPreviews = profile.hideNotificationPreviews,
                    silenceCalls = profile.silenceCalls,
                    brightnessLockEnabled = profile.brightnessLockEnabled,
                    lockedBrightnessPercent = profile.lockedBrightnessPercent,
                    disableAutoBrightness = profile.disableAutoBrightness,
                    lockRotation = profile.lockRotation,
                    lockNavigationGestures = profile.lockNavigationGestures,
                    mistouchProtection = profile.mistouchProtection,
                    edgeTouchGuard = profile.edgeTouchGuard,
                    threeFingerGuard = profile.threeFingerGuard,
                    eyeComfortEnabled = profile.eyeComfortEnabled,
                    colorProfile = profile.colorProfile,
                    soundProfile = profile.soundProfile,
                    headphoneSpatialMode = profile.headphoneMode
                )
            } else {
                settings
            }

            if (!app.repository.getSystemRestoreSnapshot().hasSnapshot) {
                val snap = app.systemSettingsController.captureCurrentSnapshot()
                app.repository.saveSystemRestoreSnapshot(snap)
            }
            app.systemSettingsController.applyGamingSettings(effectiveSettings)
            if (settings.autoBoostOnGameLaunch) {
                app.gameBoosterEngine.runBoost(
                    reason = gameName?.let { "Launch: $it" } ?: "Session Start",
                    targetGamePackage = gamePkg
                )
            }
            app.telemetryMonitor.refreshNow()
            val tel = app.telemetryMonitor.telemetry.value

            val activeVoiceParams = if (profile != null && profile.voicePreset != VoiceEffectPreset.ORIGINAL) {
                VoiceDspParams(
                    preset = profile.voicePreset,
                    intensity = profile.voiceIntensity,
                    pitchSemitones = profile.voicePitchSemitones,
                    echoMix = profile.voiceEchoMix,
                    reverbMix = profile.voiceReverbMix,
                    modulation = profile.voiceModulation,
                    wetDryMix = profile.voiceWetDryMix
                )
            } else {
                settings.toVoiceDspParams()
            }
            app.voiceChangerEngine.updateLiveDspParams(activeVoiceParams)

            val resolvedName = gameName ?: profile?.displayName ?: "Universal Focus"
            GamingSessionStateHolder.update {
                it.copy(
                    isActive = true,
                    sidebarStandbyActive = settings.sidebarEnabled,
                    startedAtMs = System.currentTimeMillis(),
                    elapsedSeconds = 0L,
                    activeGamePackage = gamePkg,
                    activeGameName = resolvedName,
                    activePerformanceProfile = effectiveSettings.performanceProfile,
                    activeVoicePreset = activeVoiceParams.preset,
                    esportsActive = effectiveSettings.esportsModeEnabled,
                    blockedNotificationsCount = 0,
                    peakTempC = tel.batteryTempC,
                    startBatteryPct = tel.batteryPercent,
                    statusNotice = null
                )
            }

            if (profile != null) {
                app.repository.upsertGameProfile(
                    profile.copy(lastPlayedAt = System.currentTimeMillis())
                )
            }

            launch(Dispatchers.Main) {
                syncEdgeHandleOverlay(effectiveSettings)
                syncFpsOverlayFromSettings(settings)
                syncExtraOverlaysFromSettings(settings)
                requestTileRefresh()
            }
        }

        startTimerLoop()
    }

    private fun startTimerLoop() {
        val app = applicationContext as HvnixoApplication
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            var tick = 0
            while (isActive && GamingSessionStateHolder.state.value.isActive) {
                delay(1000L)
                tick++
                val current = GamingSessionStateHolder.state.value
                val elapsed = ((System.currentTimeMillis() - current.startedAtMs) / 1000L)
                    .coerceAtLeast(0L)
                val tel = app.telemetryMonitor.telemetry.value
                val peak = maxOf(current.peakTempC, tel.batteryTempC)
                val nextCountdown = current.gamingCountdownRemainingSec?.let { rem ->
                    (rem - 1L).coerceAtLeast(0L)
                }
                val countdownDoneNotice = if (nextCountdown == 0L && current.gamingCountdownRemainingSec == 1L) {
                    "Gaming break timer reached — consider resting your eyes."
                } else {
                    current.statusNotice
                }
                GamingSessionStateHolder.update {
                    it.copy(
                        elapsedSeconds = elapsed,
                        peakTempC = peak,
                        gamingCountdownRemainingSec = if (nextCountdown == 0L) null else nextCountdown,
                        statusNotice = countdownDoneNotice
                    )
                }

                if (tick % 3 == 0) {
                    val mins = elapsed / 60
                    val secs = elapsed % 60
                    val lctx = locCtx()
                    val (thermWarn, battWarn, _) = app.smartGamePriorityEngine.evaluateProtectionWarnings(tel)
                    val extraNote = thermWarn ?: battWarn ?: lctx.getString(R.string.notif_focus_active)
                    val titlePrefix = if (current.beastModeActive) "HVNIXO ♥ BEAST" else lctx.getString(R.string.tile_game_mode_label)
                    updateNotification(
                        title = "$titlePrefix • ${current.activeGameName}",
                        body = "%02d:%02d • %s".format(Locale.US, mins, secs, extraNote),
                        isActive = true
                    )
                    if (currentSettings.autoDetectForegroundGames &&
                        PermissionHelper.hasUsageStatsPermission(applicationContext)
                    ) {
                        checkForegroundGameSwitch(app)
                    }
                }
            }
        }
    }

    private suspend fun checkForegroundGameSwitch(app: HvnixoApplication) {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val now = System.currentTimeMillis()
        val events = runCatching { usm.queryEvents(now - 6000L, now) }.getOrNull() ?: return
        var latestPkg: String? = null
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                latestPkg = event.packageName
            }
        }
        if (latestPkg != null &&
            latestPkg != packageName &&
            latestPkg != GamingSessionStateHolder.state.value.activeGamePackage
        ) {
            val matchedProfile = app.repository.getGameProfileOnce(latestPkg)
            if (matchedProfile != null) {
                val merged = currentSettings.copy(
                    performanceProfile = matchedProfile.performanceProfile,
                    esportsModeEnabled = matchedProfile.esportsMode,
                    blockNotifications = matchedProfile.blockNotifications,
                    blockFloatingNotifications = matchedProfile.blockFloatingNotifications,
                    silenceCalls = matchedProfile.silenceCalls,
                    brightnessLockEnabled = matchedProfile.brightnessLockEnabled,
                    lockedBrightnessPercent = matchedProfile.lockedBrightnessPercent,
                    disableAutoBrightness = matchedProfile.disableAutoBrightness,
                    lockRotation = matchedProfile.lockRotation
                )
                app.systemSettingsController.applyGamingSettings(merged)
                if (currentSettings.autoBoostOnGameLaunch) {
                    app.gameBoosterEngine.runBoost(
                        reason = "Auto-Detect: ${matchedProfile.displayName}",
                        targetGamePackage = matchedProfile.packageName
                    )
                }
                val gameVoiceParams = if (matchedProfile.voicePreset != VoiceEffectPreset.ORIGINAL) {
                    VoiceDspParams(
                        preset = matchedProfile.voicePreset,
                        intensity = matchedProfile.voiceIntensity,
                        pitchSemitones = matchedProfile.voicePitchSemitones,
                        echoMix = matchedProfile.voiceEchoMix,
                        reverbMix = matchedProfile.voiceReverbMix,
                        modulation = matchedProfile.voiceModulation,
                        wetDryMix = matchedProfile.voiceWetDryMix
                    )
                } else {
                    currentSettings.toVoiceDspParams()
                }
                app.voiceChangerEngine.updateLiveDspParams(gameVoiceParams)
                GamingSessionStateHolder.update {
                    it.copy(
                        activeGamePackage = matchedProfile.packageName,
                        activeGameName = matchedProfile.displayName,
                        activePerformanceProfile = matchedProfile.performanceProfile,
                        activeVoicePreset = gameVoiceParams.preset,
                        esportsActive = matchedProfile.esportsMode
                    )
                }
            }
        }
    }

    private fun stopGamingSessionAndMaybeKeepSidebar() {
        val app = applicationContext as HvnixoApplication
        val snapshotState = GamingSessionStateHolder.state.value
        timerJob?.cancel()
        removeTouchShield()

        serviceScope.launch(Dispatchers.IO) {
            val sysSnapshot = app.repository.getSystemRestoreSnapshot()
            app.systemSettingsController.restoreFromSnapshot(sysSnapshot)
            app.repository.clearSystemRestoreSnapshot()

            if (snapshotState.isActive && snapshotState.startedAtMs > 0L) {
                val endedAt = System.currentTimeMillis()
                val duration = (endedAt - snapshotState.startedAtMs).coerceAtLeast(1000L)
                val endBat = app.telemetryMonitor.telemetry.value.batteryPercent
                app.repository.recordSessionLog(
                    SessionLogEntity(
                        gamePackageName = snapshotState.activeGamePackage,
                        gameName = snapshotState.activeGameName,
                        startedAt = snapshotState.startedAtMs,
                        endedAt = endedAt,
                        durationMs = duration,
                        peakTempC = snapshotState.peakTempC,
                        startBatteryPct = snapshotState.startBatteryPct,
                        endBatteryPct = endBat,
                        esportsUsed = snapshotState.esportsActive
                    )
                )
                snapshotState.activeGamePackage?.let { pkg ->
                    app.repository.getGameProfileOnce(pkg)?.let { existing ->
                        app.repository.upsertGameProfile(
                            existing.copy(totalPlayTimeMs = existing.totalPlayTimeMs + duration)
                        )
                    }
                }
            }

            val settings = app.repository.getSettingsOnce()
            val prevProfile = snapshotState.preBeastPerformanceProfile
            if (settings.autoRestoreProfileOnExit && prevProfile != null) {
                app.repository.updateSettings { it.copy(performanceProfile = prevProfile) }
                currentSettings = app.repository.getSettingsOnce()
            } else {
                currentSettings = settings
            }

            val allowBg = GamingSessionStateHolder.isAppInForeground || currentSettings.keepGameAssistantRunning
            val keepSidebar = (currentSettings.sidebarEnabled ||
                currentSettings.fpsOverlayEnabled ||
                currentSettings.telemetryHudEnabled ||
                currentSettings.aimCrosshairEnabled ||
                floatingMiniWindowController.isOpen) &&
                PermissionHelper.hasOverlayPermission(applicationContext) &&
                allowBg

            GamingSessionStateHolder.update {
                it.copy(
                    isActive = false,
                    beastModeActive = false,
                    preBeastPerformanceProfile = null,
                    beastActivatedAtMs = 0L,
                    gamingCountdownRemainingSec = null,
                    sidebarStandbyActive = keepSidebar && currentSettings.sidebarEnabled,
                    serviceRunning = keepSidebar,
                    elapsedSeconds = 0L,
                    touchShieldActive = false,
                    statusNotice = "System settings restored"
                )
            }

            launch(Dispatchers.Main) {
                requestTileRefresh()
                if (keepSidebar) {
                    app.telemetryMonitor.setMonitoringCadence(assistantBackdropView != null)
                    syncEdgeHandleOverlay(currentSettings)
                    syncFpsOverlayFromSettings(currentSettings)
                    syncExtraOverlaysFromSettings(currentSettings)
                    val lctx = locCtx()
                    updateNotification(
                        title = lctx.getString(R.string.notif_assistant_title),
                        body = lctx.getString(R.string.notif_restored_body),
                        isActive = false
                    )
                } else {
                    stopCompletely()
                }
            }
        }
    }

    private fun stopCompletely() {
        mainHandler.removeCallbacksAndMessages(null)
        removeAllOverlays()
        timerJob?.cancel()
        panelTelemetryJob?.cancel()
        settingsObserverJob?.cancel()
        (applicationContext as? HvnixoApplication)?.stopBackgroundMonitoring()
        GamingSessionStateHolder.update {
            it.copy(
                isActive = false,
                beastModeActive = false,
                preBeastPerformanceProfile = null,
                beastActivatedAtMs = 0L,
                gamingCountdownRemainingSec = null,
                sidebarStandbyActive = false,
                serviceRunning = false,
                overlayShowing = false,
                assistantExpanded = false,
                touchShieldActive = false,
                fpsOverlayActive = false,
                telemetryHudActive = false,
                aimCrosshairActive = false,
                floatingMiniAppOpen = false,
                floatingMiniAppMinimized = false,
                floatingMiniAppName = null,
                activeFloatingPackages = emptyList()
            )
        }
        requestTileRefresh()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private suspend fun refreshOverlayFromSettings() {
        val app = applicationContext as HvnixoApplication
        currentSettings = app.repository.getSettingsOnce()
        val s = GamingSessionStateHolder.state.value
        if (!currentSettings.sidebarEnabled &&
            !currentSettings.fpsOverlayEnabled &&
            !currentSettings.telemetryHudEnabled &&
            !currentSettings.aimCrosshairEnabled &&
            !floatingMiniWindowController.isOpen &&
            !s.isActive
        ) {
            stopCompletely()
            return
        }
        val wasAssistantOpen = assistantBackdropView != null
        syncEdgeHandleOverlay(currentSettings)
        syncFpsOverlayFromSettings(currentSettings)
        syncExtraOverlaysFromSettings(currentSettings)
        if (!s.isActive && (s.sidebarStandbyActive || s.serviceRunning)) {
            val lctx = locCtx()
            updateNotification(
                title = lctx.getString(R.string.notif_assistant_title),
                body = lctx.getString(R.string.notif_assistant_body),
                isActive = false
            )
        }
        if (wasAssistantOpen && currentSettings.sidebarEnabled && Settings.canDrawOverlays(this)) {
            removeAssistantPanel()
            showAssistantPanel()
        }
    }

    private fun syncFpsOverlayFromSettings(settings: GlobalSettingsState) {
        if (!::fpsOverlayController.isInitialized) return
        if (settings.fpsOverlayEnabled && Settings.canDrawOverlays(this)) {
            val app = applicationContext as HvnixoApplication
            fpsOverlayController.show(settings.fpsOverlayX, settings.fpsOverlayY) { xDp, yDp ->
                serviceScope.launch(Dispatchers.IO) {
                    app.repository.updateSettings {
                        it.copy(fpsOverlayX = xDp, fpsOverlayY = yDp)
                    }
                }
            }
        } else {
            fpsOverlayController.hide(stopSampling = !GamingSessionStateHolder.isAppInForeground && !settings.telemetryHudEnabled)
        }
    }

    private fun syncExtraOverlaysFromSettings(settings: GlobalSettingsState) {
        val hasOverlay = Settings.canDrawOverlays(this)
        if (::telemetryHudOverlayController.isInitialized) {
            if (settings.telemetryHudEnabled && hasOverlay) {
                telemetryHudOverlayController.show()
            } else {
                telemetryHudOverlayController.hide(stopFpsIfAllowed = !GamingSessionStateHolder.isAppInForeground && !settings.fpsOverlayEnabled)
            }
        }
        if (::aimCrosshairOverlayController.isInitialized) {
            if (settings.aimCrosshairEnabled && hasOverlay) {
                aimCrosshairOverlayController.show(
                    style = settings.aimCrosshairStyle,
                    colorHex = settings.aimCrosshairColorHex,
                    sizeDp = settings.aimCrosshairSizeDp
                )
            } else {
                aimCrosshairOverlayController.hide()
            }
        }
    }

    private fun handleSetFpsOverlay(enabled: Boolean) {
        if (!enabled) {
            if (::fpsOverlayController.isInitialized) {
                fpsOverlayController.hide(stopSampling = !GamingSessionStateHolder.isAppInForeground && !currentSettings.telemetryHudEnabled)
            }
            val s = GamingSessionStateHolder.state.value
            if (!s.isActive && !currentSettings.sidebarEnabled && !currentSettings.telemetryHudEnabled &&
                !currentSettings.aimCrosshairEnabled && !floatingMiniWindowController.isOpen
            ) {
                stopCompletely()
            }
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            stopCompletely()
            return
        }
        val app = applicationContext as HvnixoApplication
        app.startTelemetryIfNeeded()
        val lctx = locCtx()
        startForeground(
            NOTIFICATION_ID,
            buildNotification(
                title = lctx.getString(R.string.notif_fps_title),
                body = lctx.getString(R.string.notif_fps_body),
                isActive = GamingSessionStateHolder.state.value.isActive
            )
        )
        GamingSessionStateHolder.update { it.copy(serviceRunning = true) }
        serviceScope.launch(Dispatchers.IO) {
            val settings = app.repository.getSettingsOnce()
            currentSettings = settings
            launch(Dispatchers.Main) {
                syncFpsOverlayFromSettings(settings.copy(fpsOverlayEnabled = true))
                if (settings.sidebarEnabled) syncEdgeHandleOverlay(settings)
            }
        }
    }

    private fun handleSetTelemetryHud(enabled: Boolean) {
        if (!enabled) {
            if (::telemetryHudOverlayController.isInitialized) {
                telemetryHudOverlayController.hide(stopFpsIfAllowed = !GamingSessionStateHolder.isAppInForeground && !currentSettings.fpsOverlayEnabled)
            }
            val s = GamingSessionStateHolder.state.value
            if (!s.isActive && !currentSettings.sidebarEnabled && !currentSettings.fpsOverlayEnabled &&
                !currentSettings.aimCrosshairEnabled && !floatingMiniWindowController.isOpen
            ) {
                stopCompletely()
            }
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            stopCompletely()
            return
        }
        val app = applicationContext as HvnixoApplication
        app.startTelemetryIfNeeded()
        val lctx = locCtx()
        startForeground(
            NOTIFICATION_ID,
            buildNotification(
                title = "HVNIXO Hardware Telemetry HUD",
                body = "Live CPU, GPU, RAM & FPS overlay active",
                isActive = GamingSessionStateHolder.state.value.isActive
            )
        )
        GamingSessionStateHolder.update { it.copy(serviceRunning = true) }
        serviceScope.launch(Dispatchers.IO) {
            val settings = app.repository.getSettingsOnce()
            currentSettings = settings
            launch(Dispatchers.Main) {
                if (::telemetryHudOverlayController.isInitialized) telemetryHudOverlayController.show()
                if (settings.sidebarEnabled) syncEdgeHandleOverlay(settings)
            }
        }
    }

    private fun handleSetAimCrosshair(enabled: Boolean) {
        if (!enabled) {
            if (::aimCrosshairOverlayController.isInitialized) {
                aimCrosshairOverlayController.hide()
            }
            val s = GamingSessionStateHolder.state.value
            if (!s.isActive && !currentSettings.sidebarEnabled && !currentSettings.fpsOverlayEnabled &&
                !currentSettings.telemetryHudEnabled && !floatingMiniWindowController.isOpen
            ) {
                stopCompletely()
            }
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            stopCompletely()
            return
        }
        val app = applicationContext as HvnixoApplication
        val lctx = locCtx()
        startForeground(
            NOTIFICATION_ID,
            buildNotification(
                title = lctx.getString(R.string.notif_assistant_title),
                body = "Aim Crosshair Reticle active",
                isActive = GamingSessionStateHolder.state.value.isActive
            )
        )
        GamingSessionStateHolder.update { it.copy(serviceRunning = true) }
        serviceScope.launch(Dispatchers.IO) {
            val settings = app.repository.getSettingsOnce()
            currentSettings = settings
            launch(Dispatchers.Main) {
                if (::aimCrosshairOverlayController.isInitialized) {
                    aimCrosshairOverlayController.show(
                        style = settings.aimCrosshairStyle,
                        colorHex = settings.aimCrosshairColorHex,
                        sizeDp = settings.aimCrosshairSizeDp
                    )
                }
                if (settings.sidebarEnabled) syncEdgeHandleOverlay(settings)
            }
        }
    }

    private fun handleOpenFloatingDock(appName: String?, packageName: String?) {
        if (!Settings.canDrawOverlays(this)) return
        val app = applicationContext as HvnixoApplication
        app.startTelemetryIfNeeded()
        val lctx = locCtx()
        val title = appName?.takeIf { it.isNotBlank() } ?: "Floating Apps"
        startForeground(
            NOTIFICATION_ID,
            buildNotification(
                title = "${lctx.getString(R.string.notif_dual_window_title)} • $title",
                body = lctx.getString(R.string.notif_dual_window_body),
                isActive = GamingSessionStateHolder.state.value.isActive
            )
        )
        GamingSessionStateHolder.update { it.copy(serviceRunning = true) }
        serviceScope.launch(Dispatchers.IO) {
            val s = app.repository.getSettingsOnce()
            currentSettings = s
            val config = com.example.system.FloatingWindowBoundsConfig(
                xDp = s.floatingWindowX,
                yDp = s.floatingWindowY,
                widthDp = s.floatingWindowWidthDp,
                heightDp = s.floatingWindowHeightDp,
                opacity = s.floatingWindowOpacity,
                preferSplitScreen = s.floatingPreferSplitScreen
            )
            launch(Dispatchers.Main) {
                floatingMiniWindowController.openDock(
                    focusAppName = appName,
                    focusPackageName = packageName,
                    config = config
                )
            }
        }
    }

    private fun syncEdgeHandleOverlay(settings: GlobalSettingsState) {
        if (!settings.sidebarEnabled || !Settings.canDrawOverlays(this)) {
            removeEdgeHandle()
            removeAssistantPanel()
            GamingSessionStateHolder.update { it.copy(overlayShowing = false) }
            return
        }

        removeEdgeHandle()
        val wm = windowManager ?: return

        val handleWidthDp = (16f * settings.sidebarSizeScale * settings.sidebarActivationWidthScale)
            .roundToInt()
            .coerceIn(12, 42)
        val handleHeightDp = (92f * settings.sidebarSizeScale).roundToInt().coerceIn(64, 156)
        val containerWidthPx = dpToPx(handleWidthDp + 10)
        val containerHeightPx = dpToPx(handleHeightDp)

        val container = FrameLayout(this).apply {
            alpha = settings.sidebarOpacity.coerceIn(0.3f, 1.0f)
        }

        val isBeastActive = GamingSessionStateHolder.state.value.beastModeActive
        val handleNeonHex = if (isBeastActive) "#FF1E3C" else settings.sidebarNeonColor.hex
        val pillBackground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(14).toFloat()
            setColor(Color.parseColor("#D80A0D16"))
            setStroke(dpToPx(if (isBeastActive) 2 else 1), Color.parseColor(handleNeonHex))
        }
        val pill = View(this).apply {
            background = pillBackground
        }
        val innerBar = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(4).toFloat()
                setColor(Color.parseColor(handleNeonHex))
            }
        }
        val pillLp = FrameLayout.LayoutParams(
            dpToPx((7f * settings.sidebarSizeScale).roundToInt().coerceIn(5, 12)),
            containerHeightPx - dpToPx(14),
            if (settings.sidebarSide == SidebarSide.LEFT) Gravity.START or Gravity.CENTER_VERTICAL
            else Gravity.END or Gravity.CENTER_VERTICAL
        )
        val innerLp = FrameLayout.LayoutParams(
            dpToPx(2),
            containerHeightPx / 2,
            if (settings.sidebarSide == SidebarSide.LEFT) Gravity.START or Gravity.CENTER_VERTICAL
            else Gravity.END or Gravity.CENTER_VERTICAL
        ).apply {
            if (settings.sidebarSide == SidebarSide.LEFT) marginStart = dpToPx(2)
            else marginEnd = dpToPx(2)
        }
        container.addView(pill, pillLp)
        container.addView(innerBar, innerLp)

        val metrics = resources.displayMetrics
        val screenWidth = metrics.widthPixels
        val screenHeight = metrics.heightPixels
        val initialX = if (settings.sidebarSide == SidebarSide.LEFT) 0 else screenWidth - containerWidthPx
        val initialY = ((settings.sidebarVerticalBias - 0.12f) * (screenHeight - containerHeightPx - dpToPx(120)))
            .roundToInt()
            .coerceIn(dpToPx(48), (screenHeight - containerHeightPx - dpToPx(48)).coerceAtLeast(dpToPx(48)))

        val layoutParams = WindowManager.LayoutParams(
            containerWidthPx,
            containerHeightPx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }

        val swipeThresholdPx = dpToPx((44f * (1.25f - settings.sidebarSensitivity)).roundToInt().coerceIn(16, 64))
        var downRawX = 0f
        var downRawY = 0f
        var startWinX = initialX
        var startWinY = initialY
        var isRepositionDrag = false
        var triggeredPanelOpen = false

        val longPressRunnable = Runnable {
            isRepositionDrag = true
            vibrateSubtly()
            pillBackground.setColor(Color.parseColor("#0284C7"))
        }

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startWinX = layoutParams.x
                    startWinY = layoutParams.y
                    isRepositionDrag = false
                    triggeredPanelOpen = false
                    mainHandler.postDelayed(longPressRunnable, 240L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isRepositionDrag && abs(dy) > dpToPx(18) && abs(dy) > abs(dx)) {
                        // Immediate vertical drag also enters reposition mode cleanly
                        mainHandler.removeCallbacks(longPressRunnable)
                        isRepositionDrag = true
                        pillBackground.setColor(Color.parseColor("#0284C7"))
                    }

                    if (isRepositionDrag) {
                        layoutParams.x = (startWinX + dx.roundToInt())
                            .coerceIn(0, (screenWidth - containerWidthPx).coerceAtLeast(0))
                        layoutParams.y = (startWinY + dy.roundToInt())
                            .coerceIn(dpToPx(36), (screenHeight - containerHeightPx - dpToPx(36)).coerceAtLeast(dpToPx(36)))
                        runCatching { wm.updateViewLayout(container, layoutParams) }
                    } else if (!triggeredPanelOpen) {
                        val inwardDx = if (settings.sidebarSide == SidebarSide.LEFT) dx else -dx
                        if (inwardDx >= swipeThresholdPx) {
                            mainHandler.removeCallbacks(longPressRunnable)
                            triggeredPanelOpen = true
                            // Open ONLY the compact floating overlay — NEVER MainActivity
                            toggleAssistantInternal()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (isRepositionDrag) {
                        val newSide = if (event.rawX < screenWidth / 2f) SidebarSide.LEFT else SidebarSide.RIGHT
                        val snapX = if (newSide == SidebarSide.LEFT) 0 else (screenWidth - containerWidthPx).coerceAtLeast(0)
                        layoutParams.x = snapX
                        runCatching { wm.updateViewLayout(container, layoutParams) }

                        val availableRange = (screenHeight - containerHeightPx - dpToPx(120)).coerceAtLeast(1)
                        val newBias = ((layoutParams.y.toFloat() / availableRange) + 0.12f).coerceIn(0.15f, 0.85f)
                        val app = applicationContext as HvnixoApplication
                        serviceScope.launch(Dispatchers.IO) {
                            app.repository.updateSettings {
                                it.copy(sidebarSide = newSide, sidebarVerticalBias = newBias)
                            }
                        }
                    } else if (!triggeredPanelOpen &&
                        abs(event.rawX - downRawX) < dpToPx(12) &&
                        abs(event.rawY - downRawY) < dpToPx(12)
                    ) {
                        // Tap opens ONLY the compact floating overlay — NEVER MainActivity
                        toggleAssistantInternal()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, layoutParams)
            edgeHandleView = container
            GamingSessionStateHolder.update { it.copy(overlayShowing = true) }
        }
    }

    private fun toggleAssistantInternal() {
        if (!Settings.canDrawOverlays(this)) return
        if (assistantBackdropView != null) {
            removeAssistantPanel()
            return
        }
        showAssistantPanel()
    }

    private fun toggleBeastModeInternal() {
        val next = !GamingSessionStateHolder.state.value.beastModeActive
        setBeastModeInternal(next)
    }

    private fun setBeastModeInternal(enabled: Boolean) {
        val app = applicationContext as HvnixoApplication
        vibrateSubtly()
        if (enabled) {
            val prevProfile = GamingSessionStateHolder.state.value.preBeastPerformanceProfile
                ?: currentSettings.performanceProfile
            GamingSessionStateHolder.update {
                it.copy(
                    beastModeActive = true,
                    preBeastPerformanceProfile = prevProfile,
                    beastActivatedAtMs = System.currentTimeMillis(),
                    activePerformanceProfile = com.example.data.db.PerformanceProfile.PERFORMANCE,
                    esportsActive = true,
                    statusNotice = "♥ BEAST MODE ACTIVATED"
                )
            }
            if (!GamingSessionStateHolder.state.value.isActive) {
                startGamingSession(null, null)
            }
            serviceScope.launch(Dispatchers.IO) {
                app.repository.updateSettings {
                    it.copy(
                        performanceProfile = com.example.data.db.PerformanceProfile.PERFORMANCE,
                        esportsModeEnabled = true,
                        prioritizeResponsiveness = true,
                        blockNotifications = true,
                        blockFloatingNotifications = true
                    )
                }
                val updated = app.repository.getSettingsOnce()
                currentSettings = updated
                app.systemSettingsController.applyGamingSettings(updated)
                val s = GamingSessionStateHolder.state.value
                val report = app.smartGamePriorityEngine.runPriorityOptimization(
                    activeGamePackage = s.activeGamePackage,
                    activeGameName = s.activeGameName,
                    beastModeActive = true
                )
                GamingSessionStateHolder.update {
                    it.copy(lastPriorityNote = report.statusSummary)
                }
                launch(Dispatchers.Main) {
                    syncEdgeHandleOverlay(updated)
                    requestTileRefresh()
                }
            }
        } else {
            val savedPrev = GamingSessionStateHolder.state.value.preBeastPerformanceProfile
                ?: com.example.data.db.PerformanceProfile.BALANCED
            val targetProfile = if (currentSettings.autoRestoreProfileOnExit) {
                savedPrev
            } else {
                currentSettings.performanceProfile
            }
            GamingSessionStateHolder.update {
                it.copy(
                    beastModeActive = false,
                    beastActivatedAtMs = 0L,
                    activePerformanceProfile = targetProfile,
                    esportsActive = false,
                    lastPriorityNote = "Beast Mode disabled — lightweight monitoring restored",
                    statusNotice = "Beast Mode deactivated"
                )
            }
            serviceScope.launch(Dispatchers.IO) {
                app.repository.updateSettings {
                    it.copy(
                        performanceProfile = targetProfile,
                        esportsModeEnabled = false
                    )
                }
                val updated = app.repository.getSettingsOnce()
                currentSettings = updated
                launch(Dispatchers.Main) {
                    app.telemetryMonitor.setMonitoringCadence(assistantBackdropView != null)
                    syncEdgeHandleOverlay(updated)
                    requestTileRefresh()
                }
            }
        }
    }

    private fun showAssistantPanel() {
        val wm = windowManager ?: return
        val app = applicationContext as HvnixoApplication
        app.startTelemetryIfNeeded()
        app.telemetryMonitor.setMonitoringCadence(true)

        val callbacks = object : BeastSidebarCallbacks {
            override fun getSettings(): GlobalSettingsState = currentSettings

            override fun updateSettingsAsync(
                transform: (GlobalSettingsState) -> GlobalSettingsState,
                onDone: (GlobalSettingsState) -> Unit
            ) {
                serviceScope.launch(Dispatchers.IO) {
                    app.repository.updateSettings(transform)
                    val updated = app.repository.getSettingsOnce()
                    currentSettings = updated
                    launch(Dispatchers.Main) { onDone(updated) }
                }
            }

            override fun onDismiss() = removeAssistantPanel()

            override fun onToggleBeastMode() = toggleBeastModeInternal()

            override fun onSelectPerformanceProfile(profile: com.example.data.db.PerformanceProfile) {
                val turnOffBeast = profile != com.example.data.db.PerformanceProfile.PERFORMANCE &&
                    GamingSessionStateHolder.state.value.beastModeActive
                GamingSessionStateHolder.update {
                    it.copy(
                        activePerformanceProfile = profile,
                        beastModeActive = if (turnOffBeast) false else it.beastModeActive,
                        esportsActive = profile == com.example.data.db.PerformanceProfile.PERFORMANCE
                    )
                }
                serviceScope.launch(Dispatchers.IO) {
                    app.repository.updateSettings { it.copy(performanceProfile = profile) }
                    val updated = app.repository.getSettingsOnce()
                    currentSettings = updated
                    val s = GamingSessionStateHolder.state.value
                    val rep = app.smartGamePriorityEngine.runPriorityOptimization(
                        activeGamePackage = s.activeGamePackage,
                        activeGameName = s.activeGameName,
                        beastModeActive = s.beastModeActive || profile == com.example.data.db.PerformanceProfile.PERFORMANCE
                    )
                    GamingSessionStateHolder.update { it.copy(lastPriorityNote = rep.statusSummary) }
                    launch(Dispatchers.Main) { syncEdgeHandleOverlay(updated) }
                }
            }

            override fun onToggleSessionOnOff() {
                if (GamingSessionStateHolder.state.value.isActive) {
                    stopGamingSessionAndMaybeKeepSidebar()
                    removeAssistantPanel()
                } else {
                    startGamingSession(null, null)
                }
            }

            override fun onToggleTouchShield() = toggleTouchShieldInternal()

            override fun onOpenFloatingApps() {
                removeAssistantPanel()
                showFloatingAppsLauncherPanel()
            }

            override fun onOpenVoiceChanger() {
                removeAssistantPanel()
                showCompactVoicePanel()
            }

            override fun onToggleTelemetryHud(enabled: Boolean) {
                serviceScope.launch(Dispatchers.IO) {
                    app.repository.updateSettings { it.copy(telemetryHudEnabled = enabled) }
                    val updated = app.repository.getSettingsOnce()
                    currentSettings = updated
                    launch(Dispatchers.Main) { syncExtraOverlaysFromSettings(updated) }
                }
            }

            override fun onToggleFpsOverlay(enabled: Boolean) {
                serviceScope.launch(Dispatchers.IO) {
                    app.repository.updateSettings { it.copy(fpsOverlayEnabled = enabled) }
                    val updated = app.repository.getSettingsOnce()
                    currentSettings = updated
                    launch(Dispatchers.Main) { syncFpsOverlayFromSettings(updated) }
                }
            }

            override fun onToggleAimCrosshair(enabled: Boolean) {
                serviceScope.launch(Dispatchers.IO) {
                    app.repository.updateSettings { it.copy(aimCrosshairEnabled = enabled) }
                    val updated = app.repository.getSettingsOnce()
                    currentSettings = updated
                    launch(Dispatchers.Main) { syncExtraOverlaysFromSettings(updated) }
                }
            }

            override fun onStartGameWithProfile(packageName: String, displayName: String) {
                startGamingSession(packageName, displayName)
            }

            override fun onStopAllOverlays() {
                HvnixoLifecycleController.stopEverything(applicationContext)
            }

            override fun onSetCountdownMinutes(minutes: Int?) {
                GamingSessionStateHolder.update {
                    it.copy(gamingCountdownRemainingSec = minutes?.times(60L))
                }
            }
        }

        val (backdrop, liveJob) = BeastSidebarOverlayBuilder.build(
            context = this,
            app = app,
            scope = serviceScope,
            callbacks = callbacks
        )
        panelTelemetryJob?.cancel()
        panelTelemetryJob = liveJob

        val backdropParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        runCatching {
            wm.addView(backdrop, backdropParams)
            assistantBackdropView = backdrop
            GamingSessionStateHolder.update { it.copy(assistantExpanded = true) }
        }
    }

    private fun showFloatingAppsLauncherPanel() {
        val wm = windowManager ?: return
        val app = applicationContext as HvnixoApplication

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#26061224"))
            setOnClickListener { removeAssistantPanel() }
        }
        val panelCard = FloatingAppsOverlayHelper.buildLauncherCard(
            context = this,
            app = app,
            scope = serviceScope,
            settings = currentSettings,
            dockController = floatingMiniWindowController,
            onBackToAssistant = {
                removeAssistantPanel()
                showAssistantPanel()
            },
            onDismissOverlay = { removeAssistantPanel() }
        )

        val side = currentSettings.sidebarSide
        val panelWidth = dpToPx(316)
        val cardLp = FrameLayout.LayoutParams(
            panelWidth,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            (if (side == SidebarSide.LEFT) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
        ).apply {
            val marginSide = dpToPx(14)
            if (side == SidebarSide.LEFT) marginStart = marginSide else marginEnd = marginSide
            topMargin = dpToPx(24)
            bottomMargin = dpToPx(24)
        }
        backdrop.addView(panelCard, cardLp)

        // Omit FLAG_NOT_FOCUSABLE so the Search EditText receives soft keyboard input cleanly
        val backdropParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        runCatching {
            wm.addView(backdrop, backdropParams)
            assistantBackdropView = backdrop
            GamingSessionStateHolder.update { it.copy(assistantExpanded = true) }
        }
    }

    private fun showCompactVoicePanel() {
        val wm = windowManager ?: return
        val app = applicationContext as HvnixoApplication

        val backdrop = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#26061224"))
            setOnClickListener { removeAssistantPanel() }
        }

        val side = currentSettings.sidebarSide
        val panelCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(22).toFloat()
                setColor(Color.parseColor("#FFFFFF"))
                setStroke(dpToPx(1), Color.parseColor("#D0E0FF"))
            }
            elevation = dpToPx(14).toFloat()
        }

        var cardDownX = 0f
        panelCard.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    cardDownX = ev.rawX
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - cardDownX
                    val outwardDx = if (side == SidebarSide.LEFT) -dx else dx
                    if (outwardDx > dpToPx(54)) {
                        removeAssistantPanel()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        // Header: Back to Assistant + Title + Close
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val backBtn = Button(this).apply {
            text = "←"
            setTextColor(Color.parseColor("#1664FF"))
            setBackgroundColor(Color.TRANSPARENT)
            minWidth = dpToPx(34)
            minimumWidth = dpToPx(34)
            setOnClickListener {
                removeAssistantPanel()
                showAssistantPanel()
            }
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleTv = TextView(this).apply {
            text = "🎙 ${locCtx().getString(R.string.assistant_voice_changer)}"
            setTextColor(Color.parseColor("#0B1220"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTypeface(typeface, Typeface.BOLD)
        }
        val scopeTv = TextView(this).apply {
            setTextColor(Color.parseColor("#1664FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        }
        titleCol.addView(titleTv)
        titleCol.addView(scopeTv)

        val closeBtn = Button(this).apply {
            text = "✕"
            setTextColor(Color.parseColor("#475569"))
            setBackgroundColor(Color.TRANSPARENT)
            minWidth = dpToPx(34)
            minimumWidth = dpToPx(34)
            setOnClickListener { removeAssistantPanel() }
        }
        header.addView(backBtn)
        header.addView(titleCol)
        header.addView(closeBtn)
        panelCard.addView(header)

        val statusTv = TextView(this).apply {
            text = "Tap a preset below • Swiping never opens main app"
            setTextColor(Color.parseColor("#475569"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dpToPx(4), 0, dpToPx(6))
        }
        panelCard.addView(statusTv)

        val scroll = ScrollView(this)
        val contentCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        var activeParams = currentSettings.toVoiceDspParams()
        val presetButtons = mutableMapOf<VoiceEffectPreset, Button>()

        val pitchLabel = TextView(this).apply {
            setTextColor(Color.parseColor("#0B1220"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(0, dpToPx(4), 0, 0)
        }
        val pitchSeek = SeekBar(this).apply { max = 24 } // -12 to +12
        val intensityLabel = TextView(this).apply {
            setTextColor(Color.parseColor("#0B1220"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(0, dpToPx(4), 0, 0)
        }
        val intensitySeek = SeekBar(this).apply { max = 100 }

        fun syncOverlayControls(params: VoiceDspParams) {
            activeParams = params
            app.voiceChangerEngine.updateLiveDspParams(params)
            GamingSessionStateHolder.update { it.copy(activeVoicePreset = params.preset) }
            presetButtons.forEach { (preset, btn) ->
                styleChip(btn, preset.displayName.replace(" Voice", ""), params.preset == preset)
            }
            pitchLabel.text = "Pitch: ${if (params.pitchSemitones > 0f) "+" else ""}${params.pitchSemitones.roundToInt()} st"
            pitchSeek.progress = (params.pitchSemitones.roundToInt() + 12).coerceIn(0, 24)
            intensityLabel.text = "Effect Intensity: ${(params.intensity * 100).roundToInt()}%"
            intensitySeek.progress = (params.intensity * 100).roundToInt().coerceIn(0, 100)
        }

        fun persistOverlayVoiceParams(params: VoiceDspParams) {
            val activePkg = GamingSessionStateHolder.state.value.activeGamePackage
            serviceScope.launch(Dispatchers.IO) {
                if (activePkg != null) {
                    val profile = app.repository.getGameProfileOnce(activePkg)
                    if (profile != null) {
                        app.repository.upsertGameProfile(
                            profile.copy(
                                voicePreset = params.preset,
                                voiceIntensity = params.intensity,
                                voicePitchSemitones = params.pitchSemitones,
                                voiceEchoMix = params.echoMix,
                                voiceReverbMix = params.reverbMix,
                                voiceModulation = params.modulation,
                                voiceWetDryMix = params.wetDryMix
                            )
                        )
                        return@launch
                    }
                }
                app.repository.updateSettings {
                    it.copy(
                        voicePreset = params.preset,
                        voiceIntensity = params.intensity,
                        voicePitchSemitones = params.pitchSemitones,
                        voiceEchoMix = params.echoMix,
                        voiceReverbMix = params.reverbMix,
                        voiceModulation = params.modulation,
                        voiceWetDryMix = params.wetDryMix
                    )
                }
                currentSettings = app.repository.getSettingsOnce()
            }
        }

        // Load initial global or per-game params
        val activeGamePkg = GamingSessionStateHolder.state.value.activeGamePackage
        val activeGameTitle = GamingSessionStateHolder.state.value.activeGameName
        scopeTv.text = if (activeGamePkg != null) {
            "Saved for: $activeGameTitle"
        } else {
            "Global / Pre-Game Voice Profile"
        }

        // 8 Presets in 2x4 grid
        EIGHT_VOICE_PRESETS.chunked(2).forEach { pair ->
            val row = createGridRow()
            val leftPreset = pair[0]
            val rightPreset = pair[1]
            val leftBtn = createPanelChip(leftPreset.displayName.replace(" Voice", ""), false) {
                val defaults = defaultVoiceDspParams(leftPreset)
                syncOverlayControls(defaults)
                persistOverlayVoiceParams(defaults)
            }
            val rightBtn = createPanelChip(rightPreset.displayName.replace(" Voice", ""), false) {
                val defaults = defaultVoiceDspParams(rightPreset)
                syncOverlayControls(defaults)
                persistOverlayVoiceParams(defaults)
            }
            presetButtons[leftPreset] = leftBtn
            presetButtons[rightPreset] = rightBtn
            addTwoChips(row, leftBtn, rightBtn)
            contentCol.addView(row)
        }

        // Original (Bypass) chip
        val origBtn = createPanelChip("Natural / Original (Bypass)", false) {
            val defaults = defaultVoiceDspParams(VoiceEffectPreset.ORIGINAL)
            syncOverlayControls(defaults)
            persistOverlayVoiceParams(defaults)
        }
        presetButtons[VoiceEffectPreset.ORIGINAL] = origBtn
        contentCol.addView(
            origBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(36)).apply {
                topMargin = dpToPx(3)
                bottomMargin = dpToPx(4)
            }
        )

        pitchSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) {
                    val updated = activeParams.copy(pitchSemitones = (p - 12).toFloat())
                    syncOverlayControls(updated)
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {
                persistOverlayVoiceParams(activeParams)
            }
        })
        intensitySeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) {
                    val updated = activeParams.copy(intensity = p / 100f)
                    syncOverlayControls(updated)
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {
                persistOverlayVoiceParams(activeParams)
            }
        })
        contentCol.addView(pitchLabel)
        contentCol.addView(pitchSeek)
        contentCol.addView(intensityLabel)
        contentCol.addView(intensitySeek)

        // Audio Test & Preview Controls inside Overlay
        val audioRow1 = createGridRow()
        val rec5Btn = createPanelChip("🎙 5s Test", false) {
            if (!PermissionHelper.hasRecordAudioPermission(this)) {
                statusTv.text = "Grant Microphone permission inside HVNIXO app first"
                return@createPanelChip
            }
            if (app.voiceChangerEngine.state.value.isRecording) {
                app.voiceChangerEngine.stopRecording()
            } else {
                app.voiceChangerEngine.updateLiveDspParams(activeParams)
                app.voiceChangerEngine.startQuick5SecTest(onCompleteAutoPlay = true)
            }
        }
        val playEffectBtn = createPanelChip("▶ Preview", false) {
            val engine = app.voiceChangerEngine
            val vs = engine.state.value
            if (vs.isPlaying) {
                engine.stopPlayback()
            } else if (!vs.hasRecordedSample) {
                if (!PermissionHelper.hasRecordAudioPermission(this)) {
                    statusTv.text = "Grant Microphone permission inside HVNIXO app first"
                } else {
                    engine.updateLiveDspParams(activeParams)
                    engine.startQuick5SecTest(onCompleteAutoPlay = true)
                }
            } else {
                engine.playSample(params = activeParams, compareOriginal = false)
            }
        }
        addTwoChips(audioRow1, rec5Btn, playEffectBtn)
        contentCol.addView(audioRow1)

        val audioRow2 = createGridRow()
        val playOrigBtn = createPanelChip("Original", false) {
            val engine = app.voiceChangerEngine
            if (!engine.state.value.hasRecordedSample) {
                statusTv.text = "Record a 5s sample first"
            } else {
                engine.playSample(params = activeParams, compareOriginal = true)
            }
        }
        val liveMicBtn = createPanelChip("🎧 Live Mic", false) {
            if (!PermissionHelper.hasRecordAudioPermission(this)) {
                statusTv.text = "Grant Microphone permission inside HVNIXO app first"
                return@createPanelChip
            }
            val engine = app.voiceChangerEngine
            if (engine.state.value.isLiveMonitoring) {
                engine.stopLiveMonitor()
            } else {
                engine.startLiveMonitor(activeParams)
            }
        }
        addTwoChips(audioRow2, playOrigBtn, liveMicBtn)
        contentCol.addView(audioRow2)

        scroll.addView(contentCol)
        panelCard.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        // Sync stored params asynchronously & start status watcher
        serviceScope.launch(Dispatchers.IO) {
            val loaded = if (activeGamePkg != null) {
                val p = app.repository.getGameProfileOnce(activeGamePkg)
                if (p != null) {
                    VoiceDspParams(
                        preset = p.voicePreset,
                        intensity = p.voiceIntensity,
                        pitchSemitones = p.voicePitchSemitones,
                        echoMix = p.voiceEchoMix,
                        reverbMix = p.voiceReverbMix,
                        modulation = p.voiceModulation,
                        wetDryMix = p.voiceWetDryMix
                    )
                } else {
                    app.repository.getSettingsOnce().toVoiceDspParams()
                }
            } else {
                app.repository.getSettingsOnce().toVoiceDspParams()
            }
            launch(Dispatchers.Main) {
                syncOverlayControls(loaded)
            }
        }

        panelTelemetryJob?.cancel()
        panelTelemetryJob = serviceScope.launch {
            while (isActive && assistantBackdropView != null) {
                val vs = app.voiceChangerEngine.state.value
                styleChip(rec5Btn, if (vs.isRecording) "■ Stop Rec" else "🎙 5s Test", vs.isRecording)
                styleChip(playEffectBtn, if (vs.isPlaying && !vs.isPlayingOriginal) "■ Stop" else "▶ Preview", vs.isPlaying && !vs.isPlayingOriginal)
                styleChip(liveMicBtn, if (vs.isLiveMonitoring) "■ Live Mic" else "🎧 Live Mic", vs.isLiveMonitoring)
                val statusMsg = vs.statusMessage
                statusTv.text = when {
                    vs.isQuick5SecRecording -> "Recording 5s test: ${"%.1f".format(java.util.Locale.US, vs.recordedDurationSec)} / 5.0s"
                    vs.isRecording -> "Recording sample: ${"%.1f".format(java.util.Locale.US, vs.recordedDurationSec)}s"
                    vs.isLiveMonitoring -> "Live Mic DSP Monitor (Headphones recommended)"
                    vs.isPlaying && vs.isPlayingOriginal -> "Playing Original dry sample..."
                    vs.isPlaying -> "Previewing ${activeParams.preset.displayName}..."
                    statusMsg != null -> statusMsg
                    vs.hasRecordedSample -> "Sample ready (${"%.1f".format(java.util.Locale.US, vs.recordedDurationSec)}s) • Tap Preview"
                    else -> "Android restricts direct mic injection into other games; preview & test locally here."
                }
                delay(400L)
            }
        }

        val panelWidth = dpToPx(312)
        val cardLp = FrameLayout.LayoutParams(
            panelWidth,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            (if (side == SidebarSide.LEFT) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
        ).apply {
            val marginSide = dpToPx(14)
            if (side == SidebarSide.LEFT) marginStart = marginSide else marginEnd = marginSide
            topMargin = dpToPx(24)
            bottomMargin = dpToPx(24)
        }
        backdrop.addView(panelCard, cardLp)

        val backdropParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        runCatching {
            wm.addView(backdrop, backdropParams)
            assistantBackdropView = backdrop
            GamingSessionStateHolder.update { it.copy(assistantExpanded = true) }
        }
    }

    private fun createMetricPill(label: String, value: String): Pair<LinearLayout, TextView> {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(10).toFloat()
                setColor(Color.parseColor("#F1F5F9"))
            }
        }
        val lbl = TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#64748B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        }
        val valTv = TextView(this).apply {
            text = value
            setTextColor(Color.parseColor("#0B1220"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTypeface(typeface, Typeface.BOLD)
        }
        box.addView(lbl)
        box.addView(valTv)
        return box to valTv
    }

    private fun createGridRow(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dpToPx(3), 0, dpToPx(3))
    }

    private fun addTwoChips(row: LinearLayout, left: Button, right: Button) {
        row.addView(
            left,
            LinearLayout.LayoutParams(0, dpToPx(38), 1f).apply { marginEnd = dpToPx(6) }
        )
        row.addView(
            right,
            LinearLayout.LayoutParams(0, dpToPx(38), 1f)
        )
    }

    private fun createPanelChip(label: String, active: Boolean, onClick: () -> Unit): Button {
        return Button(this).apply {
            styleChip(this, label, active)
            setOnClickListener { onClick() }
        }
    }

    private fun styleChip(btn: Button, label: String, active: Boolean) {
        btn.text = label
        btn.isAllCaps = false
        btn.minHeight = 0
        btn.minimumHeight = 0
        btn.setPadding(dpToPx(6), dpToPx(4), dpToPx(6), dpToPx(4))
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        btn.setTextColor(if (active) Color.WHITE else Color.parseColor("#0B1220"))
        btn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(10).toFloat()
            setColor(if (active) Color.parseColor("#1664FF") else Color.parseColor("#EEF3FB"))
        }
    }

    private fun toggleTouchShieldInternal() {
        if (!Settings.canDrawOverlays(this)) return
        if (touchShieldView != null) {
            removeTouchShield()
            return
        }
        val wm = windowManager ?: return
        val shield = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#AA061224"))
            isClickable = true
            isFocusable = true
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dpToPx(24), dpToPx(20), dpToPx(24), dpToPx(20))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(20).toFloat()
                setColor(Color.parseColor("#111827"))
                setStroke(dpToPx(1), Color.parseColor("#3B82F6"))
            }
        }
        val title = TextView(this).apply {
            text = "Screen Lock Shield Active"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(typeface, Typeface.BOLD)
        }
        val hint = TextView(this).apply {
            text = "Accidental touches are blocked while gaming."
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dpToPx(6), 0, dpToPx(14))
        }
        val unlockBtn = Button(this).apply {
            text = "Tap Twice or Long-Press to Unlock"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(14).toFloat()
                setColor(Color.parseColor("#1664FF"))
            }
            var lastTap = 0L
            setOnClickListener {
                val now = System.currentTimeMillis()
                if (now - lastTap < 450L) {
                    removeTouchShield()
                } else {
                    lastTap = now
                    text = "Tap once more to unlock"
                }
            }
            setOnLongClickListener {
                removeTouchShield()
                true
            }
        }
        card.addView(title)
        card.addView(hint)
        card.addView(unlockBtn)

        shield.addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        runCatching {
            wm.addView(shield, params)
            touchShieldView = shield
            GamingSessionStateHolder.update { it.copy(touchShieldActive = true) }
        }
    }

    private fun vibrateSubtly() {
        runCatching {
            @Suppress("DEPRECATION")
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(28L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(28L)
            }
        }
    }

    private fun removeEdgeHandle() {
        edgeHandleView?.let { runCatching { windowManager?.removeView(it) } }
        edgeHandleView = null
    }

    private fun removeAssistantPanel() {
        panelTelemetryJob?.cancel()
        assistantBackdropView?.let { runCatching { windowManager?.removeView(it) } }
        assistantBackdropView = null
        (applicationContext as? HvnixoApplication)?.telemetryMonitor?.setMonitoringCadence(false)
        GamingSessionStateHolder.update { it.copy(assistantExpanded = false) }
    }

    private fun removeTouchShield() {
        touchShieldView?.let { runCatching { windowManager?.removeView(it) } }
        touchShieldView = null
        GamingSessionStateHolder.update { it.copy(touchShieldActive = false) }
    }

    private fun removeAllOverlays() {
        removeTouchShield()
        removeAssistantPanel()
        removeEdgeHandle()
        if (::fpsOverlayController.isInitialized) {
            fpsOverlayController.hide(stopSampling = true)
        }
        if (::telemetryHudOverlayController.isInitialized) {
            telemetryHudOverlayController.hide(stopFpsIfAllowed = true)
        }
        if (::aimCrosshairOverlayController.isInitialized) {
            aimCrosshairOverlayController.hide()
        }
        if (::floatingMiniWindowController.isInitialized) {
            floatingMiniWindowController.closeCompletely()
        }
    }

    private fun requestTileRefresh() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(
                    applicationContext,
                    ComponentName(applicationContext, GameModeTileService::class.java)
                )
            }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "HVNIXO Gaming Session",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent Gaming Mode status and floating sidebar service"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(title: String, body: String, isActive: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(title, body, isActive))
    }

    private fun buildNotification(title: String, body: String, isActive: Boolean): android.app.Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val sidebarIntent = PendingIntent.getBroadcast(
            this,
            2,
            Intent(this, GamingActionReceiver::class.java).apply {
                action = GamingActionReceiver.ACTION_TOGGLE_ASSISTANT
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getBroadcast(
            this,
            1,
            Intent(this, GamingActionReceiver::class.java).apply {
                action = GamingActionReceiver.ACTION_STOP_EVERYTHING
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_gamepad)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "Assistant", sidebarIntent)
            .addAction(0, "STOP", stopIntent)

        return builder.build()
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).roundToInt()

    companion object {
        private const val CHANNEL_ID = "hvnixo_gaming_session"
        private const val NOTIFICATION_ID = 4102
        const val PUBLIC_NOTIFICATION_ID = NOTIFICATION_ID

        private const val ACTION_START_SIDEBAR = "ACTION_START_SIDEBAR"
        private const val ACTION_START = "ACTION_START"
        private const val ACTION_STOP = "ACTION_STOP"
        private const val ACTION_STOP_ALL = "ACTION_STOP_ALL"
        private const val ACTION_REFRESH_OVERLAY = "ACTION_REFRESH_OVERLAY"
        private const val ACTION_TOGGLE_ASSISTANT = "ACTION_TOGGLE_ASSISTANT"
        private const val ACTION_TOGGLE_TOUCH_SHIELD = "ACTION_TOGGLE_TOUCH_SHIELD"
        private const val ACTION_SET_FPS_OVERLAY = "ACTION_SET_FPS_OVERLAY"
        private const val ACTION_SET_TELEMETRY_HUD = "ACTION_SET_TELEMETRY_HUD"
        private const val ACTION_SET_AIM_CROSSHAIR = "ACTION_SET_AIM_CROSSHAIR"
        private const val ACTION_OPEN_FLOATING_DOCK = "ACTION_OPEN_FLOATING_DOCK"
        private const val ACTION_CLOSE_ALL_FLOATING = "ACTION_CLOSE_ALL_FLOATING"
        private const val ACTION_TOGGLE_BEAST_MODE = "ACTION_TOGGLE_BEAST_MODE"
        private const val ACTION_SET_BEAST_MODE = "ACTION_SET_BEAST_MODE"
        private const val EXTRA_GAME_PKG = "EXTRA_GAME_PKG"
        private const val EXTRA_GAME_NAME = "EXTRA_GAME_NAME"
        private const val EXTRA_FPS_ENABLED = "EXTRA_FPS_ENABLED"
        private const val EXTRA_HUD_ENABLED = "EXTRA_HUD_ENABLED"
        private const val EXTRA_CROSSHAIR_ENABLED = "EXTRA_CROSSHAIR_ENABLED"
        private const val EXTRA_BEAST_ENABLED = "EXTRA_BEAST_ENABLED"
        private const val EXTRA_MINI_APP_NAME = "EXTRA_MINI_APP_NAME"
        private const val EXTRA_MINI_APP_PKG = "EXTRA_MINI_APP_PKG"

        fun toggleBeastMode(context: Context) {
            val appCtx = context.applicationContext
            if (!Settings.canDrawOverlays(appCtx)) return
            val intent = Intent(appCtx, GamingSessionService::class.java).apply {
                action = ACTION_TOGGLE_BEAST_MODE
            }
            ContextCompat.startForegroundService(appCtx, intent)
        }

        fun setBeastMode(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, GamingSessionService::class.java).apply {
                action = ACTION_SET_BEAST_MODE
                putExtra(EXTRA_BEAST_ENABLED, enabled)
            }
            if (enabled) {
                ContextCompat.startForegroundService(appCtx, intent)
            } else {
                runCatching { appCtx.startService(intent) }
            }
        }

        fun ensureSidebarRunning(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, GamingSessionService::class.java).apply {
                action = ACTION_START_SIDEBAR
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopSidebarIfIdle(context: Context) {
            val s = GamingSessionStateHolder.state.value
            if (s.isActive || s.fpsOverlayActive || s.telemetryHudActive || s.aimCrosshairActive || s.floatingMiniAppOpen) {
                refreshOverlay(context)
            } else if (s.serviceRunning || s.sidebarStandbyActive || s.overlayShowing) {
                stopAllCompletely(context)
            }
        }

        fun stopAllCompletely(context: Context) {
            val appCtx = context.applicationContext
            val isRunning = GamingSessionStateHolder.state.value.serviceRunning ||
                GamingSessionStateHolder.state.value.sidebarStandbyActive ||
                GamingSessionStateHolder.state.value.isActive ||
                GamingSessionStateHolder.state.value.overlayShowing ||
                GamingSessionStateHolder.state.value.fpsOverlayActive ||
                GamingSessionStateHolder.state.value.telemetryHudActive ||
                GamingSessionStateHolder.state.value.aimCrosshairActive ||
                GamingSessionStateHolder.state.value.floatingMiniAppOpen
            if (isRunning) {
                val intent = Intent(appCtx, GamingSessionService::class.java).apply {
                    action = ACTION_STOP_ALL
                }
                val started = runCatching { appCtx.startService(intent) }.isSuccess
                if (!started) {
                    runCatching { appCtx.stopService(Intent(appCtx, GamingSessionService::class.java)) }
                }
            } else {
                runCatching { appCtx.stopService(Intent(appCtx, GamingSessionService::class.java)) }
            }
        }

        fun setFpsOverlayEnabled(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext
            if (enabled && !Settings.canDrawOverlays(appCtx)) return
            if (!enabled && !GamingSessionStateHolder.state.value.serviceRunning) {
                GamingSessionStateHolder.update { it.copy(fpsOverlayActive = false) }
                return
            }
            val intent = Intent(appCtx, GamingSessionService::class.java).apply {
                action = ACTION_SET_FPS_OVERLAY
                putExtra(EXTRA_FPS_ENABLED, enabled)
            }
            if (enabled) {
                ContextCompat.startForegroundService(appCtx, intent)
            } else {
                runCatching { appCtx.startService(intent) }
            }
        }

        fun setTelemetryHudEnabled(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext
            if (enabled && !Settings.canDrawOverlays(appCtx)) return
            if (!enabled && !GamingSessionStateHolder.state.value.serviceRunning) {
                GamingSessionStateHolder.update { it.copy(telemetryHudActive = false) }
                return
            }
            val intent = Intent(appCtx, GamingSessionService::class.java).apply {
                action = ACTION_SET_TELEMETRY_HUD
                putExtra(EXTRA_HUD_ENABLED, enabled)
            }
            if (enabled) {
                ContextCompat.startForegroundService(appCtx, intent)
            } else {
                runCatching { appCtx.startService(intent) }
            }
        }

        fun setAimCrosshairEnabled(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext
            if (enabled && !Settings.canDrawOverlays(appCtx)) return
            if (!enabled && !GamingSessionStateHolder.state.value.serviceRunning) {
                GamingSessionStateHolder.update { it.copy(aimCrosshairActive = false) }
                return
            }
            val intent = Intent(appCtx, GamingSessionService::class.java).apply {
                action = ACTION_SET_AIM_CROSSHAIR
                putExtra(EXTRA_CROSSHAIR_ENABLED, enabled)
            }
            if (enabled) {
                ContextCompat.startForegroundService(appCtx, intent)
            } else {
                runCatching { appCtx.startService(intent) }
            }
        }

        fun openFloatingDock(context: Context, appName: String? = null, packageName: String? = null) {
            val appCtx = context.applicationContext
            if (!Settings.canDrawOverlays(appCtx)) return
            val intent = Intent(appCtx, GamingSessionService::class.java).apply {
                action = ACTION_OPEN_FLOATING_DOCK
                if (!appName.isNullOrBlank()) putExtra(EXTRA_MINI_APP_NAME, appName)
                if (!packageName.isNullOrBlank()) putExtra(EXTRA_MINI_APP_PKG, packageName)
            }
            ContextCompat.startForegroundService(appCtx, intent)
        }

        fun closeAllFloatingWindows(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, GamingSessionService::class.java).apply {
                action = ACTION_CLOSE_ALL_FLOATING
            }
            runCatching { appCtx.startService(intent) }
        }

        fun startSession(context: Context, gamePkg: String?, gameName: String?) {
            val intent = Intent(context, GamingSessionService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_GAME_PKG, gamePkg)
                putExtra(EXTRA_GAME_NAME, gameName)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopSession(context: Context) {
            val intent = Intent(context, GamingSessionService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        fun refreshOverlay(context: Context) {
            if (!GamingSessionStateHolder.state.value.isActive &&
                !GamingSessionStateHolder.state.value.sidebarStandbyActive &&
                !GamingSessionStateHolder.state.value.serviceRunning
            ) return
            val intent = Intent(context, GamingSessionService::class.java).apply {
                action = ACTION_REFRESH_OVERLAY
            }
            runCatching { context.startService(intent) }
        }

        fun toggleAssistantPanel(context: Context) {
            val intent = Intent(context, GamingSessionService::class.java).apply {
                action = ACTION_TOGGLE_ASSISTANT
            }
            runCatching { context.startService(intent) }
        }

        fun toggleTouchShield(context: Context) {
            val intent = Intent(context, GamingSessionService::class.java).apply {
                action = ACTION_TOGGLE_TOUCH_SHIELD
            }
            runCatching { context.startService(intent) }
        }
    }
}
