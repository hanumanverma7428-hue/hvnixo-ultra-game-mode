package com.example.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import com.example.data.prefs.BeastActivationEffect
import com.example.data.prefs.MeterAnimationStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Animated circular CPU/GPU telemetry meter with layered neon glow.
 * Displays real percentage when hardware exposes it, or "N/A" with clear status when restricted.
 */
class CircularNeonMeterView(
    context: Context,
    private val title: String
) : View(context) {

    private var targetPercent: Int? = null
    private var animatedProgress: Float = 0f
    private var subtitle: String = "CHECKING"
    private var accentColor: Int = Color.parseColor("#1E88FF")
    private var secondaryColor: Int = Color.parseColor("#00E5FF")
    private var animationStyle: MeterAnimationStyle = MeterAnimationStyle.NEON_SWEEP
    private var animationIntensity: Float = 0.85f
    private var pulsePhase: Float = 0f

    private var progressAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null

    private val rectF = RectF()

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#2A3244")
    }
    private val glowOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val glowMidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = Color.WHITE
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = Color.parseColor("#CBD5E1")
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.parseColor("#94A3B8")
    }

    fun updateStyle(
        accent: Int,
        secondary: Int,
        style: MeterAnimationStyle,
        intensity: Float
    ) {
        accentColor = accent
        secondaryColor = secondary
        animationStyle = style
        animationIntensity = intensity.coerceIn(0f, 1f)
        syncPulseAnimator()
        invalidate()
    }

    fun setTelemetry(percent: Int?, statusText: String) {
        subtitle = statusText
        val clamped = percent?.coerceIn(0, 100)
        if (clamped == targetPercent) {
            invalidate()
            return
        }
        targetPercent = clamped
        val goal = (clamped ?: 0).toFloat()
        progressAnimator?.cancel()
        if (animationIntensity <= 0.05f) {
            animatedProgress = goal
            invalidate()
        } else {
            progressAnimator = ValueAnimator.ofFloat(animatedProgress, goal).apply {
                duration = (420L / (0.6f + animationIntensity * 0.6f)).toLong().coerceIn(220L, 650L)
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    animatedProgress = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }
    }

    private fun syncPulseAnimator() {
        val shouldPulse = animationIntensity > 0.1f && animationStyle == MeterAnimationStyle.PULSE_RING
        if (!shouldPulse) {
            pulseAnimator?.cancel()
            pulseAnimator = null
            pulsePhase = 0f
            return
        }
        if (pulseAnimator?.isRunning == true) return
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                pulsePhase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncPulseAnimator()
    }

    override fun onDetachedFromWindow() {
        progressAnimator?.cancel()
        pulseAnimator?.cancel()
        progressAnimator = null
        pulseAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val strokeCore = dpF(6f)
        val pad = dpF(11f)
        val diameter = min(w, h) - pad * 2f
        val left = (w - diameter) / 2f
        val top = (h - diameter) / 2f
        rectF.set(left, top, left + diameter, top + diameter)

        trackPaint.strokeWidth = strokeCore
        canvas.drawArc(rectF, 135f, 270f, false, trackPaint)

        // Optional segmented reactor ticks
        if (animationStyle == MeterAnimationStyle.SEGMENTED_REACTOR) {
            val cx = w / 2f
            val cy = h / 2f
            val rInner = diameter / 2f - dpF(7f)
            val rOuter = diameter / 2f - dpF(4f)
            tickPaint.strokeWidth = dpF(1.4f)
            for (i in 0..18) {
                val frac = i / 18f
                val deg = 135f + frac * 270f
                val rad = Math.toRadians(deg.toDouble())
                val active = targetPercent != null && (frac * 100f) <= animatedProgress
                tickPaint.color = if (active) accentColor else Color.parseColor("#334155")
                canvas.drawLine(
                    cx + (cos(rad) * rInner).toFloat(),
                    cy + (sin(rad) * rInner).toFloat(),
                    cx + (cos(rad) * rOuter).toFloat(),
                    cy + (sin(rad) * rOuter).toFloat(),
                    tickPaint
                )
            }
        }

        if (targetPercent != null) {
            val sweep = (animatedProgress / 100f).coerceIn(0f, 1f) * 270f
            val glowAlphaBoost = if (animationStyle == MeterAnimationStyle.PULSE_RING) {
                0.7f + 0.3f * sin(pulsePhase * 2f * PI).toFloat()
            } else {
                1f
            }

            glowOuterPaint.strokeWidth = strokeCore * 2.2f
            glowOuterPaint.color = withAlpha(accentColor, (0.20f * glowAlphaBoost * (0.4f + animationIntensity * 0.6f)))
            canvas.drawArc(rectF, 135f, sweep, false, glowOuterPaint)

            glowMidPaint.strokeWidth = strokeCore * 1.45f
            glowMidPaint.color = withAlpha(accentColor, (0.42f * glowAlphaBoost))
            canvas.drawArc(rectF, 135f, sweep, false, glowMidPaint)

            arcPaint.strokeWidth = strokeCore
            arcPaint.shader = LinearGradient(
                rectF.left, rectF.top, rectF.right, rectF.bottom,
                accentColor, secondaryColor, Shader.TileMode.CLAMP
            )
            canvas.drawArc(rectF, 135f, sweep, false, arcPaint)
            arcPaint.shader = null

            // Glowing tip indicator dot
            val tipRad = Math.toRadians((135f + sweep).toDouble())
            val r = diameter / 2f
            val tx = w / 2f + (cos(tipRad) * r).toFloat()
            val ty = h / 2f + (sin(tipRad) * r).toFloat()
            dotPaint.color = Color.WHITE
            canvas.drawCircle(tx, ty, dpF(2.8f), dotPaint)
        }

        val cx = w / 2f
        val cy = h / 2f
        titlePaint.textSize = spF(10f)
        titlePaint.color = secondaryColor
        canvas.drawText(title, cx, cy - dpF(12f), titlePaint)

        valuePaint.textSize = spF(if (targetPercent == null) 16f else 19f)
        valuePaint.color = if (targetPercent == null) Color.parseColor("#94A3B8") else Color.WHITE
        val readout = targetPercent?.let { "${animatedProgress.roundToInt().coerceIn(0, 100)}%" } ?: "N/A"
        canvas.drawText(readout, cx, cy + dpF(7f), valuePaint)

        subPaint.textSize = spF(8.2f)
        subPaint.color = if (targetPercent == null) Color.parseColor("#F59E0B") else Color.parseColor("#94A3B8")
        canvas.drawText(subtitle.take(16), cx, cy + dpF(24f), subPaint)
    }

    private fun dpF(v: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics
    )

    private fun spF(v: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics
    )

    private fun withAlpha(color: Int, factor: Float): Int {
        val alpha = (255f * factor.coerceIn(0f, 1f)).roundToInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }
}

