package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.i18n.LocalHvnixoStrings
import com.example.ui.theme.HvnixoBluePrimary
import com.example.ui.theme.HvnixoCyanAccent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class SplashParticle(
    val baseX: Float,
    val baseY: Float,
    val speedY: Float,
    val driftAmp: Float,
    val phaseOffset: Float,
    val radiusDp: Float,
    val isCyan: Boolean
)

@Composable
fun LaunchSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalHvnixoStrings.current

    val logoScale = remember { Animatable(0.68f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textSlidePx = remember { Animatable(24f) }
    val overlayAlpha = remember { Animatable(1f) }
    val overlayScale = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splashLoop")
    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitalRing"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )
    val particleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particles"
    )

    val particles = remember {
        List(28) { idx ->
            val seed = (idx * 37 + 13) % 100
            SplashParticle(
                baseX = ((idx * 53 + 19) % 100) / 100f,
                baseY = ((idx * 71 + 7) % 100) / 100f,
                speedY = 0.14f + (seed % 18) * 0.01f,
                driftAmp = 0.015f + (idx % 5) * 0.005f,
                phaseOffset = idx * 0.45f,
                radiusDp = 1.6f + (idx % 4) * 0.9f,
                isCyan = idx % 3 == 0
            )
        }
    }

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1.04f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
            logoScale.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        }
        delay(260L)
        launch {
            textAlpha.animateTo(1f, tween(durationMillis = 440, easing = FastOutSlowInEasing))
        }
        launch {
            textSlidePx.animateTo(0f, tween(durationMillis = 440, easing = FastOutSlowInEasing))
        }
        delay(1520L)
        launch {
            overlayScale.animateTo(1.04f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        }
        overlayAlpha.animateTo(0f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
        onFinished()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .alpha(overlayAlpha.value)
            .scale(overlayScale.value)
            .testTag("launch_splash_overlay")
    ) {
        val minSide = minOf(maxWidth, maxHeight)
        val emblemSize = (minSide * 0.28f).coerceIn(96.dp, 148.dp)
        val haloSize = emblemSize * 1.55f

        // Gaming-style animated dark navy/obsidian backdrop + grid + sweeping light + particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0F2557),
                        Color(0xFF09132B),
                        Color(0xFF040814)
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.44f),
                    radius = maxOf(size.width, size.height) * 0.78f
                )
            )

            // Subtle gaming tactical grid
            val step = 38.dp.toPx()
            val gridAlpha = 0.06f * logoAlpha.value
            var x = 0f
            while (x <= size.width) {
                drawLine(
                    color = Color(0xFF60A5FA).copy(alpha = gridAlpha),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
                x += step
            }
            var y = 0f
            while (y <= size.height) {
                drawLine(
                    color = Color(0xFF60A5FA).copy(alpha = gridAlpha),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += step
            }

            // Diagonal light beam sweep
            val beamX = size.width * (particleProgress * 1.6f - 0.3f)
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        HvnixoBluePrimary.copy(alpha = 0.14f),
                        HvnixoCyanAccent.copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    start = Offset(beamX - 120f, 0f),
                    end = Offset(beamX + 120f, size.height)
                ),
                start = Offset(beamX - size.width * 0.25f, 0f),
                end = Offset(beamX + size.width * 0.25f, size.height),
                strokeWidth = 90.dp.toPx()
            )

            // 60 FPS floating glowing particles
            particles.forEach { p ->
                val pyFrac = (p.baseY - particleProgress * p.speedY + 1f) % 1f
                val pxFrac = (p.baseX + sin(particleProgress * 2f * PI.toFloat() + p.phaseOffset) * p.driftAmp)
                    .coerceIn(0f, 1f)
                val cx = pxFrac * size.width
                val cy = pyFrac * size.height
                val pColor = if (p.isCyan) Color(0xFF38BDF8) else Color(0xFF60A5FA)
                val alphaFactor = (0.35f + 0.45f * sin(particleProgress * PI.toFloat() + p.phaseOffset).let { kotlin.math.abs(it) }) * logoAlpha.value
                drawCircle(
                    color = pColor.copy(alpha = alphaFactor.coerceIn(0.08f, 0.85f)),
                    radius = p.radiusDp.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }

        // Centered Logo + Orbital Halo + Text Reveal
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier.size(haloSize),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(logoAlpha.value)
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val glowRadius = (size.minDimension / 2f) * glowPulse
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                HvnixoBluePrimary.copy(alpha = 0.48f),
                                HvnixoCyanAccent.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = center
                    )

                    val strokePx = 3.dp.toPx()
                    val arcInset = 6.dp.toPx()
                    val arcSize = Size(size.width - arcInset * 2f, size.height - arcInset * 2f)
                    val arcTopLeft = Offset(arcInset, arcInset)

                    drawArc(
                        color = Color(0xFF38BDF8).copy(alpha = 0.78f),
                        startAngle = ringRotation,
                        sweepAngle = 115f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = HvnixoBluePrimary.copy(alpha = 0.85f),
                        startAngle = ringRotation + 180f,
                        sweepAngle = 95f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                Surface(
                    modifier = Modifier
                        .size(emblemSize)
                        .scale(logoScale.value)
                        .alpha(logoAlpha.value)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF60A5FA), Color(0xFF38BDF8))
                            ),
                            shape = CircleShape
                        ),
                    shape = CircleShape,
                    color = Color(0xFF0A1429),
                    shadowElevation = 14.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.hvnixo_icon_fg),
                        contentDescription = strings.appTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier
                    .alpha(textAlpha.value)
                    .padding(top = (textSlidePx.value * 0.5f).dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = HvnixoBluePrimary.copy(alpha = 0.22f),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = Color(0xFF60A5FA).copy(alpha = 0.4f),
                        shape = RoundedCornerShape(50)
                    )
                ) {
                    Text(
                        text = "HVNIXO",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF93C5FD),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "HVNIXO ULTRA GAME MODE",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFBFDBFE),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
