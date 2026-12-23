package com.aperture.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.ui.theme.ApertureColors
import com.aperture.app.ui.theme.ApertureMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val MORPH_SAMPLES = 72

/**
 * Google Material 3 Expressive morphing polygon loading indicator with optional frosted glass
 * container (`contained = true`). Smoothly morphs between Google M3 Expressive silhouettes:
 * soft burst -> rounded clover -> cushioned diamond -> pill-oval -> octagon-flower.
 * Automatically falls back to clean M3 CircularProgressIndicator when Classic/Glass is chosen.
 */
@Composable
fun ApertureLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    color: Color = Color.Unspecified,
    containerColor: Color = Color.Unspecified,
    contained: Boolean = false,
    strokeWidth: Dp = 2.5.dp,
) {
    val uiStyle = LocalUiStyle.current
    val resolvedColor = if (color == Color.Unspecified) ApertureColors.AccentWhite else color
    val resolvedContainer = if (containerColor == Color.Unspecified) {
        if (uiStyle == ApertureUiStyle.EXPRESSIVE) ApertureColors.SecondaryContainer else ApertureColors.ExpressiveSurface
    } else {
        containerColor
    }
    if (uiStyle != ApertureUiStyle.EXPRESSIVE) {
        if (contained) {
            val glassBorder = remember {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.44f),
                        Color.White.copy(alpha = 0.12f),
                        Color.White.copy(alpha = 0.22f),
                    ),
                )
            }
            val glassSheen = remember {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.03f),
                        Color.White.copy(alpha = 0.06f),
                    ),
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(0x940D0E12))
                    .background(glassSheen)
                    .border(0.9.dp, glassBorder, CircleShape),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(size * 0.56f),
                    color = resolvedColor,
                    strokeWidth = strokeWidth,
                )
            }
        } else {
            CircularProgressIndicator(
                modifier = modifier.size(size),
                color = resolvedColor,
                strokeWidth = strokeWidth,
            )
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "m3_expressive_loader")
    val morphClock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "m3_morph_clock",
    )
    val rotationDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "m3_morph_rotation",
    )

    val path = remember { Path() }
    val innerContent: @Composable (Modifier) -> Unit = { canvasMod ->
        Canvas(modifier = canvasMod) {
            val radius = min(this.size.width, this.size.height) * 0.44f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            val stage = morphClock.toInt().coerceIn(0, 3)
            val rawT = (morphClock - stage).coerceIn(0f, 1f)
            // Fast-in slow-out M3 expressive easing curve
            val t = rawT * rawT * (3f - 2f * rawT)
            val nextStage = (stage + 1) % 4

            path.reset()
            for (i in 0 until MORPH_SAMPLES) {
                val theta = (i.toFloat() / MORPH_SAMPLES) * (2f * PI.toFloat())
                val r0 = expressiveShapeRadius(stage, theta)
                val r1 = expressiveShapeRadius(nextStage, theta)
                val r = radius * (r0 + (r1 - r0) * t)
                val x = cx + r * cos(theta)
                val y = cy + r * sin(theta)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()

            rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
                drawPath(path = path, color = resolvedColor)
            }
        }
    }

    if (contained) {
        val outerSize = if (size < 40.dp) 40.dp else size
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(outerSize)
                .clip(CircleShape)
                .background(resolvedContainer)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ApertureColors.AccentWhite.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                    ),
                )
                .border(
                    width = 0.85.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            ApertureColors.AccentWhite.copy(alpha = 0.34f),
                            Color.White.copy(alpha = 0.08f),
                        ),
                    ),
                    shape = CircleShape,
                ),
        ) {
            innerContent(Modifier.size(outerSize * 0.56f))
        }
    } else {
        innerContent(modifier.size(size))
    }
}

private fun expressiveShapeRadius(shapeIndex: Int, theta: Float): Float {
    return when (shapeIndex) {
        // 0: Google M3 Soft Burst (7-lobe scalloped star)
        0 -> 0.82f + 0.18f * cos(7f * theta)
        // 1: Rounded Clover / 4-lobe flower
        1 -> 0.84f + 0.16f * cos(4f * theta)
        // 2: Cushioned Pill / Soft Oval
        2 -> 0.86f + 0.14f * cos(2f * theta)
        // 3: Rounded Pentagon / Burst transition
        else -> 0.87f + 0.12f * cos(5f * theta)
    }
}

/**
 * Google Material 3 Expressive Wavy Linear Progress Bar.
 * Supports both determinate (`progress != null`) and indeterminate wavy animations
 * with a clean glass track and trailing stop indicator dot.
 */