/**
 * Master Beast Mode toggle emblem.
 * Default: metallic emblem with neon-blue orbital ring.
 * Active Beast Mode: glowing RED HEART with animated lub-dub heartbeat or shockwave pulse.
 */
class BeastHeartEmblemView(context: Context) : View(context) {

    private var beastActive: Boolean = false
    private var heartbeatEnabled: Boolean = true
    private var effect: BeastActivationEffect = BeastActivationEffect.RED_HEART_PULSE
    private var idleAccentColor: Int = Color.parseColor("#1E88FF")
    private var animationIntensity: Float = 0.85f

    private var pulsePhase: Float = 0f
    private var orbitAngle: Float = 0f
    private var animator: ValueAnimator? = null

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val heartHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#99FFFFFF")
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val heartPath = Path()
    private val orbitRect = RectF()

    fun configure(
        isBeastActive: Boolean,
        idleNeon: Int,
        heartbeat: Boolean,
        activationEffect: BeastActivationEffect,
        intensity: Float
    ) {
        beastActive = isBeastActive
        idleAccentColor = idleNeon
        heartbeatEnabled = heartbeat
        effect = activationEffect
        animationIntensity = intensity.coerceIn(0f, 1f)
        syncAnimator()
        invalidate()
    }

    private fun syncAnimator() {
        val shouldAnimate = animationIntensity > 0.05f && (!beastActive || heartbeatEnabled || effect != BeastActivationEffect.STEALTH_EMBER)
        if (!shouldAnimate) {
            animator?.cancel()
            animator = null
            pulsePhase = 0f
            return
        }
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1150L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                pulsePhase = v
                orbitAngle = (v * 360f) % 360f
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimator()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f
        val cy = h / 2f
        val baseR = min(w, h) / 2f - dpF(5f)

        if (beastActive) {
            // Two-peak realistic lub-dub heartbeat curve in [0..1]
            val beatScale = if (heartbeatEnabled && animationIntensity > 0.05f) {
                val p = pulsePhase
                val beat = when {
                    p < 0.14f -> sin((p / 0.14f) * PI).toFloat() * 0.15f
                    p in 0.20f..0.34f -> sin(((p - 0.20f) / 0.14f) * PI).toFloat() * 0.10f
                    else -> 0f
                }
                1f + beat * animationIntensity
            } else 1f

            // Crimson expanding shockwave if enabled
            if (effect == BeastActivationEffect.CRIMSON_SHOCKWAVE && animationIntensity > 0.1f) {
                val waveR = baseR + dpF(5f) * pulsePhase
                glowPaint.strokeWidth = dpF(2.2f)
                glowPaint.color = Color.argb(
                    ((1f - pulsePhase) * 180f * animationIntensity).roundToInt().coerceIn(0, 255),
                    255, 30, 60
                )
                canvas.drawCircle(cx, cy, waveR, glowPaint)
            }

            // Outer red halo
            glowPaint.strokeWidth = dpF(6f)
            glowPaint.color = Color.argb((95f * (0.5f + 0.5f * beatScale)).roundToInt().coerceIn(0, 255), 255, 30, 60)
            canvas.drawCircle(cx, cy, baseR, glowPaint)

            // Dark metallic crimson disk
            bgPaint.shader = LinearGradient(
                cx - baseR, cy - baseR, cx + baseR, cy + baseR,
                Color.parseColor("#2A0710"), Color.parseColor("#0D0509"),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, baseR, bgPaint)
            bgPaint.shader = null

            ringPaint.strokeWidth = dpF(2.2f)
            ringPaint.color = Color.parseColor("#FF1E3C")
            canvas.drawCircle(cx, cy, baseR, ringPaint)

            // Draw glossy Red Heart
            val hs = dpF(11.5f) * beatScale
            heartPath.reset()
            heartPath.moveTo(cx, cy + hs * 0.85f)
            heartPath.cubicTo(
                cx - hs * 1.45f, cy - hs * 0.05f,
                cx - hs * 0.85f, cy - hs * 1.05f,
                cx, cy - hs * 0.32f
            )
            heartPath.cubicTo(
                cx + hs * 0.85f, cy - hs * 1.05f,
                cx + hs * 1.45f, cy - hs * 0.05f,
                cx, cy + hs * 0.85f
            )
            heartPath.close()

            heartPaint.shader = LinearGradient(
                cx, cy - hs, cx, cy + hs,
                Color.parseColor("#FF4D6D"), Color.parseColor("#D90429"),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(heartPath, heartPaint)
            heartPaint.shader = null

            heartHighlightPaint.strokeWidth = dpF(1.2f)
            canvas.drawPath(heartPath, heartHighlightPaint)
        } else {
            // Default metallic emblem with animated neon-blue orbital outline
            bgPaint.shader = LinearGradient(
                cx - baseR, cy - baseR, cx + baseR, cy + baseR,
                Color.parseColor("#1D2538"), Color.parseColor("#0C101B"),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, baseR, bgPaint)
            bgPaint.shader = null

            ringPaint.strokeWidth = dpF(1.6f)
            ringPaint.color = Color.argb(90, Color.red(idleAccentColor), Color.green(idleAccentColor), Color.blue(idleAccentColor))
            canvas.drawCircle(cx, cy, baseR, ringPaint)

            orbitRect.set(cx - baseR, cy - baseR, cx + baseR, cy + baseR)
            glowPaint.strokeWidth = dpF(2.6f)
            glowPaint.color = idleAccentColor
            canvas.drawArc(orbitRect, orbitAngle, 125f, false, glowPaint)

            glyphPaint.textSize = spF(15f)
            glyphPaint.color = Color.WHITE
            canvas.drawText("⚡", cx, cy + dpF(5.5f), glyphPaint)
        }
    }

    private fun dpF(v: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics
    )

    private fun spF(v: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics
    )
}

/**
 * Subtle red ember particle overlay active ONLY while Beast Mode is enabled and sidebar is open.
 */
class BeastParticlesView(context: Context) : View(context) {

