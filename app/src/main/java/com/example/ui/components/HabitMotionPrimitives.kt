package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal const val HABIT_GROUND_Y = 0.89f

/** Bold solid baseline bar for grounded pictograms. */
internal fun DrawScope.drawHabitFloorLine(
    color: Color,
    startX: Float = 0.14f,
    endX: Float = 0.86f,
    alpha: Float = 0.55f
) {
    drawLine(
        color = color.copy(alpha = alpha),
        start = Offset(size.width * startX, size.height * HABIT_GROUND_Y),
        end = Offset(size.width * endX, size.height * HABIT_GROUND_Y),
        strokeWidth = size.width * 0.068f,
        cap = StrokeCap.Round
    )
}

/** Crisp 4-point diamond sparkle dots used for clean/shine pictograms. */
internal fun DrawScope.drawHabitSparkles(
    t: Float,
    color: Color,
    x1: Float = 0.79f,
    y1: Float = 0.21f,
    x2: Float = 0.22f,
    y2: Float = 0.24f
) {
    val w = size.width
    val h = size.height
    val pulse = 0.35f + 0.65f * abs(sin(t * 2f * PI.toFloat()))
    fun drawStar(cx: Float, cy: Float, r: Float, a: Float) {
        val p = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.32f, cy - r * 0.32f)
            lineTo(cx + r, cy)
            lineTo(cx + r * 0.32f, cy + r * 0.32f)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.32f, cy + r * 0.32f)
            lineTo(cx - r, cy)
            lineTo(cx - r * 0.32f, cy - r * 0.32f)
            close()
        }
        drawPath(p, color.copy(alpha = a))
    }
    drawStar(w * x1, h * y1, w * 0.085f, pulse)
    drawStar(w * x2, h * y2, w * 0.062f, (1.15f - pulse).coerceIn(0.25f, 1f))
}

/** Solid teardrop water droplets falling cleanly. */
internal fun DrawScope.drawHabitFallingDrops(
    t: Float,
    color: Color,
    count: Int = 3,
    centerX: Float = 0.50f,
    startY: Float = 0.26f,
    travel: Float = 0.34f,
    spread: Float = 0.14f
) {
    val w = size.width
    val h = size.height
    for (i in 0 until count) {
        val dt = (t + i.toFloat() / count) % 1f
        val offsetX = if (count == 1) 0f else (i - (count - 1) / 2f) * spread
        val cx = w * (centerX + offsetX)
        val cy = h * (startY + dt * travel)
        val r = w * 0.048f
        val drop = Path().apply {
            moveTo(cx, cy - r * 1.45f)
            quadraticTo(cx + r * 1.15f, cy, cx, cy + r * 0.95f)
            quadraticTo(cx - r * 1.15f, cy, cx, cy - r * 1.45f)
            close()
        }
        drawPath(drop, color.copy(alpha = (1f - dt * 0.45f).coerceIn(0.32f, 1f)))
    }
}

/** Bold rising steam ribbons for hot drinks and cooking pots. */
internal fun DrawScope.drawHabitSteam(
    t: Float,
    color: Color,
    topY: Float = 0.36f,
    leftX: Float = 0.35f,
    gapX: Float = 0.19f,
    count: Int = 2
) {
    val w = size.width
    val h = size.height
    val sw = w * 0.065f
    for (i in 0 until count) {
        val st = (t + i * 0.42f) % 1f
        val sx = w * (leftX + i * gapX)
        val sway = sin((st + i * 0.3f) * 2f * PI.toFloat()) * w * 0.048f
        val rise = st * h * 0.11f
        val p = Path().apply {
            moveTo(sx, h * topY - rise * 0.25f)
            quadraticTo(
                sx + sway, h * (topY - 0.10f) - rise * 0.5f,
                sx - sway * 0.45f, h * (topY - 0.20f) - rise * 0.6f
            )
        }
        drawPath(p, color.copy(alpha = (1f - st * 0.72f).coerceIn(0.28f, 1f)), style = Stroke(sw, cap = StrokeCap.Round))
    }
}

