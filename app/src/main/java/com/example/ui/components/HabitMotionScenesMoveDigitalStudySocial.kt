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

internal fun DrawScope.drawWalkingPerson(t: Float, color: Color, isRunning: Boolean) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val phase = t * 2f * PI.toFloat()
    val wave = sin(phase)
    val bounce = abs(wave) * (if (isRunning) h * 0.068f else h * 0.032f)
    val stride = wave * (if (isRunning) 0.25f else 0.20f)
    val lean = if (isRunning) w * 0.11f else w * 0.04f
    val limbW = w * 0.115f

    // Solid pictogram head (clean detached gap from torso like the reference screenshot)
    drawCircle(color, w * 0.105f, Offset(w * 0.52f + lean, h * 0.16f - bounce))

    val shoulder = Offset(w * 0.48f + lean * 0.72f, h * 0.34f - bounce)
    val hip = Offset(w * 0.44f, h * 0.58f - bounce * 0.45f)
    drawLine(color, shoulder, hip, limbW * 1.56f, cap = StrokeCap.Round)

    // Arms swinging vigorously
    val fElbow = Offset(shoulder.x + w * (0.12f + stride * 0.90f), shoulder.y + h * 0.12f)
    val fHand = Offset(fElbow.x + w * (if (isRunning) 0.11f else 0.08f), fElbow.y + h * (if (isRunning) -0.04f else 0.07f))
    drawLine(color, shoulder, fElbow, limbW * 0.88f, cap = StrokeCap.Round)
    drawLine(color, fElbow, fHand, limbW * 0.88f, cap = StrokeCap.Round)

    val bElbow = Offset(shoulder.x - w * (0.11f + stride * 0.85f), shoulder.y + h * 0.13f)
    drawLine(color, shoulder, bElbow, limbW * 0.88f, cap = StrokeCap.Round)
    drawLine(color, bElbow, Offset(bElbow.x - w * 0.07f, bElbow.y + h * 0.08f), limbW * 0.88f, cap = StrokeCap.Round)

    // Legs striding crisply on baseline
    val fLift = (-cos(phase)).coerceAtLeast(0f) * (if (isRunning) h * 0.085f else h * 0.032f)
    val bLift = (cos(phase)).coerceAtLeast(0f) * (if (isRunning) h * 0.085f else h * 0.032f)
    val fKnee = Offset(hip.x + w * (0.14f - stride * 0.96f), hip.y + h * 0.16f - fLift * 0.4f)
    val bKnee = Offset(hip.x - w * (0.10f - stride * 0.96f), hip.y + h * 0.16f - bLift * 0.4f)
    drawLine(color, hip, fKnee, limbW * 1.04f, cap = StrokeCap.Round)
    drawLine(color, fKnee, Offset(fKnee.x + w * (0.04f - stride * 0.42f), gy - fLift), limbW * 1.04f, cap = StrokeCap.Round)
    drawLine(color, hip, bKnee, limbW * 1.04f, cap = StrokeCap.Round)
    drawLine(color, bKnee, Offset(bKnee.x - w * (0.08f - stride * 0.42f), gy - bLift), limbW * 1.04f, cap = StrokeCap.Round)

    if (isRunning) {
        val alpha = 0.35f + 0.50f * abs(wave)
        drawLine(color.copy(alpha = alpha), Offset(w * 0.06f, h * 0.34f), Offset(w * 0.24f, h * 0.34f), w * 0.055f, cap = StrokeCap.Round)
        drawLine(color.copy(alpha = alpha * 0.8f), Offset(w * 0.04f, h * 0.50f), Offset(w * 0.19f, h * 0.50f), w * 0.055f, cap = StrokeCap.Round)
    }
}

