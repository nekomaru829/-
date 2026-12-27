package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.HealthConnectRepository
import com.example.model.DailyStepPoint
import com.example.model.DashboardUiState
import com.example.model.SleepStageSegment
import com.example.model.SleepStageType
import com.example.model.WeatherCondition
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

object WidgetSnapshotStore {
    const val EXTRA_OPEN_TARGET = "extra_open_widget_target"
    const val TARGET_CLOCK = "CLOCK"
    const val TARGET_TIMELINE = "TIMELINE"
    const val TARGET_TIMETABLE = "TIMETABLE"
    const val TARGET_TASKS = "TASKS"
    const val TARGET_ACTIVITY_TODAY = "ACTIVITY_TODAY"
    const val TARGET_ACTIVITY_WEEKLY = "ACTIVITY_WEEKLY"
    const val TARGET_ACTIVITY_SLEEP = "ACTIVITY_SLEEP"
    const val TARGET_NEWS = "NEWS"
    const val TARGET_WEATHER = "WEATHER"

    private const val PREFS = "dashboard_widgets_extra_snapshot"
    private const val KEY_TIMELINE_JSON = "timeline_json"
    private const val KEY_TIMETABLE_JSON = "timetable_json"
    private const val KEY_TIMETABLE_EVENTS_JSON = "timetable_events_json"
    private const val KEY_TIMETABLE_WEEKDAY = "timetable_weekday"
    private const val KEY_TIMETABLE_IS_WEEKEND = "timetable_is_weekend"
    private const val KEY_TASKS_JSON = "tasks_json"
    private const val KEY_TASKS_COUNT = "tasks_count"
    private const val KEY_NEWS_JSON = "news_json"
    private const val KEY_NEWS_SOURCE = "news_source"
    private const val KEY_STEPS = "steps"
    private const val KEY_STEPS_GOAL = "steps_goal"
    private const val KEY_CALORIES = "calories"
    private const val KEY_CALORIES_GOAL = "calories_goal"
    private const val KEY_ACTIVE = "active"
    private const val KEY_ACTIVE_GOAL = "active_goal"
    private const val KEY_WEEKLY_JSON = "weekly_json"
    private const val KEY_SLEEP_MIN = "sleep_min"
    private const val KEY_SLEEP_GOAL = "sleep_goal"
    private const val KEY_SLEEP_BED = "sleep_bed"
    private const val KEY_SLEEP_WAKE = "sleep_wake"
    private const val KEY_SLEEP_REM = "sleep_rem"
    private const val KEY_SLEEP_LIGHT = "sleep_light"
    private const val KEY_SLEEP_DEEP = "sleep_deep"
    private const val KEY_SLEEP_SEGMENTS_JSON = "sleep_segments_json"
    private const val KEY_WEATHER_CITY = "weather_city"
    private const val KEY_WEATHER_TEMP = "weather_temp"
    private const val KEY_WEATHER_COND = "weather_cond"
    private const val KEY_WEATHER_HILO = "weather_hilo"
    private const val KEY_WEATHER_ADVICE = "weather_advice"
    private const val KEY_WEATHER_HOURLY_JSON = "weather_hourly_json"

