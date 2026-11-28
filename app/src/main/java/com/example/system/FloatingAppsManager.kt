package com.example.system

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import kotlin.math.roundToInt

data class MultitaskingCapabilityReport(
    val isFreeformSupported: Boolean,
    val isSplitScreenSupported: Boolean,
    val isOemFloatingCapable: Boolean,
    val isPipSupported: Boolean,
    val oemName: String,
    val freeformSourceLabel: String,
    val compatibilitySummary: String
)

data class FloatingWindowBoundsConfig(
    val xDp: Int = 36,
    val yDp: Int = 120,
    val widthDp: Int = 300,
    val heightDp: Int = 390,
    val opacity: Float = 0.94f,
    val preferSplitScreen: Boolean = false
)

enum class NativeLaunchMode {
    AUTO_FLOATING,
    FREEFORM_WINDOW,
    SPLIT_SCREEN,
    FULL_SCREEN
}

sealed class FloatingLaunchOutcome {
    data class LaunchedFreeform(
        val appName: String,
        val packageName: String,
        val note: String
    ) : FloatingLaunchOutcome()

    data class LaunchedSplitScreen(
        val appName: String,
        val packageName: String,
        val note: String
    ) : FloatingLaunchOutcome()

    data class LaunchedFullScreen(
        val appName: String,
        val packageName: String,
        val note: String
    ) : FloatingLaunchOutcome()

    data class NotInstalled(
        val appName: String,
        val packageName: String,
        val reason: String
    ) : FloatingLaunchOutcome()

    data class UnsupportedFallback(
        val appName: String,
        val packageName: String,
        val reason: String,
        val canTrySplitScreen: Boolean,
        val canLaunchFullScreen: Boolean,
        val oemHint: String? = null
    ) : FloatingLaunchOutcome()
}

class FloatingAppsManager(private val context: Context) {

    fun inspectCapabilities(): MultitaskingCapabilityReport {
        val pm = context.packageManager
        val hwFreeform = pm.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        val devFreeform = runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val lowerMfg = manufacturer.lowercase()

        val oemLabel = when {
            lowerMfg.contains("xiaomi") || lowerMfg.contains("redmi") || lowerMfg.contains("poco") -> "Xiaomi HyperOS / MIUI"
            lowerMfg.contains("samsung") -> "Samsung One UI"
            lowerMfg.contains("vivo") || lowerMfg.contains("iqoo") -> "Vivo OriginOS / FuntouchOS"
            lowerMfg.contains("oppo") || lowerMfg.contains("realme") || lowerMfg.contains("oneplus") -> "ColorOS / OxygenOS"
            lowerMfg.contains("google") -> "Pixel Android"
            manufacturer.isNotEmpty() -> manufacturer
            else -> "Android Device"
        }

        val oemMultiWindow = lowerMfg.contains("samsung") ||
            lowerMfg.contains("xiaomi") ||
            lowerMfg.contains("redmi") ||
            lowerMfg.contains("poco") ||
            lowerMfg.contains("vivo") ||
            lowerMfg.contains("iqoo") ||
            lowerMfg.contains("oppo") ||
            lowerMfg.contains("realme") ||
            lowerMfg.contains("oneplus")

        val freeform = hwFreeform || devFreeform
        val splitSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N
        val pip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            pm.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

        val sourceLabel = when {
            hwFreeform -> "Native Freeform Windowing Enabled"
            devFreeform -> "Developer Freeform Support Active"
            oemMultiWindow -> "$oemLabel • Split-Screen & OEM Windowing Ready"
            else -> "$oemLabel • Split-Screen Ready (Freeform Restricted by ROM)"
        }

        val summary = when {
            freeform -> "Priority 1 OS Freeform windows & Priority 2 Split-Screen are supported. Real installed apps launch directly keeping all logins intact."
            oemMultiWindow -> "Uses Android Freeform launch options when permitted by $oemLabel, with instant Priority 2 Split-Screen & Full-Screen fallback. Real apps always open natively."
            else -> "Stock Android restricts third-party apps from forcing OS Freeform unless enabled in Developer Options. Priority 2 Split-Screen & Full-Screen native launch are available."
        }

        return MultitaskingCapabilityReport(
            isFreeformSupported = freeform,
            isSplitScreenSupported = splitSupported,
            isOemFloatingCapable = oemMultiWindow,
            isPipSupported = pip,
            oemName = oemLabel,
            freeformSourceLabel = sourceLabel,
            compatibilitySummary = summary
        )
    }