internal fun DrawScope.drawStairsClimb(t: Float, color: Color, goingDown: Boolean = false) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    // Solid filled staircase wedge silhouette
    val steps = Path().apply {
        moveTo(w * 0.12f, gy)
        lineTo(w * 0.38f, gy)
        lineTo(w * 0.38f, h * 0.72f)
        lineTo(w * 0.62f, h * 0.72f)
        lineTo(w * 0.62f, h * 0.54f)
        lineTo(w * 0.88f, h * 0.54f)
        lineTo(w * 0.88f, gy)
        close()
    }
    drawPath(steps, color.copy(alpha = 0.42f))
    val p = if (goingDown) 1f - t else t
    val px = w * (0.28f + p * 0.42f)
    val py = gy - h * (0.22f + p * 0.36f)
    val swing = sin(t * 4f * PI.toFloat()) * w * 0.08f
    drawHabitPersonSilhouette(
        color = color,
        headOffset = Offset(px + w * 0.04f, py - h * 0.26f),
        shoulder = Offset(px + w * 0.02f, py - h * 0.11f),
        hip = Offset(px - w * 0.02f, py + h * 0.06f),
        leftHand = Offset(px - w * 0.11f + swing, py - h * 0.01f),
        rightHand = Offset(px + w * 0.13f - swing, py - h * 0.01f),
        leftFoot = Offset(px - w * 0.08f - swing, py + h * 0.20f),
        rightFoot = Offset(px + w * 0.10f + swing, py + h * 0.14f),
        limbScale = 0.78f
    )
}

internal fun DrawScope.drawBicycle(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val sw = w * 0.088f
    val r = w * 0.155f
    val wy = gy - r
    drawCircle(color, r, Offset(w * 0.25f, wy), style = Stroke(sw))
    drawCircle(color, r, Offset(w * 0.75f, wy), style = Stroke(sw))
    // Bold geometric triangle frame
    val frame = Path().apply {
        moveTo(w * 0.25f, wy)
        lineTo(w * 0.48f, h * 0.48f)
        lineTo(w * 0.75f, wy)
        moveTo(w * 0.48f, h * 0.48f)
        lineTo(w * 0.65f, h * 0.36f)
    }
    drawPath(frame, color, style = Stroke(sw * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(color, Offset(w * 0.38f, h * 0.46f), Offset(w * 0.56f, h * 0.46f), sw * 0.95f, cap = StrokeCap.Round)
    val a = t * 2f * PI.toFloat()
    drawLine(color.copy(alpha = 0.7f), Offset(w * 0.25f, wy), Offset(w * 0.25f + cos(a) * r, wy + sin(a) * r), sw * 0.45f)
    drawLine(color.copy(alpha = 0.7f), Offset(w * 0.75f, wy), Offset(w * 0.75f + cos(a) * r, wy + sin(a) * r), sw * 0.45f)
}

internal fun DrawScope.drawTrain(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val bob = sin(t * 6f * PI.toFloat()) * h * 0.015f
    val bodyTop = h * 0.18f + bob
    val bodyH = h * 0.54f
    // Bold rounded transit frame (open upper window area)
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.20f, bodyTop),
        size = Size(w * 0.60f, bodyH),
        cornerRadius = CornerRadius(w * 0.12f),
        style = Stroke(w * 0.075f)
    )
    // Solid lower front apron
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.20f, bodyTop + bodyH * 0.55f),
        size = Size(w * 0.60f, bodyH * 0.45f),
        cornerRadius = CornerRadius(w * 0.09f)
    )
    // Window mullion & subtle top pantograph/destination bar
    drawLine(color, Offset(w * 0.50f, bodyTop), Offset(w * 0.50f, bodyTop + bodyH * 0.55f), w * 0.055f)
    drawLine(color, Offset(w * 0.36f, h * 0.11f + bob), Offset(w * 0.64f, h * 0.11f + bob), w * 0.06f, cap = StrokeCap.Round)
    // Angled railway rails beneath train
    drawLine(color, Offset(w * 0.30f, bodyTop + bodyH + h * 0.03f), Offset(w * 0.16f, gy), w * 0.075f, cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.70f, bodyTop + bodyH + h * 0.03f), Offset(w * 0.84f, gy), w * 0.075f, cap = StrokeCap.Round)
    drawLine(color.copy(alpha = 0.7f), Offset(w * 0.22f, gy - h * 0.04f), Offset(w * 0.78f, gy - h * 0.04f), w * 0.05f, cap = StrokeCap.Round)
}

