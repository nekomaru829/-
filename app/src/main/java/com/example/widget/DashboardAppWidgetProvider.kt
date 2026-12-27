package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.model.DashboardUiState
import com.example.model.WeatherCondition
import java.text.NumberFormat
import java.util.Locale

/**
 * Refined home screen widget mirroring the warm espresso & cream dashboard theme.
 * Displays live TextClock date/time, weather pill (condition/temp/city/umbrella hint),
 * next schedule/task strip, and daily steps progress bar with calories & active minutes.
 */
class DashboardAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val snap = WidgetSnapshot(
            tempText = prefs.getString(KEY_TEMP, "--°") ?: "--°",
            condText = prefs.getString(KEY_COND, "天気") ?: "天気",
            cityText = prefs.getString(KEY_CITY, "東京") ?: "東京",
            nextBadge = prefs.getString(KEY_NEXT_BADGE, "次") ?: "次",
            nextText = prefs.getString(KEY_NEXT, "タップしてダッシュボードを開く")
                ?: "タップしてダッシュボードを開く",
            stepsText = prefs.getString(KEY_STEPS, "0 / 8,000歩") ?: "0 / 8,000歩",
            stepsProgress = prefs.getInt(KEY_STEPS_PROGRESS, 0).coerceIn(0, 100),
            caloriesText = prefs.getString(KEY_CALORIES, "0 kcal") ?: "0 kcal",
            activeText = prefs.getString(KEY_ACTIVE, "0分") ?: "0分"
        )

        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId, snap)
        }
    }

    private data class WidgetSnapshot(
        val tempText: String,
        val condText: String,
        val cityText: String,
        val nextBadge: String,
        val nextText: String,
        val stepsText: String,
        val stepsProgress: Int,
        val caloriesText: String,
        val activeText: String
    )

    companion object {
        private const val PREFS_NAME = "dashboard_widget_snapshot"
        private const val KEY_TEMP = "temp"
        private const val KEY_COND = "cond"
        private const val KEY_CITY = "city"
        private const val KEY_NEXT_BADGE = "next_badge"
        private const val KEY_NEXT = "next"
        private const val KEY_STEPS = "steps"
        private const val KEY_STEPS_PROGRESS = "steps_progress"
        private const val KEY_CALORIES = "calories"
        private const val KEY_ACTIVE = "active"

        fun updateAllWidgets(context: Context, state: DashboardUiState) {
            val numberFmt = NumberFormat.getNumberInstance(Locale.JAPAN)
            val cleanCity = state.selectedCity.name.ifBlank { "東京" }
            val tempText = if (state.weather.isLoading && state.weather.currentTempC == 0) {
                "--°"
            } else {
                "${state.weather.currentTempC}°"
            }
            val condText = when (state.weather.condition) {
                WeatherCondition.CLEAR -> "晴れ"
                WeatherCondition.PARTLY_CLOUDY -> "曇時々晴"
                WeatherCondition.CLOUDY -> "曇り"
                WeatherCondition.RAIN -> "雨"
                WeatherCondition.SNOW -> "雪"
                WeatherCondition.STORM -> "雷雨"
            }
            val precipHint = state.weather.hourlySlots.firstOrNull()?.precipitationProbability ?: 0
            val cityWithHint = if (precipHint >= 40) {
                "$cleanCity ・ 降水${precipHint}%"
            } else {
                cleanCity
            }

            val goalSteps = state.activityStats.stepsGoal.coerceAtLeast(1)
            val curSteps = state.activityStats.steps.coerceAtLeast(0)
            val progress = ((curSteps.toFloat() / goalSteps.toFloat()) * 100f).toInt().coerceIn(0, 100)
            val stepsText = "${numberFmt.format(curSteps)} / ${numberFmt.format(goalSteps)}歩"
            val caloriesText = "${numberFmt.format(state.activityStats.caloriesKcal.coerceAtLeast(0))} kcal"
            val activeText = "${state.activityStats.activeMinutes.coerceAtLeast(0)}分"

            val upcomingEvent = state.scheduleEvents
                .sortedBy { it.startMinutes }
                .firstOrNull { it.endMinutes >= state.currentMinutesOfDay }
            val nextPendingTask = state.tasks.firstOrNull { !it.completed }

            val (nextBadge, nextText) = when {
                upcomingEvent != null -> "予定" to "${upcomingEvent.startTime}  ${upcomingEvent.title}"
                nextPendingTask != null -> "タスク" to nextPendingTask.title
                state.weather.umbrellaAdvice.isNotBlank() -> "傘" to state.weather.umbrellaAdvice
                else -> "今日" to "予定はありません"
            }

            val snap = WidgetSnapshot(
                tempText = tempText,
                condText = condText,
                cityText = cityWithHint,
                nextBadge = nextBadge,
                nextText = nextText,
                stepsText = stepsText,
                stepsProgress = progress,
                caloriesText = caloriesText,
                activeText = activeText
            )

            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_TEMP, snap.tempText)
                .putString(KEY_COND, snap.condText)
                .putString(KEY_CITY, snap.cityText)
                .putString(KEY_NEXT_BADGE, snap.nextBadge)
                .putString(KEY_NEXT, snap.nextText)
                .putString(KEY_STEPS, snap.stepsText)
                .putInt(KEY_STEPS_PROGRESS, snap.stepsProgress)
                .putString(KEY_CALORIES, snap.caloriesText)
                .putString(KEY_ACTIVE, snap.activeText)
                .apply()

            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, DashboardAppWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                ids.forEach { id ->
                    updateSingleWidget(context, manager, id, snap)
                }
            }
            WidgetSnapshotStore.saveAndUpdateAllExtraWidgets(context, state)
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            snap: WidgetSnapshot
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_dashboard).apply {
                setTextViewText(R.id.widget_weather_temp, snap.tempText)
                setTextViewText(R.id.widget_weather_cond, snap.condText)
                setTextViewText(R.id.widget_weather_city, snap.cityText)
                setTextViewText(R.id.widget_next_badge, snap.nextBadge)
                setTextViewText(R.id.widget_next_item, snap.nextText)
                setTextViewText(R.id.widget_steps, snap.stepsText)
                setProgressBar(R.id.widget_steps_progress, 100, snap.stepsProgress, false)
                setTextViewText(R.id.widget_calories, snap.caloriesText)
                setTextViewText(R.id.widget_active, snap.activeText)

                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