    fun saveAndUpdateAllExtraWidgets(context: Context, state: DashboardUiState) {
        val tokyoZone = ZoneId.of("Asia/Tokyo")
        val today = LocalDate.now(tokyoZone)
        val isWeekend = today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY
        val targetWeekday = if (isWeekend) 1 else today.dayOfWeek.value.coerceIn(1, 5)

        val timelineArr = JSONArray()
        state.scheduleEvents.sortedBy { it.startMinutes }.take(4).forEach { ev ->
            timelineArr.put(
                JSONObject()
                    .put("time", ev.startTime)
                    .put("title", ev.title)
            )
        }

        val timetableArr = JSONArray()
        val periods = state.timetablePeriods
            .filter { it.dayOfWeek == 0 || it.dayOfWeek == targetWeekday }
            .sortedBy { it.period }
        periods.take(5).forEach { p ->
            timetableArr.put(
                JSONObject()
                    .put("period", p.period.toString())
                    .put("subject", p.subject)
                    .put("detail", p.detail.trim())
            )
        }
        val dayEventsArr = JSONArray()
        state.timetableDayEvents[targetWeekday].orEmpty().forEach { dayEventsArr.put(it) }

        val pendingTasks = state.tasks.filter { !it.completed }
        val tasksArr = JSONArray()
        pendingTasks.take(4).forEach { t ->
            val due = t.dueLabel.takeIf { it.isNotBlank() && it != "期限なし" }.orEmpty()
            tasksArr.put(
                JSONObject()
                    .put("title", t.title)
                    .put("due", due)
            )
        }

        val newsArr = JSONArray()
        state.newsArticles.take(4).forEach { art ->
            newsArr.put(
                JSONObject()
                    .put("title", art.title)
                    .put("source", art.sourceName)
            )
        }
        val newsSource = state.newsArticles.firstOrNull()?.sourceName.orEmpty()

        val weeklyArr = JSONArray()
        state.activityStats.weeklySteps.forEach { pt ->
            weeklyArr.put(
                JSONObject()
                    .put("day", pt.dayLabel)
                    .put("steps", pt.steps)
                    .put("today", pt.isToday)
            )
        }

        val sleepDetail = state.activityStats.lastNightSleepDetail
        val segArr = JSONArray()
        sleepDetail.segments.forEach { s ->
            segArr.put(
                JSONObject()
                    .put("stage", s.stage.name)
                    .put("start", s.startEpochSec)
                    .put("end", s.endEpochSec)
            )
        }

        val condText = when (state.weather.condition) {
            WeatherCondition.CLEAR -> "晴れ"
            WeatherCondition.PARTLY_CLOUDY -> "曇時々晴"
            WeatherCondition.CLOUDY -> "曇り"
            WeatherCondition.RAIN -> "雨"
            WeatherCondition.SNOW -> "雪"
            WeatherCondition.STORM -> "雷雨"
        }
        val tempText = if (state.weather.isLoading && state.weather.currentTempC == 0) "--°" else "${state.weather.currentTempC}°"
        val hiloText = if (state.weather.isLoading && state.weather.maxTempC == 0 && state.weather.minTempC == 0) {
            "最高 --° / 最低 --°"
        } else {
            "最高 ${state.weather.maxTempC}° / 最低 ${state.weather.minTempC}°"
        }
        val hourlyArr = JSONArray()
        state.weather.hourlySlots.take(4).forEach { slot ->
            hourlyArr.put("${slot.hourLabel}\n${slot.temperatureC}° / ${slot.precipitationProbability}%")
        }
        val advice = state.weather.umbrellaAdvice.ifBlank {
            state.weather.rainStatusMessage.ifBlank { "気象庁アメダス実測・予報" }
        }

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_TIMELINE_JSON, timelineArr.toString())
            .putString(KEY_TIMETABLE_JSON, timetableArr.toString())
            .putString(KEY_TIMETABLE_EVENTS_JSON, dayEventsArr.toString())
            .putInt(KEY_TIMETABLE_WEEKDAY, targetWeekday)
            .putBoolean(KEY_TIMETABLE_IS_WEEKEND, isWeekend)
            .putString(KEY_TASKS_JSON, tasksArr.toString())
            .putInt(KEY_TASKS_COUNT, pendingTasks.size)
            .putString(KEY_NEWS_JSON, newsArr.toString())
            .putString(KEY_NEWS_SOURCE, newsSource)
            .putInt(KEY_STEPS, state.activityStats.steps.coerceAtLeast(0))
            .putInt(KEY_STEPS_GOAL, state.activityStats.stepsGoal.coerceAtLeast(1))
            .putInt(KEY_CALORIES, state.activityStats.caloriesKcal.coerceAtLeast(0))
            .putInt(KEY_CALORIES_GOAL, state.activityStats.caloriesGoalKcal.coerceAtLeast(1))
            .putInt(KEY_ACTIVE, state.activityStats.activeMinutes.coerceAtLeast(0))
            .putInt(KEY_ACTIVE_GOAL, state.activityStats.activeMinutesGoal.coerceAtLeast(1))
            .putString(KEY_WEEKLY_JSON, weeklyArr.toString())
            .putInt(KEY_SLEEP_MIN, state.activityStats.lastNightSleepMinutes.coerceAtLeast(0))
            .putInt(KEY_SLEEP_GOAL, state.activityStats.sleepGoalMinutes.coerceAtLeast(60))
            .putString(KEY_SLEEP_BED, sleepDetail.bedTimeLabel)
            .putString(KEY_SLEEP_WAKE, sleepDetail.wakeTimeLabel)
            .putInt(KEY_SLEEP_REM, sleepDetail.remMinutes)
            .putInt(KEY_SLEEP_LIGHT, sleepDetail.lightMinutes)
            .putInt(KEY_SLEEP_DEEP, sleepDetail.deepMinutes)
            .putString(KEY_SLEEP_SEGMENTS_JSON, segArr.toString())
            .putString(KEY_WEATHER_CITY, state.selectedCity.name.ifBlank { "東京" })
            .putString(KEY_WEATHER_TEMP, tempText)
            .putString(KEY_WEATHER_COND, condText)
            .putString(KEY_WEATHER_HILO, hiloText)
            .putString(KEY_WEATHER_ADVICE, advice)
            .putString(KEY_WEATHER_HOURLY_JSON, hourlyArr.toString())
            .apply()

