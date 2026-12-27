package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.HealthConnectRepository
import com.example.model.ActivityStats
import com.example.model.DailyStepPoint
import com.example.model.HealthConnectStatus
import com.example.model.SleepDetailSummary
import com.example.model.SleepStageSegment
import com.example.model.SleepStageType
import com.example.ui.theme.InterDisplayFamily
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ActivitySection(
    stats: ActivityStats,
    cardColor: Color,
    @Suppress("UNUSED_PARAMETER") onRequestPermission: () -> Unit = {},
    onConnectHealthConnect: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onRefreshHealthConnect: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onOpenHealthConnectSettings: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onInstallHealthConnect: () -> Unit = {},
    onUpdateGoals: (steps: Int, calories: Int, activeMinutes: Int, sleepMinutes: Int) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val numberFmt = NumberFormat.getNumberInstance(Locale.JAPAN)
    var showGoalDialog by remember { mutableStateOf(false) }

    val realPageCount = 3
    val virtualPageCount = 3000
    val initialVirtualPage = remember { (virtualPageCount / 2) - ((virtualPageCount / 2) % realPageCount) }
    val pagerState = rememberPagerState(initialPage = initialVirtualPage, pageCount = { virtualPageCount })
    val scope = rememberCoroutineScope()
    val pageLabels = listOf("今日", "週間歩数", "睡眠")
    val activePage = pagerState.currentPage % realPageCount
    val dragFraction = pagerState.currentPageOffsetFraction.coerceIn(-1f, 1f)
    val smoothSpring = spring<Float>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)

    var lastSettledPage by remember { mutableIntStateOf(initialVirtualPage % realPageCount) }
    LaunchedEffect(pagerState.settledPage) {
        val modPage = pagerState.settledPage % realPageCount
        if (modPage != lastSettledPage) {
            lastSettledPage = modPage
            HapticUtils.tick(context)
        }
    }

    val backCard1Rotation by animateFloatAsState(
        targetValue = when (activePage) {
            0 -> -2.0f
            1 -> 2.2f
            else -> -1.5f
        },
        animationSpec = smoothSpring,
        label = "activity_back_1_tilt"
    )
    val backCard1OffsetX by animateFloatAsState(
        targetValue = when (activePage) {
            0 -> -5f
            1 -> 6f
            else -> -3f
        },
        animationSpec = smoothSpring,
        label = "activity_back_1_x"
    )
    val backCard2Rotation by animateFloatAsState(
        targetValue = when (activePage) {
            0 -> 1.6f
            1 -> -1.9f
            else -> 2.4f
        },
        animationSpec = smoothSpring,
        label = "activity_back_2_tilt"
    )

    val sourceBadge = when {
        stats.healthConnectStatus == HealthConnectStatus.CONNECTED -> "ヘルスコネクト・${pageLabels[activePage]}"
        stats.isPermissionGranted && stats.isSensorAvailable -> "端末センサー・${pageLabels[activePage]}"
        else -> pageLabels[activePage]
    }

    Column(modifier = modifier.fillMaxWidth()) {
        PillSectionHeader(
            title = "アクティビティ",
            trailingBadge = sourceBadge
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Layered smooth card deck matching ScheduleStackSection (all buttons moved into double-tap dock)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
        ) {
            // Layer 3 (deepest backing card)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .graphicsLayer {
                        rotationZ = backCard2Rotation + (dragFraction * 2.0f)
                        translationX = -dragFraction * 10f
                        translationY = 6f
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardColor.copy(alpha = 0.28f))
            )

            // Layer 2 (mid backing card)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .graphicsLayer {
                        rotationZ = backCard1Rotation - (dragFraction * 2.4f)
                        translationX = backCard1OffsetX + (dragFraction * 12f)
                        translationY = 3f
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardColor.copy(alpha = 0.50f))
            )

            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val absDrag = abs(dragFraction)
                        val subtleScale = 1f - absDrag * 0.018f
                        scaleX = subtleScale
                        scaleY = subtleScale
                        cameraDistance = 16f * density
                    }
                    .testTag("activity_card"),
                shape = RoundedCornerShape(22.dp),
                color = cardColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("activity_horizontal_pager")
                    ) { virtualPage ->
                        val page = virtualPage % realPageCount
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val offset = (pagerState.currentPage - virtualPage) +
                                        pagerState.currentPageOffsetFraction
                                    val absOff = abs(offset).coerceIn(0f, 1f)
                                    alpha = 1f - absOff * 0.22f
                                    scaleX = 1f - absOff * 0.03f
                                    scaleY = 1f - absOff * 0.03f
                                    translationX = offset * 14f
                                }
                        ) {
                            when (page) {
                                0 -> TodayActivityRingsPage(
                                    stats = stats,
                                    numberFmt = numberFmt,
                                    onEditGoals = {
                                        HapticUtils.tick(context)
                                        showGoalDialog = true
                                    }
                                )

                                1 -> WeeklyStepsChartPage(
                                    weeklySteps = stats.weeklySteps,
                                    todaySteps = stats.steps,
                                    stepsGoal = stats.stepsGoal.coerceAtLeast(1),
                                    numberFmt = numberFmt
                                )

                                else -> SleepSummaryPage(
                                    lastNightSleepMinutes = stats.lastNightSleepMinutes,
                                    sleepDetail = stats.lastNightSleepDetail,
                                    sleepGoalMinutes = stats.sleepGoalMinutes.coerceAtLeast(60),
                                    hasSleepPermission = stats.hasSleepPermission,
                                    healthConnectStatus = stats.healthConnectStatus,
                                    onConnectHealthConnect = onConnectHealthConnect
                                )
                            }
                        }
                    }

                    // Interactive dot indicator for Today / Weekly / Sleep pages (loops cleanly)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(realPageCount) { idx ->
                            val isSelected = activePage == idx
                            val dotColor by animateColorAsState(
                                targetValue = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                },
                                label = "activity_dot_color"
                            )
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(width = if (isSelected) 16.dp else 6.dp, height = 5.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .clickable {
                                        if (!isSelected) {
                                            HapticUtils.tick(context)
                                            val diff = (idx - activePage + realPageCount) % realPageCount
                                            val step = if (diff <= realPageCount / 2) diff else diff - realPageCount
                                            scope.launch {
                                                pagerState.animateScrollToPage(pagerState.currentPage + step)
                                            }
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showGoalDialog) {
        ActivityGoalsDialog(
            initialSteps = stats.stepsGoal,
            initialCalories = stats.caloriesGoalKcal,
            initialActiveMinutes = stats.activeMinutesGoal,
            initialSleepMinutes = stats.sleepGoalMinutes,
            onDismiss = { showGoalDialog = false },
            onSave = { s, c, a, sl ->
                onUpdateGoals(s, c, a, sl)
                showGoalDialog = false
            }
        )
    }
}

@Composable
private fun TodayActivityRingsPage(
    stats: ActivityStats,
    numberFmt: NumberFormat,
    onEditGoals: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActivityGoalRingTile(
            icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
            label = "歩数",
            value = stats.steps,
            goal = stats.stepsGoal.coerceAtLeast(1),
            valueText = numberFmt.format(stats.steps),
            goalText = numberFmt.format(stats.stepsGoal),
            unit = "歩",
            ringColor = MaterialTheme.colorScheme.primary,
            testTag = "activity_steps_value",
            onClick = onEditGoals,
            modifier = Modifier.weight(1f)
        )
        ActivityGoalRingTile(
            icon = Icons.Outlined.LocalFireDepartment,
            label = "カロリー",
            value = stats.caloriesKcal,
            goal = stats.caloriesGoalKcal.coerceAtLeast(1),
            valueText = numberFmt.format(stats.caloriesKcal),
            goalText = numberFmt.format(stats.caloriesGoalKcal),
            unit = "kcal",
            ringColor = MaterialTheme.colorScheme.tertiary,
            testTag = "activity_calories_value",
            onClick = onEditGoals,
            modifier = Modifier.weight(1f)
        )
        ActivityGoalRingTile(
            icon = Icons.Outlined.Bolt,
            label = "アクティブ",
            value = stats.activeMinutes,
            goal = stats.activeMinutesGoal.coerceAtLeast(1),
            valueText = numberFmt.format(stats.activeMinutes),
            goalText = numberFmt.format(stats.activeMinutesGoal),
            unit = "分",
            ringColor = MaterialTheme.colorScheme.secondary,
            testTag = "activity_minutes_value",
            onClick = onEditGoals,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun WeeklyStepsChartPage(
    weeklySteps: List<DailyStepPoint>,
    todaySteps: Int,
    stepsGoal: Int,
    numberFmt: NumberFormat
) {
    val effectiveDays = remember(weeklySteps, todaySteps) {
        if (weeklySteps.isNotEmpty()) {
            weeklySteps.map { pt -> if (pt.isToday && pt.steps == 0 && todaySteps > 0) pt.copy(steps = todaySteps) else pt }
        } else {
            val labels = listOf("月", "火", "水", "木", "金", "土", "日")
            labels.mapIndexed { idx, lbl ->
                DailyStepPoint(isoDate = "", dayLabel = lbl, steps = if (idx == 6) todaySteps else 0, isToday = idx == 6)
            }
        }
    }
    val maxVal = maxOf(stepsGoal, effectiveDays.maxOfOrNull { it.steps } ?: 0, 1000)
    val totalWeekly = effectiveDays.sumOf { it.steps }

    val goalLineColor = MaterialTheme.colorScheme.outlineVariant
    val todayBarColor = MaterialTheme.colorScheme.primary
    val metBarColor = MaterialTheme.colorScheme.secondary
    val defaultBarColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("weekly_steps_chart_page"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "週間歩数",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "合計 ${numberFmt.format(totalWeekly)}歩 / 目標 ${numberFmt.format(stepsGoal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Bar chart with goal dashed reference line
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 8.dp)
        ) {
            val count = effectiveDays.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = slotW * 0.52f

            // Dashed goal line
            val goalRatio = (stepsGoal.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            val goalY = size.height * (1f - goalRatio)
            drawLine(
                color = goalLineColor,
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            effectiveDays.forEachIndexed { idx, pt ->
                val ratio = (pt.steps.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val barH = maxOf(size.height * ratio, if (pt.steps > 0) 6.dp.toPx() else 3.dp.toPx())
                val left = idx * slotW + (slotW - barW) / 2f
                val top = size.height - barH
                val barColor = when {
                    pt.isToday -> todayBarColor
                    pt.steps >= stepsGoal -> metBarColor
                    else -> defaultBarColor
                }
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            effectiveDays.forEach { pt ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = pt.dayLabel,
                        fontSize = 11.sp,
                        fontWeight = if (pt.isToday) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (pt.isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepSummaryPage(
    lastNightSleepMinutes: Int,
    sleepDetail: SleepDetailSummary,
    sleepGoalMinutes: Int,
    hasSleepPermission: Boolean,
    healthConnectStatus: HealthConnectStatus,
    onConnectHealthConnect: () -> Unit
) {
    val safeGoal = sleepGoalMinutes.coerceAtLeast(60)
    val progress = (lastNightSleepMinutes.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
    val pct = (progress * 100f).roundToInt()
    val hasRecord = lastNightSleepMinutes > 0
    val sleepHours = lastNightSleepMinutes / 60
    val sleepMins = lastNightSleepMinutes % 60
    val goalLabel = HealthConnectRepository.formatSleepDuration(safeGoal)
    val needsPermission = healthConnectStatus != HealthConnectStatus.CONNECTED || !hasSleepPermission
    val goalMet = hasRecord && lastNightSleepMinutes >= safeGoal
    val hasStages = !needsPermission && sleepDetail.segments.any { it.stage != SleepStageType.UNKNOWN }

    val sleepAccent = MaterialTheme.colorScheme.tertiary
    val achievedAccent = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.outlineVariant

    val statusText = when {
        needsPermission -> "未連携"
        goalMet -> "目標達成"
        hasRecord -> "あと${HealthConnectRepository.formatSleepDuration(safeGoal - lastNightSleepMinutes)}"
        else -> "記録待機中"
    }
    val statusBg = when {
        goalMet -> MaterialTheme.colorScheme.primaryContainer
        needsPermission -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val statusFg = when {
        goalMet -> MaterialTheme.colorScheme.onPrimaryContainer
        needsPermission -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    if (hasStages) {
        SleepHypnogramContent(
            lastNightSleepMinutes = lastNightSleepMinutes,
            sleepDetail = sleepDetail,
            goalLabel = goalLabel,
            statusText = statusText,
            statusBg = statusBg,
            statusFg = statusFg
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("sleep_summary_card_page"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Circular sleep progress ring
        Box(
            modifier = Modifier.size(94.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 8.5.dp.toPx()
                val inset = strokeW / 2f
                val arcSize = Size(size.width - strokeW, size.height - strokeW)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                if (progress > 0f) {
                    val sweep = 360f * progress
                    drawArc(
                        color = if (goalMet) achievedAccent else sleepAccent,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.Bedtime,
                    contentDescription = "睡眠",
                    tint = if (goalMet) achievedAccent else sleepAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = if (hasRecord) "$pct%" else "--",
                    fontFamily = InterDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Right details column
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "昨夜の睡眠",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusBg
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            // Hero duration typography
            if (hasRecord) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.testTag("sleep_duration_text")
                ) {
                    if (sleepHours > 0) {
                        Text(
                            text = "$sleepHours",
                            fontFamily = InterDisplayFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 26.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 28.sp
                        )
                        Text(
                            text = "時間",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp, start = 2.dp, end = 4.dp)
                        )
                    }
                    Text(
                        text = String.format("%02d", sleepMins),
                        fontFamily = InterDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 26.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 28.sp
                    )
                    Text(
                        text = "分",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp, start = 2.dp)
                    )
                }
            } else {
                Text(
                    text = "記録なし",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("sleep_duration_text")
                )
            }

            // Linear goal progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(trackColor)
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .clip(RoundedCornerShape(50))
                            .background(if (goalMet) achievedAccent else sleepAccent)
                    )
                }
            }

            if (needsPermission) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onConnectHealthConnect)
                ) {
                    Text(
                        text = "睡眠の読み取りを許可",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            } else {
                Text(
                    text = "目標 $goalLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SleepHypnogramContent(
    lastNightSleepMinutes: Int,
    sleepDetail: SleepDetailSummary,
    goalLabel: String,
    statusText: String,
    statusBg: Color,
    statusFg: Color
) {
    val context = LocalContext.current
    val tokyoZone = remember { ZoneId.of("Asia/Tokyo") }
    val validSegments = remember(sleepDetail.segments) {
        sleepDetail.segments.filter { it.stage != SleepStageType.UNKNOWN && it.endEpochSec > it.startEpochSec }
    }
    val minEpoch = validSegments.minOfOrNull { it.startEpochSec } ?: 0L
    val maxEpoch = validSegments.maxOfOrNull { it.endEpochSec } ?: (minEpoch + 1L)
    val totalSpan = (maxEpoch - minEpoch).coerceAtLeast(60L).toFloat()

    var selectedSegment by remember(validSegments) { mutableStateOf<SleepStageSegment?>(null) }

    val sleepHours = lastNightSleepMinutes / 60
    val sleepMins = lastNightSleepMinutes % 60

    val colorAwake = MaterialTheme.colorScheme.error
    val colorRem = MaterialTheme.colorScheme.secondary
    val colorLight = MaterialTheme.colorScheme.tertiary
    val colorDeep = MaterialTheme.colorScheme.primary
    val colorUnknown = MaterialTheme.colorScheme.outlineVariant
    val guideLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    fun stageColor(stage: SleepStageType): Color = when (stage) {
        SleepStageType.AWAKE -> colorAwake
        SleepStageType.REM -> colorRem
        SleepStageType.LIGHT -> colorLight
        SleepStageType.DEEP -> colorDeep
        SleepStageType.UNKNOWN -> colorUnknown
    }

    fun stageName(stage: SleepStageType): String = when (stage) {
        SleepStageType.AWAKE -> "覚醒"
        SleepStageType.REM -> "レム睡眠"
        SleepStageType.LIGHT -> "浅い睡眠"
        SleepStageType.DEEP -> "深い睡眠"
        SleepStageType.UNKNOWN -> "不明"
    }

    fun formatHm(epochSec: Long): String {
        val zdt = Instant.ofEpochSecond(epochSec).atZone(tokyoZone)
        return String.format("%02d:%02d", zdt.hour, zdt.minute)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("sleep_summary_card_page"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header: duration on left + status pill or inspected stage tooltip on right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.testTag("sleep_duration_text")
            ) {
                if (sleepHours > 0) {
                    Text(
                        text = "$sleepHours",
                        fontFamily = InterDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 22.sp
                    )
                    Text(
                        text = "時間",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp, start = 1.dp, end = 3.dp)
                    )
                }
                Text(
                    text = String.format("%02d", sleepMins),
                    fontFamily = InterDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 22.sp
                )
                Text(
                    text = "分",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp, start = 1.dp)
                )
                Text(
                    text = "・目標$goalLabel",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp, start = 6.dp)
                )
            }
            val inspected = selectedSegment
            Surface(
                shape = RoundedCornerShape(50),
                color = if (inspected != null) stageColor(inspected.stage).copy(alpha = 0.28f) else statusBg
            ) {
                Text(
                    text = if (inspected != null) {
                        val mins = ((inspected.endEpochSec - inspected.startEpochSec) / 60L).coerceAtLeast(1L)
                        "${formatHm(inspected.startEpochSec)}–${formatHm(inspected.endEpochSec)} ${stageName(inspected.stage)}(${mins}分)"
                    } else {
                        statusText
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (inspected != null) MaterialTheme.colorScheme.onSurface else statusFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        // Interactive Hypnogram Canvas (Awake top -> REM -> Light -> Deep bottom)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("覚醒", fontSize = 8.sp, color = colorAwake.copy(alpha = 0.9f))
                Text("レム", fontSize = 8.sp, color = colorRem.copy(alpha = 0.95f))
                Text("浅い", fontSize = 8.sp, color = colorLight.copy(alpha = 0.9f))
                Text("深い", fontSize = 8.sp, color = colorDeep.copy(alpha = 1f))
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("sleep_hypnogram_chart")
                    .pointerInput(validSegments, minEpoch, totalSpan) {
                        fun pickAt(x: Float) {
                            if (size.width <= 0) return
                            val frac = (x / size.width.toFloat()).coerceIn(0f, 1f)
                            val targetEpoch = minEpoch + (frac * totalSpan).toLong()
                            val hit = validSegments.firstOrNull {
                                targetEpoch in it.startEpochSec..it.endEpochSec
                            } ?: validSegments.minByOrNull { seg ->
                                val mid = (seg.startEpochSec + seg.endEpochSec) / 2L
                                abs(mid - targetEpoch)
                            }
                            if (hit != selectedSegment) {
                                selectedSegment = hit
                                HapticUtils.tick(context)
                            }
                        }
                        detectTapGestures { offset -> pickAt(offset.x) }
                    }
                    .pointerInput(validSegments, minEpoch, totalSpan) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (size.width <= 0) return@detectHorizontalDragGestures
                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val targetEpoch = minEpoch + (frac * totalSpan).toLong()
                            val hit = validSegments.firstOrNull {
                                targetEpoch in it.startEpochSec..it.endEpochSec
                            } ?: validSegments.minByOrNull { seg ->
                                val mid = (seg.startEpochSec + seg.endEpochSec) / 2L
                                abs(mid - targetEpoch)
                            }
                            if (hit != selectedSegment) {
                                selectedSegment = hit
                                HapticUtils.tick(context)
                            }
                        }
                    }
            ) {
                val laneCount = 4
                val laneH = size.height / laneCount

                // Subtle horizontal guide lines
                for (i in 0 until laneCount) {
                    val y = i * laneH + laneH / 2f
                    drawLine(
                        color = guideLineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Draw stage step segments
                validSegments.forEach { seg ->
                    val laneIdx = when (seg.stage) {
                        SleepStageType.AWAKE -> 0
                        SleepStageType.REM -> 1
                        SleepStageType.LIGHT -> 2
                        SleepStageType.DEEP -> 3
                        SleepStageType.UNKNOWN -> 2
                    }
                    val left = ((seg.startEpochSec - minEpoch).toFloat() / totalSpan) * size.width
                    val right = ((seg.endEpochSec - minEpoch).toFloat() / totalSpan) * size.width
                    val width = maxOf(right - left, 2.dp.toPx())
                    val isSelected = selectedSegment == seg
                    val top = laneIdx * laneH + (if (isSelected) 0.5.dp.toPx() else 2.dp.toPx())
                    val barH = maxOf(laneH - (if (isSelected) 1.dp.toPx() else 4.dp.toPx()), 4.dp.toPx())
                    drawRoundRect(
                        color = stageColor(seg.stage).copy(alpha = if (isSelected) 1f else 0.9f),
                        topLeft = Offset(left, top),
                        size = Size(width, barH),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }
        }

        // Bottom row: bedtime -> waketime + stage summary minutes
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (sleepDetail.bedTimeLabel.isNotBlank() && sleepDetail.wakeTimeLabel.isNotBlank()) {
                    "${sleepDetail.bedTimeLabel} – ${sleepDetail.wakeTimeLabel}"
                } else {
                    ""
                },
                fontFamily = InterDisplayFamily,
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SleepLegendDot("レム", sleepDetail.remMinutes, colorRem)
                SleepLegendDot("浅", sleepDetail.lightMinutes, colorLight)
                SleepLegendDot("深", sleepDetail.deepMinutes, colorDeep)
            }
        }
    }
}

@Composable
private fun SleepLegendDot(label: String, minutes: Int, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$label${minutes}分",
            fontSize = 9.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ActivityGoalRingTile(
    icon: ImageVector,
    label: String,
    value: Int,
    goal: Int,
    valueText: String,
    goalText: String,
    unit: String,
    ringColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = (value.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    val pct = ((value.toFloat() / goal.toFloat()) * 100f).roundToInt().coerceAtLeast(0)

    val trackColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(62.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 5.5.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                if (progress > 0f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = ringColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$pct%",
                    fontFamily = InterDisplayFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = valueText,
                fontFamily = InterDisplayFamily,
                fontWeight = FontWeight.Light,
                fontSize = 19.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag(testTag)
            )
            Text(
                text = unit,
                fontFamily = InterDisplayFamily,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(bottom = 2.dp, start = 1.dp)
            )
        }

        Text(
            text = "$label / $goalText",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Tactile goal picker dialog using smooth snap-scroll wheels with real vibration tick feedback
 * on every step change instead of awkward keyboard text input.
 */
@Composable
internal fun ActivityGoalsDialog(
    initialSteps: Int,
    initialCalories: Int,
    initialActiveMinutes: Int,
    initialSleepMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (steps: Int, calories: Int, activeMinutes: Int, sleepMinutes: Int) -> Unit
) {
    val stepsOptions = remember { (1000..30000 step 500).toList() }
    val caloriesOptions = remember { (100..2000 step 50).toList() }
    val activeOptions = remember { (10..180 step 5).toList() }
    val sleepOptions = remember { (240..660 step 30).toList() }

    var stepsValue by remember {
        mutableIntStateOf(stepsOptions.minByOrNull { abs(it - initialSteps) } ?: 8000)
    }
    var caloriesValue by remember {
        mutableIntStateOf(caloriesOptions.minByOrNull { abs(it - initialCalories) } ?: 400)
    }
    var activeValue by remember {
        mutableIntStateOf(activeOptions.minByOrNull { abs(it - initialActiveMinutes) } ?: 30)
    }
    var sleepValue by remember {
        mutableIntStateOf(sleepOptions.minByOrNull { abs(it - initialSleepMinutes) } ?: 420)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Column {
                Text("1日の目標を設定", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "上下に回して調整できます",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    GoalHapticWheel(
                        label = "歩数",
                        options = stepsOptions,
                        selectedValue = stepsValue,
                        formatValue = { "${it / 1000}.${(it % 1000) / 100}k" },
                        testTag = "goal_wheel_steps",
                        onValueSelected = { stepsValue = it }
                    )
                    GoalHapticWheel(
                        label = "kcal",
                        options = caloriesOptions,
                        selectedValue = caloriesValue,
                        formatValue = { "$it" },
                        testTag = "goal_wheel_calories",
                        onValueSelected = { caloriesValue = it }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    GoalHapticWheel(
                        label = "アクティブ",
                        options = activeOptions,
                        selectedValue = activeValue,
                        formatValue = { "${it}分" },
                        testTag = "goal_wheel_active",
                        onValueSelected = { activeValue = it }
                    )
                    GoalHapticWheel(
                        label = "睡眠",
                        options = sleepOptions,
                        selectedValue = sleepValue,
                        formatValue = { HealthConnectRepository.formatSleepDuration(it) },
                        testTag = "goal_wheel_sleep",
                        onValueSelected = { sleepValue = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(stepsValue, caloriesValue, activeValue, sleepValue) },
                modifier = Modifier.testTag("save_activity_goals_button")
            ) {
                Text("保存", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("キャンセル", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun GoalHapticWheel(
    label: String,
    options: List<Int>,
    selectedValue: Int,
    formatValue: (Int) -> String,
    testTag: String,
    onValueSelected: (Int) -> Unit
) {
    val itemHeight = 34.dp
    val initialIndex = options.indexOf(selectedValue).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    var lastHapticIndex by remember { mutableIntStateOf(initialIndex) }

    val centerIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            if (info.visibleItemsInfo.isEmpty()) {
                initialIndex
            } else {
                val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
                info.visibleItemsInfo.minByOrNull { item ->
                    abs((item.offset + item.size / 2) - center)
                }?.index?.coerceIn(0, options.lastIndex) ?: initialIndex
            }
        }
    }

    LaunchedEffect(centerIndex) {
        if (centerIndex != lastHapticIndex) {
            lastHapticIndex = centerIndex
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            HapticUtils.tick(context)
        }
        val mapped = options[centerIndex]
        if (mapped != selectedValue) {
            onValueSelected(mapped)
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .width(106.dp)
                .height(itemHeight * 3)
                .testTag(testTag)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    flingBehavior = snapBehavior,
                    contentPadding = PaddingValues(vertical = itemHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(options.size) { index ->
                        val isCenter = index == centerIndex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight)
                                .clickable {
                                    scope.launch { listState.animateScrollToItem(index) }
                                }
                        ) {
                            Text(
                                text = formatValue(options[index]),
                                fontFamily = InterDisplayFamily,
                                fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Light,
                                fontSize = if (isCenter) 15.sp else 12.sp,
                                color = if (isCenter) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                HorizontalDivider(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = itemHeight, start = 10.dp, end = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                    thickness = 1.dp
                )
                HorizontalDivider(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = itemHeight, start = 10.dp, end = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                    thickness = 1.dp
                )
            }
        }
    }
}