internal fun DrawScope.drawDoorOut(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val swing = (0.5f - 0.5f * cos(t * 2f * PI.toFloat())) * 0.16f
    // Bold doorway frame
    drawRoundRect(color, Offset(w * 0.18f, h * 0.14f), Size(w * 0.54f, gy - h * 0.14f), CornerRadius(w * 0.04f), style = Stroke(w * 0.082f))
    // Solid swinging door leaf
    val door = Path().apply {
        moveTo(w * 0.22f, h * 0.18f)
        lineTo(w * (0.64f - swing), h * (0.18f + swing * 0.22f))
        lineTo(w * (0.64f - swing), gy - h * 0.04f - swing * h * 0.12f)
        lineTo(w * 0.22f, gy - h * 0.02f)
        close()
    }
    drawPath(door, color.copy(alpha = 0.85f))
    drawHabitFloorLine(color, 0.10f, 0.90f, 0.75f)
}

internal fun DrawScope.drawUmbrella(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val sw = w * 0.088f
    rotate(sin(t * 2f * PI.toFloat()) * 8f, Offset(w * 0.50f, gy)) {
        drawArc(color, 180f, 180f, true, Offset(w * 0.13f, h * 0.18f), Size(w * 0.74f, h * 0.54f))
        drawLine(color, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, gy - h * 0.06f), sw, cap = StrokeCap.Round)
        drawArc(color, 0f, 180f, false, Offset(w * 0.34f, gy - h * 0.16f), Size(w * 0.16f, h * 0.16f), style = Stroke(sw * 0.95f, cap = StrokeCap.Round))
    }
}

/**
 * Crisp pictogram phone animations.
 * "away" (スマホを置く): physically animates a solid rounded phone tilting from upright
 * smoothly down flat onto a horizontal desk surface with a soft settling shadow/ripple!
 */
