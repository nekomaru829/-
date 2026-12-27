package com.example.model

enum class LeftBottomMode {
    TIMELINE,
    TIMETABLE,
    TASKS
}

enum class DockPanel {
    NONE,
    WEATHER,
    CALENDAR,
    ACTIVITY,
    WIDGET_EDIT
}

enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    RAIN,
    SNOW,
    STORM
}

data class WeatherCity(
    val key: String,
    val name: String,
    val latitude: Double,
    val longitude: Double
) {
    companion object {
        val Presets = listOf(
            WeatherCity("tokyo", "東京", 35.6762, 139.6503),
            WeatherCity("yokohama", "横浜", 35.4437, 139.6380),
            WeatherCity("osaka", "大阪", 34.6937, 135.5023),
            WeatherCity("kyoto", "京都", 35.0116, 135.7681),
            WeatherCity("kobe", "神戸", 34.6901, 135.1955),
            WeatherCity("nagoya", "名古屋", 35.1815, 136.9066),
            WeatherCity("sapporo", "札幌", 43.0618, 141.3545),
            WeatherCity("sendai", "仙台", 38.2682, 140.8694),
            WeatherCity("niigata", "新潟", 37.9161, 139.0364),
            WeatherCity("kanazawa", "金沢", 36.5613, 136.6562),
            WeatherCity("hiroshima", "広島", 34.3853, 132.4553),
            WeatherCity("takamatsu", "高松", 34.3428, 134.0466),
            WeatherCity("fukuoka", "福岡", 33.5902, 130.4017),
            WeatherCity("kagoshima", "鹿児島", 31.5966, 130.5571),
            WeatherCity("naha", "那覇", 26.2124, 127.6809)
        )

        fun findByKey(key: String): WeatherCity =
            Presets.firstOrNull { it.key == key } ?: Presets.first()
    }
}

enum class UmbrellaLevel {
    NONE,
    FOLDING,
    FULL
}

data class HourlyPrecipPoint(
    val hourLabel: String,
    val probability: Int,
    val precipitationMm: Double = 0.0
)

data class RainRadarFrame(
    val timeEpochSec: Long,
    val path: String = "",
    val baseTime: String = "",
    val validTime: String = "",
    val tileLayer: String = "hrpns",
    val frameHost: String = ""
)

data class RainRadarData(
    val host: String = "https://www.jma.go.jp/bosai/jmatile/data/nowc",
    val frames: List<RainRadarFrame> = emptyList(),
    val centerLat: Double = 35.6762,
    val centerLon: Double = 139.6503,
    val zoom: Int = 7,
    val isJmaNowcast: Boolean = false
)

data class JmaWarningItem(
    val name: String,
    val isSpecial: Boolean = false,
    val isWarning: Boolean = false
)

data class AirQualityData(
    val aqi: Int,
    val pm25: Double,
    val pm10: Double,
    val label: String
)

data class GdacsAlertItem(
    val title: String,
    val eventType: String,
    val alertLevel: String,
    val distanceKm: Int
)

data class SunTimes(
    val sunrise: String,
    val sunset: String
)

enum class HealthConnectStatus {
    UNAVAILABLE,
    UPDATE_REQUIRED,
    AVAILABLE_NOT_CONNECTED,
    CONNECTED
}

data class DailyStepPoint(
    val dayLabel: String,
    val isoDate: String,
    val steps: Int,
    val isToday: Boolean = false
)

enum class SleepStageType {
    AWAKE,
    REM,
    LIGHT,
    DEEP,
    UNKNOWN
}

data class SleepStageSegment(
    val stage: SleepStageType,
    val startEpochSec: Long,
    val endEpochSec: Long
)

data class SleepDetailSummary(
    val totalMinutes: Int = 0,
    val bedTimeLabel: String = "",
    val wakeTimeLabel: String = "",
    val remMinutes: Int = 0,
    val lightMinutes: Int = 0,
    val deepMinutes: Int = 0,
    val awakeMinutes: Int = 0,
    val segments: List<SleepStageSegment> = emptyList()
)

