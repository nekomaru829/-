package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.example.model.HourlyPrecipPoint
import com.example.model.HourlyWeatherSlot
import com.example.model.RainRadarData
import com.example.model.UmbrellaLevel
import com.example.model.WeatherData
import com.example.ui.theme.InterDisplayFamily
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

@Composable
fun WeatherSection(
    weather: WeatherData,
    cardColor: Color,
    @Suppress("UNUSED_PARAMETER") onOpenWeatherSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cityBadge = weather.cityName.removeSuffix("の天気").ifBlank { null }

    Column(modifier = modifier.fillMaxWidth()) {
        PillSectionHeader(
            title = "天気",
            trailingBadge = cityBadge
        )

        Spacer(modifier = Modifier.height(14.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useCompactVerticalLayout = maxWidth < 480.dp

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_card"),
                shape = RoundedCornerShape(22.dp),
                color = cardColor
            ) {
                if (weather.isLoading && weather.hourlySlots.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Top hero block (display only — settings live inside the double-tap dock)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (useCompactVerticalLayout) {
                                CompactWeatherHeroAndForecast(weather = weather)
                            } else {
                                WideWeatherHeroAndForecast(weather = weather)
                            }
                        }

                        // Umbrella recommendation & Rain end-time alert banner
                        AnimatedVisibility(
                            visible = weather.umbrellaLevel != UmbrellaLevel.NONE ||
                                weather.rainStatusMessage.isNotBlank()
                        ) {
                            UmbrellaAndRainBanner(
                                umbrellaLevel = weather.umbrellaLevel,
                                umbrellaAdvice = weather.umbrellaAdvice,
                                umbrellaReason = weather.umbrellaReason,
                                rainStatusMessage = weather.rainStatusMessage
                            )
                        }

                        val hasAnyRainInForecast = weather.currentPrecipitationMm >= 0.05 ||
                            weather.hourlyPrecipPoints.any { it.precipitationMm >= 0.05 }

                        // Hourly precipitation probability curve (next 12 hours)
                        if (hasAnyRainInForecast && weather.hourlyPrecipPoints.size >= 2) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 1.dp
                            )
                            PrecipitationProbabilitySection(points = weather.hourlyPrecipPoints)
                        }

                        // Live Rain Cloud Radar (JMA High-Res Nowcast) — hidden when zero rain clouds in graph window
                        if (hasAnyRainInForecast && weather.radar != null && weather.radar.frames.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 1.dp
                            )
                            RainRadarSection(
                                radar = weather.radar,
                                cityName = cityBadge ?: weather.cityName
                            )
                        }

                        // Compact official data source credits
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            thickness = 1.dp
                        )
                        WeatherSourceCredits()
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactWeatherHeroAndForecast(weather: WeatherData) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                WeatherHeroCanvasIcon(
                    condition = weather.condition,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(64.dp)
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${weather.currentTempC}",
                        fontFamily = InterDisplayFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = 52.sp,
                        lineHeight = 52.sp,
                        maxLines = 1,
                        softWrap = false,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "℃",
                        fontFamily = InterDisplayFamily,
                        fontSize = 20.sp,
                        maxLines = 1,
                        softWrap = false,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp, start = 2.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text(
                    text = weather.cityName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "最高 ${weather.maxTempC}℃",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "最低 ${weather.minTempC}℃",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

        // Rolling 3-hour forecast starting from NOW (今, +3h, +6h, +9h)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            weather.hourlySlots.take(4).forEach { slot ->
                HourlyForecastCell(slot = slot, compact = true, modifier = Modifier.weight(1f))
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            WeatherMetricCell("体感", "${weather.apparentTempC}", "℃", true, Modifier.weight(1f))
            WeatherMetricCell("湿度", "${weather.humidityPercent}", "%", true, Modifier.weight(1f))
            WeatherMetricCell("風速", "${weather.windSpeedMs}", "m/s", true, Modifier.weight(1f))
            WeatherMetricCell("視野", "${weather.visibilityKm}", "km", true, Modifier.weight(1f))
        }
    }
}

