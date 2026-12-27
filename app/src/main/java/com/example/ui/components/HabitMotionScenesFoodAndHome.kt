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

internal fun DrawScope.drawGroundedCup(t: Float, color: Color, isTea: Boolean, isCoffee: Boolean = false) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    if (isTea || isCoffee) {
        drawHabitFloorLine(color, 0.14f, 0.82f, 0.75f)
        drawHabitCupBase(color, topY = 0.43f, leftX = 0.19f, rightX = 0.65f, handle = true)
        drawHabitSteam(t, color, topY = 0.36f, leftX = 0.32f, gapX = 0.18f, count = if (isCoffee) 3 else 2)
    } else {
        // Bold filled glass silhouette with falling droplet
        val glass = Path().apply {
            moveTo(w * 0.22f, h * 0.36f)
            lineTo(w * 0.78f, h * 0.36f)
            lineTo(w * 0.68f, gy)
            lineTo(w * 0.32f, gy)
            close()
        }
        drawPath(glass, color.copy(alpha = 0.88f))
        drawHabitFallingDrops(t, color, count = 1, centerX = 0.50f, startY = 0.10f, travel = 0.24f)
    }
}

internal fun DrawScope.drawPourPitcher(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val tilt = -22f - (0.5f - 0.5f * cos(t * 2f * PI.toFloat())) * 18f
    rotate(tilt, Offset(w * 0.62f, h * 0.32f)) {
        drawRoundRect(color, Offset(w * 0.48f, h * 0.12f), Size(w * 0.28f, h * 0.30f), CornerRadius(w * 0.08f))
    }
    drawHabitFallingDrops(t, color, count = 3, centerX = 0.42f, startY = 0.38f, travel = 0.28f, spread = 0.02f)
    drawHabitCupBase(color, topY = 0.62f, leftX = 0.24f, rightX = 0.60f, handle = false)
}

internal fun DrawScope.drawFridge(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    drawRoundRect(color, Offset(w * 0.22f, h * 0.14f), Size(w * 0.56f, h * 0.24f), CornerRadius(w * 0.06f))
    drawRoundRect(color, Offset(w * 0.22f, h * 0.43f), Size(w * 0.56f, gy - h * 0.43f), CornerRadius(w * 0.06f))
}

internal fun DrawScope.drawGroundedBowl(t: Float, color: Color, isSpoon: Boolean = false) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val bob = sin(t * 2f * PI.toFloat()) * h * 0.04f
    drawLine(color, Offset(w * 0.32f, gy), Offset(w * 0.68f, gy), w * 0.095f, cap = StrokeCap.Round)
    drawArc(color, 0f, 180f, true, Offset(w * 0.14f, h * 0.38f), Size(w * 0.72f, (gy - h * 0.41f) * 1.6f))
    if (isSpoon) {
        drawLine(color, Offset(w * 0.34f, h * 0.28f + bob), Offset(w * 0.80f, h * 0.41f + bob * 0.2f), w * 0.085f, cap = StrokeCap.Round)
        drawOval(color, Offset(w * 0.20f, h * 0.21f + bob), Size(w * 0.18f, h * 0.11f))
    } else {
        drawLine(color, Offset(w * 0.20f, h * 0.22f + bob), Offset(w * 0.82f, h * 0.34f + bob * 0.3f), w * 0.075f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.24f, h * 0.33f + bob), Offset(w * 0.82f, h * 0.43f + bob * 0.3f), w * 0.075f, cap = StrokeCap.Round)
    }
}

internal fun DrawScope.drawPlateStack(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val hop = abs(sin(t * 2f * PI.toFloat())) * h * 0.06f
    drawHabitFloorLine(color, 0.14f, 0.86f, 0.8f)
    drawOval(color, Offset(w * 0.18f, gy - h * 0.24f), Size(w * 0.64f, h * 0.18f))
    drawOval(color.copy(alpha = 0.78f), Offset(w * 0.26f, gy - h * 0.46f - hop), Size(w * 0.48f, h * 0.16f))
}

