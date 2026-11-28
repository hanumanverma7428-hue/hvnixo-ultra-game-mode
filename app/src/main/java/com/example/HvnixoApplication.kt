package com.example

import android.app.Application
import com.example.data.db.HvnixoDatabase
import com.example.data.prefs.HvnixoPreferences
import com.example.data.repo.HvnixoRepository
import com.example.service.GamingSessionStateHolder
import com.example.system.AudioEnhancerManager
import com.example.system.DeviceTelemetryMonitor
import com.example.system.FloatingAppsManager
import com.example.system.GameBoosterEngine
import com.example.system.GameDetector
import com.example.system.SmartGamePriorityEngine
import com.example.system.SystemSettingsController
import com.example.system.VoiceChangerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HvnixoApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: HvnixoRepository
        private set
    lateinit var gameDetector: GameDetector
        private set
    lateinit var systemSettingsController: SystemSettingsController
        private set
    lateinit var telemetryMonitor: DeviceTelemetryMonitor
        private set
    lateinit var gameBoosterEngine: GameBoosterEngine
        private set
    lateinit var voiceChangerEngine: VoiceChangerEngine
        private set
    lateinit var audioEnhancerManager: AudioEnhancerManager
        private set
    lateinit var floatingAppsManager: FloatingAppsManager
        private set
    lateinit var smartGamePriorityEngine: SmartGamePriorityEngine
        private set

    override fun onCreate() {
        super.onCreate()
        val db = HvnixoDatabase.getInstance(this)
        val prefs = HvnixoPreferences(this)
        repository = HvnixoRepository(db.hvnixoDao(), prefs)
        gameDetector = GameDetector(this)
        systemSettingsController = SystemSettingsController(this)
        telemetryMonitor = DeviceTelemetryMonitor(this)
        gameBoosterEngine = GameBoosterEngine(this, telemetryMonitor)
        voiceChangerEngine = VoiceChangerEngine()
        audioEnhancerManager = AudioEnhancerManager()
        floatingAppsManager = FloatingAppsManager(this)
        smartGamePriorityEngine = SmartGamePriorityEngine(this, telemetryMonitor)

        applicationScope.launch {
            val saved = repository.getSettingsOnce()
            GamingSessionStateHolder.keepGameAssistantRunningCached = saved.keepGameAssistantRunning
        }
    }

    fun startTelemetryIfNeeded() {
        telemetryMonitor.startPeriodicPolling(applicationScope)
    }

    fun stopBackgroundMonitoring() {
        telemetryMonitor.releaseAll()
        voiceChangerEngine.release()
        audioEnhancerManager.release()
    }
}