internal fun DrawScope.drawPhoneAction(t: Float, color: Color, mode: String) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    when (mode) {
        "away" -> {
            // Horizontal desk surface clearly anchored across bottom
            drawLine(
                color = color.copy(alpha = 0.85f),
                start = Offset(w * 0.10f, gy - h * 0.04f),
                end = Offset(w * 0.90f, gy - h * 0.04f),
                strokeWidth = w * 0.085f,
                cap = StrokeCap.Round
            )

            // Phase: 0.0..0.52 = rotate & lower upright phone down flat onto desk; 0.52..0.82 = rest flat; 0.82..1.0 = lift gently to repeat
            val downProgress = when {
                t < 0.52f -> {
                    val p = t / 0.52f
                    // Smooth ease-in-out cubic
                    if (p < 0.5f) 4f * p * p * p else 1f - (-2f * p + 2f).let { it * it * it } / 2f
                }
                t < 0.82f -> 1f
                else -> {
                    val p = (t - 0.82f) / 0.18f
                    1f - p * p
                }
            }

            val angleDeg = downProgress * 90f
            val liftY = (1f - downProgress) * h * 0.17f
            val pivotX = w * 0.50f
            val pivotY = gy - h * 0.17f - liftY

            // Downward motion arrow chevron while phone is being lowered
            if (downProgress in 0.06f..0.72f) {
                val arrowAlpha = (1f - abs(downProgress - 0.35f) * 2.2f).coerceIn(0.20f, 0.88f)
                val arrowY = h * (0.14f + downProgress * 0.15f)
                val arrow = Path().apply {
                    moveTo(w * 0.40f, arrowY)
                    lineTo(w * 0.50f, arrowY + h * 0.085f)
                    lineTo(w * 0.60f, arrowY)
                }
                drawPath(arrow, color.copy(alpha = arrowAlpha), style = Stroke(w * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            // Solid pictogram phone rotating cleanly to lie flat on top of the desk line
            rotate(degrees = angleDeg, pivot = Offset(pivotX, pivotY)) {
                val phoneW = w * 0.30f
                val phoneH = h * 0.52f
                val left = pivotX - phoneW / 2f
                val top = pivotY - phoneH / 2f
                // Solid rounded slab
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(phoneW, phoneH),
                    cornerRadius = CornerRadius(w * 0.065f, w * 0.065f)
                )
            }

            // Subtle contact settle pulse right when the phone lands flat on the desk
            if (t in 0.50f..0.74f) {
                val rp = ((t - 0.50f) / 0.24f).coerceIn(0f, 1f)
                val spread = w * (0.26f + rp * 0.16f)
                drawLine(
                    color = color.copy(alpha = (1f - rp) * 0.65f),
                    start = Offset(w * 0.50f - spread, gy - h * 0.13f),
                    end = Offset(w * 0.50f + spread, gy - h * 0.13f),
                    strokeWidth = w * 0.042f,
                    cap = StrokeCap.Round
                )
            }
        }
        "charge" -> {
            drawHabitPhoneBody(color)
            val bolt = Path().apply {
                moveTo(w * 0.54f, h * 0.29f)
                lineTo(w * 0.40f, h * 0.52f)
                lineTo(w * 0.51f, h * 0.52f)
                lineTo(w * 0.46f, h * 0.72f)
                lineTo(w * 0.60f, h * 0.48f)
                lineTo(w * 0.49f, h * 0.48f)
                close()
            }
            drawPath(bolt, color.copy(alpha = 0.50f + 0.50f * abs(sin(t * 2f * PI.toFloat()))))
        }
        "mute" -> {
            drawHabitPhoneBody(color)
            drawLine(color, Offset(w * 0.16f, h * 0.20f), Offset(w * 0.84f, h * 0.82f), w * 0.095f, cap = StrokeCap.Round)
        }
        else -> {
            val bob = sin(t * 2f * PI.toFloat()) * h * 0.025f
            rotate(sin(t * 2f * PI.toFloat()) * 4f, Offset(w * 0.50f, h * 0.50f)) {
                drawHabitPhoneBody(color)
                drawCircle(color.copy(alpha = 0.55f + 0.45f * abs(sin(t * 4f * PI.toFloat()))), w * 0.082f, Offset(w * 0.50f, h * 0.46f + bob))
            }
        }
    }
}

internal fun DrawScope.drawTypingLaptop(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    // Bold laptop screen + solid keyboard deck
    drawRoundRect(color, Offset(w * 0.18f, h * 0.20f), Size(w * 0.64f, h * 0.46f), CornerRadius(w * 0.06f), style = Stroke(w * 0.082f))
    drawRoundRect(color, Offset(w * 0.09f, gy - h * 0.14f), Size(w * 0.82f, h * 0.12f), CornerRadius(w * 0.06f))
    val active = ((t * 3f).toInt() % 3)
    for (i in 0..2) {
        val lw = if (i == 2) 0.26f else 0.36f
        val y = h * (0.33f + i * 0.10f)
        val alpha = if (i == active) 1f else 0.45f
        drawLine(color.copy(alpha = alpha), Offset(w * 0.30f, y), Offset(w * (0.30f + lw), y), w * 0.055f, cap = StrokeCap.Round)
    }
}

internal fun DrawScope.drawHeadphones(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val pulse = sin(t * 4f * PI.toFloat()) * w * 0.025f
    drawArc(color, 180f, 180f, false, Offset(w * 0.19f, h * 0.16f), Size(w * 0.62f, h * 0.60f), style = Stroke(w * 0.095f))
    drawRoundRect(color, Offset(w * 0.13f - pulse, h * 0.47f), Size(w * 0.18f, gy - h * 0.52f), CornerRadius(w * 0.085f))
    drawRoundRect(color, Offset(w * 0.69f + pulse, h * 0.47f), Size(w * 0.18f, gy - h * 0.52f), CornerRadius(w * 0.085f))
}

internal fun DrawScope.drawGroundedBook(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val flip = sin(t * 2f * PI.toFloat())
    // Solid left & right open book silhouettes with crisp center spine gap
    val leftPage = Path().apply {
        moveTo(w * 0.46f, h * 0.34f)
        quadraticTo(w * 0.28f, h * 0.26f, w * 0.11f, h * 0.33f)
        lineTo(w * 0.11f, gy - h * 0.05f)
        quadraticTo(w * 0.28f, gy - h * 0.11f, w * 0.46f, gy)
        close()
    }
    val rightPage = Path().apply {
        moveTo(w * 0.54f, h * 0.34f)
        quadraticTo(w * 0.72f, h * 0.26f, w * 0.89f, h * 0.33f)
        lineTo(w * 0.89f, gy - h * 0.05f)
        quadraticTo(w * 0.72f, gy - h * 0.11f, w * 0.54f, gy)
        close()
    }
    drawPath(leftPage, color)
    drawPath(rightPage, color)
    // Flipping top sheet ribbon
    val tipX = w * (0.50f + flip * 0.30f)
    val tipY = h * (0.26f - abs(cos(t * 2f * PI.toFloat())) * 0.09f)
    val turning = Path().apply {
        moveTo(w * 0.50f, gy)
        lineTo(w * 0.50f, h * 0.33f)
        quadraticTo((w * 0.50f + tipX) / 2f, tipY, tipX, h * 0.40f)
    }
    drawPath(turning, color.copy(alpha = 0.78f), style = Stroke(w * 0.068f, cap = StrokeCap.Round))
}

internal fun DrawScope.drawGroundedWrite(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val writeX = w * (0.20f + t * 0.52f)
    val wobble = sin(t * 6f * PI.toFloat()) * h * 0.025f
    drawLine(color.copy(alpha = 0.85f), Offset(w * 0.14f, gy - h * 0.11f), Offset(writeX, gy - h * 0.11f), w * 0.085f, cap = StrokeCap.Round)
    drawLine(color.copy(alpha = 0.42f), Offset(w * 0.14f, gy), Offset(w * 0.86f, gy), w * 0.065f, cap = StrokeCap.Round)
    // Solid thick diagonal pencil pictogram
    val pencil = Path().apply {
        moveTo(writeX, gy - h * 0.12f + wobble)
        lineTo(writeX + w * 0.09f, gy - h * 0.25f + wobble)
        lineTo(writeX + w * 0.28f, h * 0.16f + wobble)
        lineTo(writeX + w * 0.18f, h * 0.12f + wobble)
        close()
    }
    drawPath(pencil, color)
}

internal fun DrawScope.drawStretchPerson(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val sway = sin(t * 2f * PI.toFloat())
    drawHabitPersonSilhouette(
        color = color,
        headOffset = Offset(w * 0.50f + sway * w * 0.07f, h * 0.22f),
        shoulder = Offset(w * 0.50f + sway * w * 0.08f, h * 0.39f),
        hip = Offset(w * 0.50f, h * 0.59f),
        leftHand = Offset(w * 0.19f + sway * w * 0.14f, h * 0.13f + (sway * h * 0.05f).coerceAtLeast(0f)),
        rightHand = Offset(w * 0.81f + sway * w * 0.14f, h * 0.13f + (-sway * h * 0.05f).coerceAtLeast(0f)),
        leftFoot = Offset(w * 0.32f, gy),
        rightFoot = Offset(w * 0.68f, gy)
    )
}

internal fun DrawScope.drawSquatPerson(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val drop = 0.5f - 0.5f * cos(t * 2f * PI.toFloat())
    val limbW = w * 0.112f
    val hip = Offset(w * 0.44f - drop * w * 0.05f, h * (0.55f + drop * 0.14f))
    val shoulder = Offset(w * 0.48f + drop * w * 0.06f, h * (0.33f + drop * 0.16f))
    drawCircle(color, w * 0.105f, Offset(w * 0.50f + drop * w * 0.08f, h * (0.16f + drop * 0.15f)))
    drawLine(color, shoulder, hip, limbW * 1.55f, cap = StrokeCap.Round)
    drawLine(color, shoulder, Offset(w * 0.80f, shoulder.y - h * 0.02f), limbW * 0.88f, cap = StrokeCap.Round)
    val kF = Offset(w * (0.64f + drop * 0.08f), h * (0.72f + drop * 0.04f))
    val kB = Offset(w * (0.34f - drop * 0.04f), h * (0.72f + drop * 0.04f))
    drawLine(color, hip, kF, limbW, cap = StrokeCap.Round)
    drawLine(color, kF, Offset(w * 0.54f, gy), limbW, cap = StrokeCap.Round)
    drawLine(color, hip, kB, limbW, cap = StrokeCap.Round)
    drawLine(color, kB, Offset(w * 0.36f, gy), limbW, cap = StrokeCap.Round)
}

internal fun DrawScope.drawPushUpPerson(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val drop = 0.5f - 0.5f * cos(t * 2f * PI.toFloat())
    val limbW = w * 0.112f
    val shift = drop * h * 0.15f
    val shoulder = Offset(w * 0.67f, h * 0.50f + shift)
    val hand = Offset(w * 0.75f, gy)
    drawLine(color, Offset(w * 0.13f, gy), shoulder, limbW * 1.38f, cap = StrokeCap.Round)
    drawCircle(color, w * 0.10f, Offset(w * 0.82f, h * 0.42f + shift))
    val elbow = Offset(w * (0.69f - drop * 0.07f), (shoulder.y + hand.y) * 0.5f)
    drawLine(color, shoulder, elbow, limbW * 0.90f, cap = StrokeCap.Round)
    drawLine(color, elbow, hand, limbW * 0.90f, cap = StrokeCap.Round)
}

internal fun DrawScope.drawJumpRopePerson(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val phase = t * 2f * PI.toFloat()
    val jump = abs(sin(phase)) * h * 0.10f
    val ropeY = h * (0.50f + cos(phase) * 0.40f)
    val rope = Path().apply {
        moveTo(w * 0.22f, h * 0.52f - jump)
        quadraticTo(w * 0.50f, ropeY.coerceAtMost(gy), w * 0.78f, h * 0.52f - jump)
    }
    drawPath(rope, color.copy(alpha = 0.72f), style = Stroke(w * 0.052f, cap = StrokeCap.Round))
    drawHabitPersonSilhouette(
        color = color,
        headOffset = Offset(w * 0.50f, h * 0.20f - jump),
        shoulder = Offset(w * 0.50f, h * 0.36f - jump),
        hip = Offset(w * 0.50f, h * 0.59f - jump),
        leftHand = Offset(w * 0.22f, h * 0.52f - jump),
        rightHand = Offset(w * 0.78f, h * 0.52f - jump),
        leftFoot = Offset(w * 0.40f, gy - jump),
        rightFoot = Offset(w * 0.60f, gy - jump),
        limbScale = 0.90f
    )
}

internal fun DrawScope.drawBreatheRings(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.5f, h * 0.50f)
    val breath = 0.5f - 0.5f * cos(t * 2f * PI.toFloat())
    drawCircle(color.copy(alpha = 0.26f + 0.20f * (1f - breath)), w * (0.24f + 0.20f * breath), c)
    drawCircle(color.copy(alpha = 0.52f), w * (0.16f + 0.14f * breath), c)
    drawCircle(color, w * (0.09f + 0.06f * breath), c)
}

