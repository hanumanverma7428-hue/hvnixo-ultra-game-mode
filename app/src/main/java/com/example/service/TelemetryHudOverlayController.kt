package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.example.HvnixoApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Floating Live Hardware Telemetry HUD overlay for monitoring CPU, GPU, RAM,
 * Thermal temperature, and live FPS directly while a game is running.
 */
class TelemetryHudOverlayController(
    private val context: Context,
    private val windowManager: WindowManager?,
    private val scope: CoroutineScope
) {
    private var hudView: View? = null
    private var updateJob: Job? = null

    val isShowing: Boolean
        get() = hudView != null

    @SuppressLint("ClickableViewAccessibility")
    fun show() {
        if (!Settings.canDrawOverlays(context)) return
        val wm = windowManager ?: return
        val app = context.applicationContext as HvnixoApplication

        app.startTelemetryIfNeeded()
        app.telemetryMonitor.startFpsSampling()

        if (hudView != null) {
            GamingSessionStateHolder.update { it.copy(telemetryHudActive = true) }
            return
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(10), dpToPx(6), dpToPx(8), dpToPx(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(14).toFloat()
                setColor(Color.parseColor("#E80B1220"))
                setStroke(dpToPx(1), Color.parseColor("#3B82F6"))
            }
            elevation = dpToPx(10).toFloat()
        }

        val cpuTv = makeMetricTv("CPU --%", "#60A5FA")
        val gpuTv = makeMetricTv("GPU --%", "#34D399")
        val ramTv = makeMetricTv("RAM --%", "#C4B5FD")
        val tempFpsTv = makeMetricTv("--°C • --fps", "#FDE68A")
        val closeTv = TextView(context).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dpToPx(6), dpToPx(2), dpToPx(2), dpToPx(2))
            setOnClickListener {
                hide(stopFpsIfAllowed = !GamingSessionStateHolder.isAppInForeground)
                scope.launch(Dispatchers.IO) {
                    app.repository.updateSettings { it.copy(telemetryHudEnabled = false) }
                }
            }
        }

        container.addView(cpuTv)
        container.addView(makeDivider())
        container.addView(gpuTv)
        container.addView(makeDivider())
        container.addView(ramTv)
        container.addView(makeDivider())
        container.addView(tempFpsTv)
        container.addView(closeTv)

        val metrics = context.resources.displayMetrics
        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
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
            x = dpToPx(16)
            y = dpToPx(40)
        }

        var downRawX = 0f
        var downRawY = 0f
        var startX = layoutParams.x
        var startY = layoutParams.y
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = layoutParams.x
                    startY = layoutParams.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > dpToPx(4) || abs(dy) > dpToPx(4)) moved = true
                    if (moved) {
                        layoutParams.x = (startX + dx.roundToInt())
                            .coerceIn(0, (metrics.widthPixels - dpToPx(160)).coerceAtLeast(0))
                        layoutParams.y = (startY + dy.roundToInt())
                            .coerceIn(dpToPx(16), (metrics.heightPixels - dpToPx(48)).coerceAtLeast(dpToPx(16)))
                        runCatching { wm.updateViewLayout(container, layoutParams) }
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, layoutParams)
            hudView = container
            GamingSessionStateHolder.update { it.copy(telemetryHudActive = true) }

            updateJob?.cancel()
            updateJob = scope.launch(Dispatchers.Main.immediate) {
                while (isActive && hudView != null) {
                    val tel = app.telemetryMonitor.telemetry.value
                    val fps = app.telemetryMonitor.realTimeFps.value.fps
                    cpuTv.text = "CPU ${tel.cpuLoadPercent}%"
                    gpuTv.text = "GPU ${tel.gpuMeterPercent}%"
                    ramTv.text = "RAM ${tel.ramUsagePercent}%"
                    tempFpsTv.text = "${tel.batteryTempC}°C • ${fps}fps"
                    delay(1000L)
                }
            }
        }
    }

    fun hide(stopFpsIfAllowed: Boolean = false) {
        updateJob?.cancel()
        updateJob = null
        hudView?.let { runCatching { windowManager?.removeView(it) } }
        hudView = null
        if (stopFpsIfAllowed) {
            val app = context.applicationContext as? HvnixoApplication
            if (GamingSessionStateHolder.state.value.fpsOverlayActive.not()) {
                app?.telemetryMonitor?.stopFpsSampling()
            }
        }
        GamingSessionStateHolder.update { it.copy(telemetryHudActive = false) }
    }

    private fun makeMetricTv(initial: String, colorHex: String): TextView {
        return TextView(context).apply {
            text = initial
            setTextColor(Color.parseColor(colorHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dpToPx(4), 0, dpToPx(4), 0)
        }
    }

    private fun makeDivider(): View {
        return View(context).apply {
            setBackgroundColor(Color.parseColor("#334155"))
            layoutParams = LinearLayout.LayoutParams(dpToPx(1), dpToPx(12)).apply {
                marginStart = dpToPx(2)
                marginEnd = dpToPx(2)
            }
        }
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()
}