internal fun DrawScope.drawToastBread(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val pop = abs(sin(t * 2f * PI.toFloat())) * h * 0.11f
    drawRoundRect(color.copy(alpha = 0.80f), Offset(w * 0.26f, h * 0.28f - pop), Size(w * 0.48f, h * 0.34f), CornerRadius(w * 0.12f))
    drawRoundRect(color, Offset(w * 0.14f, h * 0.50f), Size(w * 0.72f, gy - h * 0.50f), CornerRadius(w * 0.09f))
}

internal fun DrawScope.drawCrackEgg(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val drop = t * h * 0.18f
    drawArc(color, 180f, 180f, true, Offset(w * 0.26f, h * 0.16f), Size(w * 0.48f, h * 0.28f))
    drawCircle(color.copy(alpha = (1f - t * 0.35f).coerceIn(0.42f, 1f)), w * 0.095f, Offset(w * 0.50f, h * (0.48f + drop * 0.62f)))
    drawOval(color.copy(alpha = 0.78f), Offset(w * 0.20f, gy - h * 0.18f), Size(w * 0.60f, h * 0.18f))
}

internal fun DrawScope.drawCookingPot(t: Float, color: Color, isStir: Boolean = false) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val potTop = h * 0.50f
    drawRoundRect(color, Offset(w * 0.18f, potTop), Size(w * 0.64f, gy - potTop), CornerRadius(w * 0.10f))
    drawLine(color, Offset(w * 0.08f, potTop + h * 0.10f), Offset(w * 0.20f, potTop + h * 0.10f), w * 0.088f, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.80f, potTop + h * 0.10f), Offset(w * 0.92f, potTop + h * 0.10f), w * 0.088f, cap = StrokeCap.Round)
    if (isStir) {
        val sx = w * (0.50f + sin(t * 4f * PI.toFloat()) * 0.16f)
        drawLine(color, Offset(sx, potTop + h * 0.05f), Offset(sx + w * 0.16f, h * 0.16f), w * 0.09f, cap = StrokeCap.Round)
    } else {
        val lidHop = abs(sin(t * 4f * PI.toFloat())) * h * 0.06f
        drawLine(color, Offset(w * 0.18f, potTop - h * 0.06f - lidHop), Offset(w * 0.82f, potTop - h * 0.06f - lidHop), w * 0.09f, cap = StrokeCap.Round)
        drawCircle(color, w * 0.06f, Offset(w * 0.50f, potTop - h * 0.13f - lidHop))
    }
    drawHabitSteam(t, color, topY = 0.34f, leftX = 0.36f, gapX = 0.26f, count = 2)
}

internal fun DrawScope.drawWashDishes(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    drawCircle(color, w * 0.31f, Offset(w * 0.50f, gy - w * 0.31f), style = Stroke(w * 0.092f))
    val b = sin(t * 2f * PI.toFloat())
    drawCircle(color, w * 0.085f, Offset(w * (0.34f + b * 0.04f), h * 0.28f))
    drawCircle(color.copy(alpha = 0.78f), w * 0.065f, Offset(w * (0.68f - b * 0.04f), h * 0.22f))
    drawHabitSparkles(t, color, 0.80f, 0.44f, 0.20f, 0.46f)
}

internal fun DrawScope.drawCleanBroom(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    rotate(sin(t * 2f * PI.toFloat()) * 16f, Offset(w * 0.50f, h * 0.16f)) {
        drawLine(color, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.62f), w * 0.092f, cap = StrokeCap.Round)
        val brush = Path().apply {
            moveTo(w * 0.32f, h * 0.58f)
            lineTo(w * 0.68f, h * 0.58f)
            lineTo(w * 0.78f, gy)
            lineTo(w * 0.22f, gy)
            close()
        }
        drawPath(brush, color)
    }
    drawHabitSparkles(t, color, 0.22f, 0.30f, 0.78f, 0.24f)
}

internal fun DrawScope.drawVacuum(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val slide = sin(t * 2f * PI.toFloat()) * w * 0.10f
    drawLine(color, Offset(w * 0.28f + slide, h * 0.18f), Offset(w * 0.58f + slide, gy - h * 0.09f), w * 0.092f, cap = StrokeCap.Round)
    drawRoundRect(color, Offset(w * 0.44f + slide, gy - h * 0.16f), Size(w * 0.34f, h * 0.16f), CornerRadius(w * 0.08f))
    drawHabitFloorLine(color, 0.12f, 0.88f, 0.6f)
}

