package com.example.ui.components

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSignatureHelper
import com.example.data.HealthConnectRepository
import com.example.model.ActivityStats
import com.example.model.GoogleUserSession
import com.example.model.HealthConnectStatus
import com.example.model.LeftBottomMode
import com.example.model.RssSourcePreset
import com.example.model.WeatherCity
import com.example.model.WidgetConfig
import com.example.widget.ActivityTodayWidgetProvider
import com.example.widget.ClockWidgetProvider
import com.example.widget.DashboardAppWidgetProvider
import com.example.widget.NewsWidgetProvider
import com.example.widget.SleepWidgetProvider
import com.example.widget.TasksWidgetProvider
import com.example.widget.TimelineWidgetProvider
import com.example.widget.TimetableWidgetProvider
import com.example.widget.WeatherWidgetProvider
import com.example.widget.WeeklyStepsWidgetProvider
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun WeatherNewsSettingsPage(
    selectedCity: WeatherCity,
    citySearchResults: List<WeatherCity>,
    isSearchingCity: Boolean,
    citySearchError: String?,
    selectedRssUrl: String,
    onSelectCity: (WeatherCity) -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectRssFeed: (String) -> Unit
) {
    val context = LocalContext.current
    var cityQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_settings_drawer"),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsGroupCard(title = "天気の地域を検索") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = cityQuery,
                        onValueChange = { cityQuery = it },
                        placeholder = { Text("市区町村名で検索（例: 仙台, 渋谷）", fontSize = 14.sp) },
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
                            .size(50.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isSearchingCity) {
                                HapticUtils.tick(context)
                                onSearchCities(cityQuery)
                            }
                            .testTag("weather_city_search_button")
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
                    Text(
                        text = citySearchError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (citySearchResults.isNotEmpty()) {
                    Text(
                        text = "検索結果",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        citySearchResults.forEach { city ->
                            FilterChip(
                                selected = city.name == selectedCity.name,
                                onClick = {
                                    HapticUtils.tick(context)
                                    onSelectCity(city)
                                    cityQuery = ""
                                },
                                label = { Text(city.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                }
            }
        }

        SettingsGroupCard(title = "主な都市から選択（現在: ${selectedCity.name}）") {
            WeatherCity.Presets.forEachIndexed { idx, city ->
                val selected = city.key == selectedCity.key || city.name == selectedCity.name
                if (idx > 0) SettingsHairlineDivider()
                SettingsSelectableRow(
                    icon = Icons.Outlined.LocationOn,
                    badgeColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    iconTint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    title = city.name,
                    subtitle = String.format(Locale.JAPAN, "緯度 %.2f / 経度 %.2f", city.latitude, city.longitude),
                    selected = selected,
                    tag = "city_chip_${city.key}",
                    onClick = {
                        HapticUtils.tick(context)
                        onSelectCity(city)
                    }
                )
            }
        }

        SettingsGroupCard(title = "ニュース配信元（RSS）") {
            RssSourcePreset.Presets.forEachIndexed { idx, preset ->
                val selected = preset.feedUrl == selectedRssUrl
                if (idx > 0) SettingsHairlineDivider()
                SettingsSelectableRow(
                    icon = Icons.Outlined.Newspaper,
                    badgeColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    iconTint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    title = preset.label,
                    subtitle = preset.feedUrl.removePrefix("https://"),
                    selected = selected,
                    tag = "rss_chip_${preset.key}",
                    onClick = {
                        HapticUtils.tick(context)
                        onSelectRssFeed(preset.feedUrl)
                    }
                )
            }
        }
    }
}

@Composable
internal fun GoogleSyncSettingsPage(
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
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val appSha1 = remember(context) { AppSignatureHelper.getCurrentAppSha1(context) }
    val packageName = remember(context) { context.packageName }

    var showAdvanced by remember { mutableStateOf(false) }
    var draftWorkerUrl by remember(workerUrl) { mutableStateOf(workerUrl) }
    var draftClientId by remember(webClientIdOverride) { mutableStateOf(webClientIdOverride) }
    var copiedLabel by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_settings_drawer"),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsGroupCard(title = "アカウント") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingsIconBadge(
                    icon = Icons.Outlined.CalendarToday,
                    badgeColor = if (googleUser.isSignedIn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (googleUser.isSignedIn) {
                            googleUser.displayName.ifBlank { googleUser.email }
                        } else {
                            "未ログイン"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (googleUser.isSignedIn) {
                            googleUser.email
                        } else {
                            "Googleカレンダー・時間割・タスクを同期"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            SettingsHairlineDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            HapticUtils.click(context)
                            if (googleUser.isSignedIn) onSyncCalendar() else onSignInGoogle()
                        }
                        .testTag("google_calendar_connect_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = when {
                                isSyncing -> "同期中..."
                                googleUser.isSignedIn -> "今すぐカレンダーを同期"
                                else -> "Googleアカウントでログイン"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                if (googleUser.isSignedIn) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                HapticUtils.tick(context)
                                onSignOutGoogle()
                            }
                            .testTag("google_sign_out_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "ログアウト",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            SettingsGroupCard(title = "同期ステータス") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 20.sp
                    )
                    if (!googleUser.isSignedIn && (statusMessage.contains("エラー") || statusMessage.contains("失敗"))) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    HapticUtils.tick(context)
                                    onAuthorizeCalendarDirectly()
                                }
                                .testTag("direct_calendar_auth_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "カレンダー権限だけで接続を試す",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        SettingsGroupCard(title = "接続の詳細設定") {
            SettingsLinkRow(
                icon = Icons.Outlined.Tune,
                badgeColor = MaterialTheme.colorScheme.secondaryContainer,
                title = if (showAdvanced) "詳細設定を閉じる" else "Worker URL / OAuth / SHA-1",
                subtitle = "上級者向けの接続情報と診断コピー",
                valueText = "",
                tag = "toggle_google_advanced_settings",
                onClick = {
                    HapticUtils.tick(context)
                    showAdvanced = !showAdvanced
                }
            )
            AnimatedVisibility(visible = showAdvanced) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                        label = { Text("Google Web Client ID") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FullScreenCopyRow("パッケージ名", packageName, copiedLabel == "pkg") {
                        clipboard.setText(AnnotatedString(packageName))
                        copiedLabel = "pkg"
                    }
                    FullScreenCopyRow("SHA-1 フィンガープリント", appSha1, copiedLabel == "sha1") {
                        clipboard.setText(AnnotatedString(appSha1))
                        copiedLabel = "sha1"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onAuthorizeCalendarDirectly() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("直接認可", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    HapticUtils.click(context)
                                    onSaveWorkerUrl(draftWorkerUrl)
                                    onSaveWebClientId(draftClientId)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("接続先を保存", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HealthActivitySettingsPage(
    stats: ActivityStats,
    onRequestPermission: () -> Unit,
    onConnectHealthConnect: () -> Unit,
    onRefreshHealthConnect: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onInstallHealthConnect: () -> Unit,
    onOpenActivityGoals: () -> Unit
) {
    val context = LocalContext.current
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.JAPAN) }
    val statusText = when (stats.healthConnectStatus) {
        HealthConnectStatus.CONNECTED -> "連携中"
        HealthConnectStatus.AVAILABLE_NOT_CONNECTED -> "未連携"
        HealthConnectStatus.UPDATE_REQUIRED -> "要更新"
        HealthConnectStatus.UNAVAILABLE -> if (stats.isPermissionGranted) "端末計測" else "未設定"
    }
    val sleepText = if (stats.lastNightSleepMinutes > 0) {
        HealthConnectRepository.formatSleepDuration(stats.lastNightSleepMinutes)
    } else {
        "記録なし"
    }
    val sleepGoalText = HealthConnectRepository.formatSleepDuration(stats.sleepGoalMinutes.coerceAtLeast(60))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_settings_drawer"),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsGroupCard(title = "今日の記録と目標（$statusText）") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FullScreenGoalProgressRow(
                    icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
                    label = "歩数",
                    valueText = "${numberFmt.format(stats.steps)} / ${numberFmt.format(stats.stepsGoal)}歩",
                    progress = stats.steps.toFloat() / stats.stepsGoal.coerceAtLeast(1).toFloat(),
                    barColor = MaterialTheme.colorScheme.primary
                )
                FullScreenGoalProgressRow(
                    icon = Icons.Outlined.LocalFireDepartment,
                    label = "消費カロリー",
                    valueText = "${numberFmt.format(stats.caloriesKcal)} / ${numberFmt.format(stats.caloriesGoalKcal)} kcal",
                    progress = stats.caloriesKcal.toFloat() / stats.caloriesGoalKcal.coerceAtLeast(1).toFloat(),
                    barColor = MaterialTheme.colorScheme.tertiary
                )
                FullScreenGoalProgressRow(
                    icon = Icons.Outlined.Bolt,
                    label = "アクティブ時間",
                    valueText = "${stats.activeMinutes} / ${stats.activeMinutesGoal}分",
                    progress = stats.activeMinutes.toFloat() / stats.activeMinutesGoal.coerceAtLeast(1).toFloat(),
                    barColor = MaterialTheme.colorScheme.secondary
                )
                FullScreenGoalProgressRow(
                    icon = Icons.Outlined.Bedtime,
                    label = "昨夜の睡眠",
                    valueText = "$sleepText / 目標$sleepGoalText",
                    progress = stats.lastNightSleepMinutes.toFloat() / stats.sleepGoalMinutes.coerceAtLeast(60).toFloat(),
                    barColor = MaterialTheme.colorScheme.primary
                )
            }
            SettingsHairlineDivider()
            SettingsLinkRow(
                icon = Icons.Outlined.Tune,
                badgeColor = MaterialTheme.colorScheme.tertiaryContainer,
                title = "1日の目標値を変更",
                subtitle = "歩数・カロリー・運動時間・睡眠",
                valueText = "編集",
                tag = "open_activity_goals_button",
                onClick = {
                    HapticUtils.tick(context)
                    onOpenActivityGoals()
                }
            )
        }

        SettingsGroupCard(title = "ヘルスコネクト連携") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (stats.healthConnectStatus) {
                    HealthConnectStatus.CONNECTED -> {
                        Text(
                            text = stats.healthConnectError?.takeIf { it.isNotBlank() }
                                ?: "10分ごとに歩数・消費カロリー・運動時間・睡眠を自動同期しています。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !stats.isHealthConnectLoading) {
                                    HapticUtils.tick(context)
                                    onRefreshHealthConnect()
                                }
                                .testTag("refresh_health_connect_button")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (stats.isHealthConnectLoading) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("今すぐ同期", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    HapticUtils.tick(context)
                                    onOpenHealthConnectSettings()
                                }
                                .testTag("open_health_connect_settings_button")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("権限設定を開く", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }

                    HealthConnectStatus.AVAILABLE_NOT_CONNECTED -> {
                        Text(
                            text = stats.healthConnectError?.takeIf { it.isNotBlank() }
                                ?: "連携すると歩数・消費カロリー・運動・睡眠をまとめて自動取得できます。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    HapticUtils.click(context)
                                    onConnectHealthConnect()
                                }
                                .testTag("connect_health_connect_button")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("ヘルスコネクトと連携する", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                        if (stats.isSensorAvailable && !stats.isPermissionGranted) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        HapticUtils.tick(context)
                                        onRequestPermission()
                                    }
                                    .testTag("grant_activity_permission_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("端末の歩数計測だけ許可", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }

                    HealthConnectStatus.UPDATE_REQUIRED -> {
                        Text(
                            text = "この端末でヘルスコネクトを利用するには導入または更新が必要です。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    HapticUtils.click(context)
                                    onInstallHealthConnect()
                                }
                                .testTag("install_health_connect_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("ヘルスコネクトを導入・更新", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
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
                                    .heightIn(min = 50.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        HapticUtils.click(context)
                                        onRequestPermission()
                                    }
                                    .testTag("grant_activity_permission_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("端末の歩数計測を許可", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        } else {
                            Text(
                                text = if (stats.isSensorAvailable) "端末の歩数センサーで計測中です。" else "この端末は歩数センサー非対応です。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeWidgetsSettingsPage(
    leftBottomMode: LeftBottomMode,
    onSelectLeftBottomMode: (LeftBottomMode) -> Unit
) {
    val context = LocalContext.current
    val pinOptions: List<Triple<String, Class<*>, String>> = listOf(
        Triple("統合ダッシュボード", DashboardAppWidgetProvider::class.java, "pin_home_widget_button"),
        Triple("時計", ClockWidgetProvider::class.java, "pin_widget_clock"),
        Triple("予定（タイムライン）", TimelineWidgetProvider::class.java, "pin_widget_timeline"),
        Triple("時間割", TimetableWidgetProvider::class.java, "pin_widget_timetable"),
        Triple("タスク", TasksWidgetProvider::class.java, "pin_widget_tasks"),
        Triple("アクティビティ（今日）", ActivityTodayWidgetProvider::class.java, "pin_widget_activity_today"),
        Triple("週間歩数", WeeklyStepsWidgetProvider::class.java, "pin_widget_weekly_steps"),
        Triple("睡眠記録", SleepWidgetProvider::class.java, "pin_widget_sleep"),
        Triple("ニュース", NewsWidgetProvider::class.java, "pin_widget_news"),
        Triple("天気", WeatherWidgetProvider::class.java, "pin_widget_weather")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("widget_editor_drawer"),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SettingsGroupCard(title = "左下の初期表示タブ") {
            listOf(
                LeftBottomMode.TIMELINE to "予定（タイムライン）",
                LeftBottomMode.TIMETABLE to "時間割",
                LeftBottomMode.TASKS to "タスク"
            ).forEachIndexed { idx, (mode, label) ->
                val selected = leftBottomMode == mode
                if (idx > 0) SettingsHairlineDivider()
                SettingsSelectableRow(
                    icon = Icons.Outlined.CalendarToday,
                    badgeColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    iconTint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    title = label,
                    subtitle = "",
                    selected = selected,
                    tag = "default_left_mode_${mode.name.lowercase()}",
                    onClick = {
                        HapticUtils.tick(context)
                        onSelectLeftBottomMode(mode)
                    }
                )
            }
        }

        SettingsGroupCard(title = "ホーム画面にウィジェットを追加") {
            pinOptions.forEachIndexed { idx, (label, providerCls, tag) ->
                if (idx > 0) SettingsHairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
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
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag(tag),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SettingsIconBadge(icon = Icons.Outlined.Widgets, badgeColor = MaterialTheme.colorScheme.secondaryContainer)
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Outlined.AddCircleOutline,
                        contentDescription = "${label}を追加",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSelectableRow(
    icon: ImageVector,
    badgeColor: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    selected: Boolean,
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
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "選択中",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun FullScreenGoalProgressRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    progress: Float,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = barColor, modifier = Modifier.size(18.dp))
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}

@Composable
private fun FullScreenCopyRow(
    label: String,
    value: String,
    copied: Boolean,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(
                imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                contentDescription = "コピー",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