internal fun DrawScope.drawSleepMoon(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val fy = sin(t * 2f * PI.toFloat()) * h * 0.036f
    val moon = Path().apply {
        moveTo(w * 0.62f, h * 0.20f + fy)
        cubicTo(w * 0.20f, h * 0.16f + fy, w * 0.10f, h * 0.74f + fy, w * 0.54f, h * 0.82f + fy)
        cubicTo(w * 0.74f, h * 0.84f + fy, w * 0.80f, h * 0.70f + fy, w * 0.77f, h * 0.66f + fy)
        cubicTo(w * 0.47f, h * 0.72f + fy, w * 0.37f, h * 0.38f + fy, w * 0.62f, h * 0.20f + fy)
        close()
    }
    drawPath(moon, color)
    drawHabitZzz(t, color, 0.72f, 0.28f)
}

internal fun DrawScope.drawEyeBreak(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val blink = (1f - abs(sin(t * 2f * PI.toFloat())) * 0.76f).coerceIn(0.16f, 1f)
    val eye = Path().apply {
        moveTo(w * 0.12f, h * 0.50f)
        quadraticTo(w * 0.50f, h * (0.50f - 0.26f * blink), w * 0.88f, h * 0.50f)
        quadraticTo(w * 0.50f, h * (0.50f + 0.26f * blink), w * 0.12f, h * 0.50f)
        close()
    }
    drawPath(eye, color, style = Stroke(w * 0.088f, join = StrokeJoin.Round))
    if (blink > 0.38f) drawCircle(color, w * 0.12f * blink, Offset(w * 0.50f, h * 0.50f))
}

