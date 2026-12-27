package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.R
import com.example.model.AlarmConfig
import com.example.model.AppThemeMode
import com.example.model.AppThemePalette
import com.example.model.DailyReflectionState
import com.example.model.DashboardBoard
import com.example.model.HabitConfig
import com.example.model.TodayGoalsState
import com.example.model.TodoTask
import com.example.model.WeatherCity
import com.example.model.WidgetConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dashboardDataStore: DataStore<Preferences> by preferencesDataStore(name = "dash_board_prefs")

data class StoredDashboardPrefs(
    val cityKey: String,
    val cityName: String,
    val cityLat: Double,
    val cityLon: Double,
    val rssUrl: String,
    val workerUrl: String,
    val webClientIdOverride: String,
    val widgetConfig: WidgetConfig,
    val alarmConfig: AlarmConfig,
    val localTasks: List<TodoTask>,
    val userEmail: String,
    val userName: String,
    val userPhoto: String,
    val stepSnapshot: StepTrackerSnapshot,
    val stepsGoal: Int = 8000,
    val caloriesGoalKcal: Int = 400,
    val activeMinutesGoal: Int = 30,
    val sleepGoalMinutes: Int = 420,
    val habitConfig: HabitConfig = HabitConfig(),
    val dailyReflection: DailyReflectionState = DailyReflectionState(),
    val todayGoals: TodayGoalsState = TodayGoalsState()
)

class PreferencesRepository(private val context: Context) {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val taskListType = Types.newParameterizedType(List::class.java, TodoTask::class.java)
    private val taskListAdapter = moshi.adapter<List<TodoTask>>(taskListType)
    private val habitConfigAdapter = moshi.adapter(HabitConfig::class.java)
    private val dailyReflectionAdapter = moshi.adapter(DailyReflectionState::class.java)
    private val todayGoalsAdapter = moshi.adapter(TodayGoalsState::class.java)

    private object Keys {
        val CITY_KEY = stringPreferencesKey("city_key")
        val CITY_NAME = stringPreferencesKey("city_name")
        val CITY_LAT = stringPreferencesKey("city_lat")
        val CITY_LON = stringPreferencesKey("city_lon")
        val RSS_URL = stringPreferencesKey("rss_url")
        val WORKER_URL = stringPreferencesKey("worker_url")
        val WEB_CLIENT_ID = stringPreferencesKey("web_client_id")
        val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        val SHOW_SCHEDULE = booleanPreferencesKey("show_schedule")
        val SHOW_NEWS = booleanPreferencesKey("show_news")
        val SHOW_WEATHER = booleanPreferencesKey("show_weather")
        val SHOW_ACTIVITY = booleanPreferencesKey("show_activity")
        val SHOW_HABITS = booleanPreferencesKey("show_habits")
        val SHOW_TODAY_GOALS = booleanPreferencesKey("show_today_goals")
        val SHOW_REFLECTION = booleanPreferencesKey("show_reflection")
        val USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")
        val BLINK_COLON = booleanPreferencesKey("blink_colon")
        val SWAP_MAIN_COLUMNS = booleanPreferencesKey("swap_main_columns")
        val SWAP_SCHEDULE_WEATHER = booleanPreferencesKey("swap_schedule_weather")
        val BOARD_ORDER = stringPreferencesKey("board_order")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val ALARM_MONTH = intPreferencesKey("alarm_month")
        val ALARM_DAY = intPreferencesKey("alarm_day")
        val ALARM_HOUR = intPreferencesKey("alarm_hour")
        val ALARM_MINUTE = intPreferencesKey("alarm_minute")
        val ALARM_ENABLED = booleanPreferencesKey("alarm_enabled")
        val LOCAL_TASKS_JSON = stringPreferencesKey("local_tasks_json")
        val HABIT_CONFIG_JSON = stringPreferencesKey("habit_config_json")
        val DAILY_REFLECTION_JSON = stringPreferencesKey("daily_reflection_json")
        val TODAY_GOALS_JSON = stringPreferencesKey("today_goals_json")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_PHOTO = stringPreferencesKey("user_photo")
        val STEP_DATE = stringPreferencesKey("step_date")
        val STEP_BASELINE = stringPreferencesKey("step_baseline")
        val STEP_TODAY = intPreferencesKey("step_today")
        val STEP_ACTIVE_MINS = intPreferencesKey("step_active_mins")
        val STEP_LAST_MIN_EPOCH = stringPreferencesKey("step_last_min_epoch")
        val GOAL_STEPS = intPreferencesKey("goal_steps")
        val GOAL_CALORIES = intPreferencesKey("goal_calories")
        val GOAL_ACTIVE_MINS = intPreferencesKey("goal_active_mins")
        val GOAL_SLEEP_MINS = intPreferencesKey("goal_sleep_mins")
    }

