package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BreezeTeal
import com.example.ui.theme.GlowMint
import com.example.ui.theme.SparkLime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cheerful animated emerald radial health ring with rotating radar sweep while scanning,
 * pulsing aura halo, and crisp gradient progress arc.
 */
@Composable
fun AnimatedEmeraldGauge(
    progress: Float,
    isScanning: Boolean,
    isSpotless: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp,
    content: @Composable () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "gauge_motion")

    val sweepAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 1400 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_angle"
    )

    val pulseScale by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 900 else 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 220f),
        label = "ring_progress"
    )

    val trackColor = Color.White.copy(alpha = 0.20f)
    val arcStart = if (isSpotless) SparkLime else Color(0xFFFFFFFF)
    val arcMid = if (isSpotless) GlowMint else SparkLime
    val arcEnd = if (isSpotless) Color(0xFFD6FFE9) else BreezeTeal

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val strokePx = minDim * 0.075f
            val radius = (minDim - strokePx) / 2f - minDim * 0.06f

            // Ambient breathing glow disc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        SparkLime.copy(alpha = if (isScanning) 0.34f else 0.18f),
                        GlowMint.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.18f * pulseScale
                ),
                radius = radius * 1.18f * pulseScale,
                center = center
            )

            // Outer dashed/subtle halo ticks
            val tickCount = 36
            val tickOuter = radius + strokePx * 0.85f
            val tickInner = radius + strokePx * 0.60f
            for (i in 0 until tickCount) {
                val angleRad = (i * (360f / tickCount) + sweepAngle * 0.1f) * (PI / 180.0)
                val sx = center.x + (tickInner * cos(angleRad)).toFloat()
                val sy = center.y + (tickInner * sin(angleRad)).toFloat()
                val ex = center.x + (tickOuter * cos(angleRad)).toFloat()
                val ey = center.y + (tickOuter * sin(angleRad)).toFloat()
                drawLine(
                    color = Color.White.copy(alpha = if (i % 3 == 0) 0.48f else 0.2f),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = if (i % 3 == 0) 3.5f else 2f,
                    cap = StrokeCap.Round
                )
            }

            // Track ring
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Rotating scan comet or steady health arc
            if (isScanning) {
                rotate(degrees = sweepAngle, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0f to Color.Transparent,
                            0.65f to SparkLime.copy(alpha = 0.65f),
                            0.95f to Color.White,
                            1f to Color.Transparent,
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 300f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = strokePx * 1.1f, cap = StrokeCap.Round)
                    )
                }
            } else {
                val sweep = (animatedProgress * 360f).coerceAtLeast(18f)
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to arcStart,
                        0.45f to arcMid,
                        1f to arcEnd,
                        center = center
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Leading glowing dot at arc tip
                val endRad = (-90f + sweep) * (PI / 180.0)
                val dotCenter = Offset(
                    center.x + (radius * cos(endRad)).toFloat(),
                    center.y + (radius * sin(endRad)).toFloat()
                )
                drawCircle(
                    color = SparkLime.copy(alpha = 0.55f),
                    radius = strokePx * 0.85f,
                    center = dotCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.42f,
                    center = dotCenter
                )
            }
        }
        content()
    }
}

/**
 * Floating joyful mint/lime sparkle bubbles layered gently over the hero header.
 */
@Composable
fun FloatingSparkleBubbles(
    modifier: Modifier = Modifier,
    isExcited: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "bubbles")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isExcited) 2400 else 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubble_phase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val specks = listOf(
            Triple(0.10f, 0.25f, 10f),
            Triple(0.22f, 0.72f, 6f),
            Triple(0.84f, 0.20f, 12f),
            Triple(0.92f, 0.64f, 8f),
            Triple(0.70f, 0.82f, 5f),
            Triple(0.36f, 0.16f, 7f),
            Triple(0.55f, 0.88f, 9f)
        )
        specks.forEachIndexed { idx, (fx, fy, r) ->
            val offsetY = sin(phase + idx * 1.15f) * (if (isExcited) 14f else 7f)
            val offsetX = cos(phase * 0.7f + idx * 0.9f) * 6f
            val alpha = 0.20f + 0.18f * (0.5f + 0.5f * sin(phase + idx))
            val color = if (idx % 2 == 0) SparkLime else Color.White
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = r,
                center = Offset(w * fx + offsetX, h * fy + offsetY)
            )
        }
    }
}

/**
 * Multi-segment animated storage distribution bar.
 */
@Composable
fun SegmentedStorageBar(
    usedFraction: Float,
    appsFraction: Float,
    junkFraction: Float,
    modifier: Modifier = Modifier
) {
    val animUsed by animateFloatAsState(usedFraction.coerceIn(0f, 1f), spring(0.75f, 180f), label = "u")
    val animApps by animateFloatAsState(appsFraction.coerceIn(0f, 1f), spring(0.75f, 180f), label = "a")
    val animJunk by animateFloatAsState(junkFraction.coerceIn(0f, 1f), spring(0.75f, 180f), label = "j")

    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val primary = MaterialTheme.colorScheme.primary
    val teal = BreezeTeal
    val lime = SparkLime

    Canvas(modifier = modifier) {
        val h = size.height
        val w = size.width
        val corner = androidx.compose.ui.geometry.CornerRadius(h / 2f, h / 2f)

        drawRoundRect(color = track, size = size, cornerRadius = corner)

        val systemW = (w * animUsed).coerceAtLeast(if (animUsed > 0f) h else 0f)
        drawRoundRect(
            color = primary.copy(alpha = 0.35f),
            size = Size(systemW.coerceAtMost(w), h),
            cornerRadius = corner
        )

        val appsW = (w * animApps).coerceAtMost(w)
        if (appsW > 0f) {
            drawRoundRect(
                color = teal,
                size = Size(appsW.coerceAtLeast(h * 0.6f), h),
                cornerRadius = corner
            )
        }

        val junkW = (w * animJunk).coerceAtMost(w - appsW).coerceAtLeast(0f)
        if (junkW > 0f) {
            drawRoundRect(
                color = lime,
                topLeft = Offset(appsW, 0f),
                size = Size(junkW.coerceAtLeast(6f), h),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Cheerful animated emerald mascot emblem with gentle floating motion and twinkling sparkles.
 */
@Composable
fun VerdeMascotBadge(
    isScanning: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 74.dp,
    content: @Composable () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "mascot_motion")
    val bobY by infinite.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 550 else 2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mascot_bob"
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mascot_twinkle"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val starPts = listOf(
                Triple(0.14f, 0.22f, 5.5f),
                Triple(0.86f, 0.18f, 6.5f),
                Triple(0.88f, 0.72f, 4.5f),
                Triple(0.12f, 0.76f, 4.0f)
            )
            starPts.forEachIndexed { idx, (fx, fy, r) ->
                val a = if (idx % 2 == 0) twinkle else (1.15f - twinkle).coerceIn(0.15f, 1f)
                val cx = w * fx
                val cy = h * fy + bobY
                val color = if (idx == 1) SparkLime else GlowMint
                drawLine(color.copy(alpha = a), Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawLine(color.copy(alpha = a), Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = 2.6f, cap = StrokeCap.Round)
            }
        }
        Box(
            modifier = Modifier
                .size(size * 0.78f)
                .align(Alignment.Center)
        ) {
            content()
        }
    }
}

