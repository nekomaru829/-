package com.example.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.DashboardNetworkRepository
import com.example.data.PreferencesRepository
import com.example.model.WeatherCity
import com.example.model.WeatherCondition
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class WidgetSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                syncNow(appContext)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun syncNow(context: Context) {
        val prefsRepo = PreferencesRepository(context)
        val stored = runCatching { prefsRepo.preferencesFlow.first() }.getOrNull() ?: return
        val net = DashboardNetworkRepository()
        val city = WeatherCity(
            key = stored.cityKey,
            name = stored.cityName,
            latitude = stored.cityLat,
            longitude = stored.cityLon
        )

        val extraPrefs = context.getSharedPreferences("dashboard_widgets_extra_snapshot", Context.MODE_PRIVATE)
        val editor = extraPrefs.edit()

        // 1. Sync weather
        runCatching { net.fetchWeather(city, stored.workerUrl) }.onSuccess { weather ->
            val condText = when (weather.condition) {
                WeatherCondition.CLEAR -> "晴れ"
                WeatherCondition.PARTLY_CLOUDY -> "曇時々晴"
                WeatherCondition.CLOUDY -> "曇り"
                WeatherCondition.RAIN -> "雨"
                WeatherCondition.SNOW -> "雪"
                WeatherCondition.STORM -> "雷雨"
            }
            val hourlyArr = JSONArray()
            weather.hourlySlots.take(4).forEach { slot ->
                hourlyArr.put("${slot.hourLabel}\n${slot.temperatureC}° / ${slot.precipitationProbability}%")
            }
            val advice = weather.umbrellaAdvice.ifBlank {
                weather.rainStatusMessage.ifBlank { "気象庁アメダス実測・予報" }
            }
            editor
                .putString("weather_city", city.name.ifBlank { "東京" })
                .putString("weather_temp", "${weather.currentTempC}°")
                .putString("weather_cond", condText)
                .putString("weather_hilo", "最高 ${weather.maxTempC}° / 最低 ${weather.minTempC}°")
                .putString("weather_advice", advice)
                .putString("weather_hourly_json", hourlyArr.toString())
        }

        // 2. Sync news
        runCatching { net.fetchNews(stored.rssUrl, stored.workerUrl) }.onSuccess { articles ->
            val newsArr = JSONArray()
            articles.take(4).forEach { art ->
                newsArr.put(
                    JSONObject()
                        .put("title", art.title)
                        .put("source", art.sourceName)
                )
            }
            editor
                .putString("news_json", newsArr.toString())
                .putString("news_source", articles.firstOrNull()?.sourceName.orEmpty())
        }

        // 3. Silently sync Google Calendar & Tasks if user already granted scopes (never launches UI)
        val silentAccessToken = fetchSilentGoogleAccessToken(context)
        if (!silentAccessToken.isNullOrBlank()) {
            runCatching { net.fetchCalendarAndTasks(silentAccessToken, stored.workerUrl) }.onSuccess { payload ->
                val timelineArr = JSONArray()
                payload.parsed.schedule.sortedBy { it.startMinutes }.take(4).forEach { ev ->
                    timelineArr.put(JSONObject().put("time", ev.startTime).put("title", ev.title))
                }
                editor.putString("timeline_json", timelineArr.toString())

                val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Tokyo"))
                val isWeekend = today.dayOfWeek == java.time.DayOfWeek.SATURDAY || today.dayOfWeek == java.time.DayOfWeek.SUNDAY
                val targetWeekday = if (isWeekend) 1 else today.dayOfWeek.value.coerceIn(1, 5)
                val timetableArr = JSONArray()
                payload.parsed.timetable
                    .filter { it.dayOfWeek == 0 || it.dayOfWeek == targetWeekday }
                    .sortedBy { it.period }
                    .take(5)
                    .forEach { p ->
                        timetableArr.put(
                            JSONObject()
                                .put("period", p.period.toString())
                                .put("subject", p.subject)
                                .put("detail", p.detail.trim())
                        )
                    }
                val eventsArr = JSONArray()
                payload.parsed.timetableDayEvents[targetWeekday].orEmpty().forEach { eventsArr.put(it) }
                editor
                    .putString("timetable_json", timetableArr.toString())
                    .putString("timetable_events_json", eventsArr.toString())
                    .putInt("timetable_weekday", targetWeekday)
                    .putBoolean("timetable_is_weekend", isWeekend)

                if (payload.tasksLoadedSuccessfully) {
                    val pendingTasks = payload.tasks.filter { !it.completed }
                    val tasksArr = JSONArray()
                    pendingTasks.take(4).forEach { t ->
                        val due = t.dueLabel.takeIf { it.isNotBlank() && it != "期限なし" }.orEmpty()
                        tasksArr.put(JSONObject().put("title", t.title).put("due", due))
                    }
                    editor
                        .putString("tasks_json", tasksArr.toString())
                        .putInt("tasks_count", pendingTasks.size)
                }
            }
        }

        editor.apply()
        WidgetSnapshotStore.pushAllExtraWidgets(context)
    }

    private suspend fun fetchSilentGoogleAccessToken(context: Context): String? = runCatching {
        val req = AuthorizationRequest.builder()
            .setRequestedScopes(
                listOf(
                    Scope("https://www.googleapis.com/auth/calendar.events"),
                    Scope("https://www.googleapis.com/auth/tasks")
                )
            )
            .build()
        val result = suspendCancellableCoroutine { cont ->
            Identity.getAuthorizationClient(context)
                .authorize(req)
                .addOnSuccessListener { res -> cont.resume(res) }
                .addOnFailureListener { exc -> cont.resumeWithException(exc) }
        }
        if (result.hasResolution()) null else result.accessToken
    }.getOrNull()
}