    companion object {
        internal fun resolveWebClientId(
            savedClientId: String?,
            buildConfigClientId: String?,
            googleServicesDefaultClientId: String? = null
        ): String {
            fun String?.sanitize(): String = this
                ?.trim()
                ?.takeIf {
                    it.isNotBlank() &&
                        it != "MY_GOOGLE_WEB_CLIENT_ID" &&
                        !it.startsWith("543593259196-")
                }
                .orEmpty()

            return savedClientId.sanitize()
                .ifBlank { googleServicesDefaultClientId.sanitize() }
                .ifBlank { buildConfigClientId.sanitize() }
        }
    }

    val preferencesFlow: Flow<StoredDashboardPrefs> = context.dashboardDataStore.data.map { prefs ->
        val tasksJson = prefs[Keys.LOCAL_TASKS_JSON]
        val parsedTasks = if (!tasksJson.isNullOrBlank()) {
            runCatching { taskListAdapter.fromJson(tasksJson) }.getOrNull() ?: emptyList()
        } else {
            emptyList()
        }

        val defaultFromGoogleServices = runCatching {
            context.getString(R.string.default_web_client_id)
        }.getOrNull()
        val resolvedClientId = resolveWebClientId(
            savedClientId = prefs[Keys.WEB_CLIENT_ID],
            buildConfigClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID,
            googleServicesDefaultClientId = defaultFromGoogleServices
        )

        val habitJson = prefs[Keys.HABIT_CONFIG_JSON]
        val parsedHabitConfig = if (!habitJson.isNullOrBlank()) {
            runCatching { habitConfigAdapter.fromJson(habitJson) }.getOrNull() ?: HabitConfig()
        } else {
            HabitConfig()
        }

        val reflectionJson = prefs[Keys.DAILY_REFLECTION_JSON]
        val parsedReflection = if (!reflectionJson.isNullOrBlank()) {
            runCatching { dailyReflectionAdapter.fromJson(reflectionJson) }.getOrNull() ?: DailyReflectionState()
        } else {
            DailyReflectionState()
        }

        val goalsJson = prefs[Keys.TODAY_GOALS_JSON]
        val parsedGoals = if (!goalsJson.isNullOrBlank()) {
            runCatching { todayGoalsAdapter.fromJson(goalsJson) }.getOrNull() ?: TodayGoalsState()
        } else {
            TodayGoalsState()
        }

        val fallbackCity = WeatherCity.findByKey(prefs[Keys.CITY_KEY] ?: WeatherCity.Presets.first().key)
        val savedName = prefs[Keys.CITY_NAME]?.takeIf { it.isNotBlank() } ?: fallbackCity.name
        val savedLat = prefs[Keys.CITY_LAT]?.toDoubleOrNull() ?: fallbackCity.latitude
        val savedLon = prefs[Keys.CITY_LON]?.toDoubleOrNull() ?: fallbackCity.longitude

        StoredDashboardPrefs(
            cityKey = fallbackCity.key.takeIf { savedName == fallbackCity.name } ?: (prefs[Keys.CITY_KEY] ?: fallbackCity.key),
            cityName = savedName,
            cityLat = savedLat,
            cityLon = savedLon,
            rssUrl = prefs[Keys.RSS_URL] ?: "https://feeds.bbci.co.uk/japanese/rss.xml",
            workerUrl = prefs[Keys.WORKER_URL] ?: "",
            webClientIdOverride = resolvedClientId,
            widgetConfig = WidgetConfig(
                showClock = prefs[Keys.SHOW_CLOCK] ?: true,
                showSchedule = prefs[Keys.SHOW_SCHEDULE] ?: true,
                showNews = prefs[Keys.SHOW_NEWS] ?: true,
                showWeather = prefs[Keys.SHOW_WEATHER] ?: true,
                showActivity = prefs[Keys.SHOW_ACTIVITY] ?: true,
                showHabits = prefs[Keys.SHOW_HABITS] ?: true,
                showTodayGoals = prefs[Keys.SHOW_TODAY_GOALS] ?: true,
                showReflection = prefs[Keys.SHOW_REFLECTION] ?: true,
                use24HourClock = prefs[Keys.USE_24H_CLOCK] ?: true,
                blinkColon = prefs[Keys.BLINK_COLON] ?: true,
                swapMainColumns = prefs[Keys.SWAP_MAIN_COLUMNS] ?: false,
                swapScheduleAndWeather = prefs[Keys.SWAP_SCHEDULE_WEATHER] ?: false,
                boardOrder = DashboardBoard.normalizeOrder(
                    prefs[Keys.BOARD_ORDER]
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()
                ).map { it.key },
                themeMode = AppThemeMode.fromKey(prefs[Keys.THEME_MODE]).key,
                themePalette = AppThemePalette.fromKey(prefs[Keys.THEME_PALETTE]).key
            ),
            alarmConfig = AlarmConfig(
                month = prefs[Keys.ALARM_MONTH] ?: 12,
                day = prefs[Keys.ALARM_DAY] ?: 30,
                hour = prefs[Keys.ALARM_HOUR] ?: 21,
                minute = prefs[Keys.ALARM_MINUTE] ?: 30,
                enabled = prefs[Keys.ALARM_ENABLED] ?: false
            ),
            localTasks = parsedTasks,
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            userName = prefs[Keys.USER_NAME] ?: "",
            userPhoto = prefs[Keys.USER_PHOTO] ?: "",
            stepSnapshot = StepTrackerSnapshot(
                dateKey = prefs[Keys.STEP_DATE].orEmpty(),
                baselineSensorTotal = prefs[Keys.STEP_BASELINE]?.toLongOrNull() ?: -1L,
                todaySteps = prefs[Keys.STEP_TODAY] ?: 0,
                todayActiveMinutes = prefs[Keys.STEP_ACTIVE_MINS] ?: 0,
                lastActiveMinuteEpoch = prefs[Keys.STEP_LAST_MIN_EPOCH]?.toLongOrNull() ?: 0L
            ),
            stepsGoal = (prefs[Keys.GOAL_STEPS] ?: 8000).coerceAtLeast(100),
            caloriesGoalKcal = (prefs[Keys.GOAL_CALORIES] ?: 400).coerceAtLeast(50),
            activeMinutesGoal = (prefs[Keys.GOAL_ACTIVE_MINS] ?: 30).coerceAtLeast(5),
            sleepGoalMinutes = (prefs[Keys.GOAL_SLEEP_MINS] ?: 420).coerceIn(180, 720),
            habitConfig = parsedHabitConfig,
            dailyReflection = parsedReflection,
            todayGoals = parsedGoals
        )
    }

