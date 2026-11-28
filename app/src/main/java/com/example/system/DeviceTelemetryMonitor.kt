package com.example.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Choreographer
import android.view.Display
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.roundToInt

data class CpuCoreTelemetry(
    val coreIndex: Int,
    val currentMhz: Int?,
    val maxMhz: Int?
)

data class DeviceTelemetrySnapshot(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val batteryCurrentMa: Int? = null,
    val thermalStatusLabel: String = "Nominal",
    val thermalSeverityLevel: Int = 0,
    val thermalHeadroomPct: Int? = null,
    val totalRamMb: Long = 0L,
    val usedRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val ramUsagePercent: Int = 0,
    val isLowMemory: Boolean = false,
    val cpuCores: List<CpuCoreTelemetry> = emptyList(),
    val cpuCoreCount: Int = Runtime.getRuntime().availableProcessors(),
    val cpuFreqReadable: Boolean = false,
    val cpuAvgMhz: Int? = null,
    val cpuMaxMhz: Int? = null,
    val cpuLoadPercent: Int = 0,
    val cpuLoadActualPercent: Int? = null,
    val cpuLoadSource: String = "Checking...",
    val cpuGovernor: String? = null,
    val gpuRenderer: String = "Detecting GPU...",
    val gpuVendor: String = "",
    val gpuLoadPercent: Int? = null,
    val gpuLoadActualPercent: Int? = null,
    val gpuClockMhz: Int? = null,
    val gpuMeterPercent: Int = 0,
    val gpuMeterSource: String = "Unsupported on device",
    val frameTimeMs: Float = 16.6f,
    val displayRefreshHz: Int = 60,
    val supportedRefreshRatesHz: List<Int> = listOf(60),
    val currentUiFps: Int = 60,
    val networkType: String = "Offline",
    val networkQualityLabel: String = "Checking...",
    val wifiSignalDbm: Int? = null,
    val wifiLinkSpeedMbps: Int? = null,
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
    val lastPingMs: Int? = null,
    val pingHistoryMs: List<Int> = emptyList(),
    val isPinging: Boolean = false,
    val tempHistoryC: List<Float> = emptyList(),
    val cpuHistoryPercent: List<Int> = emptyList(),
    val gpuHistoryPercent: List<Int> = emptyList(),
    val ramHistoryPercent: List<Int> = emptyList(),
    val sampleTimestampsMs: List<Long> = emptyList()
)

data class RealTimeFpsData(
    val fps: Int = 60,
    val frameTimeMs: Float = 16.6f,
    val targetRefreshHz: Int = 60,
    val samplingActive: Boolean = false,
    val minFps: Int = 60,
    val maxFps: Int = 60,
    val historyFps: List<Int> = emptyList()
)

class DeviceTelemetryMonitor(private val context: Context) {

    private val _telemetry = MutableStateFlow(DeviceTelemetrySnapshot())
    val telemetry: StateFlow<DeviceTelemetrySnapshot> = _telemetry.asStateFlow()

    private val _realTimeFps = MutableStateFlow(RealTimeFpsData())
    val realTimeFps: StateFlow<RealTimeFpsData> = _realTimeFps.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var pollingJob: Job? = null

    @Volatile
    private var pollingIntervalMs: Long = 1600L

    @Volatile
    private var fpsMonitoringActive = false

    val isFpsSamplingActive: Boolean
        get() = fpsMonitoringActive

    val isPollingActive: Boolean
        get() = pollingJob?.isActive == true

    @Volatile
    private var latestMeasuredFps = 60

    @Volatile
    private var latestFrameTimeMs = 16.6f

    private var frameCount = 0
    private var lastFrameWindowNs = 0L
    private var lastFrameTimestampNs = 0L

    private var prevCpuTotal = 0L
    private var prevCpuIdle = 0L

    @Volatile
    private var cachedGpuRenderer: String? = null

