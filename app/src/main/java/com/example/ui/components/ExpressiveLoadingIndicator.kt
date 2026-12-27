package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Material 3 Expressive-inspired shape-morphing loader rendered in pure Compose Canvas.
 * Smoothly morphs and rotates between:
 * 0 -> Soft Circle
 * 1 -> Rounded Clover (4-lobe flower)
 * 2 -> Rounded Squircle / Soft Square
 * 3 -> 6-Lobe Scallop / Cookie
 * 4 -> Rounded Diamond / Pill Star
 */
@Composable
fun ExpressiveShapeMorphLoader(
    color: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    /** When non-null (0f..1f), drives morph progress manually (e.g. while pulling down). */
    manualProgress: Float? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "expressive_shape_morph")
    val autoPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "morph_phase"
    )
    val autoRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "morph_rotation"
    )

    val phase = if (manualProgress != null) {
        (manualProgress.coerceIn(0f, 1.4f) * 3.2f) % 5f
    } else {
        autoPhase
    }
    val rotationDeg = if (manualProgress != null) {
        manualProgress.coerceIn(0f, 1.5f) * 240f
    } else {
        autoRotation
    }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = rotationDeg }
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val baseRadius = this.size.minDimension * 0.42f
        val shapeIndexA = phase.toInt().coerceIn(0, 4)
        val shapeIndexB = (shapeIndexA + 1) % 5
        val rawFrac = phase - phase.toInt()
        // Smoothstep easing for tactile spring-like morphing between shapes
        val frac = rawFrac * rawFrac * (3f - 2f * rawFrac)

        val steps = 72
        val path = Path()
        for (i in 0 until steps) {
            val theta = (i.toFloat() / steps.toFloat()) * (2f * PI.toFloat())
            val rA = sampleShapeRadius(shapeIndexA, theta)
            val rB = sampleShapeRadius(shapeIndexB, theta)
            val r = baseRadius * (rA + (rB - rA) * frac)
            val x = cx + cos(theta) * r
            val y = cy + sin(theta) * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path = path, color = color)
    }
}

private fun sampleShapeRadius(shapeIndex: Int, theta: Float): Float = when (shapeIndex) {
    // 0: Soft circle
    0 -> 0.94f
    // 1: 4-lobe clover / flower
    1 -> 0.80f + 0.24f * cos(4f * theta)
    // 2: Rounded squircle
    2 -> {
        val c = abs(cos(theta)).toDouble().pow(3.2)
        val s = abs(sin(theta)).toDouble().pow(3.2)
        (0.96 / (c + s).pow(1.0 / 3.2)).toFloat().coerceIn(0.65f, 1.05f)
    }
    // 3: 6-lobe scallop cookie
    3 -> 0.86f + 0.16f * sin(6f * theta)
    // 4: Soft rotated diamond/star
    else -> 0.78f + 0.24f * abs(cos(2f * theta))
}

/**
 * Drop-in Material 3 Expressive Pull-to-Refresh indicator styled in warm Espresso & Ivory.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressivePullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val pullFraction = state.distanceFraction.coerceIn(0f, 1.4f)
    val visible = isRefreshing || pullFraction > 0.04f
    if (!visible) return

    val alpha = if (isRefreshing) 1f else (pullFraction / 0.35f).coerceIn(0f, 1f)
    val scale = if (isRefreshing) 1f else (0.55f + 0.45f * pullFraction.coerceIn(0f, 1f))
    val offsetYDp = if (isRefreshing) 16f else (pullFraction * 58f - 36f).coerceIn(-36f, 44f)

    Box(
        modifier = modifier
            .graphicsLayer {
                this.translationY = offsetYDp * density
                this.alpha = alpha
                this.scaleX = scale
                this.scaleY = scale
            }
            .testTag("expressive_pull_refresh_indicator"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = 6.dp
        ) {
            Box(
                modifier = Modifier.padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                ExpressiveShapeMorphLoader(
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    size = 26.dp,
                    manualProgress = if (isRefreshing) null else pullFraction
                )
            }
        }
    }
}