internal fun DrawScope.drawWaveHand(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.092f
    rotate(sin(t * 4f * PI.toFloat()) * 16f, Offset(w * 0.50f, h * 0.84f)) {
        // Solid palm silhouette + bold rounded fingers
        drawRoundRect(color, Offset(w * 0.26f, h * 0.44f), Size(w * 0.48f, h * 0.38f), CornerRadius(w * 0.16f))
        for (i in 0..3) {
            val fx = w * (0.31f + i * 0.125f)
            drawLine(color, Offset(fx, h * 0.46f), Offset(fx, h * (if (i in 1..2) 0.16f else 0.24f)), sw, cap = StrokeCap.Round)
        }
    }
}

internal fun DrawScope.drawChatBubble(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(color, Offset(w * 0.12f, h * 0.18f), Size(w * 0.76f, h * 0.52f), CornerRadius(w * 0.18f))
    val tail = Path().apply {
        moveTo(w * 0.28f, h * 0.66f)
        lineTo(w * 0.22f, h * 0.84f)
        lineTo(w * 0.46f, h * 0.66f)
        close()
    }
    drawPath(tail, color)
}

internal fun DrawScope.drawKey(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.10f
    rotate(sin(t * 2f * PI.toFloat()) * 14f, Offset(w * 0.28f, h * 0.52f)) {
        drawCircle(color, w * 0.19f, Offset(w * 0.28f, h * 0.52f), style = Stroke(sw))
        drawLine(color, Offset(w * 0.46f, h * 0.52f), Offset(w * 0.88f, h * 0.52f), sw, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.52f), Offset(w * 0.72f, h * 0.70f), sw * 0.88f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.85f, h * 0.52f), Offset(w * 0.85f, h * 0.66f), sw * 0.88f, cap = StrokeCap.Round)
    }
}

