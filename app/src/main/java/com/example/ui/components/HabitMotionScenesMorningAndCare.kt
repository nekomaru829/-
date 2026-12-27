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
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal fun DrawScope.drawWakeUpAlarm(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val sw = w * 0.088f
    val ring = sin(t * 10f * PI.toFloat()) * 7f
    drawLine(color, Offset(w * 0.32f, h * 0.77f), Offset(w * 0.23f, gy), sw, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.68f, h * 0.77f), Offset(w * 0.77f, gy), sw, cap = StrokeCap.Round)
    rotate(ring, Offset(w * 0.50f, h * 0.53f)) {
        drawCircle(color, w * 0.28f, Offset(w * 0.50f, h * 0.53f), style = Stroke(sw))
        drawLine(color, Offset(w * 0.50f, h * 0.53f), Offset(w * 0.50f, h * 0.37f), sw * 0.85f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.53f), Offset(w * 0.64f, h * 0.56f), sw * 0.85f, cap = StrokeCap.Round)
        drawArc(color, 195f, 150f, true, Offset(w * 0.14f, h * 0.13f), Size(w * 0.28f, h * 0.22f))
        drawArc(color, 195f, 150f, true, Offset(w * 0.58f, h * 0.13f), Size(w * 0.28f, h * 0.22f))
    }
}

internal fun DrawScope.drawSitUp(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val sw = w * 0.105f
    val rise = 0.5f - 0.5f * cos(t * 2f * PI.toFloat())
    val hip = Offset(w * 0.34f, gy - h * 0.11f)
    val knee = Offset(w * 0.64f, gy - h * 0.14f)
    val foot = Offset(w * 0.84f, gy - h * 0.04f)
    val torsoAngle = (-10f - rise * 74f) * (PI / 180.0)
    val shoulder = Offset(hip.x + (cos(torsoAngle) * w * 0.28f).toFloat(), hip.y + (sin(torsoAngle) * h * 0.28f).toFloat())
    val head = Offset(shoulder.x + (cos(torsoAngle) * w * 0.14f).toFloat(), shoulder.y + (sin(torsoAngle) * h * 0.14f).toFloat())
    drawHabitFloorLine(color, 0.10f, 0.90f, 0.60f)
    drawCircle(color, w * 0.102f, head)
    drawLine(color, shoulder, hip, sw * 1.38f, cap = StrokeCap.Round)
    drawLine(color, hip, knee, sw, cap = StrokeCap.Round)
    drawLine(color, knee, foot, sw, cap = StrokeCap.Round)
}

internal fun DrawScope.drawMakeBed(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val fluff = sin(t * 2f * PI.toFloat()) * h * 0.03f
    // Bold headboard + footboard + solid mattress bar + plump pillow & blanket
    drawRoundRect(color, Offset(w * 0.09f, h * 0.32f), Size(w * 0.09f, gy - h * 0.32f), CornerRadius(w * 0.04f))
    drawRoundRect(color, Offset(w * 0.82f, h * 0.56f), Size(w * 0.09f, gy - h * 0.56f), CornerRadius(w * 0.04f))
    drawRoundRect(color, Offset(w * 0.10f, h * 0.66f), Size(w * 0.80f, h * 0.12f), CornerRadius(w * 0.04f))
    drawRoundRect(color, Offset(w * 0.21f, h * 0.44f + fluff), Size(w * 0.20f, h * 0.18f), CornerRadius(w * 0.08f))
    drawRoundRect(color.copy(alpha = 0.85f), Offset(w * 0.44f, h * 0.47f - fluff * 0.6f), Size(w * 0.36f, h * 0.16f), CornerRadius(w * 0.08f))
}