    /**
     * Picks up to 6 initial favourite apps from actually installed non-game apps
     * using Android's system ApplicationInfo categories (no hardcoded sample list).
     */
    fun pickDefaultFloatingPackages(installed: List<InstalledAppItem>): Set<String> {
        val pm = context.packageManager
        val prioritized = installed.filter { !it.isDetectedGame }.sortedByDescending { item ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val cat = runCatching {
                    pm.getApplicationInfo(item.packageName, 0).category
                }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
                when (cat) {
                    ApplicationInfo.CATEGORY_SOCIAL -> 4
                    ApplicationInfo.CATEGORY_VIDEO -> 3
                    ApplicationInfo.CATEGORY_AUDIO -> 2
                    ApplicationInfo.CATEGORY_PRODUCTIVITY -> 1
                    else -> 0
                }
            } else {
                0
            }
        }
        return prioritized.take(6).map { it.packageName }.toSet()
    }

    fun isPackageResizeable(packageName: String): Boolean {
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            val resolve = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(intent, 0)
            }
            val ai: ActivityInfo = resolve?.activityInfo ?: return false
            // ActivityInfo.RESIZE_MODE_UNRESIZEABLE == 0 in Android SDK internals; check safely
            val resizeField = runCatching {
                ActivityInfo::class.java.getField("resizeMode").getInt(ai)
            }.getOrNull()
            resizeField == null || resizeField != 0
        }.getOrDefault(true)
    }

    fun launchApp(
        packageName: String,
        displayName: String,
        boundsConfig: FloatingWindowBoundsConfig,
        mode: NativeLaunchMode = if (boundsConfig.preferSplitScreen) NativeLaunchMode.SPLIT_SCREEN else NativeLaunchMode.AUTO_FLOATING
    ): FloatingLaunchOutcome {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return FloatingLaunchOutcome.NotInstalled(
                appName = displayName,
                packageName = packageName,
                reason = "$displayName is not installed or has no launchable activity on this device."
            )

        val caps = inspectCapabilities()
        val resizeable = isPackageResizeable(packageName)

        return when (mode) {
            NativeLaunchMode.FULL_SCREEN -> launchFullScreenInternal(launchIntent, packageName, displayName)
            NativeLaunchMode.SPLIT_SCREEN -> {
                if (!caps.isSplitScreenSupported) {
                    FloatingLaunchOutcome.UnsupportedFallback(
                        appName = displayName,
                        packageName = packageName,
                        reason = "Android Split-Screen requires Android 7.0+.",
                        canTrySplitScreen = false,
                        canLaunchFullScreen = true
                    )
                } else if (!resizeable) {
                    FloatingLaunchOutcome.UnsupportedFallback(
                        appName = displayName,
                        packageName = packageName,
                        reason = "$displayName declares itself non-resizeable and does not support split-screen/freeform on this ROM.",
                        canTrySplitScreen = false,
                        canLaunchFullScreen = true
                    )
                } else {
                    launchAdjacentSplitScreen(launchIntent, packageName, displayName)
                }
            }
            NativeLaunchMode.FREEFORM_WINDOW, NativeLaunchMode.AUTO_FLOATING -> {
                if (!resizeable) {
                    return FloatingLaunchOutcome.UnsupportedFallback(
                        appName = displayName,
                        packageName = packageName,
                        reason = "$displayName declares itself non-resizeable; Android blocks forcing it into a floating window.",
                        canTrySplitScreen = false,
                        canLaunchFullScreen = true,
                        oemHint = "Open Full-Screen natively instead (session preserved)."
                    )
                }

                // Priority 1: Native Android Freeform Multi-Window (or Priority 3 OEM Freeform attempt when capable)
                if (caps.isFreeformSupported) {
                    val ok = launchWithFreeformBounds(launchIntent, boundsConfig)
                    if (ok) {
                        return FloatingLaunchOutcome.LaunchedFreeform(
                            appName = displayName,
                            packageName = packageName,
                            note = "Launched $displayName in native Android freeform floating window (${boundsConfig.widthDp}×${boundsConfig.heightDp}dp)."
                        )
                    }
                }

                // Priority 3: Try OEM Freeform ActivityOptions if OEM supports multi-window
                if (caps.isOemFloatingCapable && mode == NativeLaunchMode.AUTO_FLOATING) {
                    val oemOk = launchWithFreeformBounds(launchIntent, boundsConfig)
                    if (oemOk) {
                        return FloatingLaunchOutcome.LaunchedFreeform(
                            appName = displayName,
                            packageName = packageName,
                            note = "Launched $displayName with ${caps.oemName} floating/multi-window bounds."
                        )
                    }
                }

                // Priority 2 / Honest Compatibility Notice (NO WebView substitution!)
                FloatingLaunchOutcome.UnsupportedFallback(
                    appName = displayName,
                    packageName = packageName,
                    reason = "Freeform floating windows are disabled or restricted on ${caps.oemName}. Enable 'Freeform Windows' in Developer Options or use Split-Screen / Full-Screen native launch.",
                    canTrySplitScreen = caps.isSplitScreenSupported,
                    canLaunchFullScreen = true,
                    oemHint = if (caps.isOemFloatingCapable) "Tip: You can also use ${caps.oemName} Recents → Floating Window on $displayName." else null
                )
            }
        }
    }

    fun launchInSplitScreen(packageName: String, displayName: String): FloatingLaunchOutcome {
        return launchApp(
            packageName = packageName,
            displayName = displayName,
            boundsConfig = FloatingWindowBoundsConfig(preferSplitScreen = true),
            mode = NativeLaunchMode.SPLIT_SCREEN
        )
    }

    fun launchFullScreen(packageName: String, displayName: String): FloatingLaunchOutcome {
        return launchApp(
            packageName = packageName,
            displayName = displayName,
            boundsConfig = FloatingWindowBoundsConfig(),
            mode = NativeLaunchMode.FULL_SCREEN
        )
    }

    private fun launchFullScreenInternal(
        launchIntent: Intent,
        packageName: String,
        displayName: String
    ): FloatingLaunchOutcome {
        val ok = runCatching {
            val intent = Intent(launchIntent).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val options = ActivityOptions.makeBasic()
                runCatching {
                    val method = ActivityOptions::class.java.getMethod(
                        "setLaunchWindowingMode",
                        Int::class.javaPrimitiveType
                    )
                    method.invoke(options, WINDOWING_MODE_FULLSCREEN)
                }
                context.startActivity(intent, options.toBundle())
            } else {
                context.startActivity(intent)
            }
            true
        }.getOrDefault(false)

        return if (ok) {
            FloatingLaunchOutcome.LaunchedFullScreen(
                appName = displayName,
                packageName = packageName,
                note = "Launched native $displayName app (login session & data preserved)."
            )
        } else {
            FloatingLaunchOutcome.NotInstalled(
                appName = displayName,
                packageName = packageName,
                reason = "$displayName could not be launched on this device."
            )
        }
    }

    private fun launchWithFreeformBounds(
        launchIntent: Intent,
        boundsConfig: FloatingWindowBoundsConfig
    ): Boolean {
        return runCatching {
            val metrics = context.resources.displayMetrics
            val widthPx = dpToPx(boundsConfig.widthDp).coerceIn(dpToPx(220), (metrics.widthPixels * 0.92f).roundToInt())
            val heightPx = dpToPx(boundsConfig.heightDp).coerceIn(dpToPx(240), (metrics.heightPixels * 0.85f).roundToInt())
            val leftPx = dpToPx(boundsConfig.xDp).coerceIn(0, (metrics.widthPixels - widthPx).coerceAtLeast(0))
            val topPx = dpToPx(boundsConfig.yDp).coerceIn(0, (metrics.heightPixels - heightPx).coerceAtLeast(0))
            val bounds = Rect(leftPx, topPx, leftPx + widthPx, topPx + heightPx)

            val options = ActivityOptions.makeBasic()
            options.setLaunchBounds(bounds)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    val method = ActivityOptions::class.java.getMethod(
                        "setLaunchWindowingMode",
                        Int::class.javaPrimitiveType
                    )
                    method.invoke(options, WINDOWING_MODE_FREEFORM)
                }
            }
            val intent = Intent(launchIntent).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
                )
            }
            context.startActivity(intent, options.toBundle())
            true
        }.getOrDefault(false)
    }

    private fun launchAdjacentSplitScreen(
        launchIntent: Intent,
        packageName: String,
        displayName: String
    ): FloatingLaunchOutcome {
        val ok = runCatching {
            val intent = Intent(launchIntent).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                )
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)

        return if (ok) {
            FloatingLaunchOutcome.LaunchedSplitScreen(
                appName = displayName,
                packageName = packageName,
                note = "Launched $displayName in adjacent Split-Screen mode."
            )
        } else {
            FloatingLaunchOutcome.UnsupportedFallback(
                appName = displayName,
                packageName = packageName,
                reason = "$displayName could not start in adjacent split-screen on this device.",
                canTrySplitScreen = false,
                canLaunchFullScreen = true
            )
        }
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()

    companion object {
        private const val WINDOWING_MODE_FULLSCREEN = 1
        private const val WINDOWING_MODE_FREEFORM = 5
    }
}