    private data class Particle(
        var xFrac: Float,
        var yFrac: Float,
        var speedY: Float,
        var radiusDp: Float,
        var alpha: Float
    )

    private val particles = List(16) {
        Particle(
            xFrac = Random.nextFloat(),
            yFrac = Random.nextFloat(),
            speedY = 0.004f + Random.nextFloat() * 0.008f,
            radiusDp = 1.4f + Random.nextFloat() * 2.2f,
            alpha = 0.25f + Random.nextFloat() * 0.55f
        )
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var animator: ValueAnimator? = null
    private var active: Boolean = false
    private var intensity: Float = 0.85f

    fun setParticleState(isActive: Boolean, animIntensity: Float) {
        active = isActive
        intensity = animIntensity.coerceIn(0f, 1f)
        visibility = if (active && intensity > 0.08f) VISIBLE else GONE
        if (active && intensity > 0.08f) {
            startAnim()
        } else {
            stopAnim()
        }
        invalidate()
    }

    private fun startAnim() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                particles.forEach { p ->
                    p.yFrac -= p.speedY * (0.5f + intensity * 0.8f)
                    if (p.yFrac < -0.05f) {
                        p.yFrac = 1.04f
                        p.xFrac = Random.nextFloat()
                    }
                }
                invalidate()
            }
            start()
        }
    }

    private fun stopAnim() {
        animator?.cancel()
        animator = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (active && intensity > 0.08f) startAnim()
    }

    override fun onDetachedFromWindow() {
        stopAnim()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!active || intensity <= 0.08f) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        particles.forEach { p ->
            val a = (p.alpha * intensity * 255f).roundToInt().coerceIn(0, 220)
            paint.color = Color.argb(a, 255, 42, 74)
            val r = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, p.radiusDp, resources.displayMetrics)
            canvas.drawCircle(p.xFrac * w, p.yFrac * h, r, paint)
        }
    }
}

