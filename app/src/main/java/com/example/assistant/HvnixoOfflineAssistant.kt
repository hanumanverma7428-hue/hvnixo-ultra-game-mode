package com.example.assistant

import com.example.data.prefs.GlobalSettingsState
import com.example.service.ActiveGamingSessionState
import com.example.system.DeviceTelemetrySnapshot
import com.example.system.GameBoostReport
import com.example.system.MultitaskingCapabilityReport
import com.example.system.PermissionStatusSnapshot
import com.example.system.RealTimeFpsData
import kotlin.math.roundToInt

enum class OfflineBotAction {
    RUN_BOOST,
    OPEN_TELEMETRY_CHARTS,
    OPEN_TOOLS,
    OPEN_VOICE_AUDIO,
    OPEN_SETTINGS,
    GRANT_OVERLAY,
    TOGGLE_SIDEBAR,
    START_OR_STOP_GAME_MODE
}

data class OfflineBotReply(
    val answer: String,
    val action: OfflineBotAction? = null,
    val actionLabel: String? = null
)

data class OfflineBotChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val action: OfflineBotAction? = null,
    val actionLabel: String? = null
)

data class OfflineReadinessReport(
    val score: Int,
    val statusLabel: String,
    val checks: List<String>
)

data class OfflineBotContext(
    val telemetry: DeviceTelemetrySnapshot,
    val realTimeFps: RealTimeFpsData,
    val session: ActiveGamingSessionState,
    val permissions: PermissionStatusSnapshot,
    val multitaskingCaps: MultitaskingCapabilityReport,
    val settings: GlobalSettingsState,
    val boostReport: GameBoostReport,
    val installedAppsCount: Int,
    val configuredGamesCount: Int
)

/**
 * 100% Offline HVNIXO Expert Knowledge & Live Hardware Diagnostic Engine.
 * Zero network calls, zero AI APIs — direct deterministic answers in English & Hinglish.
 */
object HvnixoOfflineAssistant {

    fun computeReadiness(ctx: OfflineBotContext): OfflineReadinessReport {
        var score = 100
        val checks = mutableListOf<String>()

        if (!ctx.permissions.overlayGranted) {
            score -= 22
            checks += "Overlay permission missing (needed for Sidebar, FPS, HUD, Crosshair & Dock)"
        } else {
            checks += "Overlay permission granted"
        }

        if (!ctx.permissions.dndPolicyGranted) {
            score -= 12
            checks += "Do Not Disturb access missing (needed to block calls & alerts)"
        } else {
            checks += "DND focus access granted"
        }

        if (ctx.telemetry.ramUsagePercent >= 85) {
            score -= 18
            checks += "RAM usage high (${ctx.telemetry.ramUsagePercent}%) — run Game Booster"
        } else {
            checks += "RAM healthy (${ctx.telemetry.availableRamMb} MB free)"
        }

        if (ctx.telemetry.batteryTempC >= 42f) {
            score -= 18
            checks += "Device warm (${ctx.telemetry.batteryTempC}°C) — lower brightness or pause fast charging"
        } else {
            checks += "Thermal state good (${ctx.telemetry.batteryTempC}°C)"
        }

        if (ctx.telemetry.batteryPercent in 1..19) {
            score -= 12
            checks += "Low battery (${ctx.telemetry.batteryPercent}%)"
        }

        val clamped = score.coerceIn(0, 100)
        val label = when {
            clamped >= 85 -> "Ready to Play"
            clamped >= 60 -> "Playable (Minor Tweaks Suggested)"
            else -> "Optimize Before Playing"
        }
        return OfflineReadinessReport(score = clamped, statusLabel = label, checks = checks)
    }

    fun answerQuestion(rawQuery: String, ctx: OfflineBotContext): OfflineBotReply {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) {
            return OfflineBotReply("Ask anything about HVNIXO: CPU/GPU/RAM, Floating Apps, Voice Changer, Sidebar, Permissions, Boost, or Crosshair.")
        }