/** Solid pictogram smartphone body (thick filled chassis + faint inner screen contrast). */
internal fun DrawScope.drawHabitPhoneBody(
    color: Color,
    left: Float = 0.30f,
    top: Float = 0.14f,
    width: Float = 0.40f,
    height: Float = 0.72f
) {
    val w = size.width
    val h = size.height
    val bx = w * left
    val by = h * top
    val bw = w * width
    val bh = h * height
    // Solid rounded chassis frame (thick border + solid top/bottom bezels like a bold pictogram)
    val bezel = w * 0.072f
    drawRoundRect(
        color = color,
        topLeft = Offset(bx, by),
        size = Size(bw, bh),
        cornerRadius = CornerRadius(w * 0.095f, w * 0.095f),
        style = Stroke(bezel)
    )
    // Solid top notch/speaker bezel bar
    drawRoundRect(
        color = color,
        topLeft = Offset(bx + bw * 0.24f, by + bh * 0.04f),
        size = Size(bw * 0.52f, bh * 0.075f),
        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
    )
    // Solid bottom chin bar
    drawRoundRect(
        color = color,
        topLeft = Offset(bx + bw * 0.30f, by + bh * 0.86f),
        size = Size(bw * 0.40f, bh * 0.065f),
        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
    )
}

/** Bold filled Z glyph floating smoothly upward. */
internal fun DrawScope.drawHabitZzz(
    t: Float,
    color: Color,
    baseX: Float = 0.74f,
    baseY: Float = 0.28f
) {
    val w = size.width
    val h = size.height
    val sw = w * 0.062f
    val zAlpha = 0.4f + 0.6f * abs(sin(t * 2f * PI.toFloat()))
    val shift = t * h * 0.08f
    val zx = w * baseX
    val zy = h * baseY - shift
    val sz = w * 0.10f
    val path = Path().apply {
        moveTo(zx - sz, zy)
        lineTo(zx + sz, zy)
        lineTo(zx - sz, zy + sz * 1.35f)
        lineTo(zx + sz, zy + sz * 1.35f)
    }
    drawPath(path, color.copy(alpha = zAlpha), style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Solid pictogram mug/cup silhouette with bold detached handle. */
internal fun DrawScope.drawHabitCupBase(
    color: Color,
    topY: Float = 0.42f,
    leftX: Float = 0.20f,
    rightX: Float = 0.66f,
    handle: Boolean = true
) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val path = Path().apply {
        moveTo(w * leftX, h * topY)
        lineTo(w * rightX, h * topY)
        lineTo(w * rightX, gy - h * 0.11f)
        quadraticTo(w * rightX, gy, w * (rightX - 0.12f), gy)
        lineTo(w * (leftX + 0.12f), gy)
        quadraticTo(w * leftX, gy, w * leftX, gy - h * 0.11f)
        close()
    }
    drawPath(path, color)
    if (handle) {
        val cupH = gy - h * topY
        drawArc(
            color = color,
            startAngle = -85f,
            sweepAngle = 170f,
            useCenter = false,
            topLeft = Offset(w * (rightX - 0.08f), h * topY + cupH * 0.16f),
            size = Size(w * 0.24f, cupH * 0.56f),
            style = Stroke(w * 0.088f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Bold Japanese-style geometric pictogram human figure (matching Tokyo Metro / Olympic signage).
 * Uses a solid filled circular head, solid rounded-wedge torso, and heavy rounded limbs.
 */
internal fun DrawScope.drawHabitPersonSilhouette(
    color: Color,
    headOffset: Offset,
    shoulder: Offset,
    hip: Offset,
    leftHand: Offset,
    rightHand: Offset,
    leftFoot: Offset,
    rightFoot: Offset,
    limbScale: Float = 1f
) {
    val headR = size.width * 0.105f * limbScale
    val limbW = size.width * 0.112f * limbScale
    // Solid head
    drawCircle(color, radius = headR, center = headOffset)
    // Solid rounded torso block
    drawLine(color, shoulder, hip, strokeWidth = limbW * 1.62f, cap = StrokeCap.Round)
    // Heavy rounded arms
    drawLine(color, shoulder, leftHand, strokeWidth = limbW * 0.90f, cap = StrokeCap.Round)
    drawLine(color, shoulder, rightHand, strokeWidth = limbW * 0.90f, cap = StrokeCap.Round)
    // Heavy rounded legs
    drawLine(color, hip, leftFoot, strokeWidth = limbW * 1.02f, cap = StrokeCap.Round)
    drawLine(color, hip, rightFoot, strokeWidth = limbW * 1.02f, cap = StrokeCap.Round)
}