internal fun DrawScope.drawOpenCurtain(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val open = 0.5f - 0.5f * cos(t * 2f * PI.toFloat())
    drawLine(color, Offset(w * 0.09f, h * 0.18f), Offset(w * 0.91f, h * 0.18f), w * 0.085f, cap = StrokeCap.Round)
    drawCircle(color.copy(alpha = 0.42f + 0.55f * open), w * 0.15f, Offset(w * 0.50f, h * (0.58f - 0.09f * open)))
    val panelW = w * (0.34f - 0.16f * open)
    drawRoundRect(color, Offset(w * 0.12f, h * 0.24f), Size(panelW, gy - h * 0.24f), CornerRadius(w * 0.05f))
    drawRoundRect(color, Offset(w * 0.88f - panelW, h * 0.24f), Size(panelW, gy - h * 0.24f), CornerRadius(w * 0.05f))
}

internal fun DrawScope.drawOpenWindow(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val sw = w * 0.088f
    drawRoundRect(color, Offset(w * 0.16f, h * 0.18f), Size(w * 0.68f, gy - h * 0.18f), CornerRadius(w * 0.06f), style = Stroke(sw))
    val sash = (0.5f - 0.5f * cos(t * 2f * PI.toFloat())) * w * 0.18f
    drawLine(color, Offset(w * 0.50f - sash, h * 0.18f), Offset(w * 0.50f - sash, gy), sw * 0.85f)
    val flow = t * w * 0.16f
    for (i in 0..1) {
        val by = h * (0.44f + i * 0.21f)
        val breeze = Path().apply {
            moveTo(w * 0.28f + flow * 0.6f, by)
            quadraticTo(w * 0.48f + flow * 0.5f, by - h * 0.08f, w * 0.68f + flow * 0.4f, by)
        }
        drawPath(breeze, color.copy(alpha = (1f - t * 0.5f).coerceIn(0.32f, 1f)), style = Stroke(sw * 0.68f, cap = StrokeCap.Round))
    }
}

internal fun DrawScope.drawYawnFace(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val open = 0.5f - 0.5f * cos(t * 2f * PI.toFloat())
    drawCircle(color, w * 0.32f, Offset(w * 0.50f, h * 0.52f), style = Stroke(w * 0.092f))
    drawOval(color, Offset(w * 0.41f, h * (0.57f - 0.04f * open)), Size(w * 0.18f, h * (0.07f + 0.14f * open)))
    drawLine(color, Offset(w * 0.32f, h * 0.42f), Offset(w * 0.44f, h * 0.42f), w * 0.068f, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.56f, h * 0.42f), Offset(w * 0.68f, h * 0.42f), w * 0.068f, cap = StrokeCap.Round)
}

internal fun DrawScope.drawCheckClock(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.092f
    drawCircle(color, w * 0.34f, Offset(w * 0.50f, h * 0.52f), style = Stroke(sw))
    val angle = t * 2f * PI.toFloat() - PI.toFloat() / 2f
    drawLine(color, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.50f + cos(angle) * w * 0.22f, h * 0.52f + sin(angle) * h * 0.22f), sw * 0.85f, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.64f, h * 0.52f), sw * 0.92f, cap = StrokeCap.Round)
}

internal fun DrawScope.drawWearSlippers(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val step = sin(t * 2f * PI.toFloat()) * h * 0.055f
    drawRoundRect(color, Offset(w * 0.12f, gy - h * 0.29f - step.coerceAtLeast(0f)), Size(w * 0.32f, h * 0.27f), CornerRadius(w * 0.14f))
    drawRoundRect(color.copy(alpha = 0.85f), Offset(w * 0.56f, gy - h * 0.29f - (-step).coerceAtLeast(0f)), Size(w * 0.32f, h * 0.27f), CornerRadius(w * 0.14f))
}

