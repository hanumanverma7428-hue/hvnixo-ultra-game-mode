package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.GameProfileEntity
import com.example.data.db.HvnixoDatabase
import com.example.data.db.PerformanceProfile
import com.example.data.prefs.HvnixoPreferences
import com.example.data.prefs.SystemRestoreSnapshot
import com.example.data.repo.HvnixoRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun readAppNameFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("HVNIXO Game Mode", appName)
    }

    @Test
    fun repositoryPersistsGameProfilesAndRestoreSnapshot() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = HvnixoDatabase.getInstance(context)
        val prefs = HvnixoPreferences(context)
        val repo = HvnixoRepository(db.hvnixoDao(), prefs)

        val profile = GameProfileEntity(
            packageName = "com.dts.freefireth",
            displayName = "Free Fire",
            performanceProfile = PerformanceProfile.PERFORMANCE,
            esportsMode = true
        )
        repo.upsertGameProfile(profile)

        val saved = repo.getGameProfileOnce("com.dts.freefireth")
        assertEquals("Free Fire", saved?.displayName)
        assertTrue(saved?.esportsMode == true)

        val snap = SystemRestoreSnapshot(
            hasSnapshot = true,
            originalInterruptionFilter = 1,
            originalBrightness = 140,
            originalBrightnessMode = 1,
            originalAutoRotate = 1
        )
        repo.saveSystemRestoreSnapshot(snap)
        val loadedSnap = repo.getSystemRestoreSnapshot()
        assertTrue(loadedSnap.hasSnapshot)
        assertEquals(140, loadedSnap.originalBrightness)

        repo.clearSystemRestoreSnapshot()
        assertEquals(false, repo.getSystemRestoreSnapshot().hasSnapshot)

        val all = repo.gameProfilesFlow.first()
        assertTrue(all.any { it.packageName == "com.dts.freefireth" })
    }

    @Test
    fun gameBoosterAndTelemetryProduceValidMetrics() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val telemetry = com.example.system.DeviceTelemetryMonitor(context)
        val booster = com.example.system.GameBoosterEngine(context, telemetry)

        telemetry.refreshNow()
        val snap = telemetry.telemetry.value
        assertTrue(snap.cpuCoreCount >= 1)
        assertTrue(snap.cpuLoadPercent in 0..100)
        assertTrue(snap.gpuMeterPercent in 0..100)

        val report = booster.runBoost(reason = "Unit Test Boost", targetGamePackage = "com.dts.freefireth")
        assertEquals("Unit Test Boost", report.lastBoostReason)
        assertEquals(1, report.totalBoostsCount)
        assertEquals(false, report.isBoosting)
    }

    @Test
    fun sidebarAndActivationPreferencesWork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = HvnixoPreferences(context)

        prefs.updateSettings {
            it.copy(
                sidebarEnabled = false,
                sidebarSide = com.example.data.db.SidebarSide.RIGHT,
                showActivationNavShortcut = false
            )
        }

        val loaded = prefs.settingsFlow.first()
        assertEquals(false, loaded.sidebarEnabled)
        assertEquals(com.example.data.db.SidebarSide.RIGHT, loaded.sidebarSide)
        assertEquals(false, loaded.showActivationNavShortcut)

        com.example.service.GamingSessionStateHolder.update {
            it.copy(sidebarStandbyActive = true, isScreenRecording = true)
        }
        assertTrue(com.example.service.GamingSessionStateHolder.state.value.sidebarStandbyActive)
        assertTrue(com.example.service.GamingSessionStateHolder.state.value.isScreenRecording)

        com.example.service.GamingSessionStateHolder.update {
            it.copy(sidebarStandbyActive = false, isScreenRecording = false)
        }
    }

    @Test
    fun voiceChangerDspAndCustomPresetsWork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = HvnixoDatabase.getInstance(context)
        val prefs = HvnixoPreferences(context)
        val repo = HvnixoRepository(db.hvnixoDao(), prefs)
        val engine = com.example.system.VoiceChangerEngine()

        // Generate 1600-sample (100ms) sine wave test signal at 440Hz
        val input = ShortArray(1600) { i ->
            (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / 16000.0) * 12000.0).toInt().toShort()
        }

        val origOut = engine.processBufferForTest(
            input,
            com.example.data.db.defaultVoiceDspParams(com.example.data.db.VoiceEffectPreset.ORIGINAL)
        )
        assertEquals(input.size, origOut.size)
        assertEquals(input[250], origOut[250])

        com.example.data.db.EIGHT_VOICE_PRESETS.forEach { preset ->
            val params = com.example.data.db.defaultVoiceDspParams(preset)
            val processed = engine.processBufferForTest(input, params)
            assertEquals(input.size, processed.size)
            assertTrue("Preset ${preset.name} should modify waveform", processed.indices.any { processed[it] != input[it] })
        }

        // Custom preset save, rename, delete
        val savedId = repo.saveCustomVoicePreset(
            "Squad Robot",
            com.example.data.db.defaultVoiceDspParams(com.example.data.db.VoiceEffectPreset.ROBOT)
        )
        val listAfterSave = repo.customVoicePresetsFlow.first()
        val inserted = listAfterSave.first { it.id == savedId }
        assertEquals("Squad Robot", inserted.name)

        repo.renameCustomVoicePreset(inserted, "Pro Alien")
        val listAfterRename = repo.customVoicePresetsFlow.first()
        assertEquals("Pro Alien", listAfterRename.first { it.id == savedId }.name)

        repo.deleteCustomVoicePreset(savedId)
        val listAfterDelete = repo.customVoicePresetsFlow.first()
        assertTrue(listAfterDelete.none { it.id == savedId })

        // Per-game voice persistence
        val game = GameProfileEntity(
            packageName = "com.tencent.ig",
            displayName = "BGMI",
            voicePreset = com.example.data.db.VoiceEffectPreset.DEEP,
            voiceIntensity = 0.92f,
            voicePitchSemitones = -5.5f
        )
        repo.upsertGameProfile(game)
        val loadedGame = repo.getGameProfileOnce("com.tencent.ig")
        assertEquals(com.example.data.db.VoiceEffectPreset.DEEP, loadedGame?.voicePreset)
        assertEquals(-5.5f, loadedGame?.voicePitchSemitones ?: 0f, 0.01f)
    }

    @Test
    fun choreographerFpsSamplingAndFloatingWindowPreferencesWork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = HvnixoPreferences(context)
        val telemetry = com.example.system.DeviceTelemetryMonitor(context)

        telemetry.startFpsSampling()
        assertTrue(telemetry.isFpsSamplingActive)
        assertTrue(telemetry.realTimeFps.value.samplingActive)

        telemetry.stopFpsSampling()
        assertEquals(false, telemetry.isFpsSamplingActive)
        assertEquals(false, telemetry.realTimeFps.value.samplingActive)

        val fam = com.example.system.FloatingAppsManager(context)
        val caps = fam.inspectCapabilities()
        assertTrue(caps.isSplitScreenSupported)
        assertTrue(caps.compatibilitySummary.isNotBlank())

        // Verify uninstalled app strictly returns NotInstalled (no WebView / fake substitution)
        val missingOutcome = fam.launchApp(
            packageName = "com.nonexistent.fake.instagram",
            displayName = "Instagram",
            boundsConfig = com.example.system.FloatingWindowBoundsConfig(),
            mode = com.example.system.NativeLaunchMode.AUTO_FLOATING
        )
        assertTrue(missingOutcome is com.example.system.FloatingLaunchOutcome.NotInstalled)

        val defaults = com.example.data.prefs.GlobalSettingsState()
        assertEquals(false, defaults.keepGameAssistantRunning)
        assertEquals(false, defaults.telemetryHudEnabled)
        assertEquals(false, defaults.aimCrosshairEnabled)

        prefs.updateSettings {
            it.copy(
                floatingWindowWidthDp = 340,
                floatingWindowHeightDp = 420,
                floatingWindowX = 48,
                floatingWindowY = 160,
                floatingWindowOpacity = 0.85f,
                floatingAppsInitialized = true,
                floatingAppsPackages = setOf("com.instagram.android", "com.whatsapp"),
                recentFloatingPackages = listOf("com.whatsapp", "com.instagram.android"),
                telemetryHudEnabled = true,
                aimCrosshairEnabled = true,
                aimCrosshairStyle = 1,
                aimCrosshairColorHex = "#10B981",
                aimCrosshairSizeDp = 28
            )
        }
        val saved = prefs.settingsFlow.first()
        assertEquals(340, saved.floatingWindowWidthDp)
        assertEquals(420, saved.floatingWindowHeightDp)
        assertEquals(48, saved.floatingWindowX)
        assertEquals(160, saved.floatingWindowY)
        assertEquals(0.85f, saved.floatingWindowOpacity, 0.001f)
        assertTrue(saved.floatingAppsPackages.contains("com.instagram.android"))
        assertEquals(listOf("com.whatsapp", "com.instagram.android"), saved.recentFloatingPackages)
        assertTrue(saved.telemetryHudEnabled)
        assertTrue(saved.aimCrosshairEnabled)
        assertEquals(1, saved.aimCrosshairStyle)
        assertEquals("#10B981", saved.aimCrosshairColorHex)
        assertEquals(28, saved.aimCrosshairSizeDp)
    }

    @Test
    fun exitAppStopsAllOverlaysAndBackgroundMonitorsByDefault() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<HvnixoApplication>()
        val prefs = HvnixoPreferences(app)

        // Ensure Keep Game Assistant Running is OFF (default)
        prefs.updateSettings { it.copy(keepGameAssistantRunning = false) }

        app.startTelemetryIfNeeded()
        app.telemetryMonitor.startFpsSampling()
        com.example.service.GamingSessionStateHolder.update {
            it.copy(
                isActive = true,
                sidebarStandbyActive = true,
                serviceRunning = true,
                overlayShowing = true,
                assistantExpanded = true,
                touchShieldActive = true,
                fpsOverlayActive = true,
                floatingMiniAppOpen = true,
                floatingMiniAppName = "Mini Browser"
            )
        }

        // Simulate user closing/exiting app -> everything must terminate
        com.example.service.HvnixoLifecycleController.onMainAppTaskClosing(app)

        val stateAfterExit = com.example.service.GamingSessionStateHolder.state.value
        assertEquals(false, stateAfterExit.isActive)
        assertEquals(false, stateAfterExit.sidebarStandbyActive)
        assertEquals(false, stateAfterExit.serviceRunning)
        assertEquals(false, stateAfterExit.overlayShowing)
        assertEquals(false, stateAfterExit.assistantExpanded)
        assertEquals(false, stateAfterExit.touchShieldActive)
        assertEquals(false, stateAfterExit.fpsOverlayActive)
        assertEquals(false, stateAfterExit.floatingMiniAppOpen)
        assertEquals(null, stateAfterExit.floatingMiniAppName)
        assertEquals(false, app.telemetryMonitor.isFpsSamplingActive)
        assertEquals(false, app.telemetryMonitor.isPollingActive)

        // Now verify Keep Game Assistant Running = true preserves standby until explicit STOP
        prefs.updateSettings { it.copy(keepGameAssistantRunning = true) }
        com.example.service.GamingSessionStateHolder.update {
            it.copy(sidebarStandbyActive = true, serviceRunning = true, overlayShowing = true)
        }
        com.example.service.HvnixoLifecycleController.onMainAppTaskClosing(app)
        assertTrue(com.example.service.GamingSessionStateHolder.state.value.sidebarStandbyActive)

        // Explicit Exit / STOP always stops everything even if Keep Running is ON
        com.example.service.GamingSessionStateHolder.hasPlayedLaunchSplash = true
        com.example.service.HvnixoLifecycleController.stopEverything(app)
        val afterExplicitStop = com.example.service.GamingSessionStateHolder.state.value
        assertEquals(false, afterExplicitStop.sidebarStandbyActive)
        assertEquals(false, afterExplicitStop.serviceRunning)
        assertEquals(false, afterExplicitStop.overlayShowing)
        assertEquals(false, com.example.service.GamingSessionStateHolder.hasPlayedLaunchSplash)
    }

    @Test
    fun allThirtyLanguagesLoadDistinctNonBlankResourcesAndPersist() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = com.example.i18n.AppLanguage.entries
        assertEquals(30, entries.size)

        entries.forEach { lang ->
            val locCtx = com.example.i18n.LocaleContextHelper.localizedContext(context, lang)
            val strings = com.example.i18n.HvnixoStrings.fromContext(locCtx)
            assertTrue("${lang.code} appTitle should not be blank", strings.appTitle.isNotBlank())
            assertTrue("${lang.code} telemetryChartsTitle should not be blank", strings.telemetryChartsTitle.isNotBlank())
            assertTrue("${lang.code} languageSetupTitle should not be blank", strings.languageSetupTitle.isNotBlank())
            assertTrue("${lang.code} boostNow should not be blank", strings.boostNow.isNotBlank())
        }

        // Verify RTL configuration on Arabic, Urdu, and Persian
        assertTrue(com.example.i18n.AppLanguage.ARABIC.isRtl)
        assertTrue(com.example.i18n.AppLanguage.URDU.isRtl)
        assertTrue(com.example.i18n.AppLanguage.PERSIAN.isRtl)
        assertEquals(false, com.example.i18n.AppLanguage.ENGLISH.isRtl)

        // Verify distinct native translations load for representative locales (including Android's in/id mapping)
        val enStrings = com.example.i18n.HvnixoStrings.fromContext(
            com.example.i18n.LocaleContextHelper.localizedContext(context, com.example.i18n.AppLanguage.ENGLISH)
        )
        listOf(
            com.example.i18n.AppLanguage.HINDI,
            com.example.i18n.AppLanguage.SPANISH,
            com.example.i18n.AppLanguage.ARABIC,
            com.example.i18n.AppLanguage.JAPANESE,
            com.example.i18n.AppLanguage.INDONESIAN,
            com.example.i18n.AppLanguage.TURKISH,
            com.example.i18n.AppLanguage.UKRAINIAN,
            com.example.i18n.AppLanguage.SWAHILI
        ).forEach { lang ->
            val translated = com.example.i18n.HvnixoStrings.fromContext(
                com.example.i18n.LocaleContextHelper.localizedContext(context, lang)
            )
            assertTrue(
                "${lang.code} should differ from English for languageSetupTitle",
                translated.languageSetupTitle != enStrings.languageSetupTitle
            )
            assertTrue(
                "${lang.code} should differ from English for telemetryChartsTitle",
                translated.telemetryChartsTitle != enStrings.telemetryChartsTitle
            )
        }

        assertEquals(com.example.i18n.AppLanguage.INDONESIAN, com.example.i18n.AppLanguage.fromCode("in"))
        assertEquals(com.example.i18n.AppLanguage.INDONESIAN, com.example.i18n.AppLanguage.fromCode("id-ID"))

        val prefs = HvnixoPreferences(context)
        prefs.updateSettings {
            it.copy(
                language = com.example.i18n.AppLanguage.ARABIC,
                languageSelected = true
            )
        }
        val persisted = prefs.settingsFlow.first()
        assertEquals(com.example.i18n.AppLanguage.ARABIC, persisted.language)
        assertTrue(persisted.languageSelected)
    }

    @Test
    fun telemetryMonitorPopulatesCpuGpuRamHistorySeries() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = com.example.system.DeviceTelemetryMonitor(context)

        monitor.refreshNow()
        monitor.refreshNow()
        monitor.refreshNow()

        val snap = monitor.telemetry.value
        assertEquals(3, snap.cpuHistoryPercent.size)
        assertEquals(3, snap.gpuHistoryPercent.size)
        assertEquals(3, snap.ramHistoryPercent.size)
        assertEquals(3, snap.sampleTimestampsMs.size)
        assertTrue(snap.cpuHistoryPercent.all { it in 0..100 })
        assertTrue(snap.gpuHistoryPercent.all { it in 0..100 })
        assertTrue(snap.ramHistoryPercent.all { it in 0..100 })
    }

    @Test
    fun offlineAssistantAnswersTelemetryFloatingAndVoiceDirectly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fam = com.example.system.FloatingAppsManager(context)
        val botCtx = com.example.assistant.OfflineBotContext(
            telemetry = com.example.system.DeviceTelemetrySnapshot(
                cpuCoreCount = 8,
                cpuLoadPercent = 34,
                gpuMeterPercent = 41,
                ramUsagePercent = 55,
                availableRamMb = 3200,
                totalRamMb = 8000,
                batteryPercent = 82,
                batteryTempC = 34.5f,
                displayRefreshHz = 120
            ),
            realTimeFps = com.example.system.RealTimeFpsData(fps = 118, targetRefreshHz = 120),
            session = com.example.service.ActiveGamingSessionState(isActive = true, activeGameName = "BGMI", elapsedSeconds = 45),
            permissions = com.example.system.PermissionHelper.inspectAll(context),
            multitaskingCaps = fam.inspectCapabilities(),
            settings = com.example.data.prefs.GlobalSettingsState(),
            boostReport = com.example.system.GameBoostReport(),
            installedAppsCount = 42,
            configuredGamesCount = 3
        )

        val cpuReply = com.example.assistant.HvnixoOfflineAssistant.answerQuestion("cpu gpu kitna hai", botCtx)
        assertTrue(cpuReply.answer.contains("34%"))
        assertTrue(cpuReply.answer.contains("41%"))
        assertEquals(com.example.assistant.OfflineBotAction.OPEN_TELEMETRY_CHARTS, cpuReply.action)

        val floatReply = com.example.assistant.HvnixoOfflineAssistant.answerQuestion("Instagram floating window kaise khole", botCtx)
        assertTrue(floatReply.answer.contains("42"))
        assertTrue(floatReply.answer.contains("no WebView"))
        assertEquals(com.example.assistant.OfflineBotAction.OPEN_TOOLS, floatReply.action)

        val voiceReply = com.example.assistant.HvnixoOfflineAssistant.answerQuestion("voice changer info", botCtx)
        assertTrue(voiceReply.answer.contains("8 real-time PCM"))
        assertEquals(com.example.assistant.OfflineBotAction.OPEN_VOICE_AUDIO, voiceReply.action)

        val readiness = com.example.assistant.HvnixoOfflineAssistant.computeReadiness(botCtx)
        assertTrue(readiness.score in 0..100)
        assertTrue(readiness.checks.isNotEmpty())
    }

    @Test
    fun smartGamePriorityEngineProtectsEssentialPackagesAndWarnsOnThermalBattery() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val telemetry = com.example.system.DeviceTelemetryMonitor(context)
        val engine = com.example.system.SmartGamePriorityEngine(context, telemetry)
        val pm = context.packageManager

        assertTrue(engine.isEssentialSystemOrCommsPackage(pm, context.packageName))
        assertTrue(engine.isEssentialSystemOrCommsPackage(pm, "android"))
        assertTrue(engine.isEssentialSystemOrCommsPackage(pm, "com.android.server.telecom"))
        assertTrue(engine.isEssentialSystemOrCommsPackage(pm, "com.android.dialer"))
        assertTrue(engine.isEssentialSystemOrCommsPackage(pm, "com.android.systemui"))
        assertTrue(engine.isEssentialSystemOrCommsPackage(pm, "com.google.android.apps.nexuslauncher"))
        assertTrue(engine.isEssentialSystemOrCommsPackage(pm, "com.android.deskclock"))

        val (thermalWarn, batteryWarn, recs) = engine.evaluateProtectionWarnings(
            com.example.system.DeviceTelemetrySnapshot(
                batteryPercent = 14,
                isCharging = false,
                batteryTempC = 44.2f,
                thermalSeverityLevel = 3,
                isLowMemory = true
            )
        )
        assertTrue(thermalWarn != null && thermalWarn.contains("High Thermal"))
        assertTrue(batteryWarn != null && batteryWarn.contains("Low Battery"))
        assertTrue(recs.size >= 3)

        val rep = engine.runPriorityOptimization(
            activeGamePackage = "com.tencent.ig",
            activeGameName = "BGMI",
            beastModeActive = true
        )
        assertEquals("BGMI", rep.activeGameName)
        assertEquals("com.tencent.ig", rep.activeGamePackage)
        assertTrue(rep.statusSummary.contains("BGMI"))
    }

    @Test
    fun beastSidebarCustomizationPreferencesAndCatalogPersist() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = HvnixoPreferences(context)

        assertEquals(16, com.example.data.prefs.SidebarShortcutCatalog.ORDERED_ALL.size)
        assertEquals(16, com.example.data.prefs.SidebarShortcutCatalog.DEFAULT_IDS.size)

        val subset = setOf(
            com.example.data.prefs.SidebarShortcutCatalog.CALLS,
            com.example.data.prefs.SidebarShortcutCatalog.FLOATING_BROWSER,
            com.example.data.prefs.SidebarShortcutCatalog.CUSTOM_SHORTCUT
        )
        prefs.updateSettings {
            it.copy(
                sidebarThemeStyle = com.example.data.prefs.SidebarThemeStyle.CRIMSON_STEALTH,
                sidebarNeonColor = com.example.data.prefs.SidebarNeonColor.RED,
                meterAnimationStyle = com.example.data.prefs.MeterAnimationStyle.SEGMENTED_REACTOR,
                beastActivationEffect = com.example.data.prefs.BeastActivationEffect.CRIMSON_SHOCKWAVE,
                sidebarHeartbeatEnabled = false,
                sidebarAnimationIntensity = 0.45f,
                sidebarIconLayout = com.example.data.prefs.SidebarIconLayout.COMPACT_3_COL,
                sidebarActivationWidthScale = 1.4f,
                enabledSidebarShortcuts = subset,
                customShortcutAction = com.example.data.prefs.CustomShortcutAction.LAUNCH_APP,
                customShortcutPackage = "com.whatsapp",
                customShortcutLabel = "WhatsApp",
                autoRestoreProfileOnExit = false
            )
        }

        val loaded = prefs.settingsFlow.first()
        assertEquals(com.example.data.prefs.SidebarThemeStyle.CRIMSON_STEALTH, loaded.sidebarThemeStyle)
        assertEquals(com.example.data.prefs.SidebarNeonColor.RED, loaded.sidebarNeonColor)
        assertEquals(com.example.data.prefs.MeterAnimationStyle.SEGMENTED_REACTOR, loaded.meterAnimationStyle)
        assertEquals(com.example.data.prefs.BeastActivationEffect.CRIMSON_SHOCKWAVE, loaded.beastActivationEffect)
        assertEquals(false, loaded.sidebarHeartbeatEnabled)
        assertEquals(0.45f, loaded.sidebarAnimationIntensity, 0.001f)
        assertEquals(com.example.data.prefs.SidebarIconLayout.COMPACT_3_COL, loaded.sidebarIconLayout)
        assertEquals(1.4f, loaded.sidebarActivationWidthScale, 0.001f)
        assertEquals(subset, loaded.enabledSidebarShortcuts)
        assertEquals(com.example.data.prefs.CustomShortcutAction.LAUNCH_APP, loaded.customShortcutAction)
        assertEquals("com.whatsapp", loaded.customShortcutPackage)
        assertEquals("WhatsApp", loaded.customShortcutLabel)
        assertEquals(false, loaded.autoRestoreProfileOnExit)
    }

    @Test
    fun telemetryMonitorCadenceAndHonestActualMetricsWork() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = com.example.system.DeviceTelemetryMonitor(context)

        monitor.setMonitoringCadence(highFrequency = true)
        monitor.setMonitoringCadence(highFrequency = false)
        monitor.refreshNow()

        val snap = monitor.telemetry.value
        assertTrue(snap.cpuLoadActualPercent == null || snap.cpuLoadActualPercent in 0..100)
        assertTrue(snap.gpuLoadActualPercent == null || snap.gpuLoadActualPercent in 0..100)
        assertTrue(snap.networkQualityLabel.isNotBlank())
    }
}