        val isHinglish = containsAny(
            q,
            listOf(
                "kaise", "kya", "kitna", "kitni", "kyu", "kyun", "nahi", "nhi",
                "chalu", "band", "dikhao", "batao", "bata", "karo", "kare",
                "karna", "wala", "hai", "hoga", "mera", "mere", "bhai", "kaam"
            )
        )

        // 1. Live Telemetry / CPU / GPU / RAM / FPS / Thermal
        if (containsAny(q, listOf("cpu", "gpu", "ram", "fps", "temp", "temperature", "heat", "thermal", "battery", "telemetry", "meter", "usage", "status"))) {
            val t = ctx.telemetry
            val fps = ctx.realTimeFps.fps
            val sessionLine = if (ctx.session.isActive) {
                "Session ON: ${ctx.session.activeGameName} (${ctx.session.elapsedSeconds}s)"
            } else {
                "Session: Standby"
            }
            val msg = buildString {
                appendLine("$sessionLine")
                appendLine("CPU: ${t.cpuLoadPercent}% (${t.cpuCoreCount} cores${t.cpuAvgMhz?.let { ", $it MHz" } ?: ""})")
                appendLine("GPU Meter: ${t.gpuMeterPercent}% | Live FPS: $fps (${t.displayRefreshHz}Hz panel)")
                appendLine("RAM: ${t.ramUsagePercent}% used (${t.availableRamMb} MB free / ${t.totalRamMb} MB)")
                append("Battery: ${t.batteryPercent}% at ${t.batteryTempC}°C (${t.thermalStatusLabel})")
            }
            return OfflineBotReply(
                answer = msg,
                action = OfflineBotAction.OPEN_TELEMETRY_CHARTS,
                actionLabel = "Open Telemetry Charts"
            )
        }

        // 2. Gaming Readiness / Check
        if (containsAny(q, listOf("ready", "readiness", "check", "diagnos", "health", "lag", "slow", "hang"))) {
            val r = computeReadiness(ctx)
            val msg = buildString {
                appendLine("Readiness Score: ${r.score}/100 (${r.statusLabel})")
                r.checks.forEach { appendLine("• $it") }
            }.trimEnd()
            return OfflineBotReply(
                answer = msg,
                action = if (ctx.telemetry.ramUsagePercent >= 75) OfflineBotAction.RUN_BOOST else OfflineBotAction.OPEN_TELEMETRY_CHARTS,
                actionLabel = if (ctx.telemetry.ramUsagePercent >= 75) "Boost RAM Now" else "View Telemetry"
            )
        }

        // 3. Game Booster
        if (containsAny(q, listOf("boost", "booster", "clean", "clear", "memory", "process", "kill"))) {
            val r = ctx.boostReport
            val msg = if (r.totalBoostsCount > 0) {
                "Game Booster trims background processes using Android ActivityManager. Last boost: +${r.ramFreedMb} MB freed (${r.processesSignaledCount} processes signaled), ${ctx.telemetry.availableRamMb} MB free now. Android blocks non-root apps from killing protected foreground services."
            } else {
                "Tap Boost Now to clear background processes and trim memory before launching a game. Available RAM right now: ${ctx.telemetry.availableRamMb} MB."
            }
            return OfflineBotReply(
                answer = msg,
                action = OfflineBotAction.RUN_BOOST,
                actionLabel = "Run Game Boost"
            )
        }

        // 4. Floating Apps / Dual Window / Instagram / WhatsApp / Freeform / Split-Screen
        if (containsAny(q, listOf("float", "mini app", "dual", "window", "instagram", "whatsapp", "youtube", "chrome", "telegram", "split", "freeform", "multi", "dock"))) {
            val caps = ctx.multitaskingCaps
            val msg = buildString {
                appendLine("Detected ${ctx.installedAppsCount} installed apps via PackageManager (${ctx.settings.floatingAppsPackages.size} favourites pinned).")
                appendLine("HVNIXO launches the real installed Android app directly (no WebView, login & data stay intact):")
                appendLine("1. Freeform Floating Window (when ${caps.oemName} / Android allows freeform)")
                appendLine("2. Split-Screen Adjacent Mode (${if (caps.isSplitScreenSupported) "Supported" else "Android 7+ required"})")
                append("3. Full-Screen Native fallback if your ROM blocks third-party freeform.")
            }
            return OfflineBotReply(
                answer = msg,
                action = OfflineBotAction.OPEN_TOOLS,
                actionLabel = "Open Floating Apps"
            )
        }

