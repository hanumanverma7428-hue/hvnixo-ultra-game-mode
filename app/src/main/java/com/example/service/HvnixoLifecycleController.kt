package com.example.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import com.example.HvnixoApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

object HvnixoLifecycleController {

    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun stopEverything(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as? HvnixoApplication

        // 1. Release mic, audio processing, Choreographer FPS callbacks, and CPU/RAM polling immediately
        app?.stopBackgroundMonitoring()

        // 2. Restore system settings snapshot asynchronously if a gaming session modified DND/brightness/rotation
        if (app != null && GamingSessionStateHolder.state.value.isActive) {
            cleanupScope.launch {
                runCatching {
                    val snapshot = app.repository.getSystemRestoreSnapshot()
                    if (snapshot.hasSnapshot) {
                        app.systemSettingsController.restoreFromSnapshot(snapshot)
                        app.repository.clearSystemRestoreSnapshot()
                    }
                }
            }
        }

        // 3. Stop foreground services & clear persistent notifications
        GamingSessionService.stopAllCompletely(appContext)
        runCatching {
            appContext.stopService(Intent(appContext, ScreenCaptureService::class.java))
        }
        runCatching {
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(GamingSessionService.PUBLIC_NOTIFICATION_ID)
        }

        // 4. Reset in-memory session state
        GamingSessionStateHolder.hasPlayedLaunchSplash = false
        GamingSessionStateHolder.update {
            it.copy(
                isActive = false,
                beastModeActive = false,
                preBeastPerformanceProfile = null,
                beastActivatedAtMs = 0L,
                gamingCountdownRemainingSec = null,
                sidebarStandbyActive = false,
                serviceRunning = false,
                elapsedSeconds = 0L,
                overlayShowing = false,
                assistantExpanded = false,
                touchShieldActive = false,
                fpsOverlayActive = false,
                telemetryHudActive = false,
                aimCrosshairActive = false,
                floatingMiniAppOpen = false,
                floatingMiniAppMinimized = false,
                floatingMiniAppName = null,
                activeFloatingPackages = emptyList(),
                isScreenRecording = false,
                statusNotice = "Stopped all HVNIXO services & overlays"
            )
        }
    }

    fun onMainAppTaskClosing(context: Context) {
        val appContext = context.applicationContext
        val app = appContext as? HvnixoApplication
        val keepRunning = if (app != null) {
            runCatching {
                runBlocking { app.repository.getSettingsOnce().keepGameAssistantRunning }
            }.getOrDefault(GamingSessionStateHolder.keepGameAssistantRunningCached)
        } else {
            GamingSessionStateHolder.keepGameAssistantRunningCached
        }
        GamingSessionStateHolder.keepGameAssistantRunningCached = keepRunning

        if (!keepRunning) {
            stopEverything(appContext)
        }
    }
}
