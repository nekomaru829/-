package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DashboardNetworkRepository
import com.example.model.LeftBottomMode
import com.example.model.ScheduleEvent
import com.example.model.TimetablePeriod
import com.example.model.TodoTask
import com.example.ui.theme.InterDisplayFamily
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * Consumes leftover vertical scroll delta so scrolling past the top/bottom of an
 * inner card list (Tasks, Timetable, Full Timeline) never drags the outer dashboard.
 */
@Composable
internal fun rememberVerticalOverscrollLock(): NestedScrollConnection = remember {
    object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset = Offset(x = 0f, y = available.y)
    }
}

@Composable
fun PillSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp),
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (!trailingBadge.isNullOrBlank()) {
                    Modifier.weight(1f, fill = false)
                } else {
                    Modifier.fillMaxWidth()
                },
                textAlign = if (trailingBadge.isNullOrBlank()) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start
            )
            if (!trailingBadge.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                AnimatedContent(
                    targetState = trailingBadge,
                    transitionSpec = {
                        (slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(200))) togetherWith
                            (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(150)))
                    },
                    label = "pill_header_badge"
                ) { badge ->
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun ScheduleStackSection(
    mode: LeftBottomMode,
    scheduleEvents: List<ScheduleEvent>,
    timetablePeriods: List<TimetablePeriod>,
    timetableDayEvents: Map<Int, List<String>> = emptyMap(),
    tasks: List<TodoTask>,
    currentMinutesOfDay: Int,
    isGoogleSignedIn: Boolean,
    hasAccessToken: Boolean = true,
    tasksStatusMessage: String? = null,
    cardColor: Color,
    onCycleMode: () -> Unit,
    onSelectMode: (LeftBottomMode) -> Unit = {},
    onToggleTask: (String) -> Unit,
    onAddTask: (title: String, taskListId: String, listName: String, dueIsoDate: String, dueTimeLabel: String) -> Unit,
    onEditEvent: (eventId: String, title: String, location: String, description: String, startTime: String, endTime: String) -> Unit = { _, _, _, _, _, _ -> },
    onOpenCalendarSettings: () -> Unit,
    onSyncCalendar: () -> Unit = onOpenCalendarSettings,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val modes = remember(timetablePeriods) {
        if (timetablePeriods.isEmpty()) {
            listOf(LeftBottomMode.TIMELINE, LeftBottomMode.TASKS)
        } else {
            LeftBottomMode.entries
        }
    }
    val effectiveMode = if (mode in modes) mode else LeftBottomMode.TIMELINE
    val effectiveModeIndex = modes.indexOf(effectiveMode).coerceAtLeast(0)
    val virtualCount = modes.size * 400
    val centerBase = (virtualCount / 2) - ((virtualCount / 2) % modes.size)
    val pagerState = rememberPagerState(
        initialPage = centerBase + effectiveModeIndex,
        pageCount = { virtualCount }
    )
    val activeMode = modes[pagerState.currentPage % modes.size]

    // Keep pager synchronized when ViewModel mode or available modes change
    LaunchedEffect(effectiveMode, modes) {
        val currentIdx = pagerState.currentPage % modes.size
        val targetIdx = modes.indexOf(effectiveMode).coerceAtLeast(0)
        if (currentIdx != targetIdx) {
            val forward = (targetIdx - currentIdx + modes.size) % modes.size
            val backward = forward - modes.size
            val delta = if (abs(backward) < abs(forward)) backward else forward
            pagerState.animateScrollToPage(
                page = (pagerState.currentPage + delta).coerceIn(0, virtualCount - 1),
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    // Report horizontal swipe changes back to ViewModel with tactile feedback
    LaunchedEffect(pagerState.settledPage, modes) {
        val settledMode = modes[pagerState.settledPage % modes.size]
        if (settledMode != mode) {
            HapticUtils.tick(context)
            onSelectMode(settledMode)
        }
    }

    val modeLabel = when (activeMode) {
        LeftBottomMode.TIMELINE -> "タイムライン"
        LeftBottomMode.TIMETABLE -> "時間割"
        LeftBottomMode.TASKS -> "タスク"
    }

    // Smooth continuous deck tilt & parallax driven by pager drag offset (no jarring snap kick!)
    val dragFraction = pagerState.currentPageOffsetFraction.coerceIn(-1f, 1f)
    val smoothSpring = spring<Float>(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
    val backCard1Rotation by animateFloatAsState(
        targetValue = when (activeMode) {
            LeftBottomMode.TIMELINE -> -2.2f
            LeftBottomMode.TIMETABLE -> 2.4f
            LeftBottomMode.TASKS -> -1.6f
        },
        animationSpec = smoothSpring,
        label = "back_card_1_tilt"
    )
    val backCard1OffsetX by animateFloatAsState(
        targetValue = when (activeMode) {
            LeftBottomMode.TIMELINE -> -5f
            LeftBottomMode.TIMETABLE -> 6f
            LeftBottomMode.TASKS -> -3f
        },
        animationSpec = smoothSpring,
        label = "back_card_1_x"
    )
    val backCard2Rotation by animateFloatAsState(
        targetValue = when (activeMode) {
            LeftBottomMode.TIMELINE -> 1.8f
            LeftBottomMode.TIMETABLE -> -2.0f
            LeftBottomMode.TASKS -> 2.6f
        },
        animationSpec = smoothSpring,
        label = "back_card_2_tilt"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        PillSectionHeader(
            title = "予定",
            trailingBadge = modeLabel,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable {
                    HapticUtils.tick(context)
                    onCycleMode()
                }
        )

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(312.dp)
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
                    .clip(RoundedCornerShape(24.dp))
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
                    .clip(RoundedCornerShape(24.dp))
                    .background(cardColor.copy(alpha = 0.50f))
            )

            // Foreground interactive deck card with HorizontalPager swipe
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
                    .testTag("schedule_stack_card"),
                shape = RoundedCornerShape(24.dp),
                color = cardColor
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("schedule_horizontal_pager")
                    ) { virtualPage ->
                        val pageMode = modes[virtualPage % modes.size]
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
                            when (pageMode) {
                                LeftBottomMode.TIMELINE -> TimelineCardBody(
                                    events = scheduleEvents,
                                    currentMinutes = currentMinutesOfDay,
                                    isGoogleSignedIn = isGoogleSignedIn,
                                    hasAccessToken = hasAccessToken,
                                    onEditEvent = onEditEvent,
                                    onOpenCalendarSettings = onOpenCalendarSettings,
                                    onSyncCalendar = onSyncCalendar
                                )

                                LeftBottomMode.TIMETABLE -> TimetableCardBody(
                                    periods = timetablePeriods,
                                    dayEvents = timetableDayEvents,
                                    isGoogleSignedIn = isGoogleSignedIn,
                                    hasAccessToken = hasAccessToken,
                                    onOpenCalendarSettings = onOpenCalendarSettings,
                                    onSyncCalendar = onSyncCalendar
                                )

                                LeftBottomMode.TASKS -> TasksCardBody(
                                    tasks = tasks,
                                    isGoogleSignedIn = isGoogleSignedIn,
                                    hasAccessToken = hasAccessToken,
                                    statusMessage = tasksStatusMessage,
                                    onToggleTask = onToggleTask,
                                    onAddTask = onAddTask,
                                    onOpenCalendarSettings = onOpenCalendarSettings,
                                    onSyncCalendar = onSyncCalendar
                                )
                            }
                        }
                    }

                    // Minimal passive indicator dots (no buttons — swipe directly between 予定 / 時間割 / タスク)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp, top = 2.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        modes.forEachIndexed { idx, _ ->
                            val isSelected = (pagerState.currentPage % modes.size) == idx
                            val dotColor by animateColorAsState(
                                targetValue = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                label = "mode_dot_bg"
                            )
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(width = if (isSelected) 16.dp else 5.dp, height = 4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(dotColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineCardBody(
    events: List<ScheduleEvent>,
    currentMinutes: Int,
    isGoogleSignedIn: Boolean,
    hasAccessToken: Boolean,
    onEditEvent: (eventId: String, title: String, location: String, description: String, startTime: String, endTime: String) -> Unit,
    onOpenCalendarSettings: () -> Unit,
    onSyncCalendar: () -> Unit
) {
    // Strictly center a 4-hour rolling window on the current time bar (exact 50% vertical position!)
    val halfWindowMins = 120
    val totalWindowMins = (halfWindowMins * 2).toFloat()
    val windowStartMins = currentMinutes - halfWindowMins
    val windowEndMins = currentMinutes + halfWindowMins

    val firstWholeHour = kotlin.math.ceil(windowStartMins / 60.0).toInt()
    val lastWholeHour = kotlin.math.floor(windowEndMins / 60.0).toInt()
    val hourTicks = (firstWholeHour..lastWholeHour).toList()

    val nowLabel = String.format("%02d:%02d", (currentMinutes / 60) % 24, currentMinutes % 60)
    var showAllEventsList by remember { mutableStateOf(false) }
    var selectedEventId by remember { mutableStateOf<String?>(null) }
    val selectedEvent = selectedEventId?.let { id -> events.firstOrNull { it.id == id } }

    val context = LocalContext.current
    val overscrollLock = rememberVerticalOverscrollLock()
    val sortedEvents = remember(events) {
        events.sortedBy { it.startMinutes }
    }
    val needsResync = isGoogleSignedIn && !hasAccessToken && events.isEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 4.dp)
            .testTag("timeline_card_body")
    ) {
        // Optional compact header toggle when events exist so ALL today's events are reachable
        if (events.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showAllEventsList) "本日の全予定 (${sortedEvents.size}件)" else "現在時刻の前後2時間",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            HapticUtils.tick(context)
                            showAllEventsList = !showAllEventsList
                        }
                        .testTag("timeline_toggle_all_events_button")
                ) {
                    Text(
                        text = if (showAllEventsList) "タイムライン表示" else "全${sortedEvents.size}件を見る",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        if (showAllEventsList && events.isNotEmpty()) {
            // Scrollable full-day event list (includes all-day and outside ±2h events)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(overscrollLock)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sortedEvents, key = { it.id }) { ev ->
                        val isAllDay = ev.startTime == "00:00" && ev.endTime == "00:00"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    HapticUtils.tick(context)
                                    selectedEventId = ev.id
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ev.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val endDisplay = if (ev.endMinutes > 1440 && ev.endTime != "00:00") {
                                        "翌${ev.endTime}"
                                    } else {
                                        ev.endTime
                                    }
                                    Text(
                                        text = if (isAllDay) "終日" else "${ev.startTime}–$endDisplay",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (ev.hasNotes) {
                                        Icon(
                                            imageVector = Icons.Outlined.Folder,
                                            contentDescription = "メモあり",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    if (ev.hasLocation) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = "場所あり",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Left hour ruler synchronized dynamically to the centered current-time line
                BoxWithConstraints(
                    modifier = Modifier
                        .width(50.dp)
                        .fillMaxHeight()
                        .padding(vertical = 10.dp)
                ) {
                    val rulerHeight = maxHeight

                    hourTicks.forEach { absHour ->
                        val frac = ((absHour * 60) - windowStartMins) / totalWindowMins
                        val wrappedHour = ((absHour % 24) + 24) % 24
                        val minsFromNow = kotlin.math.abs(absHour * 60 - currentMinutes)
                        if (minsFromNow > 18 && frac in 0.01f..0.99f) {
                            Text(
                                text = String.format("%02d:00", wrappedHour),
                                fontFamily = InterDisplayFamily,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(end = 6.dp)
                                    .offset(y = (rulerHeight * frac) - 7.dp)
                            )
                        }
                    }

                    // Plain unboxed current-time text aligned strictly at 50% (center)
                    Text(
                        text = nowLabel,
                        fontFamily = InterDisplayFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 6.dp)
                            .offset(y = (rulerHeight * 0.5f) - 7.dp)
                            .testTag("timeline_current_time_label")
                    )
                }

                // Inner timeline canvas
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp)
                    ) {
                        val containerH = maxHeight
                        val innerPadV = 10.dp
                        val usableH = (containerH - innerPadV * 2).coerceAtLeast(1.dp)

                        hourTicks.forEach { absHour ->
                            val frac = ((absHour * 60) - windowStartMins) / totalWindowMins
                            if (frac in 0.01f..0.99f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset(y = innerPadV + usableH * frac)
                                        .height(0.7.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )
                            }
                        }

                        val visibleEvents = sortedEvents.filter { ev ->
                            val adjStart = ev.startMinutes
                            val adjEnd = maxOf(ev.endMinutes, ev.startMinutes + 20)
                            adjEnd > windowStartMins && adjStart < windowEndMins
                        }

                        if (sortedEvents.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = when {
                                            needsResync -> "再同期して予定を表示"
                                            isGoogleSignedIn -> "本日の予定はありません"
                                            else -> "Googleカレンダー未連携"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    if (needsResync) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .testTag("timeline_resync_calendar_button")
                                                .clickable(onClick = onSyncCalendar)
                                        ) {
                                            Text(
                                                text = "タップして再同期",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                            )
                                        }
                                    } else if (!isGoogleSignedIn) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .testTag("timeline_connect_calendar_button")
                                                .clickable(onClick = onOpenCalendarSettings)
                                        ) {
                                            Text(
                                                text = "連携設定を開く",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            val layoutEvents = remember(visibleEvents, containerH, usableH, windowStartMins, windowEndMins) {
                                data class PlacedEvent(
                                    val event: ScheduleEvent,
                                    val topDp: androidx.compose.ui.unit.Dp,
                                    val heightDp: androidx.compose.ui.unit.Dp,
                                    val lane: Int,
                                    val laneCount: Int,
                                    val startedBeforeWindow: Boolean,
                                    val continuesPastWindow: Boolean
                                )
                                val minCardH = 26.dp
                                val visualGapDp = 2.dp
                                data class RawPlacement(
                                    val event: ScheduleEvent,
                                    val topDp: androidx.compose.ui.unit.Dp,
                                    val heightDp: androidx.compose.ui.unit.Dp,
                                    val startedBeforeWindow: Boolean,
                                    val continuesPastWindow: Boolean
                                )
                                val rawList = visibleEvents.map { ev ->
                                    val effectiveEnd = maxOf(ev.endMinutes, ev.startMinutes + 10)
                                    val startedBefore = ev.startMinutes < windowStartMins
                                    val continuesPast = effectiveEnd > windowEndMins
                                    val clampedStart = ev.startMinutes.coerceIn(windowStartMins, windowEndMins)
                                    val clampedEnd = effectiveEnd.coerceIn(windowStartMins, windowEndMins)
                                    val relStart = (clampedStart - windowStartMins) / totalWindowMins
                                    val relEnd = (clampedEnd - windowStartMins) / totalWindowMins

                                    val mappedTop = if (startedBefore) {
                                        0.dp
                                    } else {
                                        (innerPadV + usableH * relStart).coerceIn(0.dp, (containerH - minCardH).coerceAtLeast(0.dp))
                                    }
                                    val mappedBottom = if (continuesPast) {
                                        containerH
                                    } else {
                                        (innerPadV + usableH * relEnd).coerceIn(mappedTop + minCardH, containerH)
                                    }
                                    val finalH = (mappedBottom - mappedTop).coerceAtLeast(minCardH)
                                    RawPlacement(
                                        event = ev,
                                        topDp = mappedTop,
                                        heightDp = finalH,
                                        startedBeforeWindow = startedBefore,
                                        continuesPastWindow = continuesPast
                                    )
                                }.sortedWith(compareBy<RawPlacement> { it.topDp.value }.thenByDescending { it.heightDp.value })

                                // Group overlapping events (visual intervals with small gap) into clusters
                                val clusters = mutableListOf<MutableList<RawPlacement>>()
                                var currentCluster = mutableListOf<RawPlacement>()
                                var clusterBottom = 0f
                                for (item in rawList) {
                                    val itemTop = item.topDp.value
                                    val itemBottom = itemTop + item.heightDp.value
                                    if (currentCluster.isEmpty()) {
                                        currentCluster.add(item)
                                        clusterBottom = itemBottom
                                    } else if (itemTop < clusterBottom + visualGapDp.value) {
                                        currentCluster.add(item)
                                        clusterBottom = maxOf(clusterBottom, itemBottom)
                                    } else {
                                        clusters.add(currentCluster)
                                        currentCluster = mutableListOf(item)
                                        clusterBottom = itemBottom
                                    }
                                }
                                if (currentCluster.isNotEmpty()) clusters.add(currentCluster)

                                val placed = mutableListOf<PlacedEvent>()
                                for (cluster in clusters) {
                                    val laneBottoms = mutableListOf<Float>()
                                    val assigned = mutableListOf<Pair<RawPlacement, Int>>()
                                    for (item in cluster) {
                                        val itemTop = item.topDp.value
                                        val itemBottom = itemTop + item.heightDp.value
                                        val freeLane = laneBottoms.indexOfFirst { it + visualGapDp.value <= itemTop }
                                        val lane = if (freeLane >= 0) {
                                            laneBottoms[freeLane] = itemBottom
                                            freeLane
                                        } else {
                                            laneBottoms.add(itemBottom)
                                            laneBottoms.lastIndex
                                        }
                                        assigned.add(item to lane)
                                    }
                                    val totalLanes = laneBottoms.size.coerceAtLeast(1)
                                    for ((item, lane) in assigned) {
                                        placed.add(
                                            PlacedEvent(
                                                event = item.event,
                                                topDp = item.topDp,
                                                heightDp = item.heightDp,
                                                lane = lane,
                                                laneCount = totalLanes,
                                                startedBeforeWindow = item.startedBeforeWindow,
                                                continuesPastWindow = item.continuesPastWindow
                                            )
                                        )
                                    }
                                }
                                placed
                            }

                            val availableW = maxWidth
                            val laneGap = 4.dp

                            layoutEvents.forEach { placed ->
                                val ev = placed.event
                                val colW = if (placed.laneCount > 1) {
                                    ((availableW - laneGap * (placed.laneCount - 1)) / placed.laneCount)
                                        .coerceAtLeast(48.dp)
                                } else {
                                    availableW
                                }
                                val leftX = (colW + laneGap) * placed.lane
                                val isOvernight = ev.endMinutes > 1440 && ev.endTime != "00:00"
                                val endText = if (isOvernight) "翌${ev.endTime}" else ev.endTime
                                val showTwoLines = placed.heightDp >= 44.dp
                                val labelText = if (placed.laneCount > 1 && !showTwoLines) {
                                    ev.title
                                } else {
                                    "${ev.title}  ${ev.startTime}~$endText"
                                }
                                val eventShape = RoundedCornerShape(
                                    topStart = if (placed.startedBeforeWindow) 0.dp else 10.dp,
                                    topEnd = if (placed.startedBeforeWindow) 0.dp else 10.dp,
                                    bottomStart = if (placed.continuesPastWindow) 0.dp else 10.dp,
                                    bottomEnd = if (placed.continuesPastWindow) 0.dp else 10.dp
                                )

                                Surface(
                                    modifier = Modifier
                                        .width(colW)
                                        .offset(x = leftX, y = placed.topDp)
                                        .height(placed.heightDp)
                                        .clickable {
                                            HapticUtils.tick(context)
                                            selectedEventId = ev.id
                                        },
                                    shape = eventShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    if (showTwoLines) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = ev.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (ev.hasNotes || ev.hasLocation) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        if (ev.hasNotes) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.Folder,
                                                                contentDescription = "メモあり",
                                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                        }
                                                        if (ev.hasLocation) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.LocationOn,
                                                                contentDescription = "場所あり",
                                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Text(
                                                text = if (placed.continuesPastWindow) {
                                                    "${ev.startTime}~$endText ↓"
                                                } else {
                                                    "${ev.startTime}~$endText"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = labelText,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (placed.laneCount == 1 && (ev.hasNotes || ev.hasLocation)) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    if (ev.hasNotes) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Folder,
                                                            contentDescription = "メモあり",
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                    if (ev.hasLocation) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.LocationOn,
                                                            contentDescription = "場所あり",
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (visibleEvents.isEmpty()) {
                                val nextEvent = sortedEvents.firstOrNull { it.startMinutes >= currentMinutes }
                                    ?: sortedEvents.first()
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(bottom = 2.dp)
                                        .clickable { showAllEventsList = true }
                                ) {
                                    Text(
                                        text = "次: ${nextEvent.startTime} ${nextEvent.title}（タップで全${sortedEvents.size}件）",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        // Current-time bar ALWAYS strictly centered at 50% height!
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = (containerH * 0.5f) - 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.dp)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }
    }

    EventDetailSheet(
        event = selectedEvent,
        onDismiss = { selectedEventId = null },
        onEditEvent = onEditEvent
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableCardBody(
    periods: List<TimetablePeriod>,
    dayEvents: Map<Int, List<String>> = emptyMap(),
    isGoogleSignedIn: Boolean,
    hasAccessToken: Boolean,
    onOpenCalendarSettings: () -> Unit,
    onSyncCalendar: () -> Unit
) {
    val context = LocalContext.current
    val overscrollLock = rememberVerticalOverscrollLock()
    val todayWeekday = remember {
        ZonedDateTime.now(ZoneId.of("Asia/Tokyo")).dayOfWeek.value
    }
    val isWeekend = todayWeekday in 6..7
    var selectedWeekday by remember { mutableStateOf(if (isWeekend) 1 else todayWeekday) }
    val weekdayLabels = listOf(1 to "月", 2 to "火", 3 to "水", 4 to "木", 5 to "金")

    val filteredPeriods = remember(periods, selectedWeekday, todayWeekday, isWeekend) {
        periods
            .filter { p ->
                p.dayOfWeek == selectedWeekday ||
                    (!isWeekend && p.dayOfWeek == 0 && selectedWeekday == todayWeekday)
            }
            .sortedBy { it.period }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("timetable_card_body"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Weekday selector strip FIRST at the top (月〜金 only; Sat/Sun removed)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("timetable_weekday_row"),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            weekdayLabels.forEach { (isoDay, label) ->
                val isSelected = selectedWeekday == isoDay
                val isToday = !isWeekend && todayWeekday == isoDay
                Surface(
                    shape = RoundedCornerShape(50),
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        isToday -> MaterialTheme.colorScheme.surfaceContainerHighest
                        else -> Color.Transparent
                    },
                    modifier = Modifier
                        .size(width = 48.dp, height = 34.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            HapticUtils.tick(context)
                            selectedWeekday = isoDay
                        }
                        .testTag("timetable_day_$isoDay")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                isToday -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        if (filteredPeriods.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isGoogleSignedIn) {
                            val dayText = weekdayLabels.firstOrNull { it.first == selectedWeekday }?.second ?: "月"
                            if (isWeekend) "来週${dayText}曜日の時間割はありません" else "${dayText}曜日の時間割はありません"
                        } else {
                            "時間割（Googleカレンダー連携）"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "例: 1時間目 数学 / 2限 英語（別カレンダーも自動取得）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isGoogleSignedIn && !hasAccessToken && periods.isEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .testTag("timetable_resync_calendar_button")
                                .clickable(onClick = onSyncCalendar)
                        ) {
                            Text(
                                text = "タップして再同期",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    } else if (!isGoogleSignedIn) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable(onClick = onOpenCalendarSettings)
                        ) {
                            Text(
                                text = "Google連携",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(overscrollLock),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredPeriods, key = { it.id }) { item ->
                    // Show calendar description/detail ONLY — never substitute clock start/end times
                    val detailText = item.detail.trim()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("timetable_row_${item.period}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.period.toString(),
                                fontFamily = InterDisplayFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = item.subject,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp,
                            modifier = if (detailText.isNotBlank()) Modifier.widthIn(max = 128.dp) else Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (detailText.isNotBlank()) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(16.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = detailText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                                lineHeight = 18.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("timetable_detail_${item.period}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksCardBody(
    tasks: List<TodoTask>,
    isGoogleSignedIn: Boolean,
    hasAccessToken: Boolean,
    statusMessage: String?,
    onToggleTask: (String) -> Unit,
    onAddTask: (title: String, taskListId: String, listName: String, dueIsoDate: String, dueTimeLabel: String) -> Unit,
    onOpenCalendarSettings: () -> Unit,
    onSyncCalendar: () -> Unit
) {
    val context = LocalContext.current
    val overscrollLock = rememberVerticalOverscrollLock()
    var draftTask by remember { mutableStateOf("") }
    var draftDueIsoDate by remember { mutableStateOf("") }
    var draftDueTimeLabel by remember { mutableStateOf("") }
    var isAddExpanded by remember { mutableStateOf(false) }
    var showCompleted by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("すべて") }

    val todayIso = remember { LocalDate.now(ZoneId.of("Asia/Tokyo")).toString() }
    val tomorrowIso = remember { LocalDate.now(ZoneId.of("Asia/Tokyo")).plusDays(1).toString() }

    // Available categories derived from synced Google Tasks lists
    val categories = remember(tasks) {
        val listNames = tasks
            .map { it.listName.ifBlank { "タスク" } }
            .distinct()
        listOf("すべて") + listNames
    }

    // Keep selectedCategory valid if tasks change
    val activeCategory = if (selectedCategory in categories) selectedCategory else "すべて"

    // Group by category when "すべて" is selected, sorting chronologically by due date INSIDE each category
    val groupedPending = remember(tasks, activeCategory) {
        val base = if (activeCategory == "すべて") {
            tasks.filter { !it.completed }
        } else {
            tasks.filter { !it.completed && it.listName.ifBlank { "タスク" } == activeCategory }
        }
        base.groupBy { it.listName.ifBlank { "タスク" } }
            .mapValues { (_, items) -> DashboardNetworkRepository.sortTasksByDueDate(items) }
    }
    val completedTasks = remember(tasks, activeCategory) {
        val base = if (activeCategory == "すべて") {
            tasks.filter { it.completed }
        } else {
            tasks.filter { it.completed && it.listName.ifBlank { "タスク" } == activeCategory }
        }
        DashboardNetworkRepository.sortTasksByDueDate(base)
    }
    val hasPending = groupedPending.values.any { it.isNotEmpty() }

    // Map selected category back to its Google Task List ID for creation
    val targetListPair = remember(tasks, activeCategory) {
        if (activeCategory == "すべて") {
            val first = tasks.firstOrNull { it.isFromGoogleTasks }
            (first?.taskListId ?: "@default") to (first?.listName ?: "タスク")
        } else {
            val match = tasks.firstOrNull { it.listName == activeCategory }
            (match?.taskListId ?: "@default") to activeCategory
        }
    }

    val submitNewTask = {
        if (draftTask.isNotBlank()) {
            HapticUtils.click(context)
            onAddTask(
                draftTask,
                targetListPair.first,
                targetListPair.second,
                draftDueIsoDate,
                draftDueTimeLabel
            )
            draftTask = ""
            draftDueIsoDate = ""
            draftDueTimeLabel = ""
            isAddExpanded = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("tasks_card_body")
    ) {
        // Top row: category pill chips + compact '+' button (input stays hidden until '+' tapped!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                categories.forEach { cat ->
                    val isSelected = cat == activeCategory
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .clickable {
                                HapticUtils.tick(context)
                                selectedCategory = cat
                            }
                            .testTag("task_category_chip_$cat")
                    ) {
                        Text(
                            text = cat,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = {
                    HapticUtils.tick(context)
                    isAddExpanded = !isAddExpanded
                },
                modifier = Modifier.testTag("add_task_button")
            ) {
                Icon(
                    imageVector = if (isAddExpanded) Icons.Outlined.Close else Icons.Outlined.Add,
                    contentDescription = if (isAddExpanded) "入力欄を閉じる" else "タスクを追加",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Collapsible add-task input field + optional date/time chips — only visible after tapping '+'
        AnimatedVisibility(
            visible = isAddExpanded,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(tween(180)) + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draftTask,
                        onValueChange = { draftTask = it },
                        placeholder = {
                            Text(
                                "${targetListPair.second}に追加...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitNewTask() }),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            cursorColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("task_input_field")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(onClick = submitNewTask)
                            .testTag("confirm_add_task_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = "追加",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Compact date & time selectors
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dateLabel = when (draftDueIsoDate) {
                        "" -> "日付"
                        todayIso -> "今日"
                        tomorrowIso -> "明日"
                        else -> draftDueIsoDate.takeLast(5).replace("-", "/")
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (draftDueIsoDate.isNotBlank()) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .clickable {
                                HapticUtils.tick(context)
                                val base = draftDueIsoDate.takeIf { it.length == 10 }
                                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                                    ?: LocalDate.now(ZoneId.of("Asia/Tokyo"))
                                DatePickerDialog(
                                    context,
                                    { _, year, monthZero, day ->
                                        draftDueIsoDate = String.format("%04d-%02d-%02d", year, monthZero + 1, day)
                                    },
                                    base.year,
                                    base.monthValue - 1,
                                    base.dayOfMonth
                                ).show()
                            }
                            .testTag("task_pick_date_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = "日付を選ぶ",
                                tint = if (draftDueIsoDate.isNotBlank()) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (draftDueIsoDate.isNotBlank()) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Quick shortcuts: 今日 / 明日
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (draftDueIsoDate == todayIso) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .clickable {
                                HapticUtils.tick(context)
                                draftDueIsoDate = if (draftDueIsoDate == todayIso) "" else todayIso
                            }
                            .testTag("task_quick_today_chip")
                    ) {
                        Text(
                            text = "今日",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (draftDueIsoDate == todayIso) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (draftDueIsoDate == tomorrowIso) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .clickable {
                                HapticUtils.tick(context)
                                draftDueIsoDate = if (draftDueIsoDate == tomorrowIso) "" else tomorrowIso
                            }
                            .testTag("task_quick_tomorrow_chip")
                    ) {
                        Text(
                            text = "明日",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (draftDueIsoDate == tomorrowIso) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (draftDueTimeLabel.isNotBlank()) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .clickable {
                                HapticUtils.tick(context)
                                val now = ZonedDateTime.now(ZoneId.of("Asia/Tokyo"))
                                val parts = draftDueTimeLabel.split(":")
                                val initH = parts.getOrNull(0)?.toIntOrNull() ?: now.hour
                                val initM = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                TimePickerDialog(
                                    context,
                                    { _, h, m ->
                                        draftDueTimeLabel = String.format("%02d:%02d", h, m)
                                    },
                                    initH,
                                    initM,
                                    true
                                ).show()
                            }
                            .testTag("task_pick_time_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = "時間を選ぶ",
                                tint = if (draftDueTimeLabel.isNotBlank()) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = draftDueTimeLabel.ifBlank { "時間" },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (draftDueTimeLabel.isNotBlank()) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (draftDueIsoDate.isNotBlank() || draftDueTimeLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.clickable {
                                HapticUtils.tick(context)
                                draftDueIsoDate = ""
                                draftDueTimeLabel = ""
                            }
                        ) {
                            Text(
                                text = "クリア",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (tasks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isGoogleSignedIn) "タスクはありません" else "Googleタスク未連携",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isGoogleSignedIn && !hasAccessToken) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .testTag("tasks_resync_google_button")
                                .clickable(onClick = onSyncCalendar)
                        ) {
                            Text(
                                text = "タップして再同期",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    } else if (!isGoogleSignedIn) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .testTag("tasks_connect_google_button")
                                .clickable(onClick = onOpenCalendarSettings)
                        ) {
                            Text(
                                text = "Googleタスクと連携",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(overscrollLock)
                    .padding(top = 4.dp)
                    .testTag("tasks_lazy_column")
            ) {
                if (!hasPending && completedTasks.isNotEmpty() && !showCompleted) {
                    item(key = "all_done_notice") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "未完了のタスクはありません",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Category-grouped task sections (each category sorted chronologically by due date)
                val showGroupHeaders = activeCategory == "すべて" && groupedPending.size > 1
                groupedPending.forEach { (categoryName, categoryTasks) ->
                    if (showGroupHeaders && categoryTasks.isNotEmpty()) {
                        item(key = "cat_header_$categoryName") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp)
                                    .testTag("task_group_header_$categoryName"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = categoryName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "${categoryTasks.size}件",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(categoryTasks, key = { it.id }) { task ->
                        TaskRowItem(
                            task = task,
                            showCategoryTag = false,
                            onToggleTask = onToggleTask
                        )
                    }
                }

                if (completedTasks.isNotEmpty()) {
                    item(key = "completed_toggle") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    HapticUtils.tick(context)
                                    showCompleted = !showCompleted
                                }
                                .padding(vertical = 10.dp)
                                .testTag("toggle_completed_tasks_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (showCompleted) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (showCompleted) {
                                    "完了のタスクを隠す (${completedTasks.size})"
                                } else {
                                    "完了のタスクを表示 (${completedTasks.size})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (showCompleted) {
                        items(completedTasks, key = { "done_${it.id}" }) { task ->
                            TaskRowItem(
                                task = task,
                                showCategoryTag = activeCategory == "すべて" && categories.size > 2,
                                onToggleTask = onToggleTask
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskRowItem(
    task: TodoTask,
    showCategoryTag: Boolean,
    onToggleTask: (String) -> Unit
) {
    val context = LocalContext.current
    val checkBg by animateColorAsState(
        targetValue = if (task.completed) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "task_check_bg"
    )
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .testTag("task_item_${task.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // ONLY tapping inside the circle checkbox toggles completion (48dp accessible hit area)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        HapticUtils.click(context)
                        onToggleTask(task.id)
                    }
                    .testTag("task_check_${task.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(checkBg)
                        .border(
                            width = 1.6.dp,
                            color = if (task.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (task.completed) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "完了",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val duePresentation = resolveTaskDuePresentation(task)
                val suffix = buildString {
                    if (showCategoryTag && task.listName.isNotBlank()) {
                        append(" ・ ")
                        append(task.listName)
                    }
                    if (task.notes.isNotBlank()) {
                        append(" ・ ")
                        append(task.notes)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = duePresentation.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = duePresentation.color,
                        fontWeight = if (duePresentation.emphasize && !task.completed) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                    if (suffix.isNotEmpty()) {
                        Text(
                            text = suffix,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
    }
}

private data class TaskDuePresentation(
    val label: String,
    val color: Color,
    val emphasize: Boolean = false
)

@Composable
private fun resolveTaskDuePresentation(task: TodoTask): TaskDuePresentation {
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    if (task.completed) {
        return TaskDuePresentation(label = task.dueLabel, color = mutedColor, emphasize = false)
    }
    val iso = task.dueIsoDate.trim()
    if (iso.isBlank()) {
        return TaskDuePresentation(label = task.dueLabel, color = mutedColor, emphasize = false)
    }
    val dueDate = runCatching { java.time.LocalDate.parse(iso) }.getOrNull()
        ?: return TaskDuePresentation(label = task.dueLabel, color = mutedColor, emphasize = false)
    val today = java.time.LocalDate.now(ZoneId.of("Asia/Tokyo"))
    val diffDays = java.time.temporal.ChronoUnit.DAYS.between(today, dueDate).toInt()
    val timeSuffix = task.dueTimeLabel.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()

    return when {
        diffDays < -1 -> TaskDuePresentation(
            label = "${-diffDays}日前 (${-diffDays}日遅れ)$timeSuffix",
            color = MaterialTheme.colorScheme.error,
            emphasize = true
        )
        diffDays == -1 -> TaskDuePresentation(
            label = "昨日$timeSuffix",
            color = MaterialTheme.colorScheme.error,
            emphasize = true
        )
        diffDays == 0 -> TaskDuePresentation(
            label = "今日$timeSuffix",
            color = MaterialTheme.colorScheme.tertiary,
            emphasize = true
        )
        diffDays == 1 -> TaskDuePresentation(
            label = "明日$timeSuffix",
            color = MaterialTheme.colorScheme.onSurface,
            emphasize = true
        )
        diffDays in 2..7 -> TaskDuePresentation(
            label = "${diffDays}日後$timeSuffix",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            emphasize = false
        )
        else -> TaskDuePresentation(
            label = task.dueLabel,
            color = mutedColor,
            emphasize = false
        )
    }
}