        // 5. Edge Sidebar / Assistant Panel
        if (containsAny(q, listOf("sidebar", "swipe", "edge", "handle", "panel", "overlay", "assistant"))) {
            val sideText = ctx.settings.sidebarSide.name
            val overlayOk = ctx.permissions.overlayGranted
            val msg = if (!overlayOk) {
                "Floating Sidebar needs 'Display over other apps' permission. Once granted, a thin blue handle stays on the $sideText edge — swipe inward to open ONLY the compact gaming panel over your game (never opens the main app). Long-press or drag vertically to move edges."
            } else {
                "Sidebar is ${if (ctx.settings.sidebarEnabled) "ON ($sideText edge)" else "OFF"}. Swipe inward from the $sideText edge pill to open the compact overlay over any game. Drag to move sides; tap 'Open App' inside the panel only if you want the main app."
            }
            return OfflineBotReply(
                answer = msg,
                action = if (!overlayOk) OfflineBotAction.GRANT_OVERLAY else OfflineBotAction.TOGGLE_SIDEBAR,
                actionLabel = if (!overlayOk) "Grant Overlay" else "Toggle Sidebar Overlay"
            )
        }

        // 6. Voice Changer
        if (containsAny(q, listOf("voice", "mic", "robot", "cartoon", "helium", "alien", "deep", "female", "male", "child", "audio", "eq", "sound"))) {
            val preset = ctx.settings.voicePreset.displayName
            val msg = buildString {
                appendLine("Voice Changer has 8 real-time PCM DSP presets: Child, Female, Male, Robot, Cartoon, Deep, Alien, Helium (plus Original bypass) with Pitch, Intensity, Echo, Reverb, Modulation & Wet/Dry sliders.")
                appendLine("Active preset: $preset | 5s Voice Test records 5 seconds and plays it with your selected filter.")
                append("Important Android rule: Standard Android blocks injecting modified mic audio into external game voice chats (like BGMI/Free Fire mic); preview, comparison, and live headphone monitoring run locally in HVNIXO.")
            }
            return OfflineBotReply(
                answer = msg,
                action = OfflineBotAction.OPEN_VOICE_AUDIO,
                actionLabel = "Open Voice Studio"
            )
        }

        // 7. Aim Crosshair Reticle & Telemetry HUD
        if (containsAny(q, listOf("crosshair", "aim", "reticle", "dot", "hud"))) {
            val styleNames = listOf("Cross + Dot", "Tactical Circle", "Precision Dot")
            val activeStyle = styleNames.getOrElse(ctx.settings.aimCrosshairStyle) { "Cross + Dot" }
            val msg = "Aim Crosshair is ${if (ctx.settings.aimCrosshairEnabled) "ON" else "OFF"} ($activeStyle, ${ctx.settings.aimCrosshairSizeDp}dp) and uses touch-passthrough overlay so game taps are never blocked. Live Telemetry HUD is ${if (ctx.settings.telemetryHudEnabled) "ON" else "OFF"} for floating CPU/GPU/RAM/FPS monitoring."
            return OfflineBotReply(
                answer = msg,
                action = OfflineBotAction.OPEN_TOOLS,
                actionLabel = "Configure Crosshair & Tools"
            )
        }