@Composable
private fun WideWeatherHeroAndForecast(weather: WeatherData) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1.05f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            WeatherHeroCanvasIcon(
                condition = weather.condition,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(78.dp)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${weather.currentTempC}",
                        fontFamily = InterDisplayFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = 44.sp,
                        maxLines = 1,
                        softWrap = false,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "℃",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp, start = 2.dp)
                    )
                }
                Text(
                    text = weather.cityName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "最高 ${weather.maxTempC}℃  最低 ${weather.minTempC}℃",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .width(1.dp)
                .fillMaxHeight(0.84f)
                .background(MaterialTheme.colorScheme.outlineVariant)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                weather.hourlySlots.take(4).forEach { slot ->
                    HourlyForecastCell(slot = slot, compact = false)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                WeatherMetricCell("体感", "${weather.apparentTempC}", "℃", false)
                WeatherMetricCell("湿度", "${weather.humidityPercent}", "%", false)
                WeatherMetricCell("風速", "${weather.windSpeedMs}", "m/s", false)
                WeatherMetricCell("視野", "${weather.visibilityKm}", "km", false)
            }
        }
    }
}

@Composable
private fun UmbrellaAndRainBanner(
    umbrellaLevel: UmbrellaLevel,
    umbrellaAdvice: String,
    umbrellaReason: String,
    rainStatusMessage: String
) {
    val bgColor = when (umbrellaLevel) {
        UmbrellaLevel.FULL -> MaterialTheme.colorScheme.primaryContainer
        UmbrellaLevel.FOLDING -> MaterialTheme.colorScheme.secondaryContainer
        UmbrellaLevel.NONE -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = when (umbrellaLevel) {
        UmbrellaLevel.FULL -> MaterialTheme.colorScheme.onPrimaryContainer
        UmbrellaLevel.FOLDING -> MaterialTheme.colorScheme.onSecondaryContainer
        UmbrellaLevel.NONE -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("umbrella_advice_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (umbrellaLevel == UmbrellaLevel.NONE) {
                    Icons.Outlined.WaterDrop
                } else {
                    Icons.Outlined.Umbrella
                },
                contentDescription = "傘の目安",
                tint = fgColor,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (umbrellaAdvice.isNotBlank()) {
                    Text(
                        text = umbrellaAdvice,
                        style = MaterialTheme.typography.titleSmall,
                        color = fgColor,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (umbrellaReason.isNotBlank()) {
                    Text(
                        text = umbrellaReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = fgColor.copy(alpha = 0.88f),
                        modifier = Modifier.testTag("umbrella_reason_text")
                    )
                }
                if (rainStatusMessage.isNotBlank()) {
                    Text(
                        text = rainStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = fgColor.copy(alpha = 0.82f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PrecipitationProbabilitySection(points: List<HourlyPrecipPoint>) {
    val rainCloudColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val curveColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val maxMm = points.maxOfOrNull { it.precipitationMm } ?: 0.0
    val scaleMaxMm = maxOf(maxMm, 1.0)
    val maxProb = points.maxOfOrNull { it.probability } ?: 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("precip_chart_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "雨雲の推移（予想降水量）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (maxMm >= 0.1) String.format("最大 %.1f mm/h", maxMm) else "雨雲なし",
                style = MaterialTheme.typography.labelSmall,
                color = if (maxMm >= 0.1) rainCloudColor else mutedColor
            )
        }

        // Smooth rain-cloud intensity bar + trend graph (precipitationMm mm/h)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .padding(top = 4.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val chartTop = 8f
                val chartBottom = h - 6f
                val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)
                val count = points.size.coerceAtLeast(1)
                val slotW = w / count
                val barW = (slotW * 0.56f).coerceAtLeast(4f)

                // Subtle reference horizontal lines (0, 50%, 100% of scaleMaxMm)
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = chartBottom - chartHeight * frac
                    drawLine(
                        color = gridColor.copy(alpha = if (frac == 0f) 0.7f else 0.35f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                }

                val curvePoints = mutableListOf<Offset>()
                points.forEachIndexed { idx, pt ->
                    val ratio = (pt.precipitationMm / scaleMaxMm).toFloat().coerceIn(0f, 1f)
                    val barH = if (pt.precipitationMm >= 0.05) {
                        maxOf(chartHeight * ratio, 5.dp.toPx())
                    } else {
                        2.dp.toPx()
                    }
                    val left = idx * slotW + (slotW - barW) / 2f
                    val top = chartBottom - barH
                    val centerX = idx * slotW + slotW / 2f
                    curvePoints.add(Offset(centerX, top))

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = if (pt.precipitationMm >= 0.05) {
                                listOf(
                                    rainCloudColor.copy(alpha = 0.85f),
                                    rainCloudColor.copy(alpha = 0.22f)
                                )
                            } else {
                                listOf(
                                    mutedColor.copy(alpha = 0.22f),
                                    mutedColor.copy(alpha = 0.08f)
                                )
                            },
                            startY = top,
                            endY = chartBottom
                        ),
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }

                // Connecting smooth cloud trend curve over the bars when rain is forecast
                if (curvePoints.size > 1 && maxMm >= 0.05) {
                    val linePath = Path().apply {
                        moveTo(curvePoints.first().x, curvePoints.first().y)
                        for (i in 1 until curvePoints.size) {
                            val prev = curvePoints[i - 1]
                            val curr = curvePoints[i]
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = curveColor.copy(alpha = 0.72f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }

        // Hour labels directly under the rain-cloud graph, with rainfall probability (%) and amount (mm)
        val tickIndices = remember(points.size) {
            if (points.size <= 6) {
                points.indices.toList()
            } else {
                listOf(0, 2, 4, 6, 8, points.lastIndex).distinct()
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("precip_probability_text_row"),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            tickIndices.forEach { idx ->
                val pt = points[idx]
                val mmText = String.format(java.util.Locale.JAPAN, "%.1fmm", pt.precipitationMm.coerceAtLeast(0.0))
                val hasRainAmount = pt.precipitationMm >= 0.05
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = pt.hourLabel,
                        fontFamily = InterDisplayFamily,
                        fontSize = 10.sp,
                        color = mutedColor,
                        maxLines = 1
                    )
                    Text(
                        text = "${pt.probability}%",
                        fontFamily = InterDisplayFamily,
                        fontWeight = if (pt.probability >= 40) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 11.sp,
                        color = if (pt.probability >= 40) rainCloudColor else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = mmText,
                        fontFamily = InterDisplayFamily,
                        fontWeight = if (hasRainAmount) FontWeight.Medium else FontWeight.Normal,
                        fontSize = 9.5.sp,
                        color = if (hasRainAmount) rainCloudColor else mutedColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun RainRadarSection(
    radar: RainRadarData,
    cityName: String
) {
    val context = LocalContext.current
    val frames = radar.frames
    val framesKey = remember(frames) {
        Triple(frames.size, frames.firstOrNull()?.timeEpochSec ?: 0L, frames.lastOrNull()?.timeEpochSec ?: 0L)
    }
    val nowSec = remember(framesKey) { System.currentTimeMillis() / 1000L }

    // Locate the frame closest to "現在" (last observed frame before forecast begins)
    val nowFrameIndex = remember(framesKey) {
        val lastObserved = frames.indexOfLast { it.timeEpochSec <= nowSec + 180 }
        when {
            lastObserved >= 0 -> lastObserved
            frames.isNotEmpty() -> 0
            else -> 0
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var frameIndex by remember(framesKey) {
        mutableIntStateOf(nowFrameIndex.coerceIn(0, (frames.size - 1).coerceAtLeast(0)))
    }
    val latestFrameIndex by rememberUpdatedState(frameIndex)

    // GSI base map supports up to z=14+; real JMA hrpns tiles cap at z=10 (even zooms 4,6,8,10),
    // so zoom levels 11..14 align & over-zoom the cached z=10 JMA tile seamlessly like JMA's web map.
    val allowedZooms = remember(radar.isJmaNowcast) {
        if (radar.isJmaNowcast) listOf(4, 6, 8, 10, 11, 12, 13, 14) else listOf(5, 6, 7, 8, 9, 10, 11, 12, 13, 14)
    }
    val initialZoom = remember(radar.zoom, allowedZooms) {
        allowedZooms.minByOrNull { kotlin.math.abs(it - radar.zoom) } ?: allowedZooms.first()
    }
    var currentZoom by remember(initialZoom) { mutableIntStateOf(initialZoom) }
    var visualPinchScale by remember { mutableFloatStateOf(1f) }
    var previewZoomLabel by remember { mutableStateOf<Int?>(null) }
    val latestCurrentZoom by rememberUpdatedState(currentZoom)

    val radarTileZoom = remember(currentZoom, radar.isJmaNowcast) {
        if (radar.isJmaNowcast) {
            when {
                currentZoom <= 4 -> 4
                currentZoom <= 6 -> 6
                currentZoom <= 8 -> 8
                else -> 10
            }
        } else {
            minOf(currentZoom, 10)
        }
    }
    val overZoomShift = (currentZoom - radarTileZoom).coerceAtLeast(0)
    val overZoomFactor = 1 shl overZoomShift

    val (safeCenterX, safeCenterY) = remember(radar.centerLat, radar.centerLon, currentZoom) {
        latLonToTileXY(radar.centerLat, radar.centerLon, currentZoom)
    }

    // Preload deduplicated active radar tiles so scrubbing & zooming past x10 stays instant
    LaunchedEffect(radar.host, frames, safeCenterX, safeCenterY, radarTileZoom, overZoomShift) {
        val loader = context.imageLoader
        val radarCoords = buildSet {
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val tx = safeCenterX + dx
                    val ty = safeCenterY + dy
                    add((tx ushr overZoomShift) to (ty ushr overZoomShift))
                }
            }
        }
        radarCoords.forEach { (rtx, rty) ->
            // Preload current window & extended frames without flooding too many concurrent requests
            val preloadFrames = if (frames.size > 20) frames.filterIndexed { i, _ -> i % 2 == 0 || i == frames.lastIndex } else frames
            preloadFrames.forEach { frame ->
                val host = frame.frameHost.ifBlank { radar.host }
                val layer = frame.tileLayer.ifBlank { "hrpns" }
                val url = if (radar.isJmaNowcast) {
                    "$host/${frame.baseTime}/none/${frame.validTime}/surf/$layer/$radarTileZoom/$rtx/$rty.png"
                } else {
                    "${radar.host}${frame.path}/256/$radarTileZoom/$rtx/$rty/2/1_1.png"
                }
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .addHeader("User-Agent", "DashBoardAndroid/1.0")
                        .build()
                )
            }
        }
    }

    LaunchedEffect(isPlaying, frames.size) {
        if (isPlaying && frames.size > 1) {
            val stepDelay = if (frames.size > 20) 850L else 1200L
            while (latestFrameIndex < frames.lastIndex) {
                delay(stepDelay)
                val next = latestFrameIndex + 1
                if (next >= frames.size) break
                frameIndex = next
            }
            // Stop cleanly at the final forecast frame instead of looping forever
            isPlaying = false
        }
    }

    val activeFrame = frames.getOrNull(frameIndex) ?: frames.last()
    val hasExtendedForecast = remember(frames) { frames.any { it.tileLayer == "rasrf" } }
    val frameTimeText = remember(activeFrame.timeEpochSec) {
        runCatching {
            val zdt = Instant.ofEpochSecond(activeFrame.timeEpochSec).atZone(ZoneId.of("Asia/Tokyo"))
            String.format("%02d:%02d", zdt.hour, zdt.minute)
        }.getOrDefault("--:--")
    }
    val currentClockText = remember(nowSec) {
        runCatching {
            val zdt = Instant.ofEpochSecond(nowSec).atZone(ZoneId.of("Asia/Tokyo"))
            String.format("%02d:%02d", zdt.hour, zdt.minute)
        }.getOrDefault("")
    }
    val isForecastFrame = activeFrame.timeEpochSec > nowSec + 180
    val frameTypeLabel = when {
        activeFrame.tileLayer == "rasrf" -> "降水予報"
        isForecastFrame -> "予想"
        else -> "実況"
    }

    fun formatRelativeOffset(epochSec: Long): String {
        val diffMin = ((epochSec - nowSec) / 60L).toInt()
        val absMin = kotlin.math.abs(diffMin)
        val amount = if (absMin >= 60) {
            "${absMin / 60}時間"
        } else {
            "${absMin}分"
        }
        return when {
            diffMin < -3 -> "${amount}前"
            diffMin > 3 -> "+${amount}後"
            else -> "現在"
        }
    }

    val earliestLabel = frames.firstOrNull()?.let { formatRelativeOffset(it.timeEpochSec) } ?: "過去"
    val latestLabel = frames.lastOrNull()?.let { formatRelativeOffset(it.timeEpochSec) } ?: "予想"
    val accentColor = MaterialTheme.colorScheme.primary
    val deckSurface = MaterialTheme.colorScheme.surfaceContainerHigh
    val radarBorderColor = MaterialTheme.colorScheme.outlineVariant
    val onRadarChipBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
    val onRadarChipFg = MaterialTheme.colorScheme.onSurface
    val trackBgColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val dotInsideColor = MaterialTheme.colorScheme.onPrimary
    val dotOutsideColor = MaterialTheme.colorScheme.onSurfaceVariant
    val nowLineColor = MaterialTheme.colorScheme.onSurface
    val thumbColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rain_radar_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "雨雲レーダー（${cityName}周辺）",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "拡大 x${previewZoomLabel ?: currentZoom}（最大 x${allowedZooms.last()}）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        // 3×3 Web Mercator map + JMA High-Res Nowcast (one-pinch continuous zoom to closest level)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(212.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(1.dp, radarBorderColor, RoundedCornerShape(16.dp))
                .pointerInput(allowedZooms) {
                    val minZ = allowedZooms.first().toFloat()
                    val maxZ = allowedZooms.last().toFloat()
                    val ln2 = ln(2f)
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val startZoom = latestCurrentZoom.toFloat()
                        var totalRatio = 1f
                        var isPinching = false
                        var targetZoomFloat = startZoom
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                isPinching = true
                                val zoomChange = event.calculateZoom()
                                if (zoomChange.isFinite() && zoomChange > 0f && zoomChange != 1f) {
                                    // Multiply ratio continuously so ONE pinch spans multiple zoom levels
                                    totalRatio = (totalRatio * zoomChange).coerceIn(0.05f, 20f)
                                    val deltaZoom = ln(totalRatio) / ln2
                                    targetZoomFloat = (startZoom + deltaZoom).coerceIn(minZ, maxZ)
                                    visualPinchScale = 2f.pow(targetZoomFloat - startZoom).coerceIn(0.32f, 4.5f)
                                    previewZoomLabel = allowedZooms.minByOrNull {
                                        kotlin.math.abs(it - targetZoomFloat)
                                    }
                                }
                                event.changes.forEach { it.consume() }
                            } else if (isPinching) {
                                break
                            }
                        } while (event.changes.any { it.pressed })

                        if (isPinching) {
                            val snappedZoom = allowedZooms.minByOrNull {
                                kotlin.math.abs(it - targetZoomFloat)
                            } ?: latestCurrentZoom
                            if (snappedZoom != latestCurrentZoom) {
                                currentZoom = snappedZoom
                                HapticUtils.tick(context)
                            }
                        }
                        visualPinchScale = 1f
                        previewZoomLabel = null
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = visualPinchScale
                        scaleY = visualPinchScale
                    }
            ) {
                for (dy in -1..1) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        for (dx in -1..1) {
                            val tx = safeCenterX + dx
                            val ty = safeCenterY + dy
                            val rtx = tx ushr overZoomShift
                            val rty = ty ushr overZoomShift
                            val subX = tx and (overZoomFactor - 1)
                            val subY = ty and (overZoomFactor - 1)
                            val baseUrl =
                                "https://cyberjapandata.gsi.go.jp/xyz/pale/$currentZoom/$tx/$ty.png"
                            val frameHost = activeFrame.frameHost.ifBlank { radar.host }
                            val frameLayer = activeFrame.tileLayer.ifBlank { "hrpns" }
                            val radarUrl = if (radar.isJmaNowcast) {
                                "$frameHost/${activeFrame.baseTime}/none/${activeFrame.validTime}/surf/$frameLayer/$radarTileZoom/$rtx/$rty.png"
                            } else {
                                "${radar.host}${activeFrame.path}/256/$radarTileZoom/$rtx/$rty/2/1_1.png"
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clipToBounds()
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(baseUrl)
                                        .addHeader("User-Agent", "DashBoardAndroid/1.0")
                                        .crossfade(false)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    alpha = 0.88f,
                                    modifier = Modifier.fillMaxSize()
                                )
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(radarUrl)
                                        .addHeader("User-Agent", "DashBoardAndroid/1.0")
                                        .crossfade(false)
                                        .build(),
                                    contentDescription = "雨雲レーダータイル",
                                    contentScale = ContentScale.Crop,
                                    alpha = if (radar.isJmaNowcast) 0.84f else 0.74f,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (overZoomShift > 0) {
                                                Modifier.graphicsLayer {
                                                    transformOrigin = TransformOrigin(0f, 0f)
                                                    scaleX = overZoomFactor.toFloat()
                                                    scaleY = overZoomFactor.toFloat()
                                                    translationX = -subX * size.width
                                                    translationY = -subY * size.height
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // Center marker pin for selected city
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .border(2.dp, MaterialTheme.colorScheme.onPrimary, CircleShape)
            )

            // Attribution chip required by JMA / GSI
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = onRadarChipBg,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = if (hasExtendedForecast) {
                        "気象庁 ナウキャスト・降水短時間予報 / 国土地理院"
                    } else {
                        "気象庁 高解像度降水ナウキャスト / 国土地理院"
                    },
                    fontSize = 8.sp,
                    color = onRadarChipFg,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        // Screenshot-inspired Radar Control Deck (clean centered time pill + scrubber + 3-segment play bar)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = deckSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, radarBorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("radar_control_deck")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top Row: centered [ HH:mm 実況 / 現在 HH:mm・実況 ] capsule (no side buttons)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isForecastFrame) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            radarBorderColor
                        )
                    ) {
                        val pillFg = if (isForecastFrame) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = frameTimeText,
                                    fontFamily = InterDisplayFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = pillFg,
                                    maxLines = 1
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = frameTypeLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "現在 $currentClockText ・ $frameTypeLabel",
                                fontSize = 10.sp,
                                color = pillFg.copy(alpha = 0.85f),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Middle draggable dotted scrubber bar with vertical "現在" marker
                if (frames.size > 1) {
                    val maxIdx = (frames.size - 1).coerceAtLeast(1)
                    val progressFraction = (frameIndex.toFloat() / maxIdx.toFloat()).coerceIn(0f, 1f)
                    val nowFraction = (nowFrameIndex.toFloat() / maxIdx.toFloat()).coerceIn(0f, 1f)

                    val latestMaxIdx by rememberUpdatedState(maxIdx)

                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .pointerInput(framesKey) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        isPlaying = false
                                        var lastEmitted = latestFrameIndex
                                        fun updateFromX(x: Float) {
                                            val pad = 14.dp.toPx()
                                            val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                                            val frac = ((x - pad) / usable).coerceIn(0f, 1f)
                                            val max = latestMaxIdx.coerceAtLeast(1)
                                            val target = (frac * max).roundToInt().coerceIn(0, max)
                                            if (target != lastEmitted) {
                                                lastEmitted = target
                                                frameIndex = target
                                                HapticUtils.tick(context)
                                            } else if (frameIndex != target) {
                                                frameIndex = target
                                            }
                                        }
                                        updateFromX(down.position.x)
                                        down.consume()
                                        val activeId = down.id
                                        do {
                                            val event = awaitPointerEvent()
                                            val pointer = event.changes.firstOrNull { it.id == activeId }
                                                ?: event.changes.firstOrNull()
                                            if (pointer != null && pointer.pressed) {
                                                updateFromX(pointer.position.x)
                                                pointer.consume()
                                            }
                                        } while (event.changes.any { it.pressed })
                                    }
                                }
                                .testTag("radar_timeline_scrubber"),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                val trackH = 18.dp.toPx()
                                val centerY = size.height / 2f
                                val trackTop = centerY - trackH / 2f
                                val safeProgress = (frameIndex.toFloat() / maxIdx.toFloat()).coerceIn(0f, 1f)
                                val fillRight = (size.width * safeProgress).coerceIn(trackH * 0.5f, size.width)
                                val nowX = size.width * nowFraction

                                // Track background
                                drawRoundRect(
                                    color = trackBgColor,
                                    topLeft = Offset(0f, trackTop),
                                    size = Size(size.width, trackH),
                                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                                )

                                // Active filled pill segment up to active frame
                                drawRoundRect(
                                    color = accentColor,
                                    topLeft = Offset(0f, trackTop),
                                    size = Size(fillRight.coerceAtLeast(trackH), trackH),
                                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                                )

                                // Dotted rail inside the track matching reference screenshot
                                val dotCount = 26
                                val dotStep = size.width / (dotCount + 1)
                                for (i in 1..dotCount) {
                                    val dx = i * dotStep
                                    val insideFill = dx <= fillRight
                                    drawCircle(
                                        color = if (insideFill) dotInsideColor.copy(alpha = 0.85f)
                                        else dotOutsideColor.copy(alpha = 0.55f),
                                        radius = 2.dp.toPx(),
                                        center = Offset(dx, centerY)
                                    )
                                }

                                // Vertical "現在" divider line
                                drawRoundRect(
                                    color = nowLineColor.copy(alpha = 0.75f),
                                    topLeft = Offset(nowX - 1.dp.toPx(), 1.dp.toPx()),
                                    size = Size(2.dp.toPx(), size.height - 2.dp.toPx()),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )

                                // Crisp thumb pill indicator right at active scrub position
                                val thumbW = 6.dp.toPx()
                                val thumbH = 24.dp.toPx()
                                val thumbLeft = (size.width * safeProgress - thumbW / 2f)
                                    .coerceIn(0f, (size.width - thumbW).coerceAtLeast(0f))
                                drawRoundRect(
                                    color = thumbColor,
                                    topLeft = Offset(thumbLeft, centerY - thumbH / 2f),
                                    size = Size(thumbW, thumbH),
                                    cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f)
                                )
                            }
                        }

                        // Timeline relative labels
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = earliestLabel,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "現在",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = latestLabel,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Bottom 3-segment joined rounded pill bar: [ |◀ ] [ ▶ / ❚❚ ] [ ▶| ]
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            // Previous frame segment
                            Surface(
                                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 6.dp, bottomEnd = 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                                    .clickable {
                                        HapticUtils.tick(context)
                                        isPlaying = false
                                        frameIndex = (frameIndex - 1 + frames.size) % frames.size
                                    }
                                    .testTag("radar_prev_frame_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.SkipPrevious,
                                        contentDescription = "前の時間のコマ",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            // Center Play/Pause segment
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        HapticUtils.tick(context)
                                        if (!isPlaying && frameIndex >= frames.lastIndex) {
                                            frameIndex = 0
                                        }
                                        isPlaying = !isPlaying
                                    }
                                    .testTag("radar_play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                        contentDescription = if (isPlaying) "レーダー一時停止" else "レーダー再生",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            // Next frame segment
                            Surface(
                                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 24.dp, bottomEnd = 24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 24.dp, bottomEnd = 24.dp))
                                    .clickable {
                                        HapticUtils.tick(context)
                                        isPlaying = false
                                        frameIndex = (frameIndex + 1) % frames.size
                                    }
                                    .testTag("radar_next_frame_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.SkipNext,
                                        contentDescription = "次の時間のコマ",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherSourceCredits() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_source_credits"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "情報ソース",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "気象実況: 気象庁 (JMA) アメダス実測",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "天気予報: 気象庁 (JMA) 府県・週間予報",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "雨雲レーダー: 気象庁 (JMA) 高解像度ナウキャスト",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "雨の降り始めなど: 気象庁 (JMA) & Open-Meteo",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun latLonToTileXY(latDeg: Double, lonDeg: Double, zoom: Int): Pair<Int, Int> {
    val n = 2.0.pow(zoom.toDouble())
    val x = floor((lonDeg + 180.0) / 360.0 * n).toInt()
    val latRad = latDeg * PI / 180.0
    val y = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt()
    return x to y
}

@Composable
private fun HourlyForecastCell(
    slot: HourlyWeatherSlot,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = slot.hourLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.height(if (compact) 6.dp else 2.dp))
        WeatherSmallCanvasIcon(
            condition = slot.condition,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(if (compact) 34.dp else 28.dp)
        )
        Spacer(modifier = Modifier.height(if (compact) 4.dp else 1.dp))
        Text(
            text = "${slot.temperatureC}℃",
            fontFamily = InterDisplayFamily,
            fontSize = if (compact) 12.sp else 10.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = if (slot.precipitationProbability > 0) "${slot.precipitationProbability}%" else " ",
            fontFamily = InterDisplayFamily,
            fontSize = if (compact) 10.sp else 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun WeatherMetricCell(
    label: String,
    value: String,
    unit: String,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.height(if (compact) 4.dp else 2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                fontFamily = InterDisplayFamily,
                fontWeight = FontWeight.Light,
                fontSize = 20.sp,
                maxLines = 1,
                softWrap = false,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = unit,
                fontFamily = InterDisplayFamily,
                fontSize = if (compact) 10.sp else 9.sp,
                maxLines = 1,
                softWrap = false,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp, start = 1.dp)
            )
        }
    }
}