/**
 * Lightweight latency history graph for Smart Network Boost sub-panel.
 */
class PingHistoryGraphView(context: Context) : View(context) {

    private var samples: List<Int> = emptyList()
    private var lineColor: Int = Color.parseColor("#00E5FF")

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        color = Color.parseColor("#2A3244")
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val path = Path()
    private val fillPath = Path()

    fun setData(pings: List<Int>, accent: Int) {
        samples = pings
        lineColor = accent
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawLine(0f, h * 0.5f, w, h * 0.5f, gridPaint)
        canvas.drawLine(0f, h * 0.85f, w, h * 0.85f, gridPaint)

        if (samples.isEmpty()) return

        linePaint.strokeWidth = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, 2.2f, resources.displayMetrics
        )
        linePaint.color = lineColor

        if (samples.size == 1) {
            val y = h * 0.5f
            canvas.drawLine(0f, y, w, y, linePaint)
            return
        }

        val maxMs = (samples.maxOrNull() ?: 100).coerceAtLeast(40).toFloat()
        val padTop = 8f
        val padBot = 8f
        val usableH = (h - padTop - padBot).coerceAtLeast(8f)

        path.reset()
        fillPath.reset()
        samples.forEachIndexed { idx, ping ->
            val x = (idx.toFloat() / (samples.size - 1)) * w
            val norm = (ping.toFloat() / maxMs).coerceIn(0.04f, 1f)
            val y = padTop + (1f - norm) * usableH
            if (idx == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            Color.argb(85, Color.red(lineColor), Color.green(lineColor), Color.blue(lineColor)),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(fillPath, fillPaint)
        fillPaint.shader = null
        canvas.drawPath(path, linePaint)
    }
}