    suspend fun saveCity(city: WeatherCity) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.CITY_KEY] = city.key
            prefs[Keys.CITY_NAME] = city.name
            prefs[Keys.CITY_LAT] = city.latitude.toString()
            prefs[Keys.CITY_LON] = city.longitude.toString()
        }
    }

    suspend fun saveRssUrl(rssUrl: String) {
        context.dashboardDataStore.edit { it[Keys.RSS_URL] = rssUrl }
    }

    suspend fun saveWorkerUrl(workerUrl: String) {
        context.dashboardDataStore.edit { it[Keys.WORKER_URL] = workerUrl.trim().trimEnd('/') }
    }

    suspend fun saveWebClientIdOverride(clientId: String) {
        context.dashboardDataStore.edit { it[Keys.WEB_CLIENT_ID] = clientId.trim() }
    }

    suspend fun saveWidgetConfig(config: WidgetConfig) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.SHOW_CLOCK] = config.showClock
            prefs[Keys.SHOW_SCHEDULE] = config.showSchedule
            prefs[Keys.SHOW_NEWS] = config.showNews
            prefs[Keys.SHOW_WEATHER] = config.showWeather
            prefs[Keys.SHOW_ACTIVITY] = config.showActivity
            prefs[Keys.SHOW_HABITS] = config.showHabits
            prefs[Keys.SHOW_TODAY_GOALS] = config.showTodayGoals
            prefs[Keys.SHOW_REFLECTION] = config.showReflection
            prefs[Keys.USE_24H_CLOCK] = config.use24HourClock
            prefs[Keys.BLINK_COLON] = config.blinkColon
            prefs[Keys.SWAP_MAIN_COLUMNS] = config.swapMainColumns
            prefs[Keys.SWAP_SCHEDULE_WEATHER] = config.swapScheduleAndWeather
            prefs[Keys.BOARD_ORDER] = DashboardBoard.normalizeOrder(config.boardOrder)
                .joinToString(",") { it.key }
            prefs[Keys.THEME_MODE] = AppThemeMode.fromKey(config.themeMode).key
            prefs[Keys.THEME_PALETTE] = AppThemePalette.fromKey(config.themePalette).key
        }
    }

    suspend fun saveHabitConfig(config: HabitConfig) {
        val json = habitConfigAdapter.toJson(config)
        context.dashboardDataStore.edit { it[Keys.HABIT_CONFIG_JSON] = json }
    }

    suspend fun saveDailyReflection(state: DailyReflectionState) {
        val json = dailyReflectionAdapter.toJson(state)
        context.dashboardDataStore.edit { it[Keys.DAILY_REFLECTION_JSON] = json }
    }

    suspend fun saveTodayGoals(state: TodayGoalsState) {
        val json = todayGoalsAdapter.toJson(state)
        context.dashboardDataStore.edit { it[Keys.TODAY_GOALS_JSON] = json }
    }

    suspend fun saveAlarmConfig(alarm: AlarmConfig) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.ALARM_MONTH] = alarm.month
            prefs[Keys.ALARM_DAY] = alarm.day
            prefs[Keys.ALARM_HOUR] = alarm.hour
            prefs[Keys.ALARM_MINUTE] = alarm.minute
            prefs[Keys.ALARM_ENABLED] = alarm.enabled
        }
    }

    suspend fun saveLocalTasks(tasks: List<TodoTask>) {
        val json = taskListAdapter.toJson(tasks)
        context.dashboardDataStore.edit { it[Keys.LOCAL_TASKS_JSON] = json }
    }

    suspend fun saveUserProfile(email: String, name: String, photoUrl: String) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.USER_EMAIL] = email
            prefs[Keys.USER_NAME] = name
            prefs[Keys.USER_PHOTO] = photoUrl
        }
    }

    suspend fun saveStepSnapshot(snapshot: StepTrackerSnapshot) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.STEP_DATE] = snapshot.dateKey
            prefs[Keys.STEP_BASELINE] = snapshot.baselineSensorTotal.toString()
            prefs[Keys.STEP_TODAY] = snapshot.todaySteps
            prefs[Keys.STEP_ACTIVE_MINS] = snapshot.todayActiveMinutes
            prefs[Keys.STEP_LAST_MIN_EPOCH] = snapshot.lastActiveMinuteEpoch.toString()
        }
    }

    suspend fun saveActivityGoals(
        stepsGoal: Int,
        caloriesGoalKcal: Int,
        activeMinutesGoal: Int,
        sleepGoalMinutes: Int = 420
    ) {
        context.dashboardDataStore.edit { prefs ->
            prefs[Keys.GOAL_STEPS] = stepsGoal.coerceIn(500, 100_000)
            prefs[Keys.GOAL_CALORIES] = caloriesGoalKcal.coerceIn(50, 10_000)
            prefs[Keys.GOAL_ACTIVE_MINS] = activeMinutesGoal.coerceIn(5, 600)
            prefs[Keys.GOAL_SLEEP_MINS] = sleepGoalMinutes.coerceIn(180, 720)
        }
    }
}
