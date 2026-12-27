package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HealthConnectRepository
import com.example.data.ScreenTimeHelper
import com.example.model.ActivityStats
import com.example.model.AppThemeMode
import com.example.model.AppThemePalette
import com.example.model.DashboardBoard
import com.example.model.GoogleUserSession
import com.example.model.HealthConnectStatus
import com.example.model.LeftBottomMode
import com.example.model.RssSourcePreset
import com.example.model.WeatherCity
import com.example.model.WidgetConfig
import com.example.ui.theme.resolveThemeSwatchColors

enum class SettingsPage(val title: String) {
    ROOT("設定"),
    DISPLAY("画面表示・レイアウト"),
    WEATHER_NEWS("天気・ニュース"),
    CALENDAR_SYNC("Google連携・同期"),
    HEALTH_ACTIVITY("アクティビティ・健康"),
    WIDGETS("ホームウィジェット")
}

/**
 * Single unified full-screen Apple-Settings-style settings hub.
 * Every category drills cleanly into its own sub-page inside the same screen —
 * zero jumping to a second floating dock.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullScreenSettingsScreen(
    isVisible: Boolean,
    initialPage: SettingsPage = SettingsPage.ROOT,
    widgetConfig: WidgetConfig,
    leftBottomMode: LeftBottomMode,
    selectedCity: WeatherCity,
    citySearchResults: List<WeatherCity> = emptyList(),
    isSearchingCity: Boolean = false,
    citySearchError: String? = null,
    selectedRssUrl: String,
    googleUser: GoogleUserSession,
    isCalendarSyncing: Boolean = false,
    calendarStatusMessage: String? = null,
    workerUrl: String = "",
    webClientIdOverride: String = "",
    activityStats: ActivityStats,
    todayScreenTimeMinutes: Int?,
    isRefreshingAll: Boolean,
    onClose: () -> Unit,
    onUpdateWidgetConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onSelectLeftBottomMode: (LeftBottomMode) -> Unit,
    onSelectCity: (WeatherCity) -> Unit,
    onSearchCities: (String) -> Unit = {},
    onSelectRssFeed: (String) -> Unit,
    onSignInGoogle: () -> Unit = {},
    onAuthorizeCalendarDirectly: () -> Unit = {},
    onSignOutGoogle: () -> Unit = {},
    onSyncCalendar: () -> Unit = {},
    onSaveWorkerUrl: (String) -> Unit = {},
    onSaveWebClientId: (String) -> Unit = {},
    onRequestActivityPermission: () -> Unit = {},
    onConnectHealthConnect: () -> Unit = {},
    onRefreshHealthConnect: () -> Unit = {},
    onOpenHealthConnectSettings: () -> Unit = {},
    onInstallHealthConnect: () -> Unit = {},
    onOpenHabitSettings: () -> Unit,
    onOpenActivityGoals: () -> Unit,
    onRefreshAll: () -> Unit
) {
    val context = LocalContext.current
    var currentPage by remember { mutableStateOf(initialPage) }

    LaunchedEffect(isVisible, initialPage) {
        if (isVisible) {
            currentPage = initialPage
        }
    }

    BackHandler(enabled = isVisible) {
        if (currentPage != SettingsPage.ROOT) {
            currentPage = SettingsPage.ROOT
        } else {
            onClose()
        }
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(180)) + slideInVertically(tween(240)) { it / 14 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 14 },
        modifier = Modifier.fillMaxSize()
    ) {
        val hasUsageAccess = remember(todayScreenTimeMinutes) {
            ScreenTimeHelper.hasUsageAccess(context)
        }
        val selectedRssLabel = remember(selectedRssUrl) {
            RssSourcePreset.Presets.firstOrNull { it.feedUrl == selectedRssUrl }?.label ?: "カスタムRSS"
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("full_screen_settings")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                // Consistent Top Bar with < 設定 back navigation on sub-pages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentPage != SettingsPage.ROOT) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    HapticUtils.tick(context)
                                    currentPage = SettingsPage.ROOT
                                }
                                .testTag("settings_back_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "設定一覧へ戻る",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "設定",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "設定",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (currentPage != SettingsPage.ROOT) {
                        Text(
                            text = currentPage.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                HapticUtils.tick(context)
                                onClose()
                            }
                            .testTag("full_settings_close_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "設定を閉じる",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Animated page content
                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        val goingForward = targetState != SettingsPage.ROOT
                        if (goingForward) {
                            (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 6 }) togetherWith
                                fadeOut(tween(140))
                        } else {
                            (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { -it / 6 }) togetherWith
                                fadeOut(tween(140))
                        }
                    },
                    label = "settings_subpage_transition",
                    modifier = Modifier.weight(1f)
                ) { page ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        when (page) {
                            SettingsPage.ROOT -> {
                                // Group 1: 基本・表示
                                SettingsGroupCard(title = "画面とレイアウト") {
                                    SettingsLinkRow(
                                        icon = Icons.Outlined.DashboardCustomize,
                                        badgeColor = MaterialTheme.colorScheme.primaryContainer,
                                        title = "カード表示・配置・時計",
                                        subtitle = "表示ON/OFF、左右入替、24時間表記",
                                        valueText = "",
                                        tag = "settings_open_display_page",
                                        onClick = {
                                            HapticUtils.tick(context)
                                            currentPage = SettingsPage.DISPLAY
                                        }
                                    )
                                    SettingsHairlineDivider()
                                    SettingsLinkRow(
                                        icon = Icons.Outlined.Widgets,
                                        badgeColor = MaterialTheme.colorScheme.secondaryContainer,
                                        title = "ホーム画面ウィジェット",
                                        subtitle = "ホーム画面に追加するウィジェットを選択",
                                        valueText = "",
                                        tag = "settings_open_widgets_page",
                                        onClick = {
                                            HapticUtils.tick(context)
                                            currentPage = SettingsPage.WIDGETS
                                        }
                                    )
                                }

                                // Group 2: 習慣・AI
                                SettingsGroupCard(title = "習慣・AI") {
                                    SettingsLinkRow(
                                        icon = Icons.Outlined.Bolt,
                                        badgeColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        title = "習慣ボタン・AI参照設定",
                                        subtitle = "感情ショートカット、固定習慣、読み込み量",
                                        valueText = "開く",
                                        tag = "settings_open_habit_ai",
                                        onClick = {
                                            HapticUtils.tick(context)
                                            onOpenHabitSettings()
                                        }
                                    )
                                    SettingsHairlineDivider()
                                    SettingsLinkRow(
                                        icon = Icons.Outlined.PhoneAndroid,
                                        badgeColor = MaterialTheme.colorScheme.secondaryContainer,
                                        title = "スクリーンタイム連携",
                                        subtitle = "AIが画面使用時間を参照する権限設定",
                                        valueText = if (hasUsageAccess) {
                                            val m = todayScreenTimeMinutes ?: 0
                                            "${m / 60}h${m % 60}m"
                                        } else {
                                            "未許可"
                                        },
                                        tag = "settings_open_usage_access",
                                        onClick = {
                                            HapticUtils.tick(context)
                                            ScreenTimeHelper.openUsageAccessSettings(context)
                                        }
                                    )
                                }

                                // Group 3: 情報ソース
                                SettingsGroupCard(title = "天気・ニュース") {
                                    SettingsLinkRow(
                                        icon = Icons.Outlined.WbSunny,
                                        badgeColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        title = "地域・ニュース配信元",
                                        subtitle = "${selectedCity.name} / $selectedRssLabel",
                                        valueText = "",
                                        tag = "settings_open_weather_page",
                                        onClick = {
                                            HapticUtils.tick(context)
                                            currentPage = SettingsPage.WEATHER_NEWS
                                        }
                                    )
                                }

                                // Group 4: 連携・同期
                                SettingsGroupCard(title = "外部連携・健康") {
                                    SettingsLinkRow(
                                        icon = Icons.Outlined.CalendarToday,
                                        badgeColor = MaterialTheme.colorScheme.primaryContainer,
                                        title = "Googleアカウント・カレンダー",
                                        subtitle = if (googleUser.isSignedIn) googleUser.email else "予定・時間割・タスクを同期",
                                        valueText = if (googleUser.isSignedIn) "連携中" else "未連携",
                                        tag = "settings_open_google_page",
                                        onClick = {
                                            HapticUtils.tick(context)
                                            currentPage = SettingsPage.CALENDAR_SYNC
                                        }
                                    )
                                    SettingsHairlineDivider()
                                    SettingsLinkRow(
                                        icon = Icons.Outlined.FavoriteBorder,
                                        badgeColor = MaterialTheme.colorScheme.secondaryContainer,
                                        title = "アクティビティ・ヘルスコネクト",
                                        subtitle = "目標 ${activityStats.stepsGoal}歩 / 睡眠 ${HealthConnectRepository.formatSleepDuration(activityStats.sleepGoalMinutes)}",
                                        valueText = when (activityStats.healthConnectStatus) {
                                            HealthConnectStatus.CONNECTED -> "連携中"
                                            HealthConnectStatus.AVAILABLE_NOT_CONNECTED -> "未連携"
                                            HealthConnectStatus.UPDATE_REQUIRED -> "要更新"
                                            HealthConnectStatus.UNAVAILABLE -> "端末計測"
                                        },
                                        tag = "settings_open_health_page",
                                        onClick = {
                                            HapticUtils.tick(context)
                                            currentPage = SettingsPage.HEALTH_ACTIVITY
                                        }
                                    )
                                    SettingsHairlineDivider()
                                    SettingsLinkRow(
                                        icon = Icons.Outlined.CloudSync,
                                        badgeColor = MaterialTheme.colorScheme.primaryContainer,
                                        title = "今すぐすべてを同期",
                                        subtitle = "天気・ニュース・予定・健康データを更新",
                                        valueText = if (isRefreshingAll) "同期中…" else "実行",
                                        tag = "settings_sync_all_now",
                                        onClick = {
                                            HapticUtils.click(context)
                                            onRefreshAll()
                                        }
                                    )
                                }
                            }

                            SettingsPage.DISPLAY -> {
                                val currentThemeMode = AppThemeMode.fromKey(widgetConfig.themeMode)
                                val currentPalette = AppThemePalette.fromKey(widgetConfig.themePalette)
                                val previewDark = when (currentThemeMode) {
                                    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                                    AppThemeMode.LIGHT -> false
                                    AppThemeMode.DARK -> true
                                }
                                SettingsGroupCard(title = "配色・テーマ") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            AppThemeMode.entries.forEach { mode ->
                                                val selected = currentThemeMode == mode
                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                                    },
                                                    border = if (selected) {
                                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                                    } else {
                                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable {
                                                            HapticUtils.tick(context)
                                                            onUpdateWidgetConfig { it.copy(themeMode = mode.key) }
                                                        }
                                                        .testTag("theme_mode_${mode.key}")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = mode.label,
                                                            color = if (selected) {
                                                                MaterialTheme.colorScheme.onPrimaryContainer
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurface
                                                            },
                                                            fontSize = 13.5.sp,
                                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        FlowRow(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("theme_palette_grid"),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            AppThemePalette.entries.forEach { palette ->
                                                val selected = currentPalette == palette
                                                val swatch = remember(palette, previewDark, context) {
                                                    resolveThemeSwatchColors(context, palette, previewDark)
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier
                                                        .widthIn(min = 60.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable {
                                                            HapticUtils.click(context)
                                                            onUpdateWidgetConfig { it.copy(themePalette = palette.key) }
                                                        }
                                                        .padding(vertical = 4.dp, horizontal = 4.dp)
                                                        .testTag("theme_palette_${palette.key}")
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .then(
                                                                if (selected) {
                                                                    Modifier.border(
                                                                        width = 2.5.dp,
                                                                        color = MaterialTheme.colorScheme.primary,
                                                                        shape = CircleShape
                                                                    )
                                                                } else {
                                                                    Modifier.border(
                                                                        width = 1.dp,
                                                                        color = MaterialTheme.colorScheme.outlineVariant,
                                                                        shape = CircleShape
                                                                    )
                                                                }
                                                            )
                                                            .padding(4.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                                            // Chrome-style split pie swatch: top primary, bottom-left container, bottom-right secondary
                                                            drawArc(
                                                                color = swatch.topPrimary,
                                                                startAngle = 180f,
                                                                sweepAngle = 180f,
                                                                useCenter = true
                                                            )
                                                            drawArc(
                                                                color = swatch.bottomLeftContainer,
                                                                startAngle = 90f,
                                                                sweepAngle = 90f,
                                                                useCenter = true
                                                            )
                                                            drawArc(
                                                                color = swatch.bottomRightSecondary,
                                                                startAngle = 0f,
                                                                sweepAngle = 90f,
                                                                useCenter = true
                                                            )
                                                        }
                                                        if (selected) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(20.dp)
                                                                    .clip(CircleShape)
                                                                    .background(MaterialTheme.colorScheme.primary),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Outlined.Check,
                                                                    contentDescription = "${palette.label}を選択中",
                                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                                    modifier = Modifier.size(13.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = palette.label,
                                                        color = if (selected) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        fontSize = 11.sp,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                SettingsGroupCard(title = "表示するカード") {
                                    SettingsSwitchRow(Icons.Outlined.Schedule, MaterialTheme.colorScheme.primaryContainer, "時計", widgetConfig.showClock, "toggle_widget_clock") {
                                        onUpdateWidgetConfig { it.copy(showClock = !it.showClock) }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.Outlined.CalendarToday, MaterialTheme.colorScheme.secondaryContainer, "予定・時間割・タスク", widgetConfig.showSchedule, "toggle_widget_schedule") {
                                        onUpdateWidgetConfig { it.copy(showSchedule = !it.showSchedule) }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.Outlined.Bolt, MaterialTheme.colorScheme.tertiaryContainer, "習慣", widgetConfig.showHabits, "toggle_widget_habits") {
                                        onUpdateWidgetConfig { it.copy(showHabits = !it.showHabits) }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.AutoMirrored.Outlined.DirectionsWalk, MaterialTheme.colorScheme.primaryContainer, "アクティビティ", widgetConfig.showActivity, "toggle_widget_activity") {
                                        onUpdateWidgetConfig { it.copy(showActivity = !it.showActivity) }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.Outlined.Newspaper, MaterialTheme.colorScheme.secondaryContainer, "ニュース", widgetConfig.showNews, "toggle_widget_news") {
                                        onUpdateWidgetConfig { it.copy(showNews = !it.showNews) }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.Outlined.WbSunny, MaterialTheme.colorScheme.tertiaryContainer, "天気", widgetConfig.showWeather, "toggle_widget_weather") {
                                        onUpdateWidgetConfig { it.copy(showWeather = !it.showWeather) }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.Outlined.Flag, MaterialTheme.colorScheme.primaryContainer, "今日の目標", widgetConfig.showTodayGoals, "toggle_widget_today_goals") {
                                        onUpdateWidgetConfig { it.copy(showTodayGoals = !it.showTodayGoals) }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.Outlined.Bedtime, MaterialTheme.colorScheme.secondaryContainer, "今日の振り返り（22:00〜5:00）", widgetConfig.showReflection, "toggle_widget_reflection") {
                                        onUpdateWidgetConfig { it.copy(showReflection = !it.showReflection) }
                                    }
                                }

                                val orderedBoards = remember(widgetConfig.boardOrder) {
                                    DashboardBoard.normalizeOrder(widgetConfig.boardOrder)
                                }
                                SettingsGroupCard(title = "ボードの並び替え") {
                                    Text(
                                        text = "上下ボタンで各ボードの表示順を変更できます（縦画面は上から順、横画面は各列の中で反映）。",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                    SettingsHairlineDivider()
                                    orderedBoards.forEachIndexed { index, board ->
                                        val isVisible = when (board) {
                                            DashboardBoard.CLOCK -> widgetConfig.showClock
                                            DashboardBoard.SCHEDULE -> widgetConfig.showSchedule
                                            DashboardBoard.REFLECTION -> widgetConfig.showReflection
                                            DashboardBoard.TODAY_GOALS -> widgetConfig.showTodayGoals
                                            DashboardBoard.HABITS -> widgetConfig.showHabits
                                            DashboardBoard.ACTIVITY -> widgetConfig.showActivity
                                            DashboardBoard.NEWS -> widgetConfig.showNews
                                            DashboardBoard.WEATHER -> widgetConfig.showWeather
                                        }
                                        val boardIcon = when (board) {
                                            DashboardBoard.CLOCK -> Icons.Outlined.Schedule
                                            DashboardBoard.SCHEDULE -> Icons.Outlined.CalendarToday
                                            DashboardBoard.REFLECTION -> Icons.Outlined.Bedtime
                                            DashboardBoard.TODAY_GOALS -> Icons.Outlined.Flag
                                            DashboardBoard.HABITS -> Icons.Outlined.Bolt
                                            DashboardBoard.ACTIVITY -> Icons.AutoMirrored.Outlined.DirectionsWalk
                                            DashboardBoard.NEWS -> Icons.Outlined.Newspaper
                                            DashboardBoard.WEATHER -> Icons.Outlined.WbSunny
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 56.dp)
                                                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                                                .testTag("board_order_row_${board.key}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${index + 1}",
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Icon(
                                                imageVector = boardIcon,
                                                contentDescription = null,
                                                tint = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = board.label,
                                                    color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (!isVisible) {
                                                    Text(
                                                        text = "非表示",
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    HapticUtils.tick(context)
                                                    onUpdateWidgetConfig { cfg ->
                                                        cfg.copy(
                                                            boardOrder = DashboardBoard.moveBoard(cfg.boardOrder, index, index - 1)
                                                        )
                                                    }
                                                },
                                                enabled = index > 0,
                                                modifier = Modifier.testTag("board_move_up_${board.key}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.KeyboardArrowUp,
                                                    contentDescription = "${board.label}を上に移動",
                                                    tint = if (index > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    HapticUtils.tick(context)
                                                    onUpdateWidgetConfig { cfg ->
                                                        cfg.copy(
                                                            boardOrder = DashboardBoard.moveBoard(cfg.boardOrder, index, index + 1)
                                                        )
                                                    }
                                                },
                                                enabled = index < orderedBoards.lastIndex,
                                                modifier = Modifier.testTag("board_move_down_${board.key}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                                    contentDescription = "${board.label}を下に移動",
                                                    tint = if (index < orderedBoards.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                )
                                            }
                                        }
                                        SettingsHairlineDivider()
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .clickable {
                                                HapticUtils.click(context)
                                                onUpdateWidgetConfig { cfg ->
                                                    cfg.copy(
                                                        swapScheduleAndWeather = false,
                                                        boardOrder = DashboardBoard.DefaultOrder.map { it.key }
                                                    )
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                            .testTag("board_order_reset_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.RestartAlt,
                                            contentDescription = "初期順序に戻す",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "初期順序に戻す",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                SettingsGroupCard(title = "配置と時計の形式") {
                                    SettingsSwitchRow(Icons.Outlined.SwapHoriz, MaterialTheme.colorScheme.secondaryContainer, "左右の列を入替", widgetConfig.swapMainColumns, "swap_columns_chip") {
                                        onUpdateWidgetConfig { it.copy(swapMainColumns = !it.swapMainColumns) }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.Outlined.SwapHoriz, MaterialTheme.colorScheme.secondaryContainer, "予定と天気を入替", widgetConfig.swapScheduleAndWeather, "swap_schedule_weather_chip") {
                                        onUpdateWidgetConfig { cfg ->
                                            cfg.copy(
                                                swapScheduleAndWeather = !cfg.swapScheduleAndWeather,
                                                boardOrder = DashboardBoard.swapBoards(
                                                    cfg.boardOrder,
                                                    DashboardBoard.SCHEDULE,
                                                    DashboardBoard.WEATHER
                                                )
                                            )
                                        }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.Outlined.Schedule, MaterialTheme.colorScheme.primaryContainer, "24時間表記", widgetConfig.use24HourClock, "clock_format_chip") {
                                        onUpdateWidgetConfig { it.copy(use24HourClock = !it.use24HourClock) }
                                    }
                                    SettingsHairlineDivider()
                                    SettingsSwitchRow(Icons.Outlined.Schedule, MaterialTheme.colorScheme.tertiaryContainer, "コロンを点滅", widgetConfig.blinkColon, "settings_blink_colon") {
                                        onUpdateWidgetConfig { it.copy(blinkColon = !it.blinkColon) }
                                    }
                                }
                            }

                            SettingsPage.WEATHER_NEWS -> {
                                WeatherNewsSettingsPage(
                                    selectedCity = selectedCity,
                                    citySearchResults = citySearchResults,
                                    isSearchingCity = isSearchingCity,
                                    citySearchError = citySearchError,
                                    selectedRssUrl = selectedRssUrl,
                                    onSelectCity = onSelectCity,
                                    onSearchCities = onSearchCities,
                                    onSelectRssFeed = onSelectRssFeed
                                )
                            }

                            SettingsPage.CALENDAR_SYNC -> {
                                GoogleSyncSettingsPage(
                                    googleUser = googleUser,
                                    isSyncing = isCalendarSyncing,
                                    statusMessage = calendarStatusMessage,
                                    workerUrl = workerUrl,
                                    webClientIdOverride = webClientIdOverride,
                                    onSignInGoogle = onSignInGoogle,
                                    onAuthorizeCalendarDirectly = onAuthorizeCalendarDirectly,
                                    onSignOutGoogle = onSignOutGoogle,
                                    onSyncCalendar = onSyncCalendar,
                                    onSaveWorkerUrl = onSaveWorkerUrl,
                                    onSaveWebClientId = onSaveWebClientId
                                )
                            }

                            SettingsPage.HEALTH_ACTIVITY -> {
                                HealthActivitySettingsPage(
                                    stats = activityStats,
                                    onRequestPermission = onRequestActivityPermission,
                                    onConnectHealthConnect = onConnectHealthConnect,
                                    onRefreshHealthConnect = onRefreshHealthConnect,
                                    onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                                    onInstallHealthConnect = onInstallHealthConnect,
                                    onOpenActivityGoals = onOpenActivityGoals
                                )
                            }

                            SettingsPage.WIDGETS -> {
                                HomeWidgetsSettingsPage(
                                    leftBottomMode = leftBottomMode,
                                    onSelectLeftBottomMode = onSelectLeftBottomMode
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(36.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
internal fun SettingsIconBadge(
    icon: ImageVector,
    badgeColor: Color
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(badgeColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColorFor(badgeColor),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun SettingsLinkRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    subtitle: String = "",
    valueText: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon = icon, badgeColor = badgeColor)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (valueText.isNotBlank()) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    badgeColor: Color,
    title: String,
    checked: Boolean,
    tag: String,
    onToggle: () -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable {
                HapticUtils.tick(context)
                onToggle()
            }
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon = icon, badgeColor = badgeColor)
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = {
                HapticUtils.tick(context)
                onToggle()
            },
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline
            )
        )
    }
}

@Composable
internal fun SettingsHairlineDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        thickness = 0.8.dp,
        modifier = Modifier.padding(start = 60.dp)
    )
}