internal fun DrawScope.drawLightBulb(t: Float, color: Color, turnOn: Boolean) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val pulse = 0.5f - 0.5f * cos(t * 2f * PI.toFloat())
    val glowAlpha = if (turnOn) 0.45f + 0.55f * pulse else 0.9f - 0.68f * pulse
    if (turnOn) {
        drawCircle(color, w * 0.21f, Offset(w * 0.50f, h * 0.44f))
    } else {
        drawCircle(color.copy(alpha = 0.7f), w * 0.21f, Offset(w * 0.50f, h * 0.44f), style = Stroke(w * 0.088f))
    }
    drawRoundRect(color, Offset(w * 0.39f, h * 0.69f), Size(w * 0.22f, gy - h * 0.72f), CornerRadius(w * 0.05f))
    for (i in 0..4) {
        val a = (i * 45f - 180f) * (PI / 180.0)
        val x0 = w * 0.50f + (cos(a) * w * 0.30f).toFloat()
        val y0 = h * 0.44f + (sin(a) * h * 0.30f).toFloat()
        val x1 = w * 0.50f + (cos(a) * w * (0.39f + 0.05f * glowAlpha)).toFloat()
        val y1 = h * 0.44f + (sin(a) * h * (0.39f + 0.05f * glowAlpha)).toFloat()
        drawLine(color.copy(alpha = glowAlpha), Offset(x0, y0), Offset(x1, y1), w * 0.068f, cap = StrokeCap.Round)
    }
}

internal fun DrawScope.drawClothesHanger(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    rotate(sin(t * 2f * PI.toFloat()) * 6f, Offset(w * 0.50f, h * 0.16f)) {
        val shirt = Path().apply {
            moveTo(w * 0.34f, h * 0.20f)
            lineTo(w * 0.10f, h * 0.40f)
            lineTo(w * 0.23f, h * 0.54f)
            lineTo(w * 0.30f, h * 0.47f)
            lineTo(w * 0.30f, gy - h * 0.05f)
            lineTo(w * 0.70f, gy - h * 0.05f)
            lineTo(w * 0.70f, h * 0.47f)
            lineTo(w * 0.77f, h * 0.54f)
            lineTo(w * 0.90f, h * 0.40f)
            lineTo(w * 0.66f, h * 0.20f)
            quadraticTo(w * 0.50f, h * 0.32f, w * 0.34f, h * 0.20f)
            close()
        }
        drawPath(shirt, color)
    }
}

internal fun DrawScope.drawFaucetWater(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    val pipe = Path().apply {
        moveTo(w * 0.20f, h * 0.48f)
        lineTo(w * 0.54f, h * 0.48f)
        quadraticTo(w * 0.70f, h * 0.48f, w * 0.70f, h * 0.32f)
    }
    drawPath(pipe, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(color, Offset(w * 0.56f, h * 0.19f), Offset(w * 0.84f, h * 0.19f), sw * 0.9f, cap = StrokeCap.Round)
    drawHabitFallingDrops(t, color, count = 2, centerX = 0.24f, startY = 0.55f, travel = 0.30f, spread = 0.08f)
    drawHabitFloorLine(color, 0.12f, 0.88f, 0.55f)
}

internal fun DrawScope.drawBrushTeeth(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val scrub = sin(t * 4f * PI.toFloat()) * w * 0.09f
    // Solid rounded tooth silhouette
    val tooth = Path().apply {
        moveTo(w * 0.23f, h * 0.57f)
        cubicTo(w * 0.20f, gy - h * 0.04f, w * 0.39f, gy + h * 0.02f, w * 0.50f, h * 0.77f)
        cubicTo(w * 0.61f, gy + h * 0.02f, w * 0.80f, gy - h * 0.04f, w * 0.77f, h * 0.57f)
        cubicTo(w * 0.75f, h * 0.40f, w * 0.60f, h * 0.36f, w * 0.50f, h * 0.42f)
        cubicTo(w * 0.40f, h * 0.36f, w * 0.25f, h * 0.40f, w * 0.23f, h * 0.57f)
        close()
    }
    drawPath(tooth, color)
    // Bold scrubbing toothbrush handle + bristles
    val brushY = h * 0.26f
    drawLine(color, Offset(w * 0.12f + scrub, brushY), Offset(w * 0.86f + scrub * 0.5f, brushY), w * 0.095f, cap = StrokeCap.Round)
    drawRoundRect(color, Offset(w * 0.24f + scrub, brushY), Size(w * 0.26f, h * 0.10f), CornerRadius(w * 0.03f))
    drawHabitSparkles(t, color, 0.78f, 0.14f, 0.22f, 0.15f)
}

internal fun DrawScope.drawWashHands(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val rub = sin(t * 4f * PI.toFloat()) * w * 0.06f
    drawLine(color, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.24f), w * 0.095f, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.34f, h * 0.13f), Offset(w * 0.66f, h * 0.13f), w * 0.088f, cap = StrokeCap.Round)
    drawHabitFallingDrops(t, color, count = 3, centerX = 0.50f, startY = 0.28f, travel = 0.30f, spread = 0.09f)
    drawRoundRect(color, Offset(w * 0.18f + rub, h * 0.58f), Size(w * 0.35f, gy - h * 0.60f), CornerRadius(w * 0.15f))
    drawRoundRect(color.copy(alpha = 0.82f), Offset(w * 0.47f - rub, h * 0.62f), Size(w * 0.35f, gy - h * 0.62f), CornerRadius(w * 0.15f))
}