        // 8. Game Mode / Calls / Notifications / Brightness / Mistouch / Screen Record
        if (containsAny(q, listOf("game mode", "dnd", "notif", "call", "calls", "bright", "rotation", "mistouch", "lock", "screenshot", "record", "esports", "restore"))) {
            val p = ctx.permissions
            val msg = buildString {
                appendLine("Ultra Game Mode currently ${if (ctx.session.isActive) "ACTIVE (${ctx.session.activeGameName})" else "STANDBY"}.")
                appendLine("• Notifications & Calls: ${if (p.dndPolicyGranted) "DND ready" else "Grant DND Access in Settings"}")
                appendLine("• Brightness & Rotation Lock: ${if (p.writeSettingsGranted) "Modify Settings ready" else "Grant Modify Settings in Settings"}")
                append("All changed system settings are backed up before starting and auto-restored when you stop Game Mode.")
            }
            return OfflineBotReply(
                answer = msg,
                action = OfflineBotAction.START_OR_STOP_GAME_MODE,
                actionLabel = if (ctx.session.isActive) "Stop & Restore" else "Start Game Mode"
            )
        }

        // 9. Permissions / Troubleshooting / Keep Running / Exit
        if (containsAny(q, listOf("permission", "grant", "allow", "error", "fix", "work", "not working", "stop", "exit", "kill app", "background", "keep"))) {
            val p = ctx.permissions
            val missing = mutableListOf<String>()
            if (!p.overlayGranted) missing += "Display Over Other Apps"
            if (!p.dndPolicyGranted) missing += "Do Not Disturb Policy"
            if (!p.writeSettingsGranted) missing += "Modify System Settings"
            if (!p.usageStatsGranted) missing += "Usage Access (auto foreground game detection)"
            if (!p.recordAudioGranted) missing += "Microphone (for 5s Voice Test)"
            val permLine = if (missing.isEmpty()) "All key permissions are granted." else "Missing permissions: ${missing.joinToString(", ")}."
            val keepLine = "Keep Assistant Running is ${if (ctx.settings.keepGameAssistantRunning) "ON (overlays stay after swiping app away)" else "OFF (default — closing HVNIXO stops all overlays & restores settings)"}."
            return OfflineBotReply(
                answer = "$permLine\n$keepLine",
                action = OfflineBotAction.OPEN_SETTINGS,
                actionLabel = "Open Settings"
            )
        }

        // 10. Language / Offline capability confirmation
        if (containsAny(q, listOf("lang", "hindi", "english", "bhasha", "offline", "ai", "internet"))) {
            val reply = if (isHinglish) {
                "Ye bot 100% offline rule-engine hai — koi AI ya internet use nahi hota. App 30 languages support karta hai (Settings → Language). Current language: ${ctx.settings.language.nativeName}."
            } else {
                "This assistant runs 100% offline on local rules and live device state (zero AI, zero internet). HVNIXO supports 30 languages under Settings → Language. Current: ${ctx.settings.language.nativeName}."
            }
            return OfflineBotReply(
                answer = reply,
                action = OfflineBotAction.OPEN_SETTINGS,
                actionLabel = "Open Settings"
            )
        }

        // Default direct help
        val helpText = if (isHinglish) {
            "Seedha puchho: 'CPU GPU status', 'Floating Instagram kaise khole', 'Game Boost karo', 'Voice Changer info', 'Sidebar swipe', 'Crosshair on', ya 'Permissions check'. (${ctx.configuredGamesCount} games configured, ${ctx.installedAppsCount} apps scanned)"
        } else {
            "Ask directly about: CPU/GPU/RAM/FPS status, Readiness check, Game Boost, Floating Apps (Instagram/WhatsApp/Split-Screen), Edge Sidebar, Voice Changer, Aim Crosshair/HUD, or Permissions. (${ctx.configuredGamesCount} games configured, ${ctx.installedAppsCount} apps scanned)"
        }
        return OfflineBotReply(answer = helpText)
    }

    private fun containsAny(text: String, keywords: List<String>): Boolean {
        for (kw in keywords) {
            val matched = when {
                kw.contains(' ') -> text.contains(kw)
                kw.length <= 4 -> Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(text)
                else -> Regex("\\b${Regex.escape(kw)}").containsMatchIn(text)
            }
            if (matched) return true
        }
        return false
    }
}
