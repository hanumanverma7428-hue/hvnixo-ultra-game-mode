package com.example.system

import android.app.ActivityManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class SmartPriorityReport(
    val activeGameName: String = "Standby",
    val activeGamePackage: String? = null,
    val actualAvailableRamMb: Long = 0L,
    val actualTotalRamMb: Long = 0L,
    val isLowMemory: Boolean = false,
    val cpuLoadActualPercent: Int? = null,
    val nonEssentialCandidates: List<String> = emptyList(),
    val processesTrimSignaled: Int = 0,
    val ramDeltaMb: Long = 0L,
    val thermalWarning: String? = null,
    val lowBatteryWarning: String? = null,
    val protectionRecommendations: List<String> = emptyList(),
    val lastUpdatedMs: Long = 0L,
    val statusSummary: String = "Ready — uses legitimate Android memory & priority APIs"
)

class SmartGamePriorityEngine(
    private val context: Context,
    private val telemetryMonitor: DeviceTelemetryMonitor
) {
    private val _report = MutableStateFlow(SmartPriorityReport())
    val report: StateFlow<SmartPriorityReport> = _report.asStateFlow()

    private val protectedKeywords = listOf(
        "telecom", "telephony", "dialer", "phone", "emergency",
        "cellbroadcast", "ims", "stk", "systemui", "settings",
        "keyguard", "inputmethod", "keyboard", "launcher", "nexuslauncher",
        "pixel.launcher", "miui.home", "bbk.launcher", "sec.android.app.launcher",
        "clock", "alarm", "contacts", "messaging", "mms", "gms", "vending"
    )

    fun isEssentialSystemOrCommsPackage(pm: PackageManager, packageName: String): Boolean {
        if (packageName == context.packageName || packageName == "android") return true
        val lower = packageName.lowercase()
        if (protectedKeywords.any { lower.contains(it) }) return true

        val appInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
        }.getOrNull() ?: return true

        val isCoreSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
            (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
        if (isCoreSystem && (appInfo.flags and ApplicationInfo.FLAG_PERSISTENT) != 0) {
            return true
        }
        return false
    }

    fun detectForegroundPackage(): String? {
        if (!PermissionHelper.hasUsageStatsPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val now = System.currentTimeMillis()
        val events = runCatching { usm.queryEvents(now - 10_000L, now) }.getOrNull() ?: return null
        var latest: String? = null
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                latest = event.packageName
            }
        }
        return latest
    }

    suspend fun runPriorityOptimization(
        activeGamePackage: String?,
        activeGameName: String?,
        beastModeActive: Boolean
    ): SmartPriorityReport = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

        val resolvedPkg = activeGamePackage ?: detectForegroundPackage()?.takeIf { it != context.packageName }
        val resolvedName = when {
            !activeGameName.isNullOrBlank() && activeGameName != "Universal Focus" -> activeGameName
            resolvedPkg != null -> runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(resolvedPkg, 0)).toString()
            }.getOrDefault(resolvedPkg)
            else -> "Active Session"
        }

        val beforeInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(beforeInfo)
        val availBeforeMb = beforeInfo.availMem / (1024L * 1024L)
        val totalMb = beforeInfo.totalMem / (1024L * 1024L)

        // Identify non-essential launchable background packages (never touching telecom, emergency, system UI, or active game)
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val launchables = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val candidates = LinkedHashSet<String>()
        for (ri in launchables) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == resolvedPkg || pkg == context.packageName) continue
            if (!isEssentialSystemOrCommsPackage(pm, pkg)) {
                candidates.add(pkg)
            }
        }

        val running = runCatching { am.runningAppProcesses }.getOrNull().orEmpty()
        for (proc in running) {
            val pkgs = proc.pkgList ?: continue
            for (pkg in pkgs) {
                if (pkg == resolvedPkg || pkg == context.packageName) continue
                if (!isEssentialSystemOrCommsPackage(pm, pkg)) {
                    candidates.add(pkg)
                }
            }
        }

        var signaled = 0
        if (beastModeActive) {
            for (pkg in candidates) {
                val ok = runCatching {
                    am.killBackgroundProcesses(pkg)
                    true
                }.getOrDefault(false)
                if (ok) signaled++
            }
            runCatching { System.gc() }
            delay(250L)
        }

        val afterInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(afterInfo)
        val availAfterMb = afterInfo.availMem / (1024L * 1024L)
        val deltaMb = (availAfterMb - availBeforeMb).coerceAtLeast(0L)

        telemetryMonitor.refreshNow()
        val tel = telemetryMonitor.telemetry.value
        val (thermalWarn, batteryWarn, recs) = evaluateProtectionWarnings(tel)

        val candidateNames = candidates.take(6).mapNotNull { pkg ->
            runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
        }

        val summary = if (beastModeActive) {
            "Priority: $resolvedName • OS trimmed $signaled cached processes • ${availAfterMb}MB free"
        } else {
            "Monitoring $resolvedName • ${availAfterMb}MB / ${totalMb}MB RAM free • Essential comms protected"
        }

        val next = SmartPriorityReport(
            activeGameName = resolvedName,
            activeGamePackage = resolvedPkg,
            actualAvailableRamMb = availAfterMb,
            actualTotalRamMb = totalMb,
            isLowMemory = afterInfo.lowMemory,
            cpuLoadActualPercent = tel.cpuLoadActualPercent,
            nonEssentialCandidates = candidateNames,
            processesTrimSignaled = signaled,
            ramDeltaMb = deltaMb,
            thermalWarning = thermalWarn,
            lowBatteryWarning = batteryWarn,
            protectionRecommendations = recs,
            lastUpdatedMs = System.currentTimeMillis(),
            statusSummary = summary
        )
        _report.value = next
        next
    }

    fun evaluateProtectionWarnings(tel: DeviceTelemetrySnapshot): Triple<String?, String?, List<String>> {
        val recs = mutableListOf<String>()
        val thermalWarning = when {
            tel.thermalSeverityLevel >= 3 || tel.batteryTempC >= 43f -> {
                recs.add("Switch to Balanced or Battery Saver to reduce heat.")
                recs.add("Lower screen brightness below 70% and close floating windows.")
                "High Thermal (${tel.batteryTempC}°C) — Risk of throttling"
            }
            tel.thermalSeverityLevel == 2 || tel.batteryTempC >= 39.5f -> {
                recs.add("Device is warming up (${tel.batteryTempC}°C). Avoid charging while playing.")
                "Warm Device (${tel.batteryTempC}°C)"
            }
            else -> null
        }

        val lowBatteryWarning = if (tel.batteryPercent in 1..20 && !tel.isCharging) {
            recs.add("Battery at ${tel.batteryPercent}%. Enable Battery Saver or lower frame target.")
            "Low Battery (${tel.batteryPercent}%)"
        } else {
            null
        }

        if (tel.isLowMemory) {
            recs.add("OS reports Low Memory. Close unused apps via Android App Management.")
        }
        if (recs.isEmpty()) {
            recs.add("Thermals and memory look healthy for gaming.")
        }
        return Triple(thermalWarning, lowBatteryWarning, recs)
    }

    companion object {
        fun openAndroidAppManagementSettings(context: Context): Boolean {
            val candidates = listOf(
                Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_SETTINGS)
            )
            for (intent in candidates) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val ok = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (ok) return true
            }
            return false
        }
    }
}