data class ActivityStats(
    val steps: Int = 0,
    val caloriesKcal: Int = 0,
    val activeMinutes: Int = 0,
    val stepsGoal: Int = 8000,
    val caloriesGoalKcal: Int = 400,
    val activeMinutesGoal: Int = 30,
    val weeklySteps: List<DailyStepPoint> = emptyList(),
    val lastNightSleepMinutes: Int = 0,
    val lastNightSleepDetail: SleepDetailSummary = SleepDetailSummary(),
    val sleepGoalMinutes: Int = 420, // 7 hours
    val hasSleepPermission: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val isSensorAvailable: Boolean = true,
    val healthConnectStatus: HealthConnectStatus = HealthConnectStatus.UNAVAILABLE,
    val isHealthConnectLoading: Boolean = false,
    val healthConnectError: String? = null,
    val sourceLabel: String = ""
)

data class HourlyWeatherSlot(
    val hourLabel: String,
    val condition: WeatherCondition,
    val precipitationProbability: Int,
    val temperatureC: Int
)

data class WeatherData(
    val cityName: String,
    val currentTempC: Int,
    val maxTempC: Int,
    val minTempC: Int,
    val apparentTempC: Int,
    val humidityPercent: Int,
    val windSpeedMs: Int,
    val visibilityKm: Int,
    val condition: WeatherCondition,
    val hourlySlots: List<HourlyWeatherSlot>,
    val currentPrecipitationMm: Double = 0.0,
    val umbrellaLevel: UmbrellaLevel = UmbrellaLevel.NONE,
    val umbrellaAdvice: String = "",
    val umbrellaReason: String = "",
    val rainStatusMessage: String = "",
    val hourlyPrecipPoints: List<HourlyPrecipPoint> = emptyList(),
    val radar: RainRadarData? = null,
    val amedasStationName: String = "",
    val isAmedasLive: Boolean = false,
    val jmaForecastText: String = "",
    val warnings: List<JmaWarningItem> = emptyList(),
    val gdacsAlerts: List<GdacsAlertItem> = emptyList(),
    val airQuality: AirQualityData? = null,
    val sunTimes: SunTimes? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

data class RssSourcePreset(
    val key: String,
    val label: String,
    val feedUrl: String
) {
    companion object {
        val Presets = listOf(
            RssSourcePreset("bbc_jp", "BBCニュース", "https://feeds.bbci.co.uk/japanese/rss.xml"),
            RssSourcePreset("nhk", "NHKニュース", "https://www.nhk.or.jp/rss/news/cat0.xml"),
            RssSourcePreset("google_jp", "主要ニュース", "https://news.google.com/rss?hl=ja&gl=JP&ceid=JP:ja")
        )
    }
}

data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val link: String,
    val pubDateLabel: String,
    val sourceName: String,
    val thumbnailUrl: String
)

data class EventAttendee(
    val email: String,
    val displayName: String = "",
    val responseStatus: String = "" // accepted, declined, tentative, needsAction
)

data class EventAttachment(
    val title: String,
    val fileUrl: String = "",
    val mimeType: String = ""
)

data class ScheduleEvent(
    val id: String,
    val title: String,
    val startTime: String,
    val endTime: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val description: String = "",
    val location: String = "",
    val hasNotes: Boolean = description.isNotBlank(),
    val hasLocation: Boolean = location.isNotBlank(),
    val conferenceUrl: String = "",
    val conferenceLabel: String = "",
    val reminders: List<String> = emptyList(),
    val attendees: List<EventAttendee> = emptyList(),
    val organizerName: String = "",
    val organizerEmail: String = "",
    val attachmentTitles: List<String> = emptyList(),
    val attachments: List<EventAttachment> = emptyList(),
    val calendarId: String = "primary",
    val htmlLink: String = "",
    val isoDate: String = "",
    val calendarName: String = "",
    val calendarColorHex: String = ""
)

data class TimetablePeriod(
    val id: String,
    val period: Int,
    val subject: String,
    val detail: String,
    val startTime: String = "",
    val endTime: String = "",
    val dayOfWeek: Int = 0 // 1=Mon .. 7=Sun (ISO DayOfWeek), 0=unspecified
)

