package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
import com.example.model.WeatherCondition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WeatherHeroCanvasIcon(
    condition: WeatherCondition,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "weather_hero")
    val slowRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sun_spin"
    )
    val bobOffset by infiniteTransition.animateFloat(
        initialValue = -2f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cloud_bob"
    )

    Canvas(modifier = modifier) {
        when (condition) {
            WeatherCondition.CLEAR -> drawSunRays(tint, slowRotation)
            WeatherCondition.PARTLY_CLOUDY -> {
                drawMiniSun(tint, Offset(size.width * 0.62f, size.height * 0.36f), size.minDimension * 0.16f)
                drawLineCloud(tint, Offset(size.width * 0.48f, size.height * 0.60f + bobOffset), size.minDimension * 0.64f)
            }
            WeatherCondition.CLOUDY -> {
                drawLineCloud(tint, Offset(size.width * 0.50f, size.height * 0.54f + bobOffset), size.minDimension * 0.72f)
            }
            WeatherCondition.RAIN -> {
                drawLineCloud(tint, Offset(size.width * 0.50f, size.height * 0.44f + bobOffset), size.minDimension * 0.66f)
                drawRainDrops(tint, Offset(size.width * 0.50f, size.height * 0.68f), size.minDimension * 0.45f)
            }
            WeatherCondition.SNOW -> {
                drawLineCloud(tint, Offset(size.width * 0.50f, size.height * 0.44f + bobOffset), size.minDimension * 0.66f)
                drawSnowDots(tint, Offset(size.width * 0.50f, size.height * 0.70f), size.minDimension * 0.42f)
            }
            WeatherCondition.STORM -> {
                drawLineCloud(tint, Offset(size.width * 0.50f, size.height * 0.42f + bobOffset), size.minDimension * 0.66f)
                drawLightning(tint, Offset(size.width * 0.50f, size.height * 0.66f), size.minDimension * 0.25f)
            }
        }
    }
}

@Composable
fun WeatherSmallCanvasIcon(
    condition: WeatherCondition,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        when (condition) {
            WeatherCondition.CLEAR -> drawMiniSun(tint, center, size.minDimension * 0.23f)
            WeatherCondition.PARTLY_CLOUDY -> {
                drawMiniSun(tint, Offset(size.width * 0.64f, size.height * 0.34f), size.minDimension * 0.14f)
                drawLineCloud(tint, Offset(size.width * 0.48f, size.height * 0.58f), size.minDimension * 0.68f)
            }
            WeatherCondition.CLOUDY -> {
                drawLineCloud(tint, Offset(size.width * 0.50f, size.height * 0.55f), size.minDimension * 0.74f)
            }
            WeatherCondition.RAIN -> {
                drawLineCloud(tint, Offset(size.width * 0.50f, size.height * 0.42f), size.minDimension * 0.70f)
                drawRainDrops(tint, Offset(size.width * 0.50f, size.height * 0.72f), size.minDimension * 0.46f)
            }
            WeatherCondition.SNOW -> {
                drawLineCloud(tint, Offset(size.width * 0.50f, size.height * 0.42f), size.minDimension * 0.70f)
                drawSnowDots(tint, Offset(size.width * 0.50f, size.height * 0.74f), size.minDimension * 0.42f)
            }
            WeatherCondition.STORM -> {
                drawLineCloud(tint, Offset(size.width * 0.50f, size.height * 0.42f), size.minDimension * 0.70f)
                drawLightning(tint, Offset(size.width * 0.50f, size.height * 0.72f), size.minDimension * 0.24f)
            }
        }
    }
}

/**
 * Compact multi-tone weather illustration shown beside the date header.
 * Draws an umbrella for rain/storm, sun for clear, cloud for cloudy,
 * sun + cloud for partly cloudy, and cloud + snow dots for snow.
 */
