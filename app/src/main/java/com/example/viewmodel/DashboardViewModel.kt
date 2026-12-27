package com.example.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.IntentSender
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActivityTracker
import com.example.data.CalendarSyncPayload
import com.example.data.DashboardFirestoreRepository
import com.example.data.DashboardNetworkRepository
import com.example.data.GoogleAuthManager
import com.example.data.GoogleAuthOutcome
import com.example.data.GoogleScopeAuthOutcome
import com.example.data.HabitAiRepository
import com.example.data.HabitAiService
import com.example.data.HealthConnectRepository
import com.example.data.PlaceholderHabitAiService
import com.example.data.PreferencesRepository
import com.example.data.RawCalendarEvent
import com.example.data.ScreenTimeHelper
import com.example.data.StepTrackerSnapshot
import com.example.data.TimetableParser
import com.example.widget.WidgetSyncScheduler
import com.example.model.ActiveHabitSession
import com.example.model.ActivityStats
import com.example.model.AlarmConfig
import com.example.model.DailyReflectionState
import com.example.model.DashboardUiState
import com.example.model.DockPanel
import com.example.model.GoogleUserSession
import com.example.model.HabitAiStreamStatus
import com.example.model.HabitConfig
import com.example.model.HabitContextConfig
import com.example.model.HabitStep
import com.example.model.HealthConnectStatus
import com.example.model.LeftBottomMode
import com.example.model.NewsArticle
import com.example.model.ReflectionMood
import com.example.model.TodayGoalItem
import com.example.model.TodayGoalsState
import com.example.model.TodoTask
import com.example.model.WeatherCity
import com.example.model.WidgetConfig
import com.example.ui.components.resolveReflectionDate
import com.example.widget.DashboardAppWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DashboardViewModel @JvmOverloads constructor(
    application: Application,
    private val prefsRepo: PreferencesRepository = PreferencesRepository(application),
    private val networkRepo: DashboardNetworkRepository = DashboardNetworkRepository(),
    private val authManager: GoogleAuthManager = GoogleAuthManager(application),
    private val startBackgroundLoops: Boolean = true
) : AndroidViewModel(application) {

    private val tokyoZone = ZoneId.of("Asia/Tokyo")

    private val _uiState = MutableStateFlow(createInitialUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _pendingAuthResolution = MutableSharedFlow<IntentSender>(extraBufferCapacity = 1)
    val pendingAuthResolution: SharedFlow<IntentSender> = _pendingAuthResolution.asSharedFlow()

    private var isActivityPermissionGranted: Boolean = false
    private var lastSensorSnapshot: StepTrackerSnapshot = StepTrackerSnapshot("", -1L, 0, 0, 0L)
    private var lastSyncEpochMs: Long = 0L

    // Firebase setup was declined; keep Firestore disabled and route AI through placeholder implementation.
    private val firestoreRepo: DashboardFirestoreRepository? = null

    private val habitAiRepo: HabitAiService by lazy {
        HabitAiRepository(PlaceholderHabitAiService())
    }

    private var habitAiJob: Job? = null
    private var reflectionJob: Job? = null
    private var todayGoalsJob: Job? = null
    private var hasRestoredReflection: Boolean = false
    private var hasRestoredTodayGoals: Boolean = false
    private var lastAutoArrangedDateIso: String = ""

    private var hasAttemptedStartupSilentAuth: Boolean = false

    val healthConnectRepo = HealthConnectRepository(application)

    private val activityTracker = ActivityTracker(application) { snapshot ->
        handleStepSnapshotUpdated(snapshot)
    }

    private fun todayDateKey(): String = ZonedDateTime.now(tokyoZone).toLocalDate().toString()

    private fun handleStepSnapshotUpdated(snapshot: StepTrackerSnapshot) {
        lastSensorSnapshot = snapshot
        val calories = ActivityTracker.estimateCaloriesKcal(snapshot.todaySteps)
        _uiState.update { state ->
            // Do not overwrite live Health Connect readings with sensor totals when connected
            if (state.activityStats.healthConnectStatus == HealthConnectStatus.CONNECTED) {
                state
            } else {
                state.copy(
                    activityStats = state.activityStats.copy(
                        steps = snapshot.todaySteps,
                        caloriesKcal = calories,
                        activeMinutes = snapshot.todayActiveMinutes,
                        isSensorAvailable = activityTracker.hasStepSensor,
                        isPermissionGranted = isActivityPermissionGranted
                    )
                )
            }
        }
        viewModelScope.launch {
            prefsRepo.saveStepSnapshot(snapshot)
        }
    }

    fun onActivityPermissionChanged(granted: Boolean) {
        isActivityPermissionGranted = granted
        _uiState.update { state ->
            state.copy(
                activityStats = state.activityStats.copy(
                    isPermissionGranted = granted,
                    isSensorAvailable = activityTracker.hasStepSensor
                )
            )
        }
        if (startBackgroundLoops && granted && activityTracker.hasStepSensor) {
            activityTracker.startListening()
        } else {
            activityTracker.stopListening()
        }
    }

    fun refreshHealthConnect(): Job = viewModelScope.launch {
        val status = healthConnectRepo.resolveConnectionStatus()
            if (status != HealthConnectStatus.CONNECTED) {
                _uiState.update { state ->
                    state.copy(
                        activityStats = state.activityStats.copy(
                            healthConnectStatus = status,
                            isHealthConnectLoading = false,
                            healthConnectError = null,
                            sourceLabel = if (isActivityPermissionGranted && activityTracker.hasStepSensor) "端末センサー" else ""
                        )
                    )
                }
                return@launch
            }

            _uiState.update { state ->
                state.copy(
                    activityStats = state.activityStats.copy(
                        healthConnectStatus = HealthConnectStatus.CONNECTED,
                        isHealthConnectLoading = true,
                        healthConnectError = null
                    )
                )
            }

            val result = runCatching { healthConnectRepo.readTodaySummary(tokyoZone) }
            val summary = result.getOrNull()
            if (summary != null) {
                val mergedSteps = if (summary.hasStepsPermission) summary.steps else lastSensorSnapshot.todaySteps
                val mergedCalories = if (summary.hasCaloriesPermission) {
                    summary.caloriesKcal
                } else {
                    ActivityTracker.estimateCaloriesKcal(mergedSteps)
                }
                val mergedActiveMinutes = HealthConnectRepository.resolveActiveMinutes(
                    healthConnectExerciseMinutes = summary.activeMinutes,
                    hasExercisePermission = summary.hasExercisePermission,
                    sensorActiveMinutes = lastSensorSnapshot.todayActiveMinutes
                )
                _uiState.update { state ->
                    state.copy(
                        activityStats = state.activityStats.copy(
                            steps = mergedSteps,
                            caloriesKcal = mergedCalories,
                            activeMinutes = mergedActiveMinutes,
                            weeklySteps = summary.weeklySteps,
                            lastNightSleepMinutes = summary.lastNightSleepMinutes,
                            lastNightSleepDetail = summary.lastNightSleepDetail,
                            hasSleepPermission = summary.hasSleepPermission,
                            healthConnectStatus = HealthConnectStatus.CONNECTED,
                            isHealthConnectLoading = false,
                            healthConnectError = null,
                            sourceLabel = "ヘルスコネクト"
                        )
                    )
                }
                syncHomeScreenWidget()
            } else {
                _uiState.update { state ->
                    state.copy(
                        activityStats = state.activityStats.copy(
                            healthConnectStatus = HealthConnectStatus.AVAILABLE_NOT_CONNECTED,
                            isHealthConnectLoading = false,
                            healthConnectError = "ヘルスコネクトの権限を確認してください"
                        )
                    )
                }
        }
    }

    fun onHealthConnectPermissionsResult(grantedPermissions: Set<String>) {
        if (grantedPermissions.any { it in HealthConnectRepository.REQUIRED_PERMISSIONS }) {
            refreshHealthConnect()
        } else {
            val availability = healthConnectRepo.getAvailabilityStatus()
            _uiState.update { state ->
                state.copy(
                    activityStats = state.activityStats.copy(
                        healthConnectStatus = availability,
                        isHealthConnectLoading = false,
                        healthConnectError = "連携が許可されませんでした"
                    )
                )
            }
        }
    }

    override fun onCleared() {
        activityTracker.stopListening()
        super.onCleared()
    }

    private fun createInitialUiState(): DashboardUiState {
        val now = ZonedDateTime.now(tokyoZone)
        val weekday = when (now.dayOfWeek) {
            DayOfWeek.MONDAY -> "月"
            DayOfWeek.TUESDAY -> "火"
            DayOfWeek.WEDNESDAY -> "水"
            DayOfWeek.THURSDAY -> "木"
            DayOfWeek.FRIDAY -> "金"
            DayOfWeek.SATURDAY -> "土"
            DayOfWeek.SUNDAY -> "日"
            else -> ""
        }
        return DashboardUiState(
            dateText = "${now.monthValue}/${now.dayOfMonth}",
            weekdayText = weekday,
            hourText = String.format("%02d", now.hour),
            minuteText = String.format("%02d", now.minute),
            currentMinutesOfDay = now.hour * 60 + now.minute,
            alarmConfig = AlarmConfig(
                month = now.monthValue,
                day = now.dayOfMonth,
                hour = now.hour,
                minute = now.minute,
                enabled = false
            )
        )
    }

    init {
        observePreferences()
        if (startBackgroundLoops) {
            WidgetSyncScheduler.schedule(application)
            startClockTicker()
            refreshWeather()
            refreshNews()
            lastSyncEpochMs = System.currentTimeMillis()
            startAutoSyncTicker()
        }
    }

    fun refreshAll() {
        if (!startBackgroundLoops || _uiState.value.isRefreshingAll) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingAll = true) }
            try {
                lastSyncEpochMs = System.currentTimeMillis()
                refreshScreenTime()
                val weatherJob = refreshWeather()
                val newsJob = refreshNews()
                val healthJob = refreshHealthConnect()
                val calendarJob = launch {
                    syncCalendarAndTasksSuspend(allowSilentRetry = true)
                }
                listOf(weatherJob, newsJob, healthJob, calendarJob).joinAll()
            } finally {
                _uiState.update { it.copy(isRefreshingAll = false) }
            }
        }
    }

    fun refreshStaleDataIfNeeded() {
        if (!startBackgroundLoops) return
        refreshScreenTime()
        val now = System.currentTimeMillis()
        if (lastSyncEpochMs == 0L || (now - lastSyncEpochMs) >= AUTO_SYNC_INTERVAL_MS) {
            lastSyncEpochMs = now
            refreshWeather()
            refreshNews()
            syncCalendarAndTasks()
        } else if (_uiState.value.googleUser.isSignedIn && _uiState.value.googleUser.accessToken.isBlank()) {
            syncCalendarAndTasks()
        }
    }

    private fun startAutoSyncTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(AUTO_SYNC_INTERVAL_MS)
                lastSyncEpochMs = System.currentTimeMillis()
                refreshWeather()
                refreshNews()
                refreshHealthConnect()
                refreshScreenTime()
                if (_uiState.value.googleUser.isSignedIn || _uiState.value.googleUser.accessToken.isNotBlank()) {
                    syncCalendarAndTasks()
                }
            }
        }
    }

    fun saveActivityGoals(
        stepsGoal: Int,
        caloriesGoalKcal: Int,
        activeMinutesGoal: Int,
        sleepGoalMinutes: Int = 420
    ) {
        val safeSteps = stepsGoal.coerceIn(500, 100_000)
        val safeCalories = caloriesGoalKcal.coerceIn(50, 10_000)
        val safeActive = activeMinutesGoal.coerceIn(5, 600)
        val safeSleep = sleepGoalMinutes.coerceIn(180, 720)
        _uiState.update { state ->
            state.copy(
                activityStats = state.activityStats.copy(
                    stepsGoal = safeSteps,
                    caloriesGoalKcal = safeCalories,
                    activeMinutesGoal = safeActive,
                    sleepGoalMinutes = safeSleep
                )
            )
        }
        syncHomeScreenWidget()
        viewModelScope.launch {
            prefsRepo.saveActivityGoals(safeSteps, safeCalories, safeActive, safeSleep)
            syncPreferencesToFirestore()
        }
    }

    private fun syncHomeScreenWidget() {
        runCatching {
            DashboardAppWidgetProvider.updateAllWidgets(getApplication(), _uiState.value)
        }
    }

    companion object {
        const val AUTO_SYNC_INTERVAL_MS = 10L * 60L * 1000L // 10 minutes
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { stored ->
                val city = WeatherCity(
                    key = stored.cityKey,
                    name = stored.cityName,
                    latitude = stored.cityLat,
                    longitude = stored.cityLon
                )
                val cityChanged = city.key != _uiState.value.selectedCity.key ||
                    city.name != _uiState.value.selectedCity.name ||
                    city.latitude != _uiState.value.selectedCity.latitude ||
                    city.longitude != _uiState.value.selectedCity.longitude
                val rssChanged = stored.rssUrl != _uiState.value.selectedRssUrl

                val todayKey = todayDateKey()
                val restoredSteps = if (stored.stepSnapshot.dateKey == todayKey) {
                    stored.stepSnapshot
                } else {
                    StepTrackerSnapshot(todayKey, -1L, 0, 0, 0L)
                }
                lastSensorSnapshot = restoredSteps
                activityTracker.restoreSnapshot(restoredSteps, ::todayDateKey)

                val logicalRefDateIso = resolveReflectionDate(ZonedDateTime.now(tokyoZone)).toString()
                val restoredReflection = if (stored.dailyReflection.reflectionDateIso == logicalRefDateIso) {
                    stored.dailyReflection
                } else {
                    DailyReflectionState(reflectionDateIso = logicalRefDateIso)
                }

                _uiState.update { state ->
                    val useHealthConnect = state.activityStats.healthConnectStatus == HealthConnectStatus.CONNECTED
                    state.copy(
                        selectedCity = city,
                        selectedRssUrl = stored.rssUrl,
                        workerUrl = stored.workerUrl,
                        webClientIdOverride = stored.webClientIdOverride,
                        widgetConfig = stored.widgetConfig,
                        habitConfig = stored.habitConfig,
                        alarmConfig = stored.alarmConfig,
                        dailyReflection = if (!hasRestoredReflection) restoredReflection else state.dailyReflection,
                        todayGoals = if (!hasRestoredTodayGoals) stored.todayGoals else state.todayGoals,
                        tasks = if (state.googleUser.accessToken.isBlank()) {
                            DashboardNetworkRepository.sortTasksByDueDate(stored.localTasks)
                        } else {
                            state.tasks
                        },
                        activityStats = if (useHealthConnect) {
                            state.activityStats.copy(
                                stepsGoal = stored.stepsGoal,
                                caloriesGoalKcal = stored.caloriesGoalKcal,
                                activeMinutesGoal = stored.activeMinutesGoal,
                                sleepGoalMinutes = stored.sleepGoalMinutes,
                                isPermissionGranted = isActivityPermissionGranted,
                                isSensorAvailable = activityTracker.hasStepSensor
                            )
                        } else {
                            state.activityStats.copy(
                                steps = restoredSteps.todaySteps,
                                caloriesKcal = ActivityTracker.estimateCaloriesKcal(restoredSteps.todaySteps),
                                activeMinutes = restoredSteps.todayActiveMinutes,
                                stepsGoal = stored.stepsGoal,
                                caloriesGoalKcal = stored.caloriesGoalKcal,
                                activeMinutesGoal = stored.activeMinutesGoal,
                                sleepGoalMinutes = stored.sleepGoalMinutes,
                                isPermissionGranted = isActivityPermissionGranted,
                                isSensorAvailable = activityTracker.hasStepSensor
                            )
                        },
                        googleUser = if (stored.userEmail.isNotBlank() && !state.googleUser.isSignedIn) {
                            state.googleUser.copy(
                                isSignedIn = true,
                                email = stored.userEmail,
                                displayName = stored.userName,
                                photoUrl = stored.userPhoto
                            )
                        } else {
                            state.googleUser
                        }
                    )
                }

                hasRestoredReflection = true
                hasRestoredTodayGoals = true
                maybeAutoArrangeTodayGoalsForMorning(ZonedDateTime.now(tokyoZone))

                if (startBackgroundLoops && cityChanged) {
                    refreshWeather()
                }
                if (startBackgroundLoops && rssChanged) {
                    refreshNews()
                }
                if (startBackgroundLoops &&
                    !hasAttemptedStartupSilentAuth &&
                    stored.userEmail.isNotBlank() &&
                    _uiState.value.googleUser.accessToken.isBlank()
                ) {
                    hasAttemptedStartupSilentAuth = true
                    syncCalendarAndTasks()
                }
            }
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            var secondToggle = true
            while (isActive) {
                val now = ZonedDateTime.now(tokyoZone)
                val use24 = _uiState.value.widgetConfig.use24HourClock
                val displayHour = if (use24) {
                    now.hour
                } else {
                    val h = now.hour % 12
                    if (h == 0) 12 else h
                }
                val amPm = if (use24) "" else if (now.hour < 12) "AM" else "PM"
                val weekday = when (now.dayOfWeek) {
                    DayOfWeek.MONDAY -> "月"
                    DayOfWeek.TUESDAY -> "火"
                    DayOfWeek.WEDNESDAY -> "水"
                    DayOfWeek.THURSDAY -> "木"
                    DayOfWeek.FRIDAY -> "金"
                    DayOfWeek.SATURDAY -> "土"
                    DayOfWeek.SUNDAY -> "日"
                    else -> ""
                }
                secondToggle = !secondToggle
                val blinkEnabled = _uiState.value.widgetConfig.blinkColon

                _uiState.update {
                    it.copy(
                        dateText = "${now.monthValue}/${now.dayOfMonth}",
                        weekdayText = weekday,
                        hourText = String.format("%02d", displayHour),
                        minuteText = String.format("%02d", now.minute),
                        amPmLabel = amPm,
                        isColonVisible = if (blinkEnabled) secondToggle else true,
                        currentMinutesOfDay = now.hour * 60 + now.minute
                    )
                }

                maybeAutoArrangeTodayGoalsForMorning(now)
                delay(1000L)
            }
        }
    }

    fun refreshWeather(): Job {
        val city = _uiState.value.selectedCity
        val workerUrl = _uiState.value.workerUrl
        return viewModelScope.launch {
            _uiState.update { it.copy(weather = it.weather.copy(isLoading = true, errorMessage = null)) }
            runCatching {
                networkRepo.fetchWeather(city, workerUrl)
            }.onSuccess { data ->
                _uiState.update { it.copy(weather = data) }
                syncHomeScreenWidget()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        weather = it.weather.copy(
                            isLoading = false,
                            cityName = "${city.name}の天気",
                            errorMessage = err.localizedMessage ?: "天気情報の取得に失敗しました"
                        )
                    )
                }
            }
        }
    }

    fun refreshNews(): Job {
        val feedUrl = _uiState.value.selectedRssUrl
        val workerUrl = _uiState.value.workerUrl
        return viewModelScope.launch {
            _uiState.update { it.copy(isNewsLoading = true, newsError = null) }
            runCatching {
                networkRepo.fetchNews(feedUrl, workerUrl)
            }.onSuccess { articles ->
                _uiState.update {
                    it.copy(
                        newsArticles = articles,
                        selectedArticleIndex = 0,
                        isNewsLoading = false,
                        newsError = if (articles.isEmpty()) "記事が見つかりませんでした" else null
                    )
                }
                syncHomeScreenWidget()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isNewsLoading = false,
                        newsError = err.localizedMessage ?: "ニュースの取得に失敗しました"
                    )
                }
            }
        }
    }

    fun cycleLeftBottomMode() {
        val state = _uiState.value
        val available = if (state.timetablePeriods.isEmpty()) {
            listOf(LeftBottomMode.TIMELINE, LeftBottomMode.TASKS)
        } else {
            LeftBottomMode.entries
        }
        val currentIdx = available.indexOf(state.leftBottomMode).coerceAtLeast(0)
        val next = available[(currentIdx + 1) % available.size]
        _uiState.update { it.copy(leftBottomMode = next) }
    }

    fun selectLeftBottomMode(mode: LeftBottomMode) {
        _uiState.update { it.copy(leftBottomMode = mode) }
    }

    fun showDock() {
        _uiState.update { it.copy(isDockVisible = true, activeDockPanel = DockPanel.NONE) }
    }

    fun hideDock() {
        _uiState.update { it.copy(isDockVisible = false, activeDockPanel = DockPanel.NONE) }
    }

    fun selectDockPanel(panel: DockPanel) {
        _uiState.update { state ->
            val target = if (state.activeDockPanel == panel) DockPanel.NONE else panel
            state.copy(isDockVisible = true, activeDockPanel = target)
        }
    }

    fun selectCity(city: WeatherCity) {
        _uiState.update {
            it.copy(
                selectedCity = city,
                citySearchResults = emptyList(),
                citySearchError = null
            )
        }
        viewModelScope.launch {
            prefsRepo.saveCity(city)
            if (startBackgroundLoops) {
                refreshWeather()
                syncPreferencesToWorker()
                syncPreferencesToFirestore()
            }
        }
    }

    fun searchCities(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            _uiState.update {
                it.copy(citySearchResults = emptyList(), isSearchingCity = false, citySearchError = null)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingCity = true, citySearchError = null) }
            runCatching {
                networkRepo.searchCities(trimmed)
            }.onSuccess { results ->
                _uiState.update {
                    it.copy(
                        citySearchResults = results,
                        isSearchingCity = false,
                        citySearchError = if (results.isEmpty()) "該当する地域が見つかりませんでした" else null
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isSearchingCity = false,
                        citySearchError = "地域の検索に失敗しました"
                    )
                }
            }
        }
    }

    fun selectRssFeed(feedUrl: String) {
        _uiState.update { it.copy(selectedRssUrl = feedUrl) }
        viewModelScope.launch {
            prefsRepo.saveRssUrl(feedUrl)
            if (startBackgroundLoops) {
                refreshNews()
                syncPreferencesToWorker()
                syncPreferencesToFirestore()
            }
        }
    }

    fun cycleNewsArticle() {
        val list = _uiState.value.newsArticles
        if (list.isEmpty()) return
        _uiState.update {
            it.copy(selectedArticleIndex = (it.selectedArticleIndex + 1) % list.size)
        }
    }

    fun selectNewsArticleIndex(index: Int) {
        val list = _uiState.value.newsArticles
        if (index in list.indices) {
            _uiState.update { it.copy(selectedArticleIndex = index) }
        }
    }

    fun openArticle(article: NewsArticle) {
        _uiState.update { it.copy(openedArticle = article) }
    }

    fun closeArticle() {
        _uiState.update { it.copy(openedArticle = null) }
    }

    fun updateWidgetConfig(transform: (WidgetConfig) -> WidgetConfig) {
        val updated = transform(_uiState.value.widgetConfig)
        _uiState.update { it.copy(widgetConfig = updated) }
        viewModelScope.launch {
            prefsRepo.saveWidgetConfig(updated)
            syncPreferencesToWorker()
        }
    }

    fun saveWorkerUrl(url: String) {
        val clean = url.trim().trimEnd('/')
        _uiState.update { it.copy(workerUrl = clean) }
        viewModelScope.launch {
            prefsRepo.saveWorkerUrl(clean)
            if (startBackgroundLoops) {
                refreshWeather()
                refreshNews()
            }
        }
    }

    fun saveWebClientIdOverride(clientId: String) {
        val clean = clientId.trim()
        _uiState.update { it.copy(webClientIdOverride = clean) }
        viewModelScope.launch {
            prefsRepo.saveWebClientIdOverride(clean)
        }
    }

    fun signInWithGoogle(activity: Activity) {
        val clientId = _uiState.value.webClientIdOverride
        viewModelScope.launch {
            _uiState.update { it.copy(isCalendarSyncing = true, calendarStatusMessage = null) }
            when (val outcome = authManager.signInWithGoogle(activity, clientId)) {
                is GoogleAuthOutcome.SignedIn -> {
                    val workerSession = networkRepo.exchangeGoogleIdTokenWithWorker(
                        idToken = outcome.idToken,
                        workerUrl = _uiState.value.workerUrl
                    )
                    prefsRepo.saveUserProfile(outcome.email, outcome.displayName, outcome.photoUrl)
                    _uiState.update {
                        it.copy(
                            googleUser = GoogleUserSession(
                                isSignedIn = true,
                                email = outcome.email,
                                displayName = outcome.displayName,
                                photoUrl = outcome.photoUrl,
                                idToken = outcome.idToken,
                                workerSessionToken = workerSession?.sessionToken.orEmpty()
                            )
                        )
                    }
                    authorizeCalendarAndTasks(activity)
                }

                is GoogleAuthOutcome.FallbackToDirectAuth -> {
                    authorizeCalendarAndTasks(activity)
                }

                is GoogleAuthOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            isCalendarSyncing = false,
                            calendarStatusMessage = outcome.message
                        )
                    }
                }
            }
        }
    }

    fun authorizeCalendarDirectly(activity: Activity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCalendarSyncing = true, calendarStatusMessage = null) }
            authorizeCalendarAndTasks(activity)
        }
    }

    fun syncCalendarOrSilentRefresh(activity: Activity) {
        viewModelScope.launch {
            if (_uiState.value.googleUser.accessToken.isNotBlank()) {
                syncCalendarAndTasksSuspend(allowSilentRetry = true)
                return@launch
            }
            val silentToken = authManager.trySilentAccessTokenRefresh()
            if (!silentToken.isNullOrBlank()) {
                handleAuthorizedAccessToken(silentToken)
            } else {
                authorizeCalendarDirectly(activity)
            }
        }
    }

    fun authorizeCalendarAndTasks(activity: Activity) {
        viewModelScope.launch {
            when (val scopeOutcome = authManager.authorizeCalendarAndTasks(activity)) {
                is GoogleScopeAuthOutcome.Authorized -> {
                    handleAuthorizedAccessToken(scopeOutcome.accessToken)
                }

                is GoogleScopeAuthOutcome.NeedsResolution -> {
                    _pendingAuthResolution.tryEmit(scopeOutcome.intentSender)
                }

                is GoogleScopeAuthOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            isCalendarSyncing = false,
                            calendarStatusMessage = scopeOutcome.message
                        )
                    }
                }
            }
        }
    }

    fun onAuthorizationIntentResult(activity: Activity, data: Intent?) {
        when (val outcome = authManager.extractAuthorizationOutcome(activity, data)) {
            is GoogleScopeAuthOutcome.Authorized -> {
                viewModelScope.launch {
                    handleAuthorizedAccessToken(outcome.accessToken)
                }
            }

            is GoogleScopeAuthOutcome.NeedsResolution -> {
                _pendingAuthResolution.tryEmit(outcome.intentSender)
            }

            is GoogleScopeAuthOutcome.Error -> {
                _uiState.update {
                    it.copy(
                        isCalendarSyncing = false,
                        calendarStatusMessage = outcome.message
                    )
                }
            }
        }
    }

    private suspend fun handleAuthorizedAccessToken(token: String) {
        val currentUser = _uiState.value.googleUser
        if (currentUser.email.isBlank()) {
            val profile = networkRepo.fetchGoogleUserProfile(token)
            val resolvedEmail = profile?.email?.ifBlank { "Googleアカウント" } ?: "Googleアカウント"
            val resolvedName = profile?.displayName ?: resolvedEmail
            val resolvedPhoto = profile?.photoUrl.orEmpty()
            prefsRepo.saveUserProfile(resolvedEmail, resolvedName, resolvedPhoto)
            _uiState.update {
                it.copy(
                    googleUser = it.googleUser.copy(
                        isSignedIn = true,
                        email = resolvedEmail,
                        displayName = resolvedName,
                        photoUrl = resolvedPhoto,
                        accessToken = token
                    ),
                    calendarStatusMessage = "Googleカレンダー連携済み"
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    googleUser = it.googleUser.copy(
                        isSignedIn = true,
                        accessToken = token
                    ),
                    calendarStatusMessage = "Googleカレンダー連携済み"
                )
            }
        }
        syncCalendarAndTasks()
    }

    fun syncCalendarAndTasks(): Job = viewModelScope.launch {
        syncCalendarAndTasksSuspend(allowSilentRetry = true)
    }

    private suspend fun syncCalendarAndTasksSuspend(allowSilentRetry: Boolean) {
        var accessToken = _uiState.value.googleUser.accessToken
        if (accessToken.isBlank()) {
            if (!_uiState.value.googleUser.isSignedIn) return
            val refreshed = authManager.trySilentAccessTokenRefresh()
            if (refreshed.isNullOrBlank()) return
            accessToken = refreshed
            _uiState.update {
                it.copy(
                    googleUser = it.googleUser.copy(isSignedIn = true, accessToken = refreshed)
                )
            }
        }
        val workerUrl = _uiState.value.workerUrl
        _uiState.update { it.copy(isCalendarSyncing = true) }
        val attempt = runCatching {
            networkRepo.fetchCalendarAndTasks(accessToken, workerUrl)
        }
        val payload = attempt.getOrNull()
        if (payload != null) {
            applyCalendarSyncPayload(payload)
            return
        }
        val err = attempt.exceptionOrNull()
        val msg = err?.message.orEmpty()
        val isAuthError = msg.contains("401") ||
            msg.contains("403") ||
            msg.contains("Unauthorized", ignoreCase = true) ||
            msg.contains("Invalid Credentials", ignoreCase = true)
        if (isAuthError && allowSilentRetry) {
            val refreshed = authManager.trySilentAccessTokenRefresh()
            if (!refreshed.isNullOrBlank()) {
                _uiState.update {
                    it.copy(
                        googleUser = it.googleUser.copy(isSignedIn = true, accessToken = refreshed)
                    )
                }
                syncCalendarAndTasksSuspend(allowSilentRetry = false)
                return
            }
        }
        _uiState.update {
            it.copy(
                isCalendarSyncing = false,
                calendarStatusMessage = if (isAuthError) {
                    "トークンの有効期限が切れました。同期ボタンまたは設定から再接続してください。"
                } else {
                    err?.localizedMessage ?: "同期エラー"
                }
            )
        }
    }

    fun signOutGoogle() {
        viewModelScope.launch {
            authManager.signOut()
            prefsRepo.saveUserProfile("", "", "")
            _uiState.update {
                it.copy(
                    googleUser = GoogleUserSession(),
                    scheduleEvents = emptyList(),
                    timetablePeriods = emptyList(),
                    timetableDayEvents = emptyMap(),
                    calendarStatusMessage = "Googleアカウントからログアウトしました"
                )
            }
        }
    }

    fun toggleTaskCompleted(taskId: String) {
        val updatedList = _uiState.value.tasks.map { task ->
            if (task.id == taskId) task.copy(completed = !task.completed) else task
        }
        val toggled = updatedList.firstOrNull { it.id == taskId }
        _uiState.update { it.copy(tasks = updatedList) }

        viewModelScope.launch {
            prefsRepo.saveLocalTasks(updatedList)
            if (toggled != null) {
                firestoreRepo?.upsertTask(toggled)
            }
            val accessToken = _uiState.value.googleUser.accessToken
            if (toggled != null && toggled.isFromGoogleTasks && accessToken.isNotBlank()) {
                networkRepo.toggleGoogleTaskCompletion(
                    accessToken = accessToken,
                    taskId = taskId,
                    completed = toggled.completed,
                    taskListId = toggled.taskListId
                )
            }
        }
    }

    fun addTask(
        title: String,
        taskListId: String = "@default",
        listName: String = "タスク",
        notes: String = "",
        dueIsoDate: String = "",
        dueTimeLabel: String = ""
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        val resolvedListId = taskListId.ifBlank { "@default" }
        val resolvedListName = listName.ifBlank { "タスク" }
        val cleanDate = dueIsoDate.trim()
        val cleanTime = dueTimeLabel.trim()
        val formattedDueLabel = DashboardNetworkRepository.formatTaskDueLabel(cleanDate, cleanTime)
        val localTask = TodoTask(
            id = "local_${System.currentTimeMillis()}",
            title = trimmed,
            dueLabel = formattedDueLabel,
            dueIsoDate = cleanDate,
            dueTimeLabel = cleanTime,
            notes = notes.trim(),
            completed = false,
            isFromGoogleTasks = false,
            taskListId = resolvedListId,
            listName = resolvedListName
        )
        val updated = DashboardNetworkRepository.sortTasksByDueDate(listOf(localTask) + _uiState.value.tasks)
        _uiState.update { it.copy(tasks = updated) }

        viewModelScope.launch {
            val accessToken = _uiState.value.googleUser.accessToken
            if (accessToken.isNotBlank()) {
                val created = networkRepo.createGoogleTask(
                    accessToken = accessToken,
                    title = trimmed,
                    notes = notes.trim(),
                    taskListId = resolvedListId,
                    listName = resolvedListName,
                    dueIsoDate = cleanDate,
                    dueTimeLabel = cleanTime
                )
                if (created != null) {
                    val synced = DashboardNetworkRepository.sortTasksByDueDate(
                        _uiState.value.tasks.map {
                            if (it.id == localTask.id) created else it
                        }
                    )
                    _uiState.update { it.copy(tasks = synced, tasksStatusMessage = null) }
                    prefsRepo.saveLocalTasks(synced)
                    return@launch
                } else {
                    _uiState.update {
                        it.copy(tasksStatusMessage = "Googleタスクへの追加に失敗しました（API有効化を確認してください）")
                    }
                }
            }
            prefsRepo.saveLocalTasks(updated)
            firestoreRepo?.upsertTask(localTask)
        }
    }

    fun editScheduleEvent(
        eventId: String,
        title: String,
        location: String,
        description: String,
        startTime: String,
        endTime: String
    ) {
        val currentEvent = _uiState.value.scheduleEvents.firstOrNull { it.id == eventId } ?: return
        val cleanTitle = title.trim().ifBlank { currentEvent.title }
        val cleanLocation = location.trim()
        val cleanDescription = description.trim()
        val cleanStart = startTime.trim().ifBlank { currentEvent.startTime }
        val cleanEnd = endTime.trim().ifBlank { currentEvent.endTime }
        val isAllDay = currentEvent.startTime == "00:00" && currentEvent.endTime == "00:00"

        fun parseMinutesOr(hhmm: String, fallback: Int): Int {
            val match = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(hhmm) ?: return fallback
            val h = match.groupValues[1].toIntOrNull() ?: return fallback
            val m = match.groupValues[2].toIntOrNull() ?: return fallback
            if (h !in 0..23 || m !in 0..59) return fallback
            return h * 60 + m
        }

        val startMins = parseMinutesOr(cleanStart, currentEvent.startMinutes)
        val rawEndMins = parseMinutesOr(cleanEnd, currentEvent.endMinutes)
        val endMins = when {
            isAllDay -> rawEndMins
            rawEndMins < startMins -> rawEndMins + 1440
            rawEndMins > startMins -> rawEndMins
            else -> startMins + 10
        }

        val updatedEvent = currentEvent.copy(
            title = cleanTitle,
            location = cleanLocation,
            description = cleanDescription,
            hasLocation = cleanLocation.isNotBlank(),
            hasNotes = cleanDescription.isNotBlank(),
            startTime = cleanStart,
            endTime = cleanEnd,
            startMinutes = startMins,
            endMinutes = endMins
        )
        val updatedEvents = _uiState.value.scheduleEvents
            .map { if (it.id == eventId) updatedEvent else it }
            .sortedBy { it.startMinutes }
        _uiState.update { it.copy(scheduleEvents = updatedEvents) }

        val accessToken = _uiState.value.googleUser.accessToken
        if (accessToken.isBlank()) {
            _uiState.update { it.copy(calendarStatusMessage = "端末上で予定を更新しました（Google連携後に同期されます）") }
            return
        }

        viewModelScope.launch {
            val outcome = networkRepo.updateGoogleCalendarEvent(
                accessToken = accessToken,
                calendarId = currentEvent.calendarId,
                eventId = eventId,
                title = cleanTitle,
                location = cleanLocation,
                description = cleanDescription,
                isoDate = currentEvent.isoDate,
                startTime = cleanStart,
                endTime = cleanEnd,
                isAllDay = isAllDay
            )
            when (outcome) {
                is DashboardNetworkRepository.CalendarUpdateOutcome.Success -> {
                    _uiState.update { it.copy(calendarStatusMessage = "Googleカレンダーの予定を更新しました") }
                }
                is DashboardNetworkRepository.CalendarUpdateOutcome.InsufficientScope -> {
                    _uiState.update {
                        it.copy(calendarStatusMessage = "カレンダー編集権限が必要です。設定からGoogle再認証を行ってください。")
                    }
                }
                is DashboardNetworkRepository.CalendarUpdateOutcome.Failed -> {
                    _uiState.update { it.copy(calendarStatusMessage = outcome.message) }
                }
            }
        }
    }

    fun applyRawCalendarEvents(rawEvents: List<RawCalendarEvent>) {
        val parsed = TimetableParser.partitionEvents(rawEvents)
        _uiState.update {
            it.copy(
                timetablePeriods = parsed.timetable,
                timetableDayEvents = parsed.timetableDayEvents,
                scheduleEvents = parsed.schedule,
                isCalendarSyncing = false
            )
        }
    }

    private fun applyCalendarSyncPayload(payload: CalendarSyncPayload) {
        _uiState.update { state ->
            val resolvedTasks = if (payload.tasksLoadedSuccessfully) {
                DashboardNetworkRepository.sortTasksByDueDate(payload.tasks)
            } else {
                state.tasks
            }
            val tasksNote = if (!payload.tasksLoadedSuccessfully && !payload.tasksErrorMessage.isNullOrBlank()) {
                "Googleタスク取得エラー: Google CloudでTasks APIが有効か確認してください"
            } else {
                null
            }
            state.copy(
                timetablePeriods = payload.parsed.timetable,
                timetableDayEvents = payload.parsed.timetableDayEvents,
                scheduleEvents = payload.parsed.schedule,
                tasks = resolvedTasks,
                tasksStatusMessage = tasksNote,
                isCalendarSyncing = false,
                calendarStatusMessage = "同期完了 (${payload.parsed.schedule.size}件の予定 / ${payload.parsed.timetable.size}件の時間割 / ${resolvedTasks.size}件のタスク)"
            )
        }
        syncHomeScreenWidget()
    }

    private suspend fun syncPreferencesToFirestore() {
        val state = _uiState.value
        firestoreRepo?.savePreferences(
            city = state.selectedCity,
            rssUrl = state.selectedRssUrl,
            stepsGoal = state.activityStats.stepsGoal,
            caloriesGoalKcal = state.activityStats.caloriesGoalKcal,
            activeMinutesGoal = state.activityStats.activeMinutesGoal,
            sleepGoalMinutes = state.activityStats.sleepGoalMinutes
        )
    }

    fun refreshScreenTime() {
        val mins = ScreenTimeHelper.getTodayScreenTimeMinutes(getApplication())
        _uiState.update { it.copy(todayScreenTimeMinutes = mins) }
    }

    fun generateAiHabit(emotionOrNote: String) {
        if (_uiState.value.isHabitAiLoading) return
        habitAiJob?.cancel()
        habitAiJob = viewModelScope.launch {
            val screenTime = ScreenTimeHelper.getTodayScreenTimeMinutes(getApplication())
            val snapshot = _uiState.value
            val loadedSources = habitAiRepo.resolveLoadedSourcesList(
                uiState = snapshot,
                cfg = snapshot.habitConfig.contextConfig,
                screenTimeMinutes = screenTime
            )
            _uiState.update {
                it.copy(
                    todayScreenTimeMinutes = screenTime,
                    isHabitAiLoading = true,
                    habitAiError = null,
                    activeHabitSession = null,
                    habitAiStreamStatus = HabitAiStreamStatus(
                        phaseLabel = "思考中…",
                        loadedSources = loadedSources,
                        isGenerating = true
                    )
                )
            }
            try {
                val routine = habitAiRepo.generateHabitRoutineStream(
                    emotionOrNote = emotionOrNote,
                    uiState = snapshot,
                    contextConfig = snapshot.habitConfig.contextConfig,
                    screenTimeMinutes = screenTime,
                    onStreamUpdate = { partial ->
                        _uiState.update { cur ->
                            val hasSteps = partial.steps.isNotEmpty()
                            val existingIdx = cur.activeHabitSession?.currentStepIndex ?: 0
                            cur.copy(
                                isHabitAiLoading = !partial.isFinal,
                                habitAiError = null,
                                habitAiStreamStatus = HabitAiStreamStatus(
                                    phaseLabel = when {
                                        partial.isFinal -> ""
                                        hasSteps -> "ステップ作成中… (${partial.steps.size})"
                                        partial.routineTitle.isNotBlank() -> "ステップ作成中…"
                                        else -> "思考中…"
                                    },
                                    loadedSources = loadedSources,
                                    streamedTitle = partial.routineTitle,
                                    streamedStepCount = partial.steps.size,
                                    isGenerating = !partial.isFinal
                                ),
                                activeHabitSession = if (hasSteps) {
                                    ActiveHabitSession(
                                        routineTitle = partial.routineTitle.ifBlank { "おすすめの習慣" },
                                        steps = partial.steps,
                                        currentStepIndex = existingIdx.coerceIn(0, partial.steps.lastIndex),
                                        isFromAi = true,
                                        sourceEmotion = emotionOrNote,
                                        isAllCompleted = false,
                                        isStreamingMore = !partial.isFinal
                                    )
                                } else {
                                    cur.activeHabitSession
                                }
                            )
                        }
                    }
                )
                _uiState.update { cur ->
                    val existingIdx = cur.activeHabitSession?.currentStepIndex ?: 0
                    cur.copy(
                        isHabitAiLoading = false,
                        habitAiError = null,
                        habitAiStreamStatus = HabitAiStreamStatus(),
                        activeHabitSession = ActiveHabitSession(
                            routineTitle = routine.title,
                            steps = routine.steps,
                            currentStepIndex = existingIdx.coerceIn(0, (routine.steps.size - 1).coerceAtLeast(0)),
                            isFromAi = true,
                            sourceEmotion = emotionOrNote,
                            isAllCompleted = false,
                            isStreamingMore = false
                        )
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(
                        isHabitAiLoading = false,
                        habitAiStreamStatus = HabitAiStreamStatus()
                    )
                }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isHabitAiLoading = false,
                        habitAiStreamStatus = HabitAiStreamStatus(),
                        habitAiError = com.example.data.HabitAiRepository.toUserFriendlyAiError(e)
                    )
                }
            }
        }
    }

    fun startPresetRoutine(routineId: String) {
        habitAiJob?.cancel()
        val routine = _uiState.value.habitConfig.routines.firstOrNull { it.id == routineId }
        if (routine == null || routine.steps.isEmpty()) {
            _uiState.update {
                it.copy(habitAiError = "この習慣にはステップがありません。設定から追加してください。")
            }
            return
        }
        _uiState.update {
            it.copy(
                isHabitAiLoading = false,
                habitAiStreamStatus = HabitAiStreamStatus(),
                habitAiError = null,
                activeHabitSession = ActiveHabitSession(
                    routineTitle = routine.title,
                    steps = routine.steps,
                    currentStepIndex = 0,
                    isFromAi = false,
                    isAllCompleted = false,
                    isStreamingMore = false
                )
            )
        }
    }

    fun advanceHabitStep() {
        _uiState.update { state ->
            val session = state.activeHabitSession ?: return@update state
            val nextIdx = session.currentStepIndex + 1
            if (nextIdx >= session.steps.size) {
                if (session.isStreamingMore) {
                    state.copy(activeHabitSession = session)
                } else {
                    state.copy(activeHabitSession = session.copy(isAllCompleted = true))
                }
            } else {
                state.copy(activeHabitSession = session.copy(currentStepIndex = nextIdx))
            }
        }
    }

    fun exitHabitSession() {
        habitAiJob?.cancel()
        habitAiJob = null
        _uiState.update {
            it.copy(
                activeHabitSession = null,
                isHabitAiLoading = false,
                habitAiStreamStatus = HabitAiStreamStatus(),
                habitAiError = null
            )
        }
    }

    fun restartHabitRoutine() {
        _uiState.update { state ->
            val session = state.activeHabitSession ?: return@update state
            state.copy(
                activeHabitSession = session.copy(
                    currentStepIndex = 0,
                    isAllCompleted = false
                )
            )
        }
    }

    fun clearHabitAiError() {
        _uiState.update { it.copy(habitAiError = null) }
    }

    fun saveHabitConfig(transform: (HabitConfig) -> HabitConfig) {
        val updated = transform(_uiState.value.habitConfig)
        _uiState.update { it.copy(habitConfig = updated) }
        viewModelScope.launch {
            prefsRepo.saveHabitConfig(updated)
        }
    }

    suspend fun suggestHabitStepFromText(description: String): Result<HabitStep> = try {
        Result.success(habitAiRepo.suggestHabitStepFromText(description))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(IllegalStateException(HabitAiRepository.toUserFriendlyAiError(e), e))
    }

    private suspend fun refreshPermittedDataForAi(cfg: HabitContextConfig): Int? = coroutineScope {
        val screenTimeDeferred = if (cfg.includeScreenTime) {
            async { ScreenTimeHelper.getTodayScreenTimeMinutes(getApplication()) }
        } else {
            null
        }
        val healthDeferred = if (cfg.includeActivity && startBackgroundLoops) {
            async {
                withTimeoutOrNull(2500L) {
                    refreshHealthConnect().join()
                }
            }
        } else {
            null
        }
        val calendarDeferred = if ((cfg.includeScheduleAndTasks || cfg.includeTimetable) && startBackgroundLoops) {
            val user = _uiState.value.googleUser
            if (user.accessToken.isNotBlank() || user.isSignedIn) {
                async {
                    withTimeoutOrNull(3000L) {
                        syncCalendarAndTasksSuspend(allowSilentRetry = false)
                    }
                }
            } else {
                null
            }
        } else {
            null
        }
        val weatherDeferred = if (cfg.includeWeather && startBackgroundLoops) {
            val w = _uiState.value.weather
            if (w.hourlySlots.isEmpty() || w.errorMessage != null) {
                async {
                    withTimeoutOrNull(2500L) {
                        refreshWeather().join()
                    }
                }
            } else {
                null
            }
        } else {
            null
        }

        healthDeferred?.await()
        calendarDeferred?.await()
        weatherDeferred?.await()
        val screenTime = screenTimeDeferred?.await()
        if (screenTime != null) {
            _uiState.update { it.copy(todayScreenTimeMinutes = screenTime) }
        }
        screenTime
    }

    fun updateReflectionDraft(
        mood: ReflectionMood,
        doneNote: String,
        undoneNote: String,
        tomorrowGoalsInput: String
    ) {
        val logicalDateIso = resolveReflectionDate(ZonedDateTime.now(tokyoZone)).toString()
        val updated = _uiState.value.dailyReflection.copy(
            reflectionDateIso = logicalDateIso,
            mood = mood,
            doneNote = doneNote,
            undoneNote = undoneNote,
            tomorrowGoalsInput = tomorrowGoalsInput
        )
        _uiState.update { it.copy(dailyReflection = updated, reflectionError = null) }
        viewModelScope.launch {
            prefsRepo.saveDailyReflection(updated)
        }
    }

    fun generateDailyReflection() {
        if (_uiState.value.isReflectionGenerating) return
        reflectionJob?.cancel()
        reflectionJob = viewModelScope.launch {
            val now = ZonedDateTime.now(tokyoZone)
            val logicalDate = resolveReflectionDate(now)
            val logicalDateIso = logicalDate.toString()
            val cfg = _uiState.value.habitConfig.contextConfig
            val draft = _uiState.value.dailyReflection

            _uiState.update {
                it.copy(
                    isReflectionGenerating = true,
                    reflectionStatusText = "データ読み込み中…",
                    reflectionError = null
                )
            }

            try {
                val screenTime = refreshPermittedDataForAi(cfg)
                _uiState.update { it.copy(reflectionStatusText = "振り返りを作成中…") }

                val snapshot = _uiState.value
                val result = habitAiRepo.generateDailyReflection(
                    reflectionDateIso = logicalDateIso,
                    mood = draft.mood,
                    doneNote = draft.doneNote,
                    undoneNote = draft.undoneNote,
                    tomorrowGoalsInput = draft.tomorrowGoalsInput,
                    uiState = snapshot,
                    contextConfig = cfg,
                    screenTimeMinutes = screenTime
                )

                val generatedAt = String.format("%02d:%02d", now.hour, now.minute)
                val updatedReflection = draft.copy(
                    reflectionDateIso = logicalDateIso,
                    generatedTitle = result.keepTitle,
                    generatedSummary = result.summary,
                    generatedKeepBody = result.keepBody,
                    loadedSources = result.loadedSources,
                    generatedAtLabel = generatedAt,
                    exportedToKeep = false
                )
                _uiState.update {
                    it.copy(
                        dailyReflection = updatedReflection,
                        isReflectionGenerating = false,
                        reflectionStatusText = "",
                        reflectionError = null
                    )
                }
                prefsRepo.saveDailyReflection(updatedReflection)

                val tomorrowGoals = draft.tomorrowGoalsInput
                    .lines()
                    .map { it.trim().removePrefix("・").removePrefix("-").removePrefix("•").trim() }
                    .filter { it.isNotBlank() }
                if (tomorrowGoals.isNotEmpty()) {
                    arrangeGoalsInternal(
                        rawGoals = tomorrowGoals,
                        targetDate = logicalDate.plusDays(1),
                        sourceDateIso = logicalDateIso,
                        refreshDataFirst = false
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(isReflectionGenerating = false, reflectionStatusText = "")
                }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isReflectionGenerating = false,
                        reflectionStatusText = "",
                        reflectionError = HabitAiRepository.toUserFriendlyAiError(e)
                    )
                }
            }
        }
    }

    fun markReflectionExportedToKeep() {
        val updated = _uiState.value.dailyReflection.copy(exportedToKeep = true)
        _uiState.update { it.copy(dailyReflection = updated) }
        viewModelScope.launch {
            prefsRepo.saveDailyReflection(updated)
        }
    }

    fun dismissReflectionForTonight() {
        val logicalDateIso = resolveReflectionDate(ZonedDateTime.now(tokyoZone)).toString()
        val updated = _uiState.value.dailyReflection.copy(
            reflectionDateIso = logicalDateIso,
            isBedtimeDismissed = true
        )
        _uiState.update { it.copy(dailyReflection = updated) }
        viewModelScope.launch {
            prefsRepo.saveDailyReflection(updated)
        }
    }

    fun reopenReflectionForTonight() {
        val updated = _uiState.value.dailyReflection.copy(isBedtimeDismissed = false)
        _uiState.update { it.copy(dailyReflection = updated) }
        viewModelScope.launch {
            prefsRepo.saveDailyReflection(updated)
        }
    }

    fun arrangeTodayGoals() {
        val existingGoals = _uiState.value.todayGoals.goals.map { it.text }.filter { it.isNotBlank() }
        if (existingGoals.isEmpty() || _uiState.value.isTodayGoalsArranging) return
        todayGoalsJob?.cancel()
        todayGoalsJob = viewModelScope.launch {
            val today = ZonedDateTime.now(tokyoZone).toLocalDate()
            arrangeGoalsInternal(
                rawGoals = existingGoals,
                targetDate = today,
                sourceDateIso = _uiState.value.todayGoals.sourceDateIso.ifBlank { today.minusDays(1).toString() },
                refreshDataFirst = true
            )
        }
    }

    private suspend fun arrangeGoalsInternal(
        rawGoals: List<String>,
        targetDate: LocalDate,
        sourceDateIso: String,
        refreshDataFirst: Boolean
    ) {
        val cfg = _uiState.value.habitConfig.contextConfig
        _uiState.update { it.copy(isTodayGoalsArranging = true) }
        try {
            val screenTime = if (refreshDataFirst) {
                refreshPermittedDataForAi(cfg)
            } else if (cfg.includeScreenTime) {
                _uiState.value.todayScreenTimeMinutes ?: ScreenTimeHelper.getTodayScreenTimeMinutes(getApplication())
            } else {
                null
            }
            val result = habitAiRepo.arrangeDailyGoals(
                targetDateIso = targetDate.toString(),
                rawGoals = rawGoals,
                uiState = _uiState.value,
                contextConfig = cfg,
                screenTimeMinutes = screenTime
            )
            val now = ZonedDateTime.now(tokyoZone)
            val updatedState = TodayGoalsState(
                targetDateIso = targetDate.toString(),
                sourceDateIso = sourceDateIso,
                goals = result.arrangedGoals,
                arrangedAtLabel = String.format("%02d:%02d 整理済", now.hour, now.minute),
                arrangementNote = result.arrangementNote,
                isArrangedByAi = true
            )
            lastAutoArrangedDateIso = targetDate.toString()
            _uiState.update {
                it.copy(
                    todayGoals = updatedState,
                    isTodayGoalsArranging = false
                )
            }
            prefsRepo.saveTodayGoals(updatedState)
        } catch (e: CancellationException) {
            _uiState.update { it.copy(isTodayGoalsArranging = false) }
            throw e
        } catch (_: Exception) {
            _uiState.update { it.copy(isTodayGoalsArranging = false) }
        }
    }

    private fun maybeAutoArrangeTodayGoalsForMorning(now: ZonedDateTime) {
        val today = now.toLocalDate()
        val todayIso = today.toString()
        if (lastAutoArrangedDateIso == todayIso || _uiState.value.isTodayGoalsArranging) return

        val goalsState = _uiState.value.todayGoals
        if (goalsState.goals.isEmpty()) return

        val isTargetTodayAndPending = goalsState.targetDateIso == todayIso && !goalsState.isArrangedByAi
        val isMorningWindowOrPastDeadline = now.hour < 6 || (now.hour == 6 && now.minute <= 30) || now.hour >= 6
        if (isTargetTodayAndPending && isMorningWindowOrPastDeadline) {
            lastAutoArrangedDateIso = todayIso
            val rawGoals = goalsState.goals.map { it.text }.filter { it.isNotBlank() }
            if (rawGoals.isNotEmpty()) {
                todayGoalsJob?.cancel()
                todayGoalsJob = viewModelScope.launch {
                    arrangeGoalsInternal(
                        rawGoals = rawGoals,
                        targetDate = today,
                        sourceDateIso = goalsState.sourceDateIso.ifBlank { today.minusDays(1).toString() },
                        refreshDataFirst = false
                    )
                }
            }
        }
    }

    fun toggleTodayGoal(goalId: String) {
        val current = _uiState.value.todayGoals
        val updated = current.copy(
            goals = current.goals.map { if (it.id == goalId) it.copy(completed = !it.completed) else it }
        )
        _uiState.update { it.copy(todayGoals = updated) }
        viewModelScope.launch {
            prefsRepo.saveTodayGoals(updated)
        }
    }

    fun addTodayGoal(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val current = _uiState.value.todayGoals
        val todayIso = ZonedDateTime.now(tokyoZone).toLocalDate().toString()
        val newItem = TodayGoalItem(
            id = "goal_${System.currentTimeMillis()}",
            text = clean,
            priorityOrder = current.goals.size
        )
        val updated = current.copy(
            targetDateIso = current.targetDateIso.ifBlank { todayIso },
            goals = current.goals + newItem
        )
        _uiState.update { it.copy(todayGoals = updated) }
        viewModelScope.launch {
            prefsRepo.saveTodayGoals(updated)
        }
    }

    fun removeTodayGoal(goalId: String) {
        val current = _uiState.value.todayGoals
        val updated = current.copy(goals = current.goals.filterNot { it.id == goalId })
        _uiState.update { it.copy(todayGoals = updated) }
        viewModelScope.launch {
            prefsRepo.saveTodayGoals(updated)
        }
    }

    private suspend fun syncPreferencesToWorker() {
        val state = _uiState.value
        networkRepo.syncPreferencesToWorker(
            workerUrl = state.workerUrl,
            sessionToken = state.googleUser.workerSessionToken,
            city = state.selectedCity,
            rssUrl = state.selectedRssUrl,
            widgetConfig = state.widgetConfig,
            alarmConfig = state.alarmConfig
        )
    }
}