        pushAllExtraWidgets(context)
    }

    fun pushAllExtraWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        fun push(providerClass: Class<*>, builder: (Context) -> RemoteViews) {
            runCatching {
                val ids = manager.getAppWidgetIds(ComponentName(context, providerClass))
                if (ids.isNotEmpty()) {
                    val rv = builder(context)
                    ids.forEach { id -> manager.updateAppWidget(id, rv) }
                }
            }
        }

        push(ClockWidgetProvider::class.java, ::buildClockViews)
        push(TimelineWidgetProvider::class.java, ::buildTimelineViews)
        push(TimetableWidgetProvider::class.java, ::buildTimetableViews)
        push(TasksWidgetProvider::class.java, ::buildTasksViews)
        push(ActivityTodayWidgetProvider::class.java, ::buildActivityTodayViews)
        push(WeeklyStepsWidgetProvider::class.java, ::buildWeeklyStepsViews)
        push(SleepWidgetProvider::class.java, ::buildSleepViews)
        push(NewsWidgetProvider::class.java, ::buildNewsViews)
        push(WeatherWidgetProvider::class.java, ::buildWeatherViews)
    }

    private fun launchPendingIntent(context: Context, target: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TARGET, target)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildClockViews(context: Context): RemoteViews {
        return RemoteViews(context.packageName, R.layout.widget_clock).apply {
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context, TARGET_CLOCK, 101))
        }
    }

    fun buildTimelineViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val items = runCatching {
            val arr = JSONArray(prefs.getString(KEY_TIMELINE_JSON, "[]") ?: "[]")
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                obj.optString("time") to obj.optString("title")
            }
        }.getOrDefault(emptyList())

        val rows = listOf(
            Triple(R.id.widget_tl_row_1, R.id.widget_tl_time_1, R.id.widget_tl_title_1),
            Triple(R.id.widget_tl_row_2, R.id.widget_tl_time_2, R.id.widget_tl_title_2),
            Triple(R.id.widget_tl_row_3, R.id.widget_tl_time_3, R.id.widget_tl_title_3),
            Triple(R.id.widget_tl_row_4, R.id.widget_tl_time_4, R.id.widget_tl_title_4)
        )

        return RemoteViews(context.packageName, R.layout.widget_timeline).apply {
            setTextViewText(R.id.widget_badge, "タイムライン・${items.size}件")
            if (items.isEmpty()) {
                setViewVisibility(R.id.widget_empty, View.VISIBLE)
                rows.forEach { (r, _, _) -> setViewVisibility(r, View.GONE) }
            } else {
                setViewVisibility(R.id.widget_empty, View.GONE)
                rows.forEachIndexed { idx, (r, tId, titleId) ->
                    val pair = items.getOrNull(idx)
                    if (pair != null) {
                        setViewVisibility(r, View.VISIBLE)
                        setTextViewText(tId, pair.first)
                        setTextViewText(titleId, pair.second)
                    } else {
                        setViewVisibility(r, View.GONE)
                    }
                }
            }
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context, TARGET_TIMELINE, 102))
        }
    }

    fun buildTimetableViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val weekday = prefs.getInt(KEY_TIMETABLE_WEEKDAY, 1).coerceIn(1, 5)
        val isWeekend = prefs.getBoolean(KEY_TIMETABLE_IS_WEEKEND, false)
        val dayEvents = runCatching {
            val arr = JSONArray(prefs.getString(KEY_TIMETABLE_EVENTS_JSON, "[]") ?: "[]")
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.getOrDefault(emptyList())
        val items = runCatching {
            val arr = JSONArray(prefs.getString(KEY_TIMETABLE_JSON, "[]") ?: "[]")
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                Triple(
                    obj.optString("period"),
                    obj.optString("subject"),
                    obj.optString("detail")
                )
            }
        }.getOrDefault(emptyList())

        val dayIds = listOf(
            R.id.widget_tt_day_1,
            R.id.widget_tt_day_2,
            R.id.widget_tt_day_3,
            R.id.widget_tt_day_4,
            R.id.widget_tt_day_5
        )
        val rows = listOf(
            listOf(R.id.widget_tt_row_1, R.id.widget_tt_num_1, R.id.widget_tt_subj_1, R.id.widget_tt_detail_1),
            listOf(R.id.widget_tt_row_2, R.id.widget_tt_num_2, R.id.widget_tt_subj_2, R.id.widget_tt_detail_2),
            listOf(R.id.widget_tt_row_3, R.id.widget_tt_num_3, R.id.widget_tt_subj_3, R.id.widget_tt_detail_3),
            listOf(R.id.widget_tt_row_4, R.id.widget_tt_num_4, R.id.widget_tt_subj_4, R.id.widget_tt_detail_4),
            listOf(R.id.widget_tt_row_5, R.id.widget_tt_num_5, R.id.widget_tt_subj_5, R.id.widget_tt_detail_5)
        )

        return RemoteViews(context.packageName, R.layout.widget_timetable).apply {
            setTextViewText(R.id.widget_tt_header_badge, "時間割")
            dayIds.forEachIndexed { idx, id ->
                val isActive = (idx + 1) == weekday
                setInt(id, "setBackgroundResource", if (isActive) R.drawable.widget_bg_cream_pill else 0)
                setTextColor(id, if (isActive) Color.rgb(73, 63, 57) else Color.rgb(184, 170, 151))
            }

            val showEventBadge = dayEvents.isNotEmpty()
            if (isWeekend || showEventBadge) {
                setViewVisibility(R.id.widget_tt_badges_row, View.VISIBLE)
                setViewVisibility(R.id.widget_tt_next_week_badge, if (isWeekend) View.VISIBLE else View.GONE)
                if (showEventBadge) {
                    setViewVisibility(R.id.widget_tt_event_badge, View.VISIBLE)
                    setTextViewText(R.id.widget_tt_event_badge, dayEvents.joinToString(" / "))
                } else {
                    setViewVisibility(R.id.widget_tt_event_badge, View.GONE)
                }
            } else {
                setViewVisibility(R.id.widget_tt_badges_row, View.GONE)
            }

            if (items.isEmpty()) {
                setViewVisibility(R.id.widget_tt_empty, View.VISIBLE)
                rows.forEach { setViewVisibility(it[0], View.GONE) }
            } else {
                setViewVisibility(R.id.widget_tt_empty, View.GONE)
                rows.forEachIndexed { idx, ids ->
                    val entry = items.getOrNull(idx)
                    if (entry != null) {
                        setViewVisibility(ids[0], View.VISIBLE)
                        setTextViewText(ids[1], entry.first)
                        setTextViewText(ids[2], entry.second)
                        setTextViewText(ids[3], entry.third)
                    } else {
                        setViewVisibility(ids[0], View.GONE)
                    }
                }
            }
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context, TARGET_TIMETABLE, 103))
        }
    }

    fun buildTasksViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val count = prefs.getInt(KEY_TASKS_COUNT, 0)
        val items = runCatching {
            val arr = JSONArray(prefs.getString(KEY_TASKS_JSON, "[]") ?: "[]")
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                obj.optString("title") to obj.optString("due")
            }
        }.getOrDefault(emptyList())

        val rows = listOf(
            Triple(R.id.widget_task_row_1, R.id.widget_task_title_1, R.id.widget_task_due_1),
            Triple(R.id.widget_task_row_2, R.id.widget_task_title_2, R.id.widget_task_due_2),
            Triple(R.id.widget_task_row_3, R.id.widget_task_title_3, R.id.widget_task_due_3),
            Triple(R.id.widget_task_row_4, R.id.widget_task_title_4, R.id.widget_task_due_4)
        )

        return RemoteViews(context.packageName, R.layout.widget_tasks).apply {
            setTextViewText(R.id.widget_tasks_badge, "タスク・${count}件")
            if (items.isEmpty()) {
                setViewVisibility(R.id.widget_tasks_empty, View.VISIBLE)
                rows.forEach { (r, _, _) -> setViewVisibility(r, View.GONE) }
            } else {
                setViewVisibility(R.id.widget_tasks_empty, View.GONE)
                rows.forEachIndexed { idx, (r, titleId, dueId) ->
                    val pair = items.getOrNull(idx)
                    if (pair != null) {
                        setViewVisibility(r, View.VISIBLE)
                        setTextViewText(titleId, pair.first)
                        if (pair.second.isNotBlank()) {
                            setViewVisibility(dueId, View.VISIBLE)
                            setTextViewText(dueId, pair.second)
                        } else {
                            setViewVisibility(dueId, View.GONE)
                        }
                    } else {
                        setViewVisibility(r, View.GONE)
                    }
                }
            }
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context, TARGET_TASKS, 104))
        }
    }

    fun buildNewsViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val source = prefs.getString(KEY_NEWS_SOURCE, "") ?: ""
        val items = runCatching {
            val arr = JSONArray(prefs.getString(KEY_NEWS_JSON, "[]") ?: "[]")
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                obj.optString("title") to obj.optString("source")
            }
        }.getOrDefault(emptyList())

        return RemoteViews(context.packageName, R.layout.widget_news).apply {
            setTextViewText(R.id.widget_news_source, source.ifBlank { "最新" })
            if (items.isEmpty()) {
                setViewVisibility(R.id.widget_news_empty, View.VISIBLE)
                setViewVisibility(R.id.widget_news_hero, View.GONE)
                setViewVisibility(R.id.widget_news_hero_sub, View.GONE)
                setViewVisibility(R.id.widget_news_div_1, View.GONE)
                setViewVisibility(R.id.widget_news_row_2, View.GONE)
                setViewVisibility(R.id.widget_news_div_2, View.GONE)
                setViewVisibility(R.id.widget_news_row_3, View.GONE)
                setViewVisibility(R.id.widget_news_div_3, View.GONE)
                setViewVisibility(R.id.widget_news_row_4, View.GONE)
            } else {
                setViewVisibility(R.id.widget_news_empty, View.GONE)
                setViewVisibility(R.id.widget_news_hero, View.VISIBLE)
                setTextViewText(R.id.widget_news_hero, items[0].first)
                if (items[0].second.isNotBlank()) {
                    setViewVisibility(R.id.widget_news_hero_sub, View.VISIBLE)
                    setTextViewText(R.id.widget_news_hero_sub, items[0].second)
                } else {
                    setViewVisibility(R.id.widget_news_hero_sub, View.GONE)
                }

                val extraSlots = listOf(
                    R.id.widget_news_div_1 to R.id.widget_news_row_2,
                    R.id.widget_news_div_2 to R.id.widget_news_row_3,
                    R.id.widget_news_div_3 to R.id.widget_news_row_4
                )
                extraSlots.forEachIndexed { idx, (divId, rowId) ->
                    val entry = items.getOrNull(idx + 1)
                    if (entry != null) {
                        setViewVisibility(divId, View.VISIBLE)
                        setViewVisibility(rowId, View.VISIBLE)
                        setTextViewText(rowId, entry.first)
                    } else {
                        setViewVisibility(divId, View.GONE)
                        setViewVisibility(rowId, View.GONE)
                    }
                }
            }
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context, TARGET_NEWS, 108))
        }
    }

    fun buildActivityTodayViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val fmt = NumberFormat.getNumberInstance(Locale.JAPAN)
        val steps = prefs.getInt(KEY_STEPS, 0)
        val stepsGoal = prefs.getInt(KEY_STEPS_GOAL, 8000).coerceAtLeast(1)
        val kcal = prefs.getInt(KEY_CALORIES, 0)
        val kcalGoal = prefs.getInt(KEY_CALORIES_GOAL, 400).coerceAtLeast(1)
        val active = prefs.getInt(KEY_ACTIVE, 0)
        val activeGoal = prefs.getInt(KEY_ACTIVE_GOAL, 30).coerceAtLeast(1)
        val pct = ((steps.toFloat() / stepsGoal.toFloat()) * 100f).toInt().coerceIn(0, 999)

        val stepsRing = renderRingBitmap(steps.toFloat() / stepsGoal, Color.rgb(220, 201, 174), "${pct.coerceAtMost(999)}%")
        val kcalPct = ((kcal.toFloat() / kcalGoal.toFloat()) * 100f).toInt().coerceIn(0, 999)
        val kcalRing = renderRingBitmap(kcal.toFloat() / kcalGoal, Color.rgb(229, 169, 137), "${kcalPct.coerceAtMost(999)}%")
        val activePct = ((active.toFloat() / activeGoal.toFloat()) * 100f).toInt().coerceIn(0, 999)
        val activeRing = renderRingBitmap(active.toFloat() / activeGoal, Color.rgb(159, 189, 212), "${activePct.coerceAtMost(999)}%")

        return RemoteViews(context.packageName, R.layout.widget_activity_today).apply {
            setTextViewText(R.id.widget_today_pct, "今日・$pct%")
            setImageViewBitmap(R.id.widget_ring_steps, stepsRing)
            setImageViewBitmap(R.id.widget_ring_calories, kcalRing)
            setImageViewBitmap(R.id.widget_ring_active, activeRing)
            setTextViewText(R.id.widget_today_steps, fmt.format(steps))
            setTextViewText(R.id.widget_today_steps_goal, "/ ${fmt.format(stepsGoal)}歩")
            setTextViewText(R.id.widget_today_kcal, fmt.format(kcal))
            setTextViewText(R.id.widget_today_active, active.toString())
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context, TARGET_ACTIVITY_TODAY, 105))
        }
    }

    fun buildWeeklyStepsViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val fmt = NumberFormat.getNumberInstance(Locale.JAPAN)
        val goal = prefs.getInt(KEY_STEPS_GOAL, 8000).coerceAtLeast(1)
        val points = runCatching {
            val arr = JSONArray(prefs.getString(KEY_WEEKLY_JSON, "[]") ?: "[]")
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                DailyStepPoint(
                    dayLabel = o.optString("day", ""),
                    isoDate = "",
                    steps = o.optInt("steps", 0),
                    isToday = o.optBoolean("today", false)
                )
            }
        }.getOrDefault(emptyList()).ifEmpty {
            listOf("月", "火", "水", "木", "金", "土", "日").mapIndexed { i, d ->
                DailyStepPoint(d, "", 0, i == 6)
            }
        }
        val total = points.sumOf { it.steps }
        val chartBmp = renderWeeklyStepsBitmap(points, goal)

        return RemoteViews(context.packageName, R.layout.widget_weekly_steps).apply {
            setTextViewText(R.id.widget_weekly_total, "合計 ${fmt.format(total)}歩")
            setTextViewText(R.id.widget_weekly_goal, "目標 ${fmt.format(goal)}歩/日")
            setImageViewBitmap(R.id.widget_weekly_chart, chartBmp)
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context, TARGET_ACTIVITY_WEEKLY, 106))
        }
    }

    fun buildSleepViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sleepMin = prefs.getInt(KEY_SLEEP_MIN, 0)
        val goalMin = prefs.getInt(KEY_SLEEP_GOAL, 420).coerceAtLeast(60)
        val bed = prefs.getString(KEY_SLEEP_BED, "") ?: ""
        val wake = prefs.getString(KEY_SLEEP_WAKE, "") ?: ""
        val remMin = prefs.getInt(KEY_SLEEP_REM, 0)
        val lightMin = prefs.getInt(KEY_SLEEP_LIGHT, 0)
        val deepMin = prefs.getInt(KEY_SLEEP_DEEP, 0)
        val segments = runCatching {
            val arr = JSONArray(prefs.getString(KEY_SLEEP_SEGMENTS_JSON, "[]") ?: "[]")
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.getJSONObject(idx)
                val type = runCatching { SleepStageType.valueOf(o.optString("stage", "UNKNOWN")) }
                    .getOrDefault(SleepStageType.UNKNOWN)
                val s = o.optLong("start", 0L)
                val e = o.optLong("end", 0L)
                if (type != SleepStageType.UNKNOWN && e > s) SleepStageSegment(type, s, e) else null
            }
        }.getOrDefault(emptyList())

        val durationText = if (sleepMin > 0) HealthConnectRepository.formatSleepDuration(sleepMin) else "記録なし"
        val badgeText = when {
            sleepMin <= 0 -> "記録待機中"
            sleepMin >= goalMin -> "目標達成"
            else -> "あと${HealthConnectRepository.formatSleepDuration(goalMin - sleepMin)}"
        }
        val pct = ((sleepMin.toFloat() / goalMin.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val metaText = if (segments.isNotEmpty()) {
            val range = if (bed.isNotBlank() && wake.isNotBlank()) "$bed–$wake  " else ""
            "${range}レム${remMin}分 / 浅${lightMin}分 / 深${deepMin}分"
        } else {
            "目標 ${HealthConnectRepository.formatSleepDuration(goalMin)}"
        }

        return RemoteViews(context.packageName, R.layout.widget_sleep).apply {
            setTextViewText(R.id.widget_sleep_duration, durationText)
            setTextViewText(R.id.widget_sleep_badge, badgeText)
            setTextViewText(R.id.widget_sleep_meta, metaText)
            if (segments.isNotEmpty()) {
                setViewVisibility(R.id.widget_sleep_chart, View.VISIBLE)
                setViewVisibility(R.id.widget_sleep_ring, View.GONE)
                setImageViewBitmap(R.id.widget_sleep_chart, renderSleepHypnogramBitmap(segments))
            } else {
                setViewVisibility(R.id.widget_sleep_chart, View.GONE)
                setViewVisibility(R.id.widget_sleep_ring, View.VISIBLE)
                setImageViewBitmap(
                    R.id.widget_sleep_ring,
                    renderRingBitmap(pct / 100f, Color.rgb(179, 166, 226), "$pct%")
                )
            }
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context, TARGET_ACTIVITY_SLEEP, 107))
        }
    }

    fun buildWeatherViews(context: Context): RemoteViews {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hourlyList = runCatching {
            val arr = JSONArray(prefs.getString(KEY_WEATHER_HOURLY_JSON, "[]") ?: "[]")
            (0 until arr.length()).map { arr.optString(it) }
        }.getOrDefault(emptyList())
        val hIds = listOf(
            R.id.widget_weather_h1,
            R.id.widget_weather_h2,
            R.id.widget_weather_h3,
            R.id.widget_weather_h4
        )
        return RemoteViews(context.packageName, R.layout.widget_weather).apply {
            setTextViewText(R.id.widget_weather_city, prefs.getString(KEY_WEATHER_CITY, "東京") ?: "東京")
            setTextViewText(R.id.widget_weather_temp, prefs.getString(KEY_WEATHER_TEMP, "--°") ?: "--°")
            setTextViewText(R.id.widget_weather_cond, prefs.getString(KEY_WEATHER_COND, "天気") ?: "天気")
            setTextViewText(R.id.widget_weather_hilo, prefs.getString(KEY_WEATHER_HILO, "最高 --° / 最低 --°") ?: "最高 --° / 最低 --°")
            setTextViewText(R.id.widget_weather_advice, prefs.getString(KEY_WEATHER_ADVICE, "気象庁アメダス実測・予報") ?: "気象庁アメダス実測・予報")
            hIds.forEachIndexed { idx, id ->
                setTextViewText(id, hourlyList.getOrNull(idx).orEmpty())
            }
            setOnClickPendingIntent(R.id.widget_root, launchPendingIntent(context, TARGET_WEATHER, 109))
        }
    }

    private fun renderRingBitmap(progress: Float, activeColor: Int, centerText: String): Bitmap {
        val size = 180
        val stroke = 16f
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pad = stroke / 2f + 6f
        val rect = RectF(pad, pad, size - pad, size - pad)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 200, 186, 166)
            style = Paint.Style.STROKE
            strokeWidth = stroke
        }
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)

        val sweep = (progress.coerceIn(0f, 1f)) * 360f
        if (sweep > 0.5f) {
            val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = activeColor
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(rect, -90f, sweep, false, activePaint)
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(236, 228, 216)
            textSize = 36f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        val fm = textPaint.fontMetrics
        val baseline = (size / 2f) - (fm.ascent + fm.descent) / 2f
        canvas.drawText(centerText, size / 2f, baseline, textPaint)
        return bmp
    }

    private fun renderWeeklyStepsBitmap(points: List<DailyStepPoint>, goal: Int): Bitmap {
        val w = 560
        val h = 190
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val maxVal = maxOf(goal, points.maxOfOrNull { it.steps } ?: 0, 1000).toFloat()
        val labelSpace = 34f
        val chartH = h - labelSpace - 10f
        val slotW = w.toFloat() / points.size.coerceAtLeast(1)
        val barW = slotW * 0.50f

        val goalRatio = (goal / maxVal).coerceIn(0f, 1f)
        val goalY = 10f + chartH * (1f - goalRatio)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 220, 201, 174)
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
        }
        canvas.drawLine(0f, goalY, w.toFloat(), goalY, linePaint)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }

        points.forEachIndexed { idx, pt ->
            val ratio = (pt.steps / maxVal).coerceIn(0f, 1f)
            val barH = maxOf(chartH * ratio, if (pt.steps > 0) 10f else 5f)
            val left = idx * slotW + (slotW - barW) / 2f
            val top = 10f + chartH - barH
            barPaint.color = when {
                pt.isToday -> Color.rgb(229, 169, 137)
                pt.steps >= goal -> Color.rgb(220, 201, 174)
                else -> Color.argb(140, 190, 176, 155)
            }
            canvas.drawRoundRect(RectF(left, top, left + barW, 10f + chartH), 8f, 8f, barPaint)

            textPaint.color = if (pt.isToday) Color.rgb(243, 239, 230) else Color.argb(170, 201, 187, 166)
            canvas.drawText(pt.dayLabel, idx * slotW + slotW / 2f, h - 6f, textPaint)
        }
        return bmp
    }

    private fun renderSleepHypnogramBitmap(segments: List<SleepStageSegment>): Bitmap {
        val w = 560
        val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val minEpoch = segments.minOfOrNull { it.startEpochSec } ?: 0L
        val maxEpoch = segments.maxOfOrNull { it.endEpochSec } ?: (minEpoch + 1L)
        val span = (maxEpoch - minEpoch).coerceAtLeast(60L).toFloat()
        val laneH = h.toFloat() / 4f

        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(40, 220, 201, 174)
            strokeWidth = 2f
        }
        for (i in 0 until 4) {
            val y = i * laneH + laneH / 2f
            canvas.drawLine(0f, y, w.toFloat(), y, guidePaint)
        }

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        segments.forEach { seg ->
            val (lane, color) = when (seg.stage) {
                SleepStageType.AWAKE -> 0 to Color.rgb(229, 169, 137)
                SleepStageType.REM -> 1 to Color.rgb(154, 197, 232)
                SleepStageType.LIGHT -> 2 to Color.rgb(179, 166, 226)
                SleepStageType.DEEP -> 3 to Color.rgb(107, 92, 165)
                SleepStageType.UNKNOWN -> 2 to Color.argb(90, 220, 201, 174)
            }
            val left = ((seg.startEpochSec - minEpoch).toFloat() / span) * w
            val right = ((seg.endEpochSec - minEpoch).toFloat() / span) * w
            val safeRight = maxOf(right, left + 4f)
            barPaint.color = color
            canvas.drawRoundRect(
                RectF(left, lane * laneH + 4f, safeRight, (lane + 1) * laneH - 4f),
                5f,
                5f,
                barPaint
            )
        }
        return bmp
    }
}