data class TodoTask(
    val id: String,
    val title: String,
    val dueLabel: String = "期限なし",
    val dueIsoDate: String = "",
    val dueTimeLabel: String = "",
    val notes: String = "",
    val completed: Boolean = false,
    val isFromGoogleTasks: Boolean = false,
    val taskListId: String = "@default",
    val listName: String = "タスク"
)

data class AlarmConfig(
    val month: Int = 12,
    val day: Int = 30,
    val hour: Int = 21,
    val minute: Int = 30,
    val enabled: Boolean = false
)

enum class DashboardBoard(val key: String, val label: String) {
    CLOCK("clock", "時計"),
    SCHEDULE("schedule", "予定・時間割・タスク"),
    REFLECTION("reflection", "今日の振り返り"),
    TODAY_GOALS("today_goals", "今日の目標"),
    HABITS("habits", "習慣"),
    ACTIVITY("activity", "アクティビティ"),
    NEWS("news", "ニュース"),
    WEATHER("weather", "天気");

    companion object {
        val DefaultOrder: List<DashboardBoard> = listOf(
            CLOCK,
            SCHEDULE,
            REFLECTION,
            TODAY_GOALS,
            HABITS,
            ACTIVITY,
            NEWS,
            WEATHER
        )

        fun normalizeOrder(rawKeys: List<String>): List<DashboardBoard> {
            val resolved = rawKeys.mapNotNull { key -> entries.firstOrNull { it.key == key } }.distinct()
            val missing = DefaultOrder.filterNot { it in resolved }
            return resolved + missing
        }

        fun moveBoard(currentKeys: List<String>, fromIndex: Int, toIndex: Int): List<String> {
            val list = normalizeOrder(currentKeys).toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
                return list.map { it.key }
            }
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            return list.map { it.key }
        }

        fun swapBoards(currentKeys: List<String>, a: DashboardBoard, b: DashboardBoard): List<String> {
            val list = normalizeOrder(currentKeys).toMutableList()
            val idxA = list.indexOf(a)
            val idxB = list.indexOf(b)
            if (idxA >= 0 && idxB >= 0 && idxA != idxB) {
                val tmp = list[idxA]
                list[idxA] = list[idxB]
                list[idxB] = tmp
            }
            return list.map { it.key }
        }
    }
}