internal fun DrawScope.drawBagPack(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    val gy = h * HABIT_GROUND_Y
    val bob = abs(sin(t * 2f * PI.toFloat())) * h * 0.04f
    drawArc(color, 180f, 180f, false, Offset(w * 0.32f, h * 0.16f - bob), Size(w * 0.36f, h * 0.26f), style = Stroke(w * 0.088f))
    drawRoundRect(color, Offset(w * 0.16f, h * 0.36f - bob), Size(w * 0.68f, gy - h * 0.36f), CornerRadius(w * 0.14f))
}

internal fun DrawScope.drawMedicinePill(t: Float, color: Color) {
    val w = size.width
    val h = size.height
    rotate(-35f + sin(t * 2f * PI.toFloat()) * 10f, Offset(w * 0.50f, h * 0.52f)) {
        // Left solid half + right outlined half = crisp unmistakable capsule pictogram
        drawRoundRect(color, Offset(w * 0.16f, h * 0.36f), Size(w * 0.68f, h * 0.30f), CornerRadius(w * 0.15f), style = Stroke(w * 0.082f))
        drawRoundRect(color, Offset(w * 0.16f, h * 0.36f), Size(w * 0.35f, h * 0.30f), CornerRadius(w * 0.15f))
    }
    drawHabitSparkles(t, color, 0.80f, 0.22f, 0.22f, 0.76f)
}
