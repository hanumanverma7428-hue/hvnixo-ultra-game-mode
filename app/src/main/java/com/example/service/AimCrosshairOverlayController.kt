package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import kotlin.math.roundToInt

/**
 * 100% offline, touch-passthrough Aim Crosshair Reticle overlay for FPS games.
 * Uses FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE so all game touches pass right through.
 */
class AimCrosshairOverlayController(
    private val context: Context,
    private val windowManager: WindowManager?
) {
    private var reticleView: ReticleCanvasView? = null

    val isShowing: Boolean
        get() = reticleView != null

    fun show(style: Int, colorHex: String, sizeDp: Int) {
        if (!Settings.canDrawOverlays(context)) return
        val wm = windowManager ?: return

        val existing = reticleView
        if (existing != null) {
            existing.updateStyle(style, colorHex, sizeDp)
            val lp = existing.layoutParams as? WindowManager.LayoutParams
            if (lp != null) {
                val boxPx = dpToPx(sizeDp.coerceIn(14, 44) + 16)
                lp.width = boxPx
                lp.height = boxPx
                runCatching { wm.updateViewLayout(existing, lp) }
            }
            GamingSessionStateHolder.update { it.copy(aimCrosshairActive = true) }
            return
        }

        val view = ReticleCanvasView(context).apply {
            updateStyle(style, colorHex, sizeDp)
        }
        val boxPx = dpToPx(sizeDp.coerceIn(14, 44) + 16)
        val params = WindowManager.LayoutParams(
            boxPx,
            boxPx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        runCatching {
            wm.addView(view, params)
            reticleView = view
            GamingSessionStateHolder.update { it.copy(aimCrosshairActive = true) }
        }
    }

    fun hide() {
        reticleView?.let { runCatching { windowManager?.removeView(it) } }
        reticleView = null
        GamingSessionStateHolder.update { it.copy(aimCrosshairActive = false) }
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()

    private class ReticleCanvasView(context: Context) : View(context) {
        private var styleIndex: Int = 0
        private var reticleColor: Int = Color.parseColor("#00E5FF")
        private var sizePx: Float = 48f

        private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 11, 18, 32)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        private val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        fun updateStyle(style: Int, colorHex: String, sizeDp: Int) {
            styleIndex = style.coerceIn(0, 2)
            reticleColor = runCatching { Color.parseColor(colorHex) }
                .getOrDefault(Color.parseColor("#00E5FF"))
            sizePx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                sizeDp.coerceIn(14, 44).toFloat(),
                resources.displayMetrics
            )
            mainPaint.color = reticleColor
            fillPaint.color = reticleColor
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val half = sizePx / 2f
            val stroke = (sizePx * 0.09f).coerceIn(3f, 7f)
            mainPaint.strokeWidth = stroke
            outlinePaint.strokeWidth = stroke + 3f

            when (styleIndex) {
                0 -> {
                    // Cross + Center Dot
                    val gap = half * 0.34f
                    drawCrossLine(canvas, cx - half, cy, cx - gap, cy)
                    drawCrossLine(canvas, cx + gap, cy, cx + half, cy)
                    drawCrossLine(canvas, cx, cy - half, cx, cy - gap)
                    drawCrossLine(canvas, cx, cy + gap, cx, cy + half)
                    canvas.drawCircle(cx, cy, stroke * 0.72f, fillPaint)
                }
                1 -> {
                    // Tactical Circle + Ticks
                    val r = half * 0.72f
                    canvas.drawCircle(cx, cy, r, outlinePaint)
                    canvas.drawCircle(cx, cy, r, mainPaint)
                    val tickStart = r * 0.78f
                    val tickEnd = half
                    drawCrossLine(canvas, cx - tickEnd, cy, cx - tickStart, cy)
                    drawCrossLine(canvas, cx + tickStart, cy, cx + tickEnd, cy)
                    drawCrossLine(canvas, cx, cy - tickEnd, cx, cy - tickStart)
                    drawCrossLine(canvas, cx, cy + tickStart, cx, cy + tickEnd)
                    canvas.drawCircle(cx, cy, stroke * 0.6f, fillPaint)
                }
                else -> {
                    // Precision Dot
                    val dotRadius = (half * 0.32f).coerceIn(4f, 12f)
                    outlinePaint.style = Paint.Style.FILL
                    canvas.drawCircle(cx, cy, dotRadius + 2f, outlinePaint)
                    outlinePaint.style = Paint.Style.STROKE
                    canvas.drawCircle(cx, cy, dotRadius, fillPaint)
                }
            }
        }

        private fun drawCrossLine(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) {
            canvas.drawLine(x1, y1, x2, y2, outlinePaint)
            canvas.drawLine(x1, y1, x2, y2, mainPaint)
        }
    }
}