enum class AppThemeMode(val key: String, val label: String) {
    SYSTEM("system", "システム"),
    LIGHT("light", "ライト"),
    DARK("dark", "ダーク");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppThemePalette(val key: String, val label: String) {
    DYNAMIC("dynamic", "壁紙連動"),
    BLUE("blue", "ブルー"),
    GREEN("green", "グリーン"),
    YELLOW("yellow", "イエロー"),
    PINK("pink", "ピンク"),
    PURPLE("purple", "パープル"),
    TEAL("teal", "ティール"),
    ORANGE("orange", "オレンジ"),
    SLATE("slate", "モノトーン");

    companion object {
        fun fromKey(key: String?): AppThemePalette =
            entries.firstOrNull { it.key == key } ?: DYNAMIC
    }
}

data class WidgetConfig(
    val showClock: Boolean = true,
    val showSchedule: Boolean = true,
    val showNews: Boolean = true,
    val showWeather: Boolean = true,
    val showActivity: Boolean = true,
    val showHabits: Boolean = true,
    val showTodayGoals: Boolean = true,
    val showReflection: Boolean = true,
    val use24HourClock: Boolean = true,
    val blinkColon: Boolean = true,
    val swapMainColumns: Boolean = false,
    val swapScheduleAndWeather: Boolean = false,
    val boardOrder: List<String> = DashboardBoard.DefaultOrder.map { it.key },
    val themeMode: String = AppThemeMode.SYSTEM.key,
    val themePalette: String = AppThemePalette.DYNAMIC.key
)

enum class ReflectionMood(val label: String) {
    GREAT("充実"),
    GOOD("すっきり"),
    NORMAL("ふつう"),
    TIRED("つかれた")
}

data class TodayGoalItem(
    val id: String,
    val text: String,
    val suggestedSlot: String = "",
    val reason: String = "",
    val completed: Boolean = false,
    val priorityOrder: Int = 0
)

data class TodayGoalsState(
    val targetDateIso: String = "",
    val sourceDateIso: String = "",
    val goals: List<TodayGoalItem> = emptyList(),
    val arrangedAtLabel: String = "",
    val arrangementNote: String = "",
    val isArrangedByAi: Boolean = false
)

data class DailyReflectionState(
    val reflectionDateIso: String = "",
    val mood: ReflectionMood = ReflectionMood.NORMAL,
    val doneNote: String = "",
    val undoneNote: String = "",
    val tomorrowGoalsInput: String = "",
    val generatedTitle: String = "",
    val generatedSummary: String = "",
    val generatedKeepBody: String = "",
    val loadedSources: List<String> = emptyList(),
    val generatedAtLabel: String = "",
    val exportedToKeep: Boolean = false,
    val isBedtimeDismissed: Boolean = false
)

data class GoogleUserSession(
    val isSignedIn: Boolean = false,
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val idToken: String = "",
    val accessToken: String = "",
    val workerSessionToken: String = ""
)

data class DashboardUiState(
    val dateText: String = "12/18",
    val weekdayText: String = "金",
    val hourText: String = "21",
    val minuteText: String = "30",
    val amPmLabel: String = "",
    val isColonVisible: Boolean = true,
    val currentMinutesOfDay: Int = 21 * 60 + 30,
    val leftBottomMode: LeftBottomMode = LeftBottomMode.TIMELINE,
    val scheduleEvents: List<ScheduleEvent> = emptyList(),
    val timetablePeriods: List<TimetablePeriod> = emptyList(),
    val timetableDayEvents: Map<Int, List<String>> = emptyMap(),
    val tasks: List<TodoTask> = emptyList(),
    val newsArticles: List<NewsArticle> = emptyList(),
    val selectedArticleIndex: Int = 0,
    val openedArticle: NewsArticle? = null,
    val isNewsLoading: Boolean = false,
    val newsError: String? = null,
    val citySearchResults: List<WeatherCity> = emptyList(),
    val isSearchingCity: Boolean = false,
    val citySearchError: String? = null,
    val tasksStatusMessage: String? = null,
    val activityStats: ActivityStats = ActivityStats(),
    val weather: WeatherData = WeatherData(
        cityName = "東京",
        currentTempC = 0,
        maxTempC = 0,
        minTempC = 0,
        apparentTempC = 0,
        humidityPercent = 0,
        windSpeedMs = 0,
        visibilityKm = 0,
        condition = WeatherCondition.CLEAR,
        hourlySlots = emptyList(),
        isLoading = true
    ),
    val selectedCity: WeatherCity = WeatherCity.Presets.first(),
    val selectedRssUrl: String = RssSourcePreset.Presets.first().feedUrl,
    val workerUrl: String = "",
    val webClientIdOverride: String = "",
    val googleUser: GoogleUserSession = GoogleUserSession(),
    val isCalendarSyncing: Boolean = false,
    val calendarStatusMessage: String? = null,
    val isDockVisible: Boolean = false,
    val activeDockPanel: DockPanel = DockPanel.NONE,
    val alarmConfig: AlarmConfig = AlarmConfig(),
    val isAlarmRinging: Boolean = false,
    val widgetConfig: WidgetConfig = WidgetConfig(),
    val habitConfig: HabitConfig = HabitConfig(),
    val activeHabitSession: ActiveHabitSession? = null,
    val isHabitAiLoading: Boolean = false,
    val habitAiStreamStatus: HabitAiStreamStatus = HabitAiStreamStatus(),
    val habitAiError: String? = null,
    val todayGoals: TodayGoalsState = TodayGoalsState(),
    val isTodayGoalsArranging: Boolean = false,
    val dailyReflection: DailyReflectionState = DailyReflectionState(),
    val isReflectionGenerating: Boolean = false,
    val reflectionStatusText: String = "",
    val reflectionError: String? = null,
    val isRefreshingAll: Boolean = false,
    val todayScreenTimeMinutes: Int? = null,
    val isOnline: Boolean = true
)
