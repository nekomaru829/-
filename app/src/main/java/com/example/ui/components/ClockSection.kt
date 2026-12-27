package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.WeatherCondition
import com.example.ui.theme.InterDisplayFamily

fun resolveTimeGreeting(hourOfDay: Int): String = when (hourOfDay.coerceIn(0, 23)) {
    in 5..10 -> "おはようございます！"
    in 11..16 -> "こんにちは！"
    in 17..21 -> "こんばんは！"
    else -> ""
}

fun WeatherCondition.toRoughJapaneseLabel(): String = when (this) {
    WeatherCondition.CLEAR -> "晴れ"
    WeatherCondition.PARTLY_CLOUDY -> "晴れ・曇り"
    WeatherCondition.CLOUDY -> "曇り"
    WeatherCondition.RAIN -> "雨"
    WeatherCondition.SNOW -> "雪"
    WeatherCondition.STORM -> "雷雨"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClockHeaderSection(
    dateText: String,
    weekdayText: String,
    hourText: String,
    minuteText: String,
    amPmLabel: String,
    isColonVisible: Boolean,
    cardColor: Color,
    isCompact: Boolean,
    greetingText: String = "",
    weatherCondition: WeatherCondition? = null,
    modifier: Modifier = Modifier
) {
    val colonAlpha by animateFloatAsState(
        targetValue = if (isColonVisible) 1f else 0.25f,
        animationSpec = tween(durationMillis = 220),
        label = "colon_alpha"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Date, Weekday pill, Time-based Greeting & Rough Weather ("12/23 (水) おはようございます！ 晴れ")
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("date_header_row"),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = dateText,
                    fontFamily = InterDisplayFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = if (isCompact) 22.sp else 26.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 32.dp else 36.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = weekdayText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = if (isCompact) 15.sp else 17.sp
                    )
                }
            }

            if (greetingText.isNotBlank()) {
                Text(
                    text = greetingText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = if (isCompact) 14.5.sp else 16.sp,
                    modifier = Modifier.testTag("header_greeting_text")
                )
            }

            if (weatherCondition != null) {
                val weatherDesc = weatherCondition.toRoughJapaneseLabel()
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .size(if (isCompact) 36.dp else 40.dp)
                        .semantics { contentDescription = weatherDesc }
                        .testTag("header_weather_badge")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        HeaderWeatherIllustration(
                            condition = weatherCondition,
                            primaryTint = when (weatherCondition) {
                                WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY -> MaterialTheme.colorScheme.tertiary
                                WeatherCondition.RAIN, WeatherCondition.STORM -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            secondaryTint = MaterialTheme.colorScheme.onSecondaryContainer,
                            accentTint = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.size(if (isCompact) 24.dp else 28.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 12.dp else 16.dp))

        // Flip-Clock style Hour : Minute tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            FlipDigitTile(
                value = hourText,
                badge = amPmLabel,
                cardColor = cardColor,
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1.06f)
                    .testTag("clock_hour_tile")
            )

            // Twin square colon dots matching screenshot
            Column(
                modifier = Modifier.padding(horizontal = if (isCompact) 10.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCompact) 18.dp else 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 9.dp else 11.dp)
                        .alpha(colonAlpha)
                        .background(MaterialTheme.colorScheme.onBackground, RoundedCornerShape(2.dp))
                )
                Box(
                    modifier = Modifier
                        .size(if (isCompact) 9.dp else 11.dp)
                        .alpha(colonAlpha)
                        .background(MaterialTheme.colorScheme.onBackground, RoundedCornerShape(2.dp))
                )
            }

            FlipDigitTile(
                value = minuteText,
                badge = "",
                cardColor = cardColor,
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1.06f)
                    .testTag("clock_minute_tile")
            )
        }
    }
}

@Composable
private fun FlipDigitTile(
    value: String,
    badge: String,
    cardColor: Color,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = cardColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { height -> -height / 2 } + fadeIn(tween(220))) togetherWith
                        (slideOutVertically(tween(180)) { height -> height / 2 } + fadeOut(tween(160)))
                },
                label = "flip_clock_digits"
            ) { targetDigits ->
                Text(
                    text = targetDigits,
                    fontFamily = InterDisplayFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = if (isCompact) 66.sp else 84.sp,
                    letterSpacing = (-2).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.graphicsLayer {
                        cameraDistance = 12f * density
                    }
                )
            }

            if (badge.isNotEmpty()) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 14.dp, top = 12.dp)
                )
            }
        }
    }
}
