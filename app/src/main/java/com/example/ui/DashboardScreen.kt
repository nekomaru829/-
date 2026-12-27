package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DashboardBoard
import com.example.model.DashboardUiState
import com.example.model.DockPanel
import com.example.model.HabitConfig
import com.example.model.LeftBottomMode
import com.example.model.NewsArticle
import com.example.model.ReflectionMood
import com.example.model.WeatherCity
import com.example.model.WidgetConfig
import com.example.ui.components.ActivityGoalsDialog
import com.example.ui.components.ActivitySection
import com.example.ui.components.ClockHeaderSection
import com.example.ui.components.DailyReflectionSection
import com.example.ui.components.ExpressivePullToRefreshIndicator
import com.example.ui.components.FullScreenSettingsScreen
import com.example.ui.components.HabitSection
import com.example.ui.components.HabitSettingsSheet
import com.example.ui.components.HapticUtils
import com.example.ui.components.NewsArticleDetailSheet
import com.example.ui.components.NewsSection
import com.example.ui.components.ScheduleStackSection
import com.example.ui.components.SettingsPage
import com.example.ui.components.TodayGoalsSection
import com.example.ui.components.WeatherSection
import com.example.ui.components.resolveReflectionDate
import com.example.ui.components.resolveTimeGreeting
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onCycleLeftBottomMode: () -> Unit,
    onSelectLeftBottomMode: (LeftBottomMode) -> Unit,
    onShowDock: () -> Unit,
    onHideDock: () -> Unit,
    onSelectDockPanel: (DockPanel) -> Unit,
    onSelectCity: (WeatherCity) -> Unit,
    onSearchCities: (String) -> Unit = {},
    onSelectRssFeed: (String) -> Unit,
    onOpenArticle: (NewsArticle) -> Unit,
    onCloseArticle: () -> Unit,
    onNextArticle: () -> Unit,
    onSelectArticleIndex: (Int) -> Unit = {},
    onRefreshNews: () -> Unit,
    onSignInGoogle: () -> Unit,
    onAuthorizeCalendarDirectly: () -> Unit = {},
    onSignOutGoogle: () -> Unit,
    onSyncCalendar: () -> Unit,
    onSaveWorkerUrl: (String) -> Unit,
    onSaveWebClientId: (String) -> Unit,
    onUpdateWidgetConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onToggleTask: (String) -> Unit,
    onAddTask: (title: String, taskListId: String, listName: String, dueIsoDate: String, dueTimeLabel: String) -> Unit,
    onEditEvent: (eventId: String, title: String, location: String, description: String, startTime: String, endTime: String) -> Unit = { _, _, _, _, _, _ -> },
    onRequestActivityPermission: () -> Unit = {},
    onConnectHealthConnect: () -> Unit = {},
    onRefreshHealthConnect: () -> Unit = {},
    onOpenHealthConnectSettings: () -> Unit = {},
    onInstallHealthConnect: () -> Unit = {},
    onUpdateActivityGoals: (steps: Int, calories: Int, activeMinutes: Int, sleepMinutes: Int) -> Unit = { _, _, _, _ -> },
    onRefreshAll: () -> Unit = {},
    onGenerateAiHabit: (String) -> Unit = {},
    onStartPresetRoutine: (String) -> Unit = {},
    onAdvanceHabitStep: () -> Unit = {},
    onExitHabitSession: () -> Unit = {},
    onRestartHabitRoutine: () -> Unit = {},
    onClearHabitAiError: () -> Unit = {},
    onSaveHabitConfig: ((HabitConfig) -> HabitConfig) -> Unit = {},
    onSuggestHabitStep: suspend (String) -> Result<com.example.model.HabitStep> = {
        Result.failure(IllegalStateException("AI設定は現在利用できません。"))
    },
    onToggleTodayGoal: (String) -> Unit = {},
    onAddTodayGoal: (String) -> Unit = {},
    onRemoveTodayGoal: (String) -> Unit = {},
    onArrangeTodayGoals: () -> Unit = {},
    onUpdateReflectionDraft: (ReflectionMood, String, String, String) -> Unit = { _, _, _, _ -> },
    onGenerateReflection: () -> Unit = {},
    onMarkReflectionExportedToKeep: () -> Unit = {},
    onDismissReflectionForTonight: () -> Unit = {},
    onReopenReflectionForTonight: () -> Unit = {}
) {
    val context = LocalContext.current
    var showActivityGoalsDialog by remember { mutableStateOf(false) }
    var showHabitSettingsSheet by remember { mutableStateOf(false) }
    var showFullScreenSettings by remember { mutableStateOf(false) }
    var settingsInitialPage by remember { mutableStateOf(SettingsPage.ROOT) }

    BackHandler(enabled = showFullScreenSettings || uiState.openedArticle != null || showActivityGoalsDialog || showHabitSettingsSheet) {
        when {
            showHabitSettingsSheet -> showHabitSettingsSheet = false
            showActivityGoalsDialog -> showActivityGoalsDialog = false
            uiState.openedArticle != null -> onCloseArticle()
            showFullScreenSettings -> showFullScreenSettings = false
        }
    }

    val cardColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(durationMillis = 280),
        label = "dashboard_card_dim_color"
    )
    val clockCardColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(durationMillis = 280),
        label = "dashboard_clock_card_color"
    )
    val backgroundBlur by animateDpAsState(
        targetValue = 0.dp,
        animationSpec = tween(durationMillis = 260),
        label = "dashboard_blur_radius"
    )
    val backgroundAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 260),
        label = "dashboard_dim_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .blur(backgroundBlur)
                .graphicsLayer { alpha = backgroundAlpha }
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isLandscapeOrWide = maxWidth >= 680.dp
            val isCompact = maxWidth < 460.dp

            val clockComposable: @Composable () -> Unit = {
                AnimatedVisibility(
                    visible = uiState.widgetConfig.showClock,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val headerGreeting = resolveTimeGreeting(uiState.currentMinutesOfDay / 60)
                    val headerWeatherCondition = if (
                        (uiState.weather.isLoading || uiState.weather.errorMessage != null) &&
                        uiState.weather.hourlySlots.isEmpty()
                    ) {
                        null
                    } else {
                        uiState.weather.condition
                    }
                    ClockHeaderSection(
                        dateText = uiState.dateText,
                        weekdayText = uiState.weekdayText,
                        hourText = uiState.hourText,
                        minuteText = uiState.minuteText,
                        amPmLabel = uiState.amPmLabel,
                        isColonVisible = uiState.isColonVisible,
                        cardColor = clockCardColor,
                        isCompact = isCompact,
                        greetingText = headerGreeting,
                        weatherCondition = headerWeatherCondition
                    )
                }
            }

            val scheduleComposable: @Composable () -> Unit = {
                AnimatedVisibility(
                    visible = uiState.widgetConfig.showSchedule,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    ScheduleStackSection(
                        mode = uiState.leftBottomMode,
                        scheduleEvents = uiState.scheduleEvents,
                        timetablePeriods = uiState.timetablePeriods,
                        timetableDayEvents = uiState.timetableDayEvents,
                        tasks = uiState.tasks,
                        currentMinutesOfDay = uiState.currentMinutesOfDay,
                        isGoogleSignedIn = uiState.googleUser.isSignedIn,
                        hasAccessToken = uiState.googleUser.accessToken.isNotBlank(),
                        tasksStatusMessage = uiState.tasksStatusMessage,
                        cardColor = cardColor,
                        onCycleMode = onCycleLeftBottomMode,
                        onSelectMode = onSelectLeftBottomMode,
                        onToggleTask = onToggleTask,
                        onAddTask = onAddTask,
                        onEditEvent = onEditEvent,
                        onOpenCalendarSettings = {
                            settingsInitialPage = SettingsPage.CALENDAR_SYNC
                            showFullScreenSettings = true
                        },
                        onSyncCalendar = onSyncCalendar
                    )
                }
            }

            val newsComposable: @Composable () -> Unit = {
                AnimatedVisibility(
                    visible = uiState.widgetConfig.showNews,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    NewsSection(
                        articles = uiState.newsArticles,
                        selectedIndex = uiState.selectedArticleIndex,
                        isLoading = uiState.isNewsLoading,
                        errorMessage = uiState.newsError,
                        cardColor = cardColor,
                        onOpenArticle = onOpenArticle,
                        onNextArticle = onNextArticle,
                        onSelectArticleIndex = onSelectArticleIndex,
                        onRefresh = onRefreshNews
                    )
                }
            }

            val weatherComposable: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AnimatedVisibility(
                        visible = uiState.widgetConfig.showWeather,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        WeatherSection(
                            weather = uiState.weather,
                            cardColor = cardColor,
                            onOpenWeatherSettings = {
                                settingsInitialPage = SettingsPage.WEATHER_NEWS
                                showFullScreenSettings = true
                            }
                        )
                    }

                    // Normal non-sticky Settings button positioned cleanly below the Weather section
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                HapticUtils.click(context)
                                settingsInitialPage = SettingsPage.ROOT
                                showFullScreenSettings = true
                            }
                            .testTag("bottom_open_settings_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "設定を開く",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "設定",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            val activityComposable: @Composable () -> Unit = {
                AnimatedVisibility(
                    visible = uiState.widgetConfig.showActivity,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    ActivitySection(
                        stats = uiState.activityStats,
                        cardColor = cardColor,
                        onRequestPermission = onRequestActivityPermission,
                        onConnectHealthConnect = onConnectHealthConnect,
                        onRefreshHealthConnect = onRefreshHealthConnect,
                        onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                        onInstallHealthConnect = onInstallHealthConnect,
                        onUpdateGoals = onUpdateActivityGoals
                    )
                }
            }

            val habitComposable: @Composable () -> Unit = {
                AnimatedVisibility(
                    visible = uiState.widgetConfig.showHabits,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    HabitSection(
                        habitConfig = uiState.habitConfig,
                        activeSession = uiState.activeHabitSession,
                        isAiLoading = uiState.isHabitAiLoading,
                        aiStreamStatus = uiState.habitAiStreamStatus,
                        aiError = uiState.habitAiError,
                        cardColor = cardColor,
                        isActivityPermissionGranted = uiState.activityStats.isPermissionGranted,
                        onGenerateAiHabit = onGenerateAiHabit,
                        onStartPresetRoutine = onStartPresetRoutine,
                        onAdvanceStep = onAdvanceHabitStep,
                        onExitSession = onExitHabitSession,
                        onRestartRoutine = onRestartHabitRoutine,
                        onClearError = onClearHabitAiError,
                        onOpenSettings = { showHabitSettingsSheet = true },
                        onRequestActivityPermission = onRequestActivityPermission
                    )
                }
            }

            val todayGoalsComposable: @Composable () -> Unit = {
                AnimatedVisibility(
                    visible = uiState.widgetConfig.showTodayGoals,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    TodayGoalsSection(
                        goalsState = uiState.todayGoals,
                        isArranging = uiState.isTodayGoalsArranging,
                        cardColor = cardColor,
                        onToggleGoal = onToggleTodayGoal,
                        onAddGoal = onAddTodayGoal,
                        onRemoveGoal = onRemoveTodayGoal,
                        onArrangeWithAi = onArrangeTodayGoals
                    )
                }
            }

            val logicalReflectionDate = remember(uiState.dateText, uiState.currentMinutesOfDay) {
                resolveReflectionDate(ZonedDateTime.now(ZoneId.of("Asia/Tokyo")))
            }

            val reflectionComposable: @Composable () -> Unit = {
                AnimatedVisibility(
                    visible = uiState.widgetConfig.showReflection,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    DailyReflectionSection(
                        reflection = uiState.dailyReflection,
                        currentMinutesOfDay = uiState.currentMinutesOfDay,
                        logicalReflectionDate = logicalReflectionDate,
                        isGenerating = uiState.isReflectionGenerating,
                        statusText = uiState.reflectionStatusText,
                        errorMessage = uiState.reflectionError,
                        cardColor = cardColor,
                        onUpdateDraft = onUpdateReflectionDraft,
                        onGenerateReflection = onGenerateReflection,
                        onMarkExportedToKeep = onMarkReflectionExportedToKeep,
                        onDismissForTonight = onDismissReflectionForTonight,
                        onReopenForTonight = onReopenReflectionForTonight
                    )
                }
            }

            val orderedBoards = remember(uiState.widgetConfig.boardOrder) {
                DashboardBoard.normalizeOrder(uiState.widgetConfig.boardOrder)
            }
            val boardComposables: Map<DashboardBoard, @Composable () -> Unit> = mapOf(
                DashboardBoard.CLOCK to clockComposable,
                DashboardBoard.SCHEDULE to scheduleComposable,
                DashboardBoard.REFLECTION to reflectionComposable,
                DashboardBoard.TODAY_GOALS to todayGoalsComposable,
                DashboardBoard.HABITS to habitComposable,
                DashboardBoard.ACTIVITY to activityComposable,
                DashboardBoard.NEWS to newsComposable,
                DashboardBoard.WEATHER to weatherComposable
            )
            val rightPaneBoardSet = remember(uiState.widgetConfig.swapScheduleAndWeather) {
                if (uiState.widgetConfig.swapScheduleAndWeather) {
                    setOf(DashboardBoard.NEWS, DashboardBoard.SCHEDULE)
                } else {
                    setOf(DashboardBoard.NEWS, DashboardBoard.WEATHER)
                }
            }

            if (isLandscapeOrWide) {
                val leftPane: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        orderedBoards.filterNot { it in rightPaneBoardSet }.forEach { board ->
                            boardComposables[board]?.invoke()
                        }
                        Spacer(modifier = Modifier.height(64.dp))
                    }
                }
                val rightPane: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        orderedBoards.filter { it in rightPaneBoardSet }.forEach { board ->
                            boardComposables[board]?.invoke()
                        }
                        Spacer(modifier = Modifier.height(64.dp))
                    }
                }

                val landscapePullState = rememberPullToRefreshState()
                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshingAll,
                    onRefresh = onRefreshAll,
                    state = landscapePullState,
                    indicator = {
                        ExpressivePullToRefreshIndicator(
                            state = landscapePullState,
                            isRefreshing = uiState.isRefreshingAll,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 14.dp)
                            .testTag("landscape_dashboard_layout"),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                        ) {
                            if (uiState.widgetConfig.swapMainColumns) rightPane() else leftPane()
                        }

                        // Thin center divider spanning cleanly through full viewport height
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 22.dp, vertical = 12.dp)
                                .width(1.8.dp)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )

                        Box(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        ) {
                            if (uiState.widgetConfig.swapMainColumns) leftPane() else rightPane()
                        }
                    }
                }
            } else {
                // Responsive Portrait / Compact layout with M3 shape-morphing pull-to-refresh
                val portraitPullState = rememberPullToRefreshState()
                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshingAll,
                    onRefresh = onRefreshAll,
                    state = portraitPullState,
                    indicator = {
                        ExpressivePullToRefreshIndicator(
                            state = portraitPullState,
                            isRefreshing = uiState.isRefreshingAll,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("portrait_pull_to_refresh")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                            .testTag("portrait_dashboard_layout"),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        orderedBoards.forEach { board ->
                            boardComposables[board]?.invoke()
                        }
                        Spacer(modifier = Modifier.height(78.dp))
                    }
                }
            }
        }

        // Single unified Apple-Settings-style full-screen settings hub
        FullScreenSettingsScreen(
            isVisible = showFullScreenSettings,
            initialPage = settingsInitialPage,
            widgetConfig = uiState.widgetConfig,
            leftBottomMode = uiState.leftBottomMode,
            selectedCity = uiState.selectedCity,
            citySearchResults = uiState.citySearchResults,
            isSearchingCity = uiState.isSearchingCity,
            citySearchError = uiState.citySearchError,
            selectedRssUrl = uiState.selectedRssUrl,
            googleUser = uiState.googleUser,
            isCalendarSyncing = uiState.isCalendarSyncing,
            calendarStatusMessage = uiState.calendarStatusMessage,
            workerUrl = uiState.workerUrl,
            webClientIdOverride = uiState.webClientIdOverride,
            activityStats = uiState.activityStats,
            todayScreenTimeMinutes = uiState.todayScreenTimeMinutes,
            isRefreshingAll = uiState.isRefreshingAll,
            onClose = {
                showFullScreenSettings = false
                settingsInitialPage = SettingsPage.ROOT
            },
            onUpdateWidgetConfig = onUpdateWidgetConfig,
            onSelectLeftBottomMode = onSelectLeftBottomMode,
            onSelectCity = onSelectCity,
            onSearchCities = onSearchCities,
            onSelectRssFeed = onSelectRssFeed,
            onSignInGoogle = onSignInGoogle,
            onAuthorizeCalendarDirectly = onAuthorizeCalendarDirectly,
            onSignOutGoogle = onSignOutGoogle,
            onSyncCalendar = onSyncCalendar,
            onSaveWorkerUrl = onSaveWorkerUrl,
            onSaveWebClientId = onSaveWebClientId,
            onRequestActivityPermission = onRequestActivityPermission,
            onConnectHealthConnect = onConnectHealthConnect,
            onRefreshHealthConnect = onRefreshHealthConnect,
            onOpenHealthConnectSettings = onOpenHealthConnectSettings,
            onInstallHealthConnect = onInstallHealthConnect,
            onOpenHabitSettings = { showHabitSettingsSheet = true },
            onOpenActivityGoals = { showActivityGoalsDialog = true },
            onRefreshAll = onRefreshAll
        )

        if (showActivityGoalsDialog) {
            ActivityGoalsDialog(
                initialSteps = uiState.activityStats.stepsGoal,
                initialCalories = uiState.activityStats.caloriesGoalKcal,
                initialActiveMinutes = uiState.activityStats.activeMinutesGoal,
                initialSleepMinutes = uiState.activityStats.sleepGoalMinutes,
                onDismiss = { showActivityGoalsDialog = false },
                onSave = { steps, calories, active, sleep ->
                    onUpdateActivityGoals(steps, calories, active, sleep)
                    showActivityGoalsDialog = false
                }
            )
        }

        if (showHabitSettingsSheet) {
            HabitSettingsSheet(
                habitConfig = uiState.habitConfig,
                todayScreenTimeMinutes = uiState.todayScreenTimeMinutes,
                onSaveConfig = onSaveHabitConfig,
                onSuggestStepWithAi = onSuggestHabitStep,
                onDismiss = { showHabitSettingsSheet = false }
            )
        }

        NewsArticleDetailSheet(
            article = uiState.openedArticle,
            allArticles = uiState.newsArticles,
            onDismiss = onCloseArticle
        )
    }
}
