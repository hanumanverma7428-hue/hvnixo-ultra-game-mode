package com.example.service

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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class FpsOverlayController(
    private val context: Context,
    private val windowManager: WindowManager?,
    private val scope: CoroutineScope
) {
    private var overlayView: View? = null
    private var updateJob: Job? = null

    val isShowing: Boolean
        get() = overlayView != null

    fun show(initialXDp: Int, initialYDp: Int, onPositionSaved: (Int, Int) -> Unit) {
        if (!Settings.canDrawOverlays(context)) return
        val wm = windowManager ?: return
        val app = context.applicationContext as HvnixoApplication

        if (overlayView != null) {
            app.telemetryMonitor.startFpsSampling()
            GamingSessionStateHolder.update { it.copy(fpsOverlayActive = true) }
            return
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(10), dpToPx(6), dpToPx(8), dpToPx(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(50).toFloat()
                setColor(Color.parseColor("#E60B1220"))
                setStroke(dpToPx(1), Color.parseColor("#3B82F6"))
            }
            elevation = dpToPx(8).toFloat()
        }

        val statusDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#10B981"))
            }
        }
        val fpsText = TextView(context).apply {
            text = "60 FPS"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dpToPx(6), 0, dpToPx(6), 0)
        }
        val frameMsText = TextView(context).apply {
            text = "16.6ms"
            setTextColor(Color.parseColor("#93C5FD"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(0, 0, dpToPx(6), 0)
        }
        val closeTv = TextView(context).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dpToPx(6), dpToPx(2), dpToPx(4), dpToPx(2))
            setOnClickListener {
                hide(stopSampling = !GamingSessionStateHolder.isAppInForeground)
                scope.launch(Dispatchers.IO) {
                    app.repository.updateSettings { it.copy(fpsOverlayEnabled = false) }
                }
            }
        }

        container.addView(statusDot, LinearLayout.LayoutParams(dpToPx(8), dpToPx(8)))
        container.addView(fpsText)
        container.addView(frameMsText)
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
            x = dpToPx(initialXDp).coerceIn(0, (metrics.widthPixels - dpToPx(120)).coerceAtLeast(0))
            y = dpToPx(initialYDp).coerceIn(dpToPx(24), (metrics.heightPixels - dpToPx(80)).coerceAtLeast(dpToPx(24)))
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
                            .coerceIn(0, (metrics.widthPixels - dpToPx(110)).coerceAtLeast(0))
                        layoutParams.y = (startY + dy.roundToInt())
                            .coerceIn(dpToPx(16), (metrics.heightPixels - dpToPx(56)).coerceAtLeast(dpToPx(16)))
                        runCatching { wm.updateViewLayout(container, layoutParams) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
                        onPositionSaved(
                            (layoutParams.x / density).roundToInt(),
                            (layoutParams.y / density).roundToInt()
                        )
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, layoutParams)
            overlayView = container
            app.telemetryMonitor.startFpsSampling()
            GamingSessionStateHolder.update { it.copy(fpsOverlayActive = true) }

            updateJob?.cancel()
            updateJob = scope.launch(Dispatchers.Main.immediate) {
                app.telemetryMonitor.realTimeFps.collectLatest { data ->
                    fpsText.text = "${data.fps} FPS"
                    frameMsText.text = String.format(java.util.Locale.US, "%.1fms", data.frameTimeMs)
                    val dotColor = when {
                        data.fps >= (data.targetRefreshHz * 0.88f) -> "#10B981"
                        data.fps >= (data.targetRefreshHz * 0.58f) -> "#F59E0B"
                        else -> "#EF4444"
                    }
                    (statusDot.background as? GradientDrawable)?.setColor(Color.parseColor(dotColor))
                }
            }
        }
    }

    fun hide(stopSampling: Boolean = true) {
        updateJob?.cancel()
        updateJob = null
        overlayView?.let { runCatching { windowManager?.removeView(it) } }
        overlayView = null
        if (stopSampling) {
            (context.applicationContext as? HvnixoApplication)?.telemetryMonitor?.stopFpsSampling()
        }
        GamingSessionStateHolder.update { it.copy(fpsOverlayActive = false) }
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()
}