@Composable
fun ApertureWavyProgressBar(
    progress: Float? = null,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
    height: Dp = 10.dp,
    strokeWidth: Dp = 3.2.dp,
    waveAmplitude: Dp = 2.6.dp,
    wavelength: Dp = 22.dp,
    animateWave: Boolean = true,
) {
    val uiStyle = LocalUiStyle.current
    val resolvedColor = if (color == Color.Unspecified) ApertureColors.AccentWhite else color
    val resolvedTrackColor = if (trackColor == Color.Unspecified) {
        if (uiStyle == ApertureUiStyle.EXPRESSIVE) ApertureColors.AccentContainer.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.18f)
    } else {
        trackColor
    }
    if (uiStyle != ApertureUiStyle.EXPRESSIVE) {
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = resolvedColor,
                trackColor = resolvedTrackColor,
                modifier = modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
            )
        } else {
            LinearProgressIndicator(
                color = resolvedColor,
                trackColor = resolvedTrackColor,
                modifier = modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
            )
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "m3_wavy_progress")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "m3_wave_phase",
    )
    val sweepFraction by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "m3_indeterminate_sweep",
    )

    val animatedDeterminate by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = ApertureMotion.effectsDefault(),
        label = "m3_wavy_progress_value",
    )

    val path = remember { Path() }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val strokePx = strokeWidth.toPx()
        val cy = size.height / 2f
        val pad = strokePx / 2f
        val usableWidth = (size.width - pad * 2f).coerceAtLeast(1f)
        val ampPx = if (animateWave) waveAmplitude.toPx().coerceAtMost(cy - pad) else 0f
        val wavelengthPx = wavelength.toPx().coerceAtLeast(8f)

        val startFrac: Float
        val endFrac: Float
        if (progress != null) {
            startFrac = 0f
            endFrac = animatedDeterminate
        } else {
            startFrac = ((sweepFraction - 0.38f) * 1.38f).coerceIn(0f, 1f)
            endFrac = (sweepFraction * 1.38f).coerceIn(0f, 1f)
        }

        val activeStartX = pad + startFrac * usableWidth
        val activeEndX = pad + endFrac * usableWidth

        // Inactive glass track
        if (progress != null) {
            val trackStart = (activeEndX + strokePx * 1.4f).coerceAtMost(size.width - pad)
            if (trackStart < size.width - pad) {
                drawLine(
                    color = resolvedTrackColor,
                    start = Offset(trackStart, cy),
                    end = Offset(size.width - pad, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }
            // M3 Expressive end-of-track stop dot
            if (animatedDeterminate < 0.985f) {
                drawCircle(
                    color = resolvedColor.copy(alpha = 0.85f),
                    radius = strokePx * 0.55f,
                    center = Offset(size.width - pad, cy),
                )
            }
        } else {
            drawLine(
                color = resolvedTrackColor,
                start = Offset(pad, cy),
                end = Offset(size.width - pad, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        // Active wavy segment
        if (activeEndX > activeStartX + 1f) {
            path.reset()
            val span = activeEndX - activeStartX
            val steps = (span / 3f).toInt().coerceIn(8, 160)
            for (i in 0..steps) {
                val frac = i.toFloat() / steps
                val x = activeStartX + frac * span
                // Smoothly taper wave amplitude right near start/end caps for clean joins
                val edgeTaper = sin(frac * PI.toFloat()).coerceIn(0.35f, 1f)
                val y = cy + ampPx * edgeTaper * sin((x / wavelengthPx) * (2f * PI.toFloat()) - phase)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = resolvedColor,
                style = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

/**
 * M3 Expressive Pull-to-Refresh indicator badge with frosted glass shell and morphing shape loader.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApertureExpressivePullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val fraction = if (isRefreshing) 1f else state.distanceFraction.coerceIn(0f, 1.35f)
    if (fraction <= 0.02f && !isRefreshing) return

    val uiStyle = LocalUiStyle.current
    val scale = if (isRefreshing) 1f else (0.55f + 0.45f * fraction.coerceAtMost(1f))
    val offsetY = (fraction.coerceAtMost(1.2f) * 52f) - 24f

    Box(
        modifier = modifier
            .padding(top = 8.dp)
            .graphicsLayer {
                translationY = offsetY * density
                scaleX = scale
                scaleY = scale
                alpha = fraction.coerceIn(0f, 1f)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (uiStyle == ApertureUiStyle.EXPRESSIVE || uiStyle == ApertureUiStyle.GLASS) {
            ApertureLoadingIndicator(
                size = 44.dp,
                contained = true,
                color = ApertureColors.AccentWhite,
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                color = ApertureColors.AccentWhite,
                strokeWidth = 2.5.dp,
            )
        }
    }
}