    @Volatile
    private var cachedGpuVendor: String? = null

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!fpsMonitoringActive) return
            if (lastFrameWindowNs == 0L) {
                lastFrameWindowNs = frameTimeNanos
            }
            if (lastFrameTimestampNs != 0L) {
                val deltaMs = (frameTimeNanos - lastFrameTimestampNs) / 1_000_000f
                if (deltaMs in 1f..250f) {
                    latestFrameTimeMs = (latestFrameTimeMs * 0.7f) + (deltaMs * 0.3f)
                }
            }
            lastFrameTimestampNs = frameTimeNanos
            frameCount++
            val elapsedNs = frameTimeNanos - lastFrameWindowNs
            if (elapsedNs >= 500_000_000L) {
                val fps = ((frameCount * 1_000_000_000.0) / elapsedNs).roundToInt().coerceIn(1, 240)
                latestMeasuredFps = fps
                frameCount = 0
                lastFrameWindowNs = frameTimeNanos

                val prevFps = _realTimeFps.value
                val nextHistory = (prevFps.historyFps + fps).takeLast(30)
                val targetHz = _telemetry.value.displayRefreshHz.coerceAtLeast(30)
                _realTimeFps.value = RealTimeFpsData(
                    fps = fps,
                    frameTimeMs = latestFrameTimeMs,
                    targetRefreshHz = targetHz,
                    samplingActive = true,
                    minFps = nextHistory.minOrNull() ?: fps,
                    maxFps = nextHistory.maxOrNull() ?: fps,
                    historyFps = nextHistory
                )
                _telemetry.value = _telemetry.value.copy(
                    currentUiFps = fps,
                    frameTimeMs = latestFrameTimeMs
                )
            }
            if (fpsMonitoringActive) {
                runCatching { Choreographer.getInstance().postFrameCallback(this) }
            }
        }
    }

    fun setMonitoringCadence(highFrequency: Boolean) {
        pollingIntervalMs = if (highFrequency) 1200L else 3500L
    }

    fun startFpsSampling() {
        if (fpsMonitoringActive) return
        fpsMonitoringActive = true
        frameCount = 0
        lastFrameWindowNs = 0L
        lastFrameTimestampNs = 0L
        _realTimeFps.value = _realTimeFps.value.copy(
            samplingActive = true,
            targetRefreshHz = _telemetry.value.displayRefreshHz.coerceAtLeast(30)
        )
        val attachBlock = Runnable {
            if (!fpsMonitoringActive) return@Runnable
            runCatching {
                Choreographer.getInstance().removeFrameCallback(frameCallback)
                Choreographer.getInstance().postFrameCallback(frameCallback)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            attachBlock.run()
        } else {
            mainHandler.post(attachBlock)
        }
    }

    fun stopFpsSampling() {
        fpsMonitoringActive = false
        _realTimeFps.value = _realTimeFps.value.copy(samplingActive = false)
        val detachBlock = Runnable {
            runCatching { Choreographer.getInstance().removeFrameCallback(frameCallback) }
        }
        mainHandler.removeCallbacksAndMessages(null)
        if (Looper.myLooper() == Looper.getMainLooper()) {
            detachBlock.run()
        } else {
            mainHandler.post(detachBlock)
        }
    }

    fun startPeriodicPolling(scope: CoroutineScope) {
        if (pollingJob?.isActive == true) return
        pollingJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                refreshNow()
                delay(pollingIntervalMs.coerceIn(1000L, 5000L))
            }
        }
    }

    fun stopPeriodicPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun releaseAll() {
        stopFpsSampling()
        stopPeriodicPolling()
    }

    suspend fun refreshNow() = withContext(Dispatchers.IO) {
        if (cachedGpuRenderer == null) {
            detectGpuHardwareOnce()
        }

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = (tempTenths / 10f).coerceAtLeast(0f)
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val rawCurrent = runCatching {
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        }.getOrNull()
        val currentMa = rawCurrent?.let { value ->
            if (value == Int.MIN_VALUE || value == 0) null
            else kotlin.math.abs(if (kotlin.math.abs(value) > 10_000) value / 1000 else value)
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val (thermalLabel, thermalLevel) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal" to 0
                PowerManager.THERMAL_STATUS_LIGHT -> "Warm (Light)" to 1
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate Load" to 2
                PowerManager.THERMAL_STATUS_SEVERE -> "High Thermal" to 3
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Critical" to 4
                else -> "Nominal" to 0
            }
        } else {
            val lvl = when {
                tempC >= 43f -> 3
                tempC >= 39f -> 2
                tempC >= 35f -> 1
                else -> 0
            }
            val lbl = when (lvl) {
                3 -> "High Thermal"
                2 -> "Moderate Load"
                1 -> "Warm"
                else -> "Nominal"
            }
            lbl to lvl
        }

        val thermalHeadroomPct = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val headroom = pm.getThermalHeadroom(5)
                if (headroom.isNaN() || headroom < 0f) null
                else (headroom.coerceIn(0f, 1.5f) * 100f).roundToInt()
            }.getOrNull()
        } else {
            null
        }

        // RAM telemetry
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val ramPct = if (totalMb > 0L) ((usedMb * 100f) / totalMb).roundToInt() else 0

        // CPU frequencies & honest load
        val coresCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cores = (0 until coresCount).map { idx ->
            val curKhz = readIntFromSys("/sys/devices/system/cpu/cpu$idx/cpufreq/scaling_cur_freq")
            val maxKhz = readIntFromSys("/sys/devices/system/cpu/cpu$idx/cpufreq/cpuinfo_max_freq")
            CpuCoreTelemetry(
                coreIndex = idx,
                currentMhz = curKhz?.div(1000),
                maxMhz = maxKhz?.div(1000)
            )
        }
        val readableCurs = cores.mapNotNull { it.currentMhz }
        val readableMaxs = cores.mapNotNull { it.maxMhz }
        val cpuReadable = readableCurs.isNotEmpty()
        val avgMhz = if (readableCurs.isNotEmpty()) readableCurs.average().roundToInt() else null
        val maxMhz = readableMaxs.maxOrNull()
        val governor = readTextFromSys("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")

        val procStatLoad = readProcStatCpuPercent()
        val freqRatioLoad = run {
            val ratios = cores.mapNotNull { c ->
                val cur = c.currentMhz
                val mx = c.maxMhz
                if (cur != null && mx != null && mx > 0) ((cur.toFloat() / mx) * 100f) else null
            }
            if (ratios.isNotEmpty()) ratios.average().roundToInt().coerceIn(1, 100) else null
        }

        val (cpuActualPct, cpuSource) = when {
            procStatLoad != null -> procStatLoad to "/proc/stat"
            freqRatioLoad != null -> freqRatioLoad to "Core Freq Ratio"
            thermalHeadroomPct != null -> thermalHeadroomPct.coerceIn(5, 100) to "Thermal Headroom"
            else -> null to "OS Restricted (N/A)"
        }
        val cpuChartPct = cpuActualPct ?: 0

        // Display refresh rates
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val primaryDisplay = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val currentHz = primaryDisplay?.mode?.refreshRate?.roundToInt() ?: 60
        val supportedHz = primaryDisplay?.supportedModes
            ?.map { it.refreshRate.roundToInt() }
            ?.distinct()
            ?.sorted()
            ?: listOf(currentHz)

        val effectiveFps = if (fpsMonitoringActive) latestMeasuredFps else currentHz
        val effectiveFrameMs = if (fpsMonitoringActive) {
            latestFrameTimeMs
        } else {
            1000f / currentHz.coerceAtLeast(1)
        }

        // GPU sysfs nodes (Adreno KGSL / Mali / vendor generic) — strictly real or Unsupported (null)
        val gpuBusySys = readGpuBusyPercent()
        val gpuClockSys = readGpuClockMhz()

        val (gpuActualPct, gpuSource) = when {
            gpuBusySys != null -> gpuBusySys to "GPU Busy Sysfs"
            gpuClockSys != null -> ((gpuClockSys.toFloat() / 900f) * 100f).roundToInt().coerceIn(5, 100) to "GPU Clock (${gpuClockSys}MHz)"
            else -> null to "Unsupported on device"
        }
        val gpuChartPct = gpuActualPct ?: 0

        // Network telemetry
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val netType = when {
            caps == null -> "Offline"
            isWifi -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular (4G/5G)"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        val downKbps = caps?.linkDownstreamBandwidthKbps ?: 0
        val upKbps = caps?.linkUpstreamBandwidthKbps ?: 0

        var wifiDbm: Int? = null
        var wifiSpeedMbps: Int? = null
        if (isWifi) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val tInfo = caps?.transportInfo as? WifiInfo
                if (tInfo != null) {
                    if (tInfo.rssi in -115..-10) wifiDbm = tInfo.rssi
                    if (tInfo.linkSpeed > 0) wifiSpeedMbps = tInfo.linkSpeed
                }
            }
            if (wifiDbm == null) {
                runCatching {
                    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    @Suppress("DEPRECATION")
                    val info = wm?.connectionInfo
                    if (info != null) {
                        if (info.rssi in -115..-10) wifiDbm = info.rssi
                        if (info.linkSpeed > 0) wifiSpeedMbps = info.linkSpeed
                    }
                }
            }
        }

        val prev = _telemetry.value
        val qualityLabel = computeNetworkQuality(netType, prev.lastPingMs, wifiDbm, downKbps)
        val updatedHistory = if (tempC > 0f) {
            (prev.tempHistoryC + tempC).takeLast(20)
        } else {
            prev.tempHistoryC
        }
        val updatedCpuHistory = (prev.cpuHistoryPercent + cpuChartPct).takeLast(30)
        val updatedGpuHistory = (prev.gpuHistoryPercent + gpuChartPct).takeLast(30)
        val updatedRamHistory = (prev.ramHistoryPercent + ramPct).takeLast(30)
        val updatedTimestamps = (prev.sampleTimestampsMs + System.currentTimeMillis()).takeLast(30)

        _telemetry.value = prev.copy(
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempC = tempC,
            batteryVoltageMv = voltageMv,
            batteryCurrentMa = currentMa,
            thermalStatusLabel = thermalLabel,
            thermalSeverityLevel = thermalLevel,
            thermalHeadroomPct = thermalHeadroomPct,
            totalRamMb = totalMb,
            usedRamMb = usedMb,
            availableRamMb = availMb,
            ramUsagePercent = ramPct,
            isLowMemory = memInfo.lowMemory,
            cpuCores = cores,
            cpuCoreCount = coresCount,
            cpuFreqReadable = cpuReadable,
            cpuAvgMhz = avgMhz,
            cpuMaxMhz = maxMhz,
            cpuLoadPercent = cpuChartPct,
            cpuLoadActualPercent = cpuActualPct,
            cpuLoadSource = cpuSource,
            cpuGovernor = governor,
            gpuRenderer = cachedGpuRenderer ?: "Android OpenGL ES",
            gpuVendor = cachedGpuVendor ?: "",
            gpuLoadPercent = gpuBusySys,
            gpuLoadActualPercent = gpuActualPct,
            gpuClockMhz = gpuClockSys,
            gpuMeterPercent = gpuChartPct,
            gpuMeterSource = gpuSource,
            frameTimeMs = effectiveFrameMs,
            displayRefreshHz = currentHz,
            supportedRefreshRatesHz = supportedHz,
            currentUiFps = effectiveFps,
            networkType = netType,
            networkQualityLabel = qualityLabel,
            wifiSignalDbm = wifiDbm,
            wifiLinkSpeedMbps = wifiSpeedMbps,
            downstreamKbps = downKbps,
            upstreamKbps = upKbps,
            tempHistoryC = updatedHistory,
            cpuHistoryPercent = updatedCpuHistory,
            gpuHistoryPercent = updatedGpuHistory,
            ramHistoryPercent = updatedRamHistory,
            sampleTimestampsMs = updatedTimestamps
        )
    }

    suspend fun runLatencyPing(): Int? = withContext(Dispatchers.IO) {
        _telemetry.value = _telemetry.value.copy(isPinging = true)
        val ms = runCatching {
            val start = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress("1.1.1.1", 443), 2500)
            }
            ((System.nanoTime() - start) / 1_000_000L).toInt().coerceAtLeast(1)
        }.getOrNull()
        val prev = _telemetry.value
        val nextPingHist = if (ms != null) (prev.pingHistoryMs + ms).takeLast(20) else prev.pingHistoryMs
        val nextQuality = computeNetworkQuality(prev.networkType, ms, prev.wifiSignalDbm, prev.downstreamKbps)
        _telemetry.value = prev.copy(
            lastPingMs = ms,
            pingHistoryMs = nextPingHist,
            networkQualityLabel = nextQuality,
            isPinging = false
        )
        ms
    }

    private fun computeNetworkQuality(
        netType: String,
        pingMs: Int?,
        wifiDbm: Int?,
        downKbps: Int
    ): String {
        if (netType == "Offline") return "Offline"
        if (pingMs != null) {
            return when {
                pingMs <= 35 -> "Excellent"
                pingMs <= 75 -> "Good"
                pingMs <= 140 -> "Fair"
                else -> "High Latency"
            }
        }
        if (wifiDbm != null) {
            return when {
                wifiDbm >= -58 -> "Strong Signal"
                wifiDbm >= -72 -> "Good Signal"
                else -> "Weak Signal"
            }
        }
        return if (downKbps >= 25_000) "Connected (Fast)" else "Connected"
    }

    private fun readProcStatCpuPercent(): Int? {
        return runCatching {
            val file = File("/proc/stat")
            if (!file.exists() || !file.canRead()) return null
            val firstLine = file.bufferedReader().use { it.readLine() } ?: return null
            if (!firstLine.startsWith("cpu ")) return null
            val parts = firstLine.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size < 4) return null
            val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
            val total = parts.sum()
            val diffTotal = total - prevCpuTotal
            val diffIdle = idle - prevCpuIdle
            prevCpuTotal = total
            prevCpuIdle = idle
            if (diffTotal <= 0L) null
            else (((diffTotal - diffIdle).toFloat() / diffTotal) * 100f).roundToInt().coerceIn(0, 100)
        }.getOrNull()
    }

    private fun readGpuBusyPercent(): Int? {
        readTextFromSys("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage")?.let { raw ->
            val cleaned = raw.replace("%", "").trim()
            cleaned.toIntOrNull()?.let { return it.coerceIn(0, 100) }
        }
        readTextFromSys("/sys/class/kgsl/kgsl-3d0/gpubusy")?.let { raw ->
            val parts = raw.trim().split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }
            if (parts.size >= 2 && parts[1] > 0L) {
                return ((parts[0].toFloat() / parts[1]) * 100f).roundToInt().coerceIn(0, 100)
            }
        }
        readIntFromSys("/sys/class/misc/mali0/device/utilization")?.let {
            return it.coerceIn(0, 100)
        }
        readIntFromSys("/sys/kernel/gpu/gpu_busy")?.let {
            return it.coerceIn(0, 100)
        }
        return null
    }

    private fun readGpuClockMhz(): Int? {
        readIntFromSys("/sys/class/kgsl/kgsl-3d0/clock_mhz")?.let { return it }
        readIntFromSys("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")?.let { hz ->
            return if (hz > 1_000_000) hz / 1_000_000 else hz / 1000
        }
        readIntFromSys("/sys/kernel/gpu/gpu_clock")?.let { return it }
        return null
    }

    private fun detectGpuHardwareOnce() {
        runCatching {
            val dpy: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (dpy == EGL14.EGL_NO_DISPLAY) return
            val vers = IntArray(2)
            if (!EGL14.eglInitialize(dpy, vers, 0, vers, 1)) return

            val configAttrib = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfig = IntArray(1)
            EGL14.eglChooseConfig(dpy, configAttrib, 0, configs, 0, 1, numConfig, 0)
            val config = configs[0] ?: return

            val ctxAttrib = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            val ctx: EGLContext = EGL14.eglCreateContext(dpy, config, EGL14.EGL_NO_CONTEXT, ctxAttrib, 0)
            val surfAttrib = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            val surf: EGLSurface = EGL14.eglCreatePbufferSurface(dpy, config, surfAttrib, 0)

            EGL14.eglMakeCurrent(dpy, surf, surf, ctx)
            cachedGpuRenderer = GLES20.glGetString(GLES20.GL_RENDERER)?.takeIf { it.isNotBlank() } ?: "OpenGL ES GPU"
            cachedGpuVendor = GLES20.glGetString(GLES20.GL_VENDOR)?.takeIf { it.isNotBlank() } ?: ""

            EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(dpy, surf)
            EGL14.eglDestroyContext(dpy, ctx)
            EGL14.eglTerminate(dpy)
        }.onFailure {
            cachedGpuRenderer = "Android GPU (${Build.HARDWARE})"
        }
    }

    private fun readIntFromSys(path: String): Int? {
        return runCatching {
            val file = File(path)
            if (file.exists() && file.canRead()) {
                file.readText().trim().toIntOrNull()
            } else {
                null
            }
        }.getOrNull()
    }

    private fun readTextFromSys(path: String): String? {
        return runCatching {
            val file = File(path)
            if (file.exists() && file.canRead()) {
                file.readText().trim().takeIf { it.isNotEmpty() }
            } else {
                null
            }
        }.getOrNull()
    }
}