internal fun DrawScope.drawWashFace(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val bob = sin(t * 2f * PI.toFloat()) * h * 0.02f
    drawCircle(color, w * 0.27f, Offset(w * 0.50f, h * 0.53f + bob), style = Stroke(w * 0.088f))
    val alpha = (1f - t * 0.52f).coerceIn(0.32f, 1f)
    val drops = listOf(-1f to -0.88f, 1f to -0.88f, -1.16f to 0.16f, 1.16f to 0.16f, 0f to -1.12f)
    drops.forEach { (dx, dy) ->
        val dist = w * (0.31f + t * 0.16f)
        drawCircle(color.copy(alpha = alpha), w * 0.056f, Offset(w * 0.50f + dx * dist, h * 0.52f + dy * dist * 0.85f))
    }
}

internal fun DrawScope.drawTowelWipe(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val rub = sin(t * 4f * PI.toFloat()) * w * 0.07f
    drawRoundRect(color, Offset(w * 0.22f + rub * 0.5f, h * 0.24f), Size(w * 0.56f, gy - h * 0.30f), CornerRadius(w * 0.10f))
    drawHabitFloorLine(color, 0.22f, 0.78f, 0.5f)
    drawHabitSparkles(t, color)
}

internal fun DrawScope.drawShower(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val sw = w * 0.09f
    val pipe = Path().apply {
        moveTo(w * 0.18f, gy)
        lineTo(w * 0.18f, h * 0.24f)
        quadraticTo(w * 0.18f, h * 0.13f, w * 0.44f, h * 0.13f)
        lineTo(w * 0.58f, h * 0.22f)
    }
    drawPath(pipe, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(color, Offset(w * 0.42f, h * 0.30f), Offset(w * 0.74f, h * 0.21f), sw * 1.15f, cap = StrokeCap.Round)
    for (i in 0..3) {
        val sx = w * (0.45f + i * 0.09f)
        val dt = (t + i * 0.24f) % 1f
        val y0 = h * (0.34f + dt * 0.40f)
        val y1 = (y0 + h * 0.14f).coerceAtMost(gy)
        drawLine(color.copy(alpha = 1f - dt * 0.48f), Offset(sx + dt * w * 0.05f, y0), Offset(sx + dt * w * 0.05f + w * 0.02f, y1), w * 0.055f, cap = StrokeCap.Round)
    }
    drawHabitFloorLine(color, 0.14f, 0.88f, 0.65f)
}

internal fun DrawScope.drawCombHair(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val glide = sin(t * 2f * PI.toFloat()) * w * 0.08f
    rotate(-28f, Offset(w * 0.50f, h * 0.50f)) {
        drawRoundRect(color, Offset(w * 0.16f + glide, h * 0.34f), Size(w * 0.68f, h * 0.12f), CornerRadius(w * 0.06f))
        for (i in 0..5) {
            val tx = w * (0.22f + i * 0.11f) + glide
            drawLine(color, Offset(tx, h * 0.42f), Offset(tx, h * 0.66f), w * 0.062f, cap = StrokeCap.Round)
        }
    }
}

internal fun DrawScope.drawHairDryer(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    drawRoundRect(color, Offset(w * 0.15f, h * 0.26f), Size(w * 0.48f, h * 0.28f), CornerRadius(w * 0.12f))
    drawLine(color, Offset(w * 0.29f, h * 0.52f), Offset(w * 0.23f, gy - h * 0.04f), w * 0.12f, cap = StrokeCap.Round)
    val blow = t * w * 0.18f
    for (i in 0..2) {
        val ly = h * (0.31f + i * 0.10f)
        drawLine(color.copy(alpha = 1f - t * 0.5f), Offset(w * 0.69f + blow * 0.4f, ly), Offset(w * 0.84f + blow * 0.6f, ly), w * 0.06f, cap = StrokeCap.Round)
    }
}

internal fun DrawScope.drawMirror(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    drawOval(color, Offset(w * 0.22f, h * 0.15f), Size(w * 0.56f, gy - h * 0.15f), style = Stroke(w * 0.092f))
    drawHabitSparkles(t, color, 0.78f, 0.22f, 0.22f, 0.74f)
}

internal fun DrawScope.drawGlasses(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val bob = sin(t * 2f * PI.toFloat()) * h * 0.03f
    drawCircle(color, w * 0.18f, Offset(w * 0.28f, h * 0.54f + bob), style = Stroke(w * 0.088f))
    drawCircle(color, w * 0.18f, Offset(w * 0.72f, h * 0.54f + bob), style = Stroke(w * 0.088f))
    drawLine(color, Offset(w * 0.46f, h * 0.54f + bob), Offset(w * 0.54f, h * 0.54f + bob), w * 0.09f, cap = StrokeCap.Round)
    drawHabitSparkles(t, color, 0.28f, 0.28f, 0.72f, 0.28f)
}

internal fun DrawScope.drawSprayPerfume(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    drawRoundRect(color, Offset(w * 0.18f, h * 0.42f), Size(w * 0.38f, gy - h * 0.42f), CornerRadius(w * 0.09f))
    drawRoundRect(color, Offset(w * 0.30f, h * 0.24f), Size(w * 0.14f, h * 0.16f), CornerRadius(w * 0.04f))
    val mist = t * w * 0.20f
    val a = (1f - t * 0.55f).coerceIn(0.28f, 1f)
    drawCircle(color.copy(alpha = a), w * 0.046f, Offset(w * 0.62f + mist, h * 0.30f))
    drawCircle(color.copy(alpha = a), w * 0.038f, Offset(w * 0.64f + mist * 1.1f, h * 0.19f))
    drawCircle(color.copy(alpha = a), w * 0.040f, Offset(w * 0.62f + mist * 1.05f, h * 0.41f))
}

internal fun DrawScope.drawNailTrim(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.095f
    val snip = abs(sin(t * 2f * PI.toFloat())) * 18f
    rotate(snip, Offset(w * 0.24f, h * 0.56f)) {
        drawLine(color, Offset(w * 0.20f, h * 0.56f), Offset(w * 0.80f, h * 0.34f), sw, cap = StrokeCap.Round)
    }
    rotate(-snip * 0.6f, Offset(w * 0.24f, h * 0.56f)) {
        drawLine(color, Offset(w * 0.20f, h * 0.58f), Offset(w * 0.80f, h * 0.68f), sw, cap = StrokeCap.Round)
    }
    drawHabitSparkles(t, color, 0.80f, 0.22f, 0.74f, 0.78f)
}
