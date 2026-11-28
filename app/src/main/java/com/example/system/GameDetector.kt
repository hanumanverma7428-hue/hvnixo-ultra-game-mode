package com.example.system

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.db.GameProfileEntity
import com.example.data.db.PerformanceProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class InstalledAppItem(
    val packageName: String,
    val displayName: String,
    val isDetectedGame: Boolean,
    val categoryLabel: String
)

class GameDetector(private val context: Context) {

    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()

    private val knownGamePackages = mapOf(
        "com.dts.freefireth" to "Free Fire",
        "com.dts.freefiremax" to "Free Fire MAX",
        "com.pubg.imobile" to "BGMI",
        "com.tencent.ig" to "PUBG Mobile",
        "com.activision.callofduty.shooter" to "Call of Duty Mobile",
        "com.garena.game.codm" to "Call of Duty Mobile",
        "com.mojang.minecraftpe" to "Minecraft",
        "com.miHoYo.GenshinImpact" to "Genshin Impact",
        "com.mobile.legends" to "Mobile Legends",
        "com.supercell.brawlstars" to "Brawl Stars",
        "com.supercell.clashroyale" to "Clash Royale",
        "com.supercell.clashofclans" to "Clash of Clans",
        "com.roblox.client" to "Roblox",
        "com.gameloft.android.ANMP.GloftA9HM" to "Asphalt Legends",
        "com.ea.gp.fifamobile" to "EA SPORTS FC Mobile",
        "jp.konami.pesam" to "eFootball"
    )

    private val gameKeywords = listOf(
        "game", "pubg", "bgmi", "freefire", "minecraft", "codm", "callofduty",
        "supercell", "gameloft", "mihoyo", "genshin", "roblox", "asphalt",
        "brawlstars", "mobilelegends", "riotgames", "efootball"
    )

    suspend fun scanLaunchableApps(): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        }

        val seenPackages = HashSet<String>()
        val items = mutableListOf<InstalledAppItem>()
        for (ri in resolveInfos) {
            val appInfo = ri.activityInfo?.applicationInfo ?: continue
            val pkg = appInfo.packageName
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue
            if (pm.getLaunchIntentForPackage(pkg) == null) continue

            val label = ri.loadLabel(pm).toString().trim().takeUnless { it.isEmpty() }
                ?: pm.getApplicationLabel(appInfo).toString()

            val isAndroidGameCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category == ApplicationInfo.CATEGORY_GAME
            } else {
                @Suppress("DEPRECATION")
                (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            }

            val lowerPkg = pkg.lowercase()
            val isKnownGame = knownGamePackages.containsKey(pkg) ||
                gameKeywords.any { lowerPkg.contains(it) }

            val detectedGame = isAndroidGameCategory || isKnownGame
            val categoryLabel = when {
                detectedGame && knownGamePackages.containsKey(pkg) -> "Esports / Popular Game"
                detectedGame -> "Installed Game"
                else -> "Installed App"
            }

            items.add(
                InstalledAppItem(
                    packageName = pkg,
                    displayName = label,
                    isDetectedGame = detectedGame,
                    categoryLabel = categoryLabel
                )
            )
        }
        items.sortedWith(compareByDescending<InstalledAppItem> { it.isDetectedGame }.thenBy { it.displayName.lowercase() })
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            context.packageManager.getLaunchIntentForPackage(packageName) != null
        }.getOrDefault(false)
    }

    fun invalidatePackageCache(packageName: String? = null) {
        if (packageName == null) {
            iconCache.clear()
        } else {
            iconCache.remove(packageName)
        }
    }

    fun defaultProfileForApp(app: InstalledAppItem, manuallyAdded: Boolean = false): GameProfileEntity {
        val lower = app.displayName.lowercase()
        val isCompetitiveShooter = lower.contains("free fire") ||
            lower.contains("bgmi") ||
            lower.contains("pubg") ||
            lower.contains("call of duty") ||
            lower.contains("cod") ||
            lower.contains("valorant")

        return GameProfileEntity(
            packageName = app.packageName,
            displayName = app.displayName,
            categoryLabel = app.categoryLabel,
            isAutoDetected = app.isDetectedGame,
            isManuallyAdded = manuallyAdded,
            isPinned = true,
            performanceProfile = if (isCompetitiveShooter) PerformanceProfile.PERFORMANCE else PerformanceProfile.BALANCED,
            esportsMode = isCompetitiveShooter,
            blockNotifications = true,
            blockFloatingNotifications = true,
            hideNotificationPreviews = true,
            silenceCalls = isCompetitiveShooter,
            lockRotation = true,
            mistouchProtection = true,
            edgeTouchGuard = true,
            threeFingerGuard = true
        )
    }

    fun loadAppIcon(packageName: String): ImageBitmap? {
        iconCache[packageName]?.let { return it }
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = drawableToBitmap(drawable)
            bitmap.asImageBitmap().also { iconCache[packageName] = it }
        }.getOrNull()
    }

    fun loadAppIconDrawable(packageName: String): Drawable? {
        return runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull()
    }

    fun findDefaultBrowserPackage(): InstalledAppItem? {
        val pm = context.packageManager
        val browserIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com")).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(browserIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(browserIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        val pkg = resolved?.activityInfo?.packageName
        if (!pkg.isNullOrBlank() && pkg != context.packageName && pkg != "android" && isPackageInstalled(pkg)) {
            val label = runCatching {
                val ai = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(ai).toString()
            }.getOrDefault("Browser")
            return InstalledAppItem(
                packageName = pkg,
                displayName = label,
                isDetectedGame = false,
                categoryLabel = "Installed Browser"
            )
        }
        val candidates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(browserIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(browserIntent, PackageManager.MATCH_ALL)
        }
        for (ri in candidates) {
            val candPkg = ri.activityInfo?.packageName ?: continue
            if (candPkg != context.packageName && isPackageInstalled(candPkg)) {
                return InstalledAppItem(
                    packageName = candPkg,
                    displayName = ri.loadLabel(pm).toString().ifBlank { "Browser" },
                    isDetectedGame = false,
                    categoryLabel = "Installed Browser"
                )
            }
        }
        return null
    }

    fun launchPackage(packageName: String): Boolean {
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ?: return false
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 128
        val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 128
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