@Composable
fun HeaderWeatherIllustration(
    condition: WeatherCondition,
    primaryTint: Color,
    secondaryTint: Color,
    accentTint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minDim = size.minDimension
        val strokeW = (minDim * 0.075f).coerceAtLeast(1.8f)

        when (condition) {
            WeatherCondition.CLEAR -> {
                val c = Offset(w * 0.5f, h * 0.5f)
                val r = minDim * 0.23f
                drawCircle(color = accentTint, radius = r * 1.15f, center = c)
                drawCircle(color = primaryTint, radius = r, center = c)
                for (i in 0 until 8) {
                    val angle = i * (PI / 4.0)
                    val inner = r * 1.38f
                    val outer = r * 1.82f
                    drawLine(
                        color = primaryTint,
                        start = Offset(c.x + (inner * cos(angle)).toFloat(), c.y + (inner * sin(angle)).toFloat()),
                        end = Offset(c.x + (outer * cos(angle)).toFloat(), c.y + (outer * sin(angle)).toFloat()),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
            }

            WeatherCondition.PARTLY_CLOUDY -> {
                val sunCenter = Offset(w * 0.65f, h * 0.34f)
                val sunR = minDim * 0.16f
                drawCircle(color = primaryTint, radius = sunR, center = sunCenter)
                for (i in 0 until 6) {
                    val angle = (-150.0 + i * 50.0) * (PI / 180.0)
                    drawLine(
                        color = primaryTint,
                        start = Offset(
                            sunCenter.x + (sunR * 1.35f * cos(angle)).toFloat(),
                            sunCenter.y + (sunR * 1.35f * sin(angle)).toFloat()
                        ),
                        end = Offset(
                            sunCenter.x + (sunR * 1.75f * cos(angle)).toFloat(),
                            sunCenter.y + (sunR * 1.75f * sin(angle)).toFloat()
                        ),
                        strokeWidth = strokeW * 0.85f,
                        cap = StrokeCap.Round
                    )
                }
                drawFilledCloud(
                    fillColor = accentTint,
                    strokeColor = secondaryTint,
                    centerPos = Offset(w * 0.46f, h * 0.62f),
                    width = minDim * 0.72f,
                    strokeW = strokeW * 0.85f
                )
            }

            WeatherCondition.CLOUDY -> {
                drawFilledCloud(
                    fillColor = accentTint,
                    strokeColor = secondaryTint,
                    centerPos = Offset(w * 0.50f, h * 0.55f),
                    width = minDim * 0.78f,
                    strokeW = strokeW * 0.9f
                )
            }

            WeatherCondition.RAIN, WeatherCondition.STORM -> {
                drawUmbrellaIllustration(
                    canopyFill = primaryTint,
                    handleTint = secondaryTint,
                    showBolt = condition == WeatherCondition.STORM
                )
            }

            WeatherCondition.SNOW -> {
                drawFilledCloud(
                    fillColor = accentTint,
                    strokeColor = secondaryTint,
                    centerPos = Offset(w * 0.50f, h * 0.44f),
                    width = minDim * 0.72f,
                    strokeW = strokeW * 0.85f
                )
                drawSnowDots(primaryTint, Offset(w * 0.50f, h * 0.72f), minDim * 0.46f)
            }
        }
    }
}

private fun DrawScope.drawFilledCloud(
    fillColor: Color,
    strokeColor: Color,
    centerPos: Offset,
    width: Float,
    strokeW: Float
) {
    val left = centerPos.x - width * 0.5f
    val bottom = centerPos.y + width * 0.19f
    val path = Path().apply {
        moveTo(left + width * 0.22f, bottom)
        lineTo(left + width * 0.80f, bottom)
        cubicTo(
            left + width * 0.96f, bottom,
            left + width * 0.98f, bottom - width * 0.24f,
            left + width * 0.78f, bottom - width * 0.27f
        )
        cubicTo(
            left + width * 0.76f, bottom - width * 0.48f,
            left + width * 0.44f, bottom - width * 0.50f,
            left + width * 0.36f, bottom - width * 0.32f
        )
        cubicTo(
            left + width * 0.16f, bottom - width * 0.34f,
            left + width * 0.04f, bottom - width * 0.02f,
            left + width * 0.22f, bottom
        )
        close()
    }
    drawPath(path, color = fillColor)
    drawPath(path, color = strokeColor, style = Stroke(width = strokeW, join = StrokeJoin.Round))
}

private fun DrawScope.drawUmbrellaIllustration(
    canopyFill: Color,
    handleTint: Color,
    showBolt: Boolean
) {
    val w = size.width
    val h = size.height
    val strokeW = (size.minDimension * 0.08f).coerceAtLeast(2f)

    // Top ferrule tip
    drawLine(
        color = handleTint,
        start = Offset(w * 0.50f, h * 0.12f),
        end = Offset(w * 0.50f, h * 0.22f),
        strokeWidth = strokeW,
        cap = StrokeCap.Round
    )

    // Center shaft and curved J-handle
    val handlePath = Path().apply {
        moveTo(w * 0.50f, h * 0.52f)
        lineTo(w * 0.50f, h * 0.78f)
        cubicTo(
            w * 0.50f, h * 0.90f,
            w * 0.31f, h * 0.90f,
            w * 0.31f, h * 0.78f
        )
    }
    drawPath(
        path = handlePath,
        color = handleTint,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Arched scalloped umbrella canopy
    val canopyPath = Path().apply {
        moveTo(w * 0.12f, h * 0.54f)
        cubicTo(
            w * 0.14f, h * 0.18f,
            w * 0.86f, h * 0.18f,
            w * 0.88f, h * 0.54f
        )
        // Scalloped bottom edge (3 gentle arches)
        quadraticTo(w * 0.75f, h * 0.44f, w * 0.63f, h * 0.54f)
        quadraticTo(w * 0.50f, h * 0.44f, w * 0.37f, h * 0.54f)
        quadraticTo(w * 0.25f, h * 0.44f, w * 0.12f, h * 0.54f)
        close()
    }
    drawPath(canopyPath, color = canopyFill)
    drawPath(
        canopyPath,
        color = handleTint,
        style = Stroke(width = strokeW * 0.7f, join = StrokeJoin.Round)
    )

    if (showBolt) {
        val bolt = Path().apply {
            moveTo(w * 0.74f, h * 0.60f)
            lineTo(w * 0.66f, h * 0.74f)
            lineTo(w * 0.74f, h * 0.74f)
            lineTo(w * 0.68f, h * 0.88f)
        }
        drawPath(
            bolt,
            color = canopyFill,
            style = Stroke(width = strokeW * 0.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun DrawScope.drawSunRays(tint: Color, rotationDeg: Float) {
    val strokeW = size.minDimension * 0.025f
    val innerR = size.minDimension * 0.24f
    drawCircle(
        color = tint,
        radius = innerR,
        center = center,
        style = Stroke(width = strokeW)
    )
    rotate(degrees = rotationDeg, pivot = center) {
        val count = 24
        for (i in 0 until count) {
            val angle = (i * (360f / count)) * (PI / 180.0)
            val isLong = i % 2 == 0
            val rStart = innerR * 1.22f
            val rEnd = if (isLong) size.minDimension * 0.47f else size.minDimension * 0.40f
            drawLine(
                color = tint,
                start = Offset(
                    center.x + (rStart * cos(angle)).toFloat(),
                    center.y + (rStart * sin(angle)).toFloat()
                ),
                end = Offset(
                    center.x + (rEnd * cos(angle)).toFloat(),
                    center.y + (rEnd * sin(angle)).toFloat()
                ),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawMiniSun(tint: Color, centerPos: Offset, radius: Float) {
    val strokeW = size.minDimension * 0.045f
    drawCircle(tint, radius = radius, center = centerPos, style = Stroke(width = strokeW))
    for (i in 0 until 8) {
        val angle = i * (PI / 4.0)
        drawLine(
            color = tint,
            start = Offset(
                centerPos.x + (radius * 1.35f * cos(angle)).toFloat(),
                centerPos.y + (radius * 1.35f * sin(angle)).toFloat()
            ),
            end = Offset(
                centerPos.x + (radius * 1.75f * cos(angle)).toFloat(),
                centerPos.y + (radius * 1.75f * sin(angle)).toFloat()
            ),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawLineCloud(tint: Color, centerPos: Offset, width: Float) {
    val strokeW = (width * 0.048f).coerceAtLeast(2f)
    val left = centerPos.x - width * 0.5f
    val bottom = centerPos.y + width * 0.18f
    val path = Path().apply {
        moveTo(left + width * 0.22f, bottom)
        lineTo(left + width * 0.80f, bottom)
        cubicTo(
            left + width * 0.96f, bottom,
            left + width * 0.98f, bottom - width * 0.24f,
            left + width * 0.78f, bottom - width * 0.27f
        )
        cubicTo(
            left + width * 0.76f, bottom - width * 0.48f,
            left + width * 0.44f, bottom - width * 0.50f,
            left + width * 0.36f, bottom - width * 0.32f
        )
        cubicTo(
            left + width * 0.16f, bottom - width * 0.34f,
            left + width * 0.04f, bottom - width * 0.02f,
            left + width * 0.22f, bottom
        )
        close()
    }
    drawPath(path, color = tint, style = Stroke(width = strokeW, join = StrokeJoin.Round))
}

private fun DrawScope.drawRainDrops(tint: Color, topCenter: Offset, span: Float) {
    val strokeW = (span * 0.06f).coerceAtLeast(2f)
    val offsets = listOf(-0.34f, -0.11f, 0.12f, 0.35f)
    offsets.forEachIndexed { idx, frac ->
        val x = topCenter.x + span * frac
        val y = topCenter.y + if (idx % 2 == 1) span * 0.14f else 0f
        drawLine(
            color = tint,
            start = Offset(x, y),
            end = Offset(x - span * 0.08f, y + span * 0.22f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSnowDots(tint: Color, topCenter: Offset, span: Float) {
    val r = (span * 0.055f).coerceAtLeast(2f)
    listOf(-0.30f, 0f, 0.30f).forEach { frac ->
        drawCircle(tint, radius = r, center = Offset(topCenter.x + span * frac, topCenter.y + span * 0.12f))
    }
}

private fun DrawScope.drawLightning(tint: Color, topCenter: Offset, h: Float) {
    val path = Path().apply {
        moveTo(topCenter.x + h * 0.15f, topCenter.y - h * 0.2f)
        lineTo(topCenter.x - h * 0.15f, topCenter.y + h * 0.35f)
        lineTo(topCenter.x + h * 0.12f, topCenter.y + h * 0.35f)
        lineTo(topCenter.x - h * 0.12f, topCenter.y + h * 0.95f)
    }
    drawPath(path, color = tint, style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
fun DockWeatherLineIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeW = size.minDimension * 0.032f
        val sunCenter = Offset(size.width * 0.38f, size.height * 0.42f)
        val sunR = size.minDimension * 0.13f
        drawCircle(tint, radius = sunR, center = sunCenter, style = Stroke(width = strokeW))
        for (i in 0 until 8) {
            val angle = i * (PI / 4.0)
            drawLine(
                color = tint,
                start = Offset(
                    sunCenter.x + (sunR * 1.4f * cos(angle)).toFloat(),
                    sunCenter.y + (sunR * 1.4f * sin(angle)).toFloat()
                ),
                end = Offset(
                    sunCenter.x + (sunR * 1.9f * cos(angle)).toFloat(),
                    sunCenter.y + (sunR * 1.9f * sin(angle)).toFloat()
                ),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
        drawLineCloud(tint, Offset(size.width * 0.56f, size.height * 0.62f), size.minDimension * 0.64f)
    }
}

@Composable
fun DockCalendarLineIcon(tint: Color, backgroundFill: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeW = size.minDimension * 0.032f
        val calLeft = size.width * 0.25f
        val calTop = size.height * 0.30f
        val calW = size.width * 0.58f
        val calH = size.height * 0.50f
        drawRoundRect(
            color = tint,
            topLeft = Offset(calLeft, calTop),
            size = Size(calW, calH),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(width = strokeW)
        )
        // Grid lines
        for (c in 1..4) {
            val x = calLeft + calW * (c / 5f)
            drawLine(tint, Offset(x, calTop + calH * 0.24f), Offset(x, calTop + calH), strokeWidth = strokeW * 0.8f)
        }
        for (r in 1..3) {
            val y = calTop + calH * (0.24f + r * 0.19f)
            drawLine(tint, Offset(calLeft, y), Offset(calLeft + calW, y), strokeWidth = strokeW * 0.8f)
        }
        // Small overlapping clock on top-left
        val clkCenter = Offset(size.width * 0.32f, size.height * 0.35f)
        val clkR = size.minDimension * 0.19f
        drawCircle(backgroundFill, radius = clkR, center = clkCenter)
        drawCircle(tint, radius = clkR, center = clkCenter, style = Stroke(width = strokeW))
        drawLine(tint, clkCenter, Offset(clkCenter.x, clkCenter.y - clkR * 0.55f), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(tint, clkCenter, Offset(clkCenter.x + clkR * 0.45f, clkCenter.y + clkR * 0.2f), strokeWidth = strokeW, cap = StrokeCap.Round)
    }
}

@Composable
fun DockAlarmLineIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeW = size.minDimension * 0.042f
        val r = size.minDimension * 0.38f
        drawCircle(tint, radius = r, center = center, style = Stroke(width = strokeW))
        for (i in 0 until 12) {
            val angle = i * (PI / 6.0)
            val tickInner = r * 0.84f
            drawLine(
                color = tint,
                start = Offset(center.x + (tickInner * cos(angle)).toFloat(), center.y + (tickInner * sin(angle)).toFloat()),
                end = Offset(center.x + (r * cos(angle)).toFloat(), center.y + (r * sin(angle)).toFloat()),
                strokeWidth = strokeW * 0.8f
            )
        }
        drawLine(tint, center, Offset(center.x, center.y - r * 0.58f), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(tint, center, Offset(center.x + r * 0.44f, center.y + r * 0.26f), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawCircle(tint, radius = strokeW * 0.9f, center = center)
    }
}

@Composable
fun DockWidgetEditLineIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeW = size.minDimension * 0.036f
        val pad = size.minDimension * 0.20f
        val gap = size.minDimension * 0.08f
        val cell = (size.minDimension - pad * 2f - gap) / 2f
        val cr = CornerRadius(6f, 6f)
        drawRoundRect(tint, Offset(pad, pad), Size(cell, cell), cr, style = Stroke(width = strokeW))
        drawRoundRect(tint, Offset(pad + cell + gap, pad), Size(cell, cell), cr, style = Stroke(width = strokeW))
        drawRoundRect(tint, Offset(pad, pad + cell + gap), Size(cell, cell), cr, style = Stroke(width = strokeW))
        // 4th cell as accented rounded square / edit badge
        drawRoundRect(tint, Offset(pad + cell + gap, pad + cell + gap), Size(cell, cell), cr, style = Stroke(width = strokeW))
        drawLine(
            tint,
            Offset(pad + cell + gap + cell * 0.28f, pad + cell + gap + cell * 0.5f),
            Offset(pad + cell + gap + cell * 0.72f, pad + cell + gap + cell * 0.5f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        drawLine(
            tint,
            Offset(pad + cell + gap + cell * 0.5f, pad + cell + gap + cell * 0.28f),
            Offset(pad + cell + gap + cell * 0.5f, pad + cell + gap + cell * 0.72f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun DockHealthLineIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeW = size.minDimension * 0.032f
        val w = size.width
        val h = size.height
        val heartPath = Path().apply {
            moveTo(w * 0.50f, h * 0.80f)
            cubicTo(w * 0.14f, h * 0.56f, w * 0.14f, h * 0.22f, w * 0.36f, h * 0.24f)
            cubicTo(w * 0.44f, h * 0.25f, w * 0.48f, h * 0.31f, w * 0.50f, h * 0.36f)
            cubicTo(w * 0.52f, h * 0.31f, w * 0.56f, h * 0.25f, w * 0.64f, h * 0.24f)
            cubicTo(w * 0.86f, h * 0.22f, w * 0.86f, h * 0.56f, w * 0.50f, h * 0.80f)
            close()
        }
        drawPath(
            path = heartPath,
            color = tint,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Delicate heartbeat pulse across the center matching line-art style
        val pulsePath = Path().apply {
            moveTo(w * 0.24f, h * 0.50f)
            lineTo(w * 0.40f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.39f)
            lineTo(w * 0.54f, h * 0.61f)
            lineTo(w * 0.60f, h * 0.50f)
            lineTo(w * 0.76f, h * 0.50f)
        }
        drawPath(
            path = pulsePath,
            color = tint,
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

