package com.example

import com.example.data.HabitAiRepository
import com.example.data.JapaneseWeatherSources
import com.example.data.PlaceholderHabitAiService
import com.example.data.buildAuthorizedAiContext
import com.example.data.formatReflectionKeepTitle
import com.example.model.ActivityStats
import com.example.model.AppThemeMode
import com.example.model.AppThemePalette
import com.example.model.DashboardBoard
import com.example.model.DashboardUiState
import com.example.model.HabitContextConfig
import com.example.model.HabitMotionType
import com.example.model.HabitVerificationType
import com.example.model.ReflectionMood
import com.example.model.ScheduleEvent
import com.example.model.TimetablePeriod
import com.example.model.TodoTask
import com.example.model.UmbrellaLevel
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import com.example.ui.components.isReflectionWindowActive
import com.example.ui.components.resolveReflectionDate
import com.example.ui.components.resolveTimeGreeting
import com.example.ui.components.toRoughJapaneseLabel
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class HabitAndWeatherLogicTest {

    @Test
    fun parseHabitRoutineJson_parsesValidMotionVerificationAndClampsValues() {
        val repo = HabitAiRepository()
        val json = """
            {
              "routineTitle": "リフレッシュ習慣",
              "steps": [
                {
                  "title": "100m歩く",
                  "motionType": "WALK",
                  "verificationType": "WALK_DISTANCE",
                  "targetValue": 100,
                  "unit": "m"
                },
                {
                  "title": "お茶を飲む",
                  "motionType": "DRINK_TEA",
                  "verificationType": "LONG_PRESS_HOLD",
                  "targetValue": 999,
                  "unit": ""
                },
                {
                  "title": "2分歯磨き",
                  "motionType": "BRUSH_TEETH",
                  "verificationType": "MOTION_RHYTHM",
                  "targetValue": 5,
                  "unit": "秒"
                }
              ]
            }
        """.trimIndent()

        val routine = repo.parseHabitRoutineJson(json)
        assertEquals("リフレッシュ習慣", routine.title)
        assertEquals(3, routine.steps.size)

        assertEquals(HabitMotionType.WALK, routine.steps[0].motionType)
        assertEquals(HabitVerificationType.WALK_DISTANCE, routine.steps[0].verificationType)
        assertEquals(100, routine.steps[0].targetValue)
        assertEquals("m", routine.steps[0].unit)

        assertEquals(HabitMotionType.DRINK_TEA, routine.steps[1].motionType)
        assertEquals(HabitVerificationType.LONG_PRESS_HOLD, routine.steps[1].verificationType)
        assertEquals(20, routine.steps[1].targetValue) // clamped
        assertEquals("回", routine.steps[1].unit) // fallback unit

        assertEquals(HabitMotionType.BRUSH_TEETH, routine.steps[2].motionType)
        assertEquals(HabitVerificationType.MOTION_RHYTHM, routine.steps[2].verificationType)
        assertEquals(15, routine.steps[2].targetValue) // min clamped
    }

    @Test
    fun mapJmaWeatherTextToCondition_prefersLeadingPrimarySegment() {
        assertEquals(
            WeatherCondition.CLEAR,
            JapaneseWeatherSources.mapJmaWeatherTextToCondition("晴れ 夜 雨")
        )
        assertEquals(
            WeatherCondition.PARTLY_CLOUDY,
            JapaneseWeatherSources.mapJmaWeatherTextToCondition("晴れ ときどき くもり")
        )
        assertEquals(
            WeatherCondition.CLOUDY,
            JapaneseWeatherSources.mapJmaWeatherTextToCondition("くもり のち 雨")
        )
        assertEquals(
            WeatherCondition.RAIN,
            JapaneseWeatherSources.mapJmaWeatherTextToCondition("雨 夕方から雪")
        )
    }

    @Test
    fun extractPartialSnapshot_parsesCompletedStepsWhileJsonStillStreaming() {
        val repo = HabitAiRepository()
        val partial = """
            {
              "routineTitle": "朝リセット",
              "steps": [
                {"title": "100m歩く", "motionType": "WALK", "verificationType": "WALK_DISTANCE", "targetValue": 100, "unit": "m"},
                {"title": "水を飲む", "motionType": "DRINK_WATER", "verificationType": "LONG_PRESS_HOLD", "targetValue": 1, "unit": "杯"},
                {"title": "歯磨
        """.trimIndent()

        val snap = repo.extractPartialSnapshot(partial, sessionTag = 123L)
        assertEquals("朝リセット", snap.routineTitle)
        assertEquals(false, snap.isFinal)
        assertEquals(2, snap.steps.size)
        assertEquals(HabitMotionType.WALK, snap.steps[0].motionType)
        assertEquals(HabitMotionType.DRINK_WATER, snap.steps[1].motionType)
    }

    @Test
    fun fromNameOrKeyword_matchesDailyLifeActionsAcrossCategories() {
        assertEquals(HabitMotionType.OPEN_CURTAIN, HabitMotionType.fromNameOrKeyword("UNKNOWN", "カーテンを開ける"))
        assertEquals(HabitMotionType.BREW_COFFEE, HabitMotionType.fromNameOrKeyword("", "コーヒーを淹れる"))
        assertEquals(HabitMotionType.WASH_DISHES, HabitMotionType.fromNameOrKeyword("", "食器を洗う"))
        assertEquals(HabitMotionType.PHONE_PUT_AWAY, HabitMotionType.fromNameOrKeyword("", "スマホを置く"))
        assertEquals(HabitMotionType.KEYS, HabitMotionType.fromNameOrKeyword("", "鍵を持つ"))
        assertEquals(HabitMotionType.LAUNDRY, HabitMotionType.fromNameOrKeyword("", "洗濯を干す"))
        assertEquals(HabitMotionType.CHAT, HabitMotionType.fromNameOrKeyword("", "友達に返信する"))
        assertEquals(HabitMotionType.MEDICINE, HabitMotionType.fromNameOrKeyword("", "薬を飲む"))
        assertEquals(HabitMotionType.BICYCLE, HabitMotionType.fromNameOrKeyword("BICYCLE", ""))
    }

    @Test
    fun toUserFriendlyAiError_translatesUnexpectedEnglishSdkErrorsToJapanese() {
        val msg = HabitAiRepository.toUserFriendlyAiError(
            IllegalStateException("Something unexpected happened.")
        )
        assertEquals("AIとの通信が一時的に不安定でした。もう一度お試しください。", msg)
    }

    @Test
    fun parseSingleStepJson_parsesPhonePutAwayStep() {
        val repo = HabitAiRepository()
        val json = """
            {"title":"スマホを置く","motionType":"PHONE_PUT_AWAY","verificationType":"LONG_PRESS_HOLD","targetValue":1,"unit":"回"}
        """.trimIndent()
        val step = repo.parseSingleStepJson(json, sessionTag = 77L)
        assertEquals("スマホを置く", step.title)
        assertEquals(HabitMotionType.PHONE_PUT_AWAY, step.motionType)
        assertEquals(HabitVerificationType.LONG_PRESS_HOLD, step.verificationType)
        assertEquals(1, step.targetValue)
        assertEquals("回", step.unit)
    }

    @Test
    fun buildAssignmentPacingSummary_computesDaysLeftAndDailyTarget() {
        val repo = HabitAiRepository()
        val today = java.time.LocalDate.of(2026, 12, 23)
        val tasks = listOf(
            com.example.model.TodoTask(
                id = "t1",
                title = "数学レポート提出",
                dueIsoDate = "2026-12-27",
                notes = "全8ページ"
            ),
            com.example.model.TodoTask(
                id = "t2",
                title = "英語ワーク",
                dueIsoDate = "2026-12-23"
            )
        )
        val events = listOf(
            com.example.model.ScheduleEvent(
                id = "e1",
                title = "化学小テスト",
                startTime = "09:00",
                endTime = "09:45",
                startMinutes = 540,
                endMinutes = 585,
                isoDate = "2026-12-24",
                description = "範囲P10-20"
            )
        )
        val lines = HabitAiRepository.buildAssignmentPacingSummary(tasks, events, today)
        assertEquals(3, lines.size)
        assertTrue(lines[0].contains("あと4日"))
        assertTrue(lines[0].contains("25%相当"))
        assertTrue(lines[1].contains("今日締切"))
        assertTrue(lines[2].contains("明日"))
    }

    @Test
    fun buildTimetableDetailSummary_includesSubjectTimeDetailAndEvents() {
        val periods = listOf(
            TimetablePeriod(
                id = "p1",
                period = 1,
                subject = "数学",
                detail = "コンパス持参",
                startTime = "08:50",
                endTime = "09:40",
                dayOfWeek = 1
            )
        )
        val summary = HabitAiRepository.buildTimetableDetailSummary(periods, mapOf(1 to listOf("朝礼")), maxItems = 5)
        assertTrue(summary.contains("月1限(08:50-09:40):数学[コンパス持参]"))
        assertTrue(summary.contains("行事(月:朝礼)"))
    }

    @Test
    fun parseJmaNowcastTimes_appendsExtendedRasrfForecastBeyondNowcast() {
        val n1 = org.json.JSONArray("""[{"basetime":"20261223000000","validtime":"20261223000000"}]""")
        val n2 = org.json.JSONArray("""[{"basetime":"20261223000000","validtime":"20261223010000"}]""")
        val rasrf = org.json.JSONArray("""[
            {"basetime":"20261223000000","validtime":"20261223010000"},
            {"basetime":"20261223000000","validtime":"20261223030000"},
            {"basetime":"20261223000000","validtime":"20261223060000"}
        ]""")
        val radar = JapaneseWeatherSources.parseJmaNowcastTimes(n1, n2, 35.68, 139.65, rasrf)
        org.junit.Assert.assertNotNull(radar)
        val frames = radar!!.frames
        assertEquals(4, frames.size)
        assertEquals("hrpns", frames[0].tileLayer)
        assertEquals("hrpns", frames[1].tileLayer)
        assertEquals("rasrf", frames[2].tileLayer)
        assertEquals("rasrf", frames[3].tileLayer)
        assertTrue(frames[2].frameHost.contains("/rasrf"))
    }

    @Test
    fun formatReflectionKeepTitle_matchesRequestedFormat() {
        assertEquals("2026/12/23（水）。", formatReflectionKeepTitle(LocalDate.of(2026, 12, 23)))
        assertEquals("2026/1/4（日）。", formatReflectionKeepTitle(LocalDate.of(2026, 1, 4)))
    }

    @Test
    fun reflectionWindow_activeFrom22Until05AndUsesPreviousDateAfterMidnight() {
        assertTrue(isReflectionWindowActive(22))
        assertTrue(isReflectionWindowActive(23))
        assertTrue(isReflectionWindowActive(0))
        assertTrue(isReflectionWindowActive(4))
        assertFalse(isReflectionWindowActive(5))
        assertFalse(isReflectionWindowActive(12))
        assertFalse(isReflectionWindowActive(21))

        val zone = ZoneId.of("Asia/Tokyo")
        val lateNight = ZonedDateTime.of(2026, 12, 23, 23, 15, 0, 0, zone)
        val afterMidnight = ZonedDateTime.of(2026, 12, 24, 2, 10, 0, 0, zone)
        assertEquals(LocalDate.of(2026, 12, 23), resolveReflectionDate(lateNight))
        assertEquals(LocalDate.of(2026, 12, 23), resolveReflectionDate(afterMidnight))
    }

    @Test
    fun buildAuthorizedAiContext_readsAllPermittedItemsAndExcludesDisabledSources() {
        val events = (1..10).map { i ->
            ScheduleEvent(
                id = "e$i",
                title = "予定$i",
                startTime = "09:00",
                endTime = "09:30",
                startMinutes = 540,
                endMinutes = 570,
                isoDate = "2026-12-24"
            )
        }
        val tasks = (1..10).map { i ->
            TodoTask(id = "t$i", title = "タスク$i", completed = (i == 10))
        }
        val uiState = DashboardUiState(
            scheduleEvents = events,
            tasks = tasks,
            timetablePeriods = listOf(TimetablePeriod("p1", 1, "英語", "単語", "08:50", "09:40", 4)),
            timetableDayEvents = mapOf(4 to listOf("集会")),
            activityStats = ActivityStats(steps = 6500, activeMinutes = 40, lastNightSleepMinutes = 420),
            weather = WeatherData(
                cityName = "東京",
                currentTempC = 14,
                maxTempC = 17,
                minTempC = 9,
                apparentTempC = 13,
                humidityPercent = 65,
                windSpeedMs = 3,
                visibilityKm = 10,
                condition = WeatherCondition.RAIN,
                hourlySlots = emptyList(),
                umbrellaLevel = UmbrellaLevel.FULL,
                umbrellaAdvice = "今日は傘を持っていきましょう",
                umbrellaReason = "現在雨が降っており、この後も降水が続く見込みです。"
            )
        )

        val allEnabled = buildAuthorizedAiContext(
            uiState = uiState,
            cfg = HabitContextConfig(
                includeWeather = true,
                includeTimetable = true,
                includeScheduleAndTasks = true,
                includeActivity = true,
                includeScreenTime = true
            ),
            screenTimeMinutes = 135
        )
        assertEquals(10, allEnabled.scheduleEvents.size)
        assertEquals(9, allEnabled.pendingTasks.size)
        assertEquals(1, allEnabled.completedTasks.size)
        assertTrue(allEnabled.toPromptText().contains("予定10"))
        assertTrue(allEnabled.toPromptText().contains("タスク10"))
        assertTrue(allEnabled.toPromptText().contains("集会"))
        assertTrue(allEnabled.toPromptText().contains("現在雨が降っており"))

        val limited = buildAuthorizedAiContext(
            uiState = uiState,
            cfg = HabitContextConfig(
                includeWeather = false,
                includeTimetable = false,
                includeScheduleAndTasks = false,
                includeActivity = false,
                includeScreenTime = true
            ),
            screenTimeMinutes = 135
        )
        assertEquals(0, limited.scheduleEvents.size)
        assertEquals(0, limited.pendingTasks.size)
        assertEquals(null, limited.weatherSummary)
        assertEquals(null, limited.steps)
        assertEquals(135, limited.screenTimeMinutes)
        assertFalse(limited.toPromptText().contains("予定"))
        assertFalse(limited.toPromptText().contains("傘"))
    }

    @Test
    fun placeholderAi_generatesReflectionAndPrioritizesGoalsUsingPermittedContext() = runBlocking {
        val service = PlaceholderHabitAiService()
        val uiState = DashboardUiState(
            tasks = listOf(TodoTask(id = "t1", title = "数学レポート提出", dueIsoDate = "2026-12-24")),
            weather = WeatherData(
                cityName = "東京",
                currentTempC = 12,
                maxTempC = 15,
                minTempC = 8,
                apparentTempC = 11,
                humidityPercent = 80,
                windSpeedMs = 4,
                visibilityKm = 8,
                condition = WeatherCondition.RAIN,
                hourlySlots = emptyList(),
                umbrellaLevel = UmbrellaLevel.FULL,
                umbrellaAdvice = "今日は傘を持っていきましょう",
                umbrellaReason = "現在雨が降っています。"
            )
        )
        val cfg = HabitContextConfig(
            includeWeather = true,
            includeTimetable = true,
            includeScheduleAndTasks = true,
            includeActivity = false,
            includeScreenTime = true
        )

        val reflection = service.generateDailyReflection(
            reflectionDateIso = "2026-12-23",
            mood = ReflectionMood.GOOD,
            doneNote = "英単語を復習できた",
            undoneNote = "部屋掃除ができなかった",
            tomorrowGoalsInput = "散歩する\n数学レポートを仕上げる\n寝る前にストレッチ",
            uiState = uiState,
            contextConfig = cfg,
            screenTimeMinutes = 150
        )
        assertEquals("2026/12/23（水）。", reflection.keepTitle)
        assertTrue(reflection.keepBody.contains("今日できなかったこと"))
        assertTrue(reflection.keepBody.contains("部屋掃除ができなかった"))
        assertTrue(reflection.keepBody.contains("スクリーンタイム"))
        assertFalse(reflection.keepBody.contains("歩数")) // activity disabled

        val arranged = service.arrangeDailyGoals(
            targetDateIso = "2026-12-24",
            rawGoals = listOf("寝る前にストレッチ", "散歩する", "数学レポートを仕上げる"),
            uiState = uiState,
            contextConfig = cfg,
            screenTimeMinutes = 150
        )
        assertEquals(3, arranged.arrangedGoals.size)
        assertEquals("数学レポートを仕上げる", arranged.arrangedGoals.first().text)
        assertEquals("寝る前にストレッチ", arranged.arrangedGoals.last().text)
    }

    @Test
    fun resolveTimeGreeting_andRoughWeatherLabel_coverAllRangesAndConditions() {
        assertEquals("おはようございます！", resolveTimeGreeting(5))
        assertEquals("おはようございます！", resolveTimeGreeting(10))
        assertEquals("こんにちは！", resolveTimeGreeting(11))
        assertEquals("こんにちは！", resolveTimeGreeting(16))
        assertEquals("こんばんは！", resolveTimeGreeting(17))
        assertEquals("こんばんは！", resolveTimeGreeting(21))
        assertEquals("", resolveTimeGreeting(22))
        assertEquals("", resolveTimeGreeting(3))

        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey("dark"))
        assertEquals(AppThemeMode.SYSTEM, AppThemeMode.fromKey("unknown"))
        assertEquals(AppThemePalette.PINK, AppThemePalette.fromKey("pink"))
        assertEquals(AppThemePalette.DYNAMIC, AppThemePalette.fromKey(null))
        assertEquals(9, AppThemePalette.entries.size)

        assertEquals("晴れ", WeatherCondition.CLEAR.toRoughJapaneseLabel())
        assertEquals("晴れ・曇り", WeatherCondition.PARTLY_CLOUDY.toRoughJapaneseLabel())
        assertEquals("曇り", WeatherCondition.CLOUDY.toRoughJapaneseLabel())
        assertEquals("雨", WeatherCondition.RAIN.toRoughJapaneseLabel())
        assertEquals("雪", WeatherCondition.SNOW.toRoughJapaneseLabel())
        assertEquals("雷雨", WeatherCondition.STORM.toRoughJapaneseLabel())
    }

    @Test
    fun dashboardBoard_normalizesMovesAndSwapsOrderSafely() {
        val normalized = DashboardBoard.normalizeOrder(listOf("news", "unknown", "news", "clock"))
        assertEquals(DashboardBoard.NEWS, normalized[0])
        assertEquals(DashboardBoard.CLOCK, normalized[1])
        assertEquals(DashboardBoard.DefaultOrder.size, normalized.size)

        val moved = DashboardBoard.moveBoard(
            currentKeys = DashboardBoard.DefaultOrder.map { it.key },
            fromIndex = 5, // ACTIVITY
            toIndex = 1
        )
        assertEquals("activity", moved[1])
        assertEquals("clock", moved[0])

        val swapped = DashboardBoard.swapBoards(
            currentKeys = DashboardBoard.DefaultOrder.map { it.key },
            a = DashboardBoard.SCHEDULE,
            b = DashboardBoard.WEATHER
        )
        assertEquals("weather", swapped[1])
        assertEquals("schedule", swapped.last())
    }
}
