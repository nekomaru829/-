package com.example.ui.components

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSignatureHelper
import com.example.model.ActivityStats
import com.example.model.DockPanel
import com.example.model.GoogleUserSession
import com.example.model.HealthConnectStatus
import com.example.model.LeftBottomMode
import com.example.model.RssSourcePreset
import com.example.model.WeatherCity
import com.example.model.WidgetConfig
import com.example.ui.theme.InterDisplayFamily
import com.example.widget.DashboardAppWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SettingsDockOverlay(
    isVisible: Boolean,
    activePanel: DockPanel,
    selectedCity: WeatherCity,
    citySearchResults: List<WeatherCity> = emptyList(),
    isSearchingCity: Boolean = false,
    citySearchError: String? = null,
    selectedRssUrl: String,
    googleUser: GoogleUserSession,
    isCalendarSyncing: Boolean,
    calendarStatusMessage: String?,
    workerUrl: String,
    webClientIdOverride: String,
    widgetConfig: WidgetConfig,
    leftBottomMode: LeftBottomMode,
    activityStats: ActivityStats = ActivityStats(),
    onClose: () -> Unit,
    onSelectPanel: (DockPanel) -> Unit,
    onSelectCity: (WeatherCity) -> Unit,
    onSearchCities: (String) -> Unit = {},
    onSelectRssFeed: (String) -> Unit,
    onSignInGoogle: () -> Unit,
    onAuthorizeCalendarDirectly: () -> Unit = {},
    onSignOutGoogle: () -> Unit,
    onSyncCalendar: () -> Unit,
    onSaveWorkerUrl: (String) -> Unit,
    onSaveWebClientId: (String) -> Unit,
    onUpdateWidgetConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onSelectLeftBottomMode: (LeftBottomMode) -> Unit,
    onRequestActivityPermission: () -> Unit = {},
    onConnectHealthConnect: () -> Unit = {},
    onRefreshHealthConnect: () -> Unit = {},
    onOpenHealthConnectSettings: () -> Unit = {},
    onInstallHealthConnect: () -> Unit = {},
    onOpenActivityGoals: () -> Unit = {},
    onOpenHabitSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Backdrop dim scrim (sibling behind dock so drawer semantics stay clean)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Floating 'x' close button with crisp rotation + spring pop
                val closeRotate = remember { Animatable(-90f) }
                LaunchedEffect(isVisible) {
                    if (isVisible) {
                        closeRotate.snapTo(-90f)
                        closeRotate.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isVisible,
                    enter = scaleIn(
                        initialScale = 0.5f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                    ) + fadeIn(tween(220)),
                    exit = scaleOut(targetScale = 0.7f) + fadeOut(tween(150))
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .padding(start = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer { rotationZ = closeRotate.value }
                                .testTag("dock_close_button")
                                .clickable(onClick = onClose),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 6.dp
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
                }

                // Expanding pill drawer above dock icons with smooth size morphing & panel transition
                AnimatedVisibility(
                    visible = activePanel != DockPanel.NONE,
                    enter = slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { it / 2 } + scaleIn(initialScale = 0.94f) + fadeIn(tween(220)),
                    exit = slideOutVertically(tween(180)) { it / 3 } + scaleOut(targetScale = 0.96f) + fadeOut(tween(150))
                ) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shadowElevation = 10.dp
                    ) {
                        AnimatedContent(
                            targetState = activePanel,
                            transitionSpec = {
                                (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 10 }) togetherWith
                                    fadeOut(tween(120))
                            },
                            label = "dock_drawer_switch"
                        ) { panel ->
                            when (panel) {
                                DockPanel.WEATHER -> WeatherSettingsDrawer(
                                    selectedCity = selectedCity,
                                    citySearchResults = citySearchResults,
                                    isSearchingCity = isSearchingCity,
                                    citySearchError = citySearchError,
                                    selectedRssUrl = selectedRssUrl,
                                    onSelectCity = onSelectCity,
                                    onSearchCities = onSearchCities,
                                    onSelectRssFeed = onSelectRssFeed
                                )

                                DockPanel.CALENDAR -> CalendarSettingsDrawer(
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

                                DockPanel.WIDGET_EDIT -> WidgetEditorDrawer(
                                    widgetConfig = widgetConfig,
                                    leftBottomMode = leftBottomMode,
                                    onUpdateWidgetConfig = onUpdateWidgetConfig,
                                    onSelectLeftBottomMode = onSelectLeftBottomMode,
                                    onOpenHabitSettings = onOpenHabitSettings
                                )

                                DockPanel.ACTIVITY -> ActivitySettingsDrawer(
                                    stats = activityStats,
                                    onRequestPermission = onRequestActivityPermission,
                                    onConnectHealthConnect = onConnectHealthConnect,
                                    onRefreshHealthConnect = onRefreshHealthConnect,
                                    onOpenHealthConnectSettings = onOpenHealthConnectSettings,
                                    onInstallHealthConnect = onInstallHealthConnect,
                                    onOpenActivityGoals = onOpenActivityGoals
                                )

                                DockPanel.NONE -> Unit
                            }
                        }
                    }
                }

                // 4 Responsive Circular Dock Buttons with staggered spring pop-up animation
                BoxWithConstraints(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                ) {
                    val isNarrowPhone = maxWidth < 420.dp
                    val circleSize: Dp = if (isNarrowPhone) 58.dp else 72.dp
                    val iconScale = if (isNarrowPhone) 30.dp else 40.dp

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top
                    ) {
                        StaggeredDockCircleButton(
                            index = 0,
                            label = if (isNarrowPhone) "天気" else "天気の設定",
                            isSelected = activePanel == DockPanel.WEATHER,
                            circleSize = circleSize,
                            testTag = "dock_weather_button",
                            onClick = {
                                HapticUtils.tick(context)
                                onSelectPanel(DockPanel.WEATHER)
                            }
                        ) {
                            DockWeatherLineIcon(tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(iconScale))
                        }

                        StaggeredDockCircleButton(
                            index = 1,
                            label = if (isNarrowPhone) "カレンダー" else "カレンダー設定",
                            isSelected = activePanel == DockPanel.CALENDAR,
                            circleSize = circleSize,
                            testTag = "dock_calendar_button",
                            onClick = {
                                HapticUtils.tick(context)
                                onSelectPanel(DockPanel.CALENDAR)
                            }
                        ) {
                            DockCalendarLineIcon(
                                tint = MaterialTheme.colorScheme.onSurface,
                                backgroundFill = if (activePanel == DockPanel.CALENDAR) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier.size(iconScale + 2.dp)
                            )
                        }

                        StaggeredDockCircleButton(
                            index = 2,
                            label = if (isNarrowPhone) "健康" else "アクティビティ",
                            isSelected = activePanel == DockPanel.ACTIVITY,
                            circleSize = circleSize,
                            testTag = "dock_activity_button",
                            onClick = {
                                HapticUtils.tick(context)
                                onSelectPanel(DockPanel.ACTIVITY)
                            }
                        ) {
                            DockHealthLineIcon(
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(iconScale)
                            )
                        }

                        StaggeredDockCircleButton(
                            index = 3,
                            label = if (isNarrowPhone) "編集" else "ウィジェット編集",
                            isSelected = activePanel == DockPanel.WIDGET_EDIT,
                            circleSize = circleSize,
                            testTag = "dock_widget_edit_button",
                            onClick = {
                                HapticUtils.tick(context)
                                onSelectPanel(DockPanel.WIDGET_EDIT)
                            }
                        ) {
                            DockWidgetEditLineIcon(tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(iconScale - 2.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaggeredDockCircleButton(
    index: Int,
    label: String,
    isSelected: Boolean,
    circleSize: Dp,
    testTag: String,
    onClick: () -> Unit,
    iconContent: @Composable () -> Unit
) {
    val offsetY = remember { Animatable(80f) }
    val scale = remember { Animatable(0.6f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(index * 45L)
        launch {
            alpha.animateTo(1f, tween(180))
        }
        launch {
            offsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer {
                translationY = offsetY.value
                scaleX = scale.value * (if (isSelected) 1.07f else 1f)
                scaleY = scale.value * (if (isSelected) 1.07f else 1f)
                this.alpha = alpha.value
            }
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Surface(
            modifier = Modifier.size(circleSize),
            shape = CircleShape,
            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                if (isSelected) 2.2.dp else 1.2.dp,
                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            ),
            shadowElevation = if (isSelected) 9.dp else 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                iconContent()
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 1.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 11.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
internal fun WeatherSettingsDrawer(
    selectedCity: WeatherCity,
    citySearchResults: List<WeatherCity>,
    isSearchingCity: Boolean,
    citySearchError: String?,
    selectedRssUrl: String,
    onSelectCity: (WeatherCity) -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectRssFeed: (String) -> Unit
) {
    var cityQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("weather_settings_drawer")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "天気の地域",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "現在: ${selectedCity.name}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Live city search input (Open-Meteo Geocoding)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = cityQuery,
                onValueChange = { cityQuery = it },
                placeholder = { Text("市区町村名で検索（例: 仙台, 渋谷）", fontSize = 13.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchCities(cityQuery) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("weather_city_search_input")
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("weather_city_search_button")
                    .clickable(enabled = !isSearchingCity) { onSearchCities(cityQuery) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isSearchingCity) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "地域を検索",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (!citySearchError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = citySearchError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (citySearchResults.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                citySearchResults.forEach { city ->
                    FilterChip(
                        selected = city.name == selectedCity.name,
                        onClick = {
                            onSelectCity(city)
                            cityQuery = ""
                        },
                        label = { Text(city.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WeatherCity.Presets.forEach { city ->
                val selected = city.key == selectedCity.key || city.name == selectedCity.name
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCity(city) },
                    label = { Text(city.name) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.testTag("city_chip_${city.key}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "ニュースRSSソース",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RssSourcePreset.Presets.forEach { preset ->
                val selected = preset.feedUrl == selectedRssUrl
                FilterChip(
                    selected = selected,
                    onClick = { onSelectRssFeed(preset.feedUrl) },
                    label = { Text(preset.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.testTag("rss_chip_${preset.key}")
                )
            }
        }
    }
}

@Composable
internal fun CalendarSettingsDrawer(
    googleUser: GoogleUserSession,
    isSyncing: Boolean,
    statusMessage: String?,
    workerUrl: String,
    webClientIdOverride: String,
    onSignInGoogle: () -> Unit,
    onAuthorizeCalendarDirectly: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onSyncCalendar: () -> Unit,
    onSaveWorkerUrl: (String) -> Unit,
    onSaveWebClientId: (String) -> Unit
) {
    var showAdvanced by remember { mutableStateOf(false) }
    var draftWorkerUrl by remember(workerUrl) { mutableStateOf(workerUrl) }
    var draftClientId by remember(webClientIdOverride) { mutableStateOf(webClientIdOverride) }
    var copiedLabel by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val appSha1 = remember(context) { AppSignatureHelper.getCurrentAppSha1(context) }
    val packageName = remember(context) { context.packageName }

    Column(
        modifier = Modifier
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .testTag("calendar_settings_drawer")
    ) {
        Text(
            text = "Google カレンダーとの連携",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("google_calendar_connect_pill")
                .clickable(onClick = {
                    if (googleUser.isSignedIn) onSyncCalendar() else onSignInGoogle()
                }),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        isSyncing -> "同期中..."
                        googleUser.isSignedIn -> googleUser.email
                        else -> "Googleアカウントでログイン"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (googleUser.isSignedIn) {
                    IconButton(onClick = onSyncCalendar) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "再同期",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Show one-tap copyable SHA-1 & package name right when Error 8 / 10 happens
            if (statusMessage.contains("SHA-1") ||
                statusMessage.contains("エラー8") ||
                statusMessage.contains("エラー10") ||
                statusMessage.contains("UNREGISTERED", ignoreCase = true)
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                AppSha1CopyBox(
                    packageName = packageName,
                    sha1 = appSha1,
                    webClientId = webClientIdOverride,
                    copiedLabel = copiedLabel,
                    onCopy = { label, value ->
                        clipboard.setText(AnnotatedString(value))
                        copiedLabel = label
                    }
                )
            }

            if (!googleUser.isSignedIn &&
                (statusMessage.contains("エラー") || statusMessage.contains("失敗"))
            ) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("direct_calendar_auth_button")
                        .clickable(onClick = onAuthorizeCalendarDirectly)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    ) {
                        Text(
                            text = "カレンダー権限だけで接続を試す",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (showAdvanced) "詳細設定を閉じる" else "Cloudflare Worker / OAuth設定",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
            )
            if (googleUser.isSignedIn) {
                Text(
                    text = "ログアウト",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .testTag("google_sign_out_button")
                        .clickable(onClick = onSignOutGoogle)
                        .padding(vertical = 8.dp, horizontal = 8.dp)
                )
            }
        }

        AnimatedVisibility(visible = showAdvanced) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draftWorkerUrl,
                    onValueChange = { draftWorkerUrl = it },
                    label = { Text("Cloudflare Worker URL") },
                    placeholder = { Text("https://dash-board-worker.workers.dev") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draftClientId,
                    onValueChange = { draftClientId = it },
                    label = { Text("Google Web Client ID (Secrets未設定時)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                AppSha1CopyBox(
                    packageName = packageName,
                    sha1 = appSha1,
                    webClientId = webClientIdOverride,
                    copiedLabel = copiedLabel,
                    onCopy = { label, value ->
                        clipboard.setText(AnnotatedString(value))
                        copiedLabel = label
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(onClick = onAuthorizeCalendarDirectly)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = "直接カレンダー認可",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .height(48.dp)
                            .clickable {
                                onSaveWorkerUrl(draftWorkerUrl)
                                onSaveWebClientId(draftClientId)
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        ) {
                            Text(
                                text = "接続先を保存",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WidgetEditorDrawer(
    widgetConfig: WidgetConfig,
    leftBottomMode: LeftBottomMode,
    onUpdateWidgetConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onSelectLeftBottomMode: (LeftBottomMode) -> Unit,
    onOpenHabitSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .testTag("widget_editor_drawer"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ウィジェット編集",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "画面とホームをまとめて調整",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Section 1: Card visibility in a clean 2-column grid (zero horizontal overflow)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "表示するカード",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetToggleCard(
                        icon = Icons.Outlined.Schedule,
                        label = "時計",
                        visible = widgetConfig.showClock,
                        tag = "toggle_widget_clock",
                        onToggle = {
                            HapticUtils.tick(context)
                            onUpdateWidgetConfig { it.copy(showClock = !it.showClock) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    WidgetToggleCard(
                        icon = Icons.Outlined.CalendarToday,
                        label = "予定・時間割",
                        visible = widgetConfig.showSchedule,
                        tag = "toggle_widget_schedule",
                        onToggle = {
                            HapticUtils.tick(context)
                            onUpdateWidgetConfig { it.copy(showSchedule = !it.showSchedule) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetToggleCard(
                        icon = Icons.Outlined.Newspaper,
                        label = "ニュース",
                        visible = widgetConfig.showNews,
                        tag = "toggle_widget_news",
                        onToggle = {
                            HapticUtils.tick(context)
                            onUpdateWidgetConfig { it.copy(showNews = !it.showNews) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    WidgetToggleCard(
                        icon = Icons.Outlined.WbSunny,
                        label = "天気",
                        visible = widgetConfig.showWeather,
                        tag = "toggle_widget_weather",
                        onToggle = {
                            HapticUtils.tick(context)
                            onUpdateWidgetConfig { it.copy(showWeather = !it.showWeather) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetToggleCard(
                        icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                        label = "アクティビティ",
                        visible = widgetConfig.showActivity,
                        tag = "toggle_widget_activity",
                        onToggle = {
                            HapticUtils.tick(context)
                            onUpdateWidgetConfig { it.copy(showActivity = !it.showActivity) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    WidgetToggleCard(
                        icon = Icons.Outlined.Bolt,
                        label = "習慣",
                        visible = widgetConfig.showHabits,
                        tag = "toggle_widget_habits",
                        onToggle = {
                            HapticUtils.tick(context)
                            onUpdateWidgetConfig { it.copy(showHabits = !it.showHabits) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("drawer_open_habit_settings_button")
                        .clickable {
                            HapticUtils.click(context)
                            onOpenHabitSettings()
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                        Text(
                            text = "習慣・AI設定を開く",
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Section 2: Layout swap & Clock format
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "レイアウトと時計",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetActionPill(
                        label = "左右入替",
                        active = widgetConfig.swapMainColumns,
                        icon = Icons.Outlined.SwapHoriz,
                        tag = "swap_columns_chip",
                        onClick = {
                            HapticUtils.tick(context)
                            onUpdateWidgetConfig { it.copy(swapMainColumns = !it.swapMainColumns) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    WidgetActionPill(
                        label = "予定・天気入替",
                        active = widgetConfig.swapScheduleAndWeather,
                        icon = Icons.Outlined.SwapHoriz,
                        tag = "swap_schedule_weather_chip",
                        onClick = {
                            HapticUtils.tick(context)
                            onUpdateWidgetConfig { it.copy(swapScheduleAndWeather = !it.swapScheduleAndWeather) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "時刻表記",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                HapticUtils.tick(context)
                                onUpdateWidgetConfig { it.copy(use24HourClock = !it.use24HourClock) }
                            }
                            .testTag("clock_format_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = if (widgetConfig.use24HourClock) "24時間制" else "12時間制",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "コロン点滅",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "時計の「:」を1秒ごとに点滅",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = widgetConfig.blinkColon,
                        onCheckedChange = { checked ->
                            HapticUtils.tick(context)
                            onUpdateWidgetConfig { it.copy(blinkColon = checked) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        // Section 3: Full-width segmented selector for left-bottom card mode
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "左下のカード切替",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        LeftBottomMode.TIMELINE to "予定",
                        LeftBottomMode.TIMETABLE to "時間割",
                        LeftBottomMode.TASKS to "タスク"
                    ).forEach { (m, label) ->
                        val selected = leftBottomMode == m
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    HapticUtils.tick(context)
                                    onSelectLeftBottomMode(m)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 4: Home Screen Widget pin picker (all 10 widgets)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "ホーム画面にウィジェットを追加",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            val pinOptions: List<Triple<String, Class<*>, String>> = listOf(
                Triple("統合", DashboardAppWidgetProvider::class.java, "pin_home_widget_button"),
                Triple("時計", com.example.widget.ClockWidgetProvider::class.java, "pin_widget_clock"),
                Triple("予定（タイムライン）", com.example.widget.TimelineWidgetProvider::class.java, "pin_widget_timeline"),
                Triple("時間割", com.example.widget.TimetableWidgetProvider::class.java, "pin_widget_timetable"),
                Triple("タスク", com.example.widget.TasksWidgetProvider::class.java, "pin_widget_tasks"),
                Triple("アクティビティ（今日）", com.example.widget.ActivityTodayWidgetProvider::class.java, "pin_widget_activity_today"),
                Triple("週間歩数", com.example.widget.WeeklyStepsWidgetProvider::class.java, "pin_widget_weekly_steps"),
                Triple("睡眠記録", com.example.widget.SleepWidgetProvider::class.java, "pin_widget_sleep"),
                Triple("ニュース", com.example.widget.NewsWidgetProvider::class.java, "pin_widget_news"),
                Triple("天気", com.example.widget.WeatherWidgetProvider::class.java, "pin_widget_weather")
            )
            pinOptions.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { (label, providerCls, tag) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    HapticUtils.click(context)
                                    val fallbackMsg = "ホーム画面を長押し → ウィジェット → Dash board から「$label」を追加してください"
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        val mgr = AppWidgetManager.getInstance(context)
                                        val provider = ComponentName(context, providerCls)
                                        val ok = if (mgr.isRequestPinAppWidgetSupported) {
                                            mgr.requestPinAppWidget(provider, null, null)
                                        } else false
                                        if (!ok) {
                                            Toast.makeText(context, fallbackMsg, Toast.LENGTH_LONG).show()
                                        }
                                    } else {
                                        Toast.makeText(context, fallbackMsg, Toast.LENGTH_LONG).show()
                                    }
                                }
                                .testTag(tag)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Widgets,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetToggleCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    visible: Boolean,
    tag: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (visible) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (visible) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (visible) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (visible) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (visible) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "表示中",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun WidgetActionPill(
    label: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ActivitySettingsDrawer(
    stats: ActivityStats,
    onRequestPermission: () -> Unit,
    onConnectHealthConnect: () -> Unit,
    onRefreshHealthConnect: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onInstallHealthConnect: () -> Unit,
    onOpenActivityGoals: () -> Unit
) {
    val context = LocalContext.current
    val numberFmt = remember { java.text.NumberFormat.getNumberInstance(java.util.Locale.JAPAN) }
    val statusText = when (stats.healthConnectStatus) {
        HealthConnectStatus.CONNECTED -> "連携中"
        HealthConnectStatus.AVAILABLE_NOT_CONNECTED -> "未連携"
        HealthConnectStatus.UPDATE_REQUIRED -> "要更新"
        HealthConnectStatus.UNAVAILABLE -> if (stats.isPermissionGranted) "端末計測" else "未設定"
    }
    val sleepText = if (stats.lastNightSleepMinutes > 0) {
        com.example.data.HealthConnectRepository.formatSleepDuration(stats.lastNightSleepMinutes)
    } else {
        "記録なし"
    }
    val sleepGoalText = com.example.data.HealthConnectRepository.formatSleepDuration(
        stats.sleepGoalMinutes.coerceAtLeast(60)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .testTag("activity_settings_drawer"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "アクティビティ設定",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = if (stats.healthConnectStatus == HealthConnectStatus.CONNECTED) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (stats.healthConnectStatus == HealthConnectStatus.CONNECTED) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Live snapshot card showing current values vs daily goals
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "今日の記録と目標",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ActivityMiniGoalBar(
                    icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                    label = "歩数",
                    valueText = "${numberFmt.format(stats.steps)} / ${numberFmt.format(stats.stepsGoal)}歩",
                    progress = stats.steps.toFloat() / stats.stepsGoal.coerceAtLeast(1).toFloat(),
                    barColor = MaterialTheme.colorScheme.primary
                )
                ActivityMiniGoalBar(
                    icon = Icons.Outlined.LocalFireDepartment,
                    label = "カロリー",
                    valueText = "${numberFmt.format(stats.caloriesKcal)} / ${numberFmt.format(stats.caloriesGoalKcal)} kcal",
                    progress = stats.caloriesKcal.toFloat() / stats.caloriesGoalKcal.coerceAtLeast(1).toFloat(),
                    barColor = MaterialTheme.colorScheme.tertiary
                )
                ActivityMiniGoalBar(
                    icon = Icons.Outlined.Bolt,
                    label = "アクティブ",
                    valueText = "${stats.activeMinutes} / ${stats.activeMinutesGoal}分",
                    progress = stats.activeMinutes.toFloat() / stats.activeMinutesGoal.coerceAtLeast(1).toFloat(),
                    barColor = MaterialTheme.colorScheme.secondary
                )
                ActivityMiniGoalBar(
                    icon = Icons.Outlined.Bedtime,
                    label = "昨夜の睡眠",
                    valueText = "$sleepText / 目標$sleepGoalText",
                    progress = stats.lastNightSleepMinutes.toFloat() / stats.sleepGoalMinutes.coerceAtLeast(60).toFloat(),
                    barColor = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Data source / Health Connect controls card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "ヘルスコネクト連携",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (stats.healthConnectStatus) {
                    HealthConnectStatus.CONNECTED -> {
                        Text(
                            text = stats.healthConnectError?.takeIf { it.isNotBlank() }
                                ?: "10分ごとに歩数・消費カロリー・運動時間・睡眠を自動同期しています",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = !stats.isHealthConnectLoading) {
                                        HapticUtils.tick(context)
                                        onRefreshHealthConnect()
                                    }
                                    .testTag("refresh_health_connect_button")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (stats.isHealthConnectLoading) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = "同期",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text("今すぐ同期", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        HapticUtils.tick(context)
                                        onOpenHealthConnectSettings()
                                    }
                                    .testTag("open_health_connect_settings_button")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "設定",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("権限設定", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }

                    HealthConnectStatus.AVAILABLE_NOT_CONNECTED -> {
                        Text(
                            text = stats.healthConnectError?.takeIf { it.isNotBlank() }
                                ?: "連携すると歩数・消費カロリー・運動・睡眠をまとめて自動取得できます",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        HapticUtils.click(context)
                                        onConnectHealthConnect()
                                    }
                                    .testTag("connect_health_connect_button")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("連携する", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                            if (stats.isSensorAvailable && !stats.isPermissionGranted) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            HapticUtils.tick(context)
                                            onRequestPermission()
                                        }
                                        .testTag("grant_activity_permission_button")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        Text("端末計測", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }

                    HealthConnectStatus.UPDATE_REQUIRED -> {
                        Text(
                            text = "この端末でヘルスコネクトを利用するには導入または更新が必要です",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    HapticUtils.click(context)
                                    onInstallHealthConnect()
                                }
                                .testTag("install_health_connect_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "ヘルスコネクトを導入・更新",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    HealthConnectStatus.UNAVAILABLE -> {
                        if (stats.isSensorAvailable && !stats.isPermissionGranted) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        HapticUtils.click(context)
                                        onRequestPermission()
                                    }
                                    .testTag("grant_activity_permission_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("端末の歩数計測を許可", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        } else {
                            Text(
                                text = if (stats.isSensorAvailable) "端末の歩数センサーで計測中" else "この端末は歩数センサー非対応です",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Goal dial editor button
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(50))
                .clickable {
                    HapticUtils.tick(context)
                    onOpenActivityGoals()
                }
                .testTag("dock_edit_activity_goals_button")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "1日の目標を変更（ダイヤル）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun ActivityMiniGoalBar(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    valueText: String,
    progress: Float,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}

@Composable
private fun AppSha1CopyBox(
    packageName: String,
    sha1: String,
    webClientId: String = "",
    copiedLabel: String?,
    onCopy: (label: String, value: String) -> Unit
) {
    val webProjectNum = webClientId.substringBefore("-", missingDelimiterValue = "")
        .takeIf { it.isNotBlank() && it.all(Char::isDigit) }
    val webClientPreview = webClientId.substringBefore(".apps.googleusercontent.com")
        .takeIf { it.isNotBlank() }
        ?.let { id -> if (id.length > 22) "${id.take(22)}…" else id }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_sha1_copy_box")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "パッケージ名: $packageName",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!webProjectNum.isNullOrBlank()) {
                Text(
                    text = "今のWeb用ID: ${webClientPreview ?: webProjectNum}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2
                )
            }
            if (sha1.isNotBlank()) {
                Text(
                    text = "SHA-1: $sha1",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (sha1.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("copy_sha1_button")
                            .clickable { onCopy("SHA-1をコピーしました", sha1) }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = "SHA-1をコピー",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("copy_package_button")
                        .clickable { onCopy("パッケージ名をコピーしました", packageName) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = "IDをコピー",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            if (!copiedLabel.isNullOrBlank()) {
                Text(
                    text = copiedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