internal fun DrawScope.drawLaundry(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    drawRoundRect(color, Offset(w * 0.18f, h * 0.15f), Size(w * 0.64f, gy - h * 0.15f), CornerRadius(w * 0.08f), style = Stroke(w * 0.088f))
    val cx = w * 0.50f
    val cy = h * 0.56f
    drawCircle(color, w * 0.19f, Offset(cx, cy), style = Stroke(w * 0.075f))
    rotate(t * 360f, Offset(cx, cy)) {
        drawArc(color, 0f, 160f, true, Offset(cx - w * 0.12f, cy - w * 0.12f), Size(w * 0.24f, w * 0.24f))
    }
}

internal fun DrawScope.drawFoldClothes(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val press = abs(sin(t * 2f * PI.toFloat())) * h * 0.06f
    drawRoundRect(color, Offset(w * 0.16f, gy - h * 0.20f), Size(w * 0.68f, h * 0.18f), CornerRadius(w * 0.07f))
    drawRoundRect(color.copy(alpha = 0.82f), Offset(w * 0.21f, gy - h * 0.44f + press * 0.4f), Size(w * 0.58f, h * 0.18f), CornerRadius(w * 0.07f))
    drawRoundRect(color.copy(alpha = 0.62f), Offset(w * 0.26f, gy - h * 0.66f + press), Size(w * 0.48f, h * 0.17f), CornerRadius(w * 0.07f))
}

internal fun DrawScope.drawTakeOutTrash(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val lidOpen = (0.5f - 0.5f * cos(t * 2f * PI.toFloat())) * 32f
    val bin = Path().apply {
        moveTo(w * 0.26f, h * 0.42f)
        lineTo(w * 0.74f, h * 0.42f)
        lineTo(w * 0.66f, gy)
        lineTo(w * 0.34f, gy)
        close()
    }
    drawPath(bin, color)
    rotate(-lidOpen, Offset(w * 0.22f, h * 0.33f)) {
        drawLine(color, Offset(w * 0.20f, h * 0.33f), Offset(w * 0.80f, h * 0.33f), w * 0.095f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.42f, h * 0.23f), Offset(w * 0.58f, h * 0.23f), w * 0.08f, cap = StrokeCap.Round)
    }
}

internal fun DrawScope.drawWaterPlant(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val grow = 0.5f - 0.5f * cos(t * 2f * PI.toFloat())
    val pot = Path().apply {
        moveTo(w * 0.29f, h * 0.60f)
        lineTo(w * 0.71f, h * 0.60f)
        lineTo(w * 0.62f, gy)
        lineTo(w * 0.38f, gy)
        close()
    }
    drawPath(pot, color)
    val stemTop = h * (0.36f - grow * 0.09f)
    drawLine(color, Offset(w * 0.50f, h * 0.60f), Offset(w * 0.50f, stemTop), w * 0.088f, cap = StrokeCap.Round)
    drawArc(color, 180f, 180f, true, Offset(w * 0.24f, stemTop - h * 0.05f), Size(w * 0.26f, h * 0.18f))
    drawArc(color, 180f, 180f, true, Offset(w * 0.50f, stemTop - h * 0.09f), Size(w * 0.26f, h * 0.18f))
    drawHabitFallingDrops(t, color, count = 2, centerX = 0.50f, startY = 0.14f, travel = 0.28f, spread = 0.42f)
}

internal fun DrawScope.drawWipeTable(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val wipeX = w * (0.34f + sin(t * 4f * PI.toFloat()) * 0.22f)
    drawLine(color, Offset(w * 0.12f, h * 0.63f), Offset(w * 0.88f, h * 0.63f), w * 0.092f, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.22f, h * 0.63f), Offset(w * 0.22f, gy), w * 0.085f, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.78f, h * 0.63f), Offset(w * 0.78f, gy), w * 0.085f, cap = StrokeCap.Round)
    drawRoundRect(color, Offset(wipeX - w * 0.16f, h * 0.40f), Size(w * 0.32f, h * 0.18f), CornerRadius(w * 0.07f))
    drawHabitSparkles(t, color, 0.24f, 0.24f, 0.76f, 0.24f)
}
