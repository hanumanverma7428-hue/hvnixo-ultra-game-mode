package com.example.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class GameBoostReport(
    val isBoosting: Boolean = false,
    val lastBoostTimestampMs: Long = 0L,
    val lastBoostReason: String = "Ready",
    val ramBeforeAvailableMb: Long = 0L,
    val ramAfterAvailableMb: Long = 0L,
    val ramFreedMb: Long = 0L,
    val processesSignaledCount: Int = 0,
    val totalBoostsCount: Int = 0
)

class GameBoosterEngine(
    private val context: Context,
    private val telemetryMonitor: DeviceTelemetryMonitor
) {
    private val _report = MutableStateFlow(GameBoostReport())
    val report: StateFlow<GameBoostReport> = _report.asStateFlow()

    private val essentialKeywords = listOf(
        "telecom", "telephony", "dialer", "phone", "emergency",
        "cellbroadcast", "ims", "stk", "systemui", "settings",
        "keyguard", "inputmethod", "keyboard", "launcher",
        "clock", "alarm", "contacts", "messaging", "mms"
    )

    suspend fun runBoost(
        reason: String,
        targetGamePackage: String? = null
    ): GameBoostReport = withContext(Dispatchers.IO) {
        if (_report.value.isBoosting) return@withContext _report.value

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val beforeInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(beforeInfo)
        val availBeforeMb = beforeInfo.availMem / (1024L * 1024L)

        _report.value = _report.value.copy(
            isBoosting = true,
            lastBoostReason = reason,
            ramBeforeAvailableMb = availBeforeMb
        )

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val launchables = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val candidates = HashSet<String>()
        for (ri in launchables) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg != context.packageName && pkg != targetGamePackage && !isEssentialPackage(pkg)) {
                candidates.add(pkg)
            }
        }

        val running = runCatching { am.runningAppProcesses }.getOrNull().orEmpty()
        for (proc in running) {
            val pkgs = proc.pkgList ?: continue
            for (pkg in pkgs) {
                if (pkg != context.packageName && pkg != targetGamePackage && !isEssentialPackage(pkg)) {
                    candidates.add(pkg)
                }
            }
        }

        var signaledCount = 0
        for (pkg in candidates) {
            val ok = runCatching {
                am.killBackgroundProcesses(pkg)
                true
            }.getOrDefault(false)
            if (ok) signaledCount++
        }

        runCatching { System.gc() }
        delay(320L)

        val afterInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(afterInfo)
        val availAfterMb = afterInfo.availMem / (1024L * 1024L)
        val freedMb = (availAfterMb - availBeforeMb).coerceAtLeast(0L)

        telemetryMonitor.refreshNow()

        val finished = GameBoostReport(
            isBoosting = false,
            lastBoostTimestampMs = System.currentTimeMillis(),
            lastBoostReason = reason,
            ramBeforeAvailableMb = availBeforeMb,
            ramAfterAvailableMb = availAfterMb,
            ramFreedMb = freedMb,
            processesSignaledCount = signaledCount,
            totalBoostsCount = _report.value.totalBoostsCount + 1
        )
        _report.value = finished
        finished
    }

    private fun isEssentialPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower == "android" || essentialKeywords.any { lower.contains(it) }
    }
}
