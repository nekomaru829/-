package com.example.data

import com.example.model.EventAttendee
import com.example.model.HourlyPrecipPoint
import com.example.model.HourlyWeatherSlot
import com.example.model.NewsArticle
import com.example.model.RainRadarData
import com.example.model.RainRadarFrame
import com.example.model.TodoTask
import com.example.model.UmbrellaLevel
import com.example.model.WeatherCity
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import com.example.model.WidgetConfig
import com.example.model.AlarmConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

data class CalendarSyncPayload(
    val parsed: ParsedCalendarResult,
    val tasks: List<TodoTask>,
    val tasksLoadedSuccessfully: Boolean = true,
    val tasksErrorMessage: String? = null
)

data class WorkerAuthResult(
    val sessionToken: String
)

data class GoogleUserProfile(
    val email: String,
    val displayName: String,
    val photoUrl: String
)

data class ExtractedArticleContent(
    val bodyText: String = "",
    val imageUrl: String = ""
)

class DashboardNetworkRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {

    private val tokyoZone = ZoneId.of("Asia/Tokyo")
    private val jmaSources = JapaneseWeatherSources(client)

    suspend fun fetchWeather(city: WeatherCity, workerUrl: String): WeatherData =
        withContext(Dispatchers.IO) {
            // Base Open-Meteo hourly/minutely data (for 3h slots, precip curve, rain stop/start)
            val baseWeather = run {
                if (workerUrl.isNotBlank()) {
                    val workerAttempt = runCatching {
                        val encodedCity = URLEncoder.encode(city.name, "UTF-8")
                        val url =
                            "$workerUrl/api/weather?lat=${city.latitude}&lon=${city.longitude}&city=$encodedCity"
                        val body = executeGet(url)
                        val root = JSONObject(body)
                        val openMeteo = root.optJSONObject("openMeteo") ?: root
                        parseOpenMeteoJson(openMeteo, city.name)
                    }
                    if (workerAttempt.isSuccess) {
                        return@run workerAttempt.getOrThrow()
                    }
                }
                val directUrl =
                    "https://api.open-meteo.com/v1/forecast?latitude=${city.latitude}" +
                        "&longitude=${city.longitude}" +
                        "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m" +
                        "&hourly=temperature_2m,precipitation_probability,precipitation,weather_code,visibility" +
                        "&minutely_15=precipitation" +
                        "&daily=temperature_2m_max,temperature_2m_min" +
                        "&timezone=Asia%2FTokyo&forecast_days=2"
                val body = executeGet(directUrl)
                parseOpenMeteoJson(JSONObject(body), city.name)
            }

            // Parallel fetch from official JMA providers backing the existing weather UI
            coroutineScope {
                val amedasDeferred = async { jmaSources.fetchAmedasObservation(city.latitude, city.longitude) }
                val jmaForecastDeferred = async { jmaSources.fetchJmaForecast(city.latitude, city.longitude) }
                val jmaNowcastDeferred = async { jmaSources.fetchJmaNowcastRadar(city.latitude, city.longitude) }

                val amedas = amedasDeferred.await()
                val jmaForecast = jmaForecastDeferred.await()
                val jmaNowcast = jmaNowcastDeferred.await()

                val mergedTemp = amedas?.temperatureC?.toInt() ?: baseWeather.currentTempC
                val mergedHumidity = amedas?.humidityPercent ?: baseWeather.humidityPercent
                val mergedWind = amedas?.windSpeedMs?.toInt() ?: baseWeather.windSpeedMs
                val mergedPrecip = amedas?.precipitation1hMm ?: baseWeather.currentPrecipitationMm
                val isAmedasLive = amedas?.temperatureC != null

                // Recompute umbrella/rain status if AMeDAS detects live rainfall
                val mergedRainStatus = if (mergedPrecip >= 0.1 && baseWeather.rainStatusMessage.isBlank()) {
                    "現在雨（アメダス実測 ${String.format("%.1f", mergedPrecip)}mm/h）"
                } else {
                    baseWeather.rainStatusMessage
                }
                val (mergedUmbrellaLevel, mergedUmbrellaAdvice, mergedUmbrellaReason) = when {
                    mergedPrecip >= 1.5 ->
                        Triple(
                            UmbrellaLevel.FULL,
                            "今日は傘を持っていきましょう",
                            "アメダスで${String.format(java.util.Locale.JAPAN, "%.1f", mergedPrecip)}mm/hの雨が観測されているためです。"
                        )
                    (jmaForecast?.todayPopPercent ?: 0) >= 60 ->
                        Triple(
                            UmbrellaLevel.FULL,
                            "今日は傘を持っていきましょう",
                            "気象庁の降水確率が${jmaForecast?.todayPopPercent}%と高いためです。"
                        )
                    mergedPrecip >= 0.1 && baseWeather.umbrellaLevel == UmbrellaLevel.NONE ->
                        Triple(
                            UmbrellaLevel.FOLDING,
                            "折りたたみ傘があると安心です",
                            "アメダスで弱い雨（${String.format(java.util.Locale.JAPAN, "%.1f", mergedPrecip)}mm/h）が観測されているためです。"
                        )
                    (jmaForecast?.todayPopPercent ?: 0) >= 30 && baseWeather.umbrellaLevel == UmbrellaLevel.NONE ->
                        Triple(
                            UmbrellaLevel.FOLDING,
                            "折りたたみ傘があると安心です",
                            "気象庁の降水確率が${jmaForecast?.todayPopPercent}%で、通り雨の可能性があるためです。"
                        )
                    else -> Triple(baseWeather.umbrellaLevel, baseWeather.umbrellaAdvice, baseWeather.umbrellaReason)
                }

                val resolvedCondition = when {
                    mergedPrecip >= 0.5 &&
                        baseWeather.condition != WeatherCondition.STORM &&
                        baseWeather.condition != WeatherCondition.SNOW -> WeatherCondition.RAIN
                    else -> baseWeather.condition
                }

                baseWeather.copy(
                    currentTempC = mergedTemp,
                    humidityPercent = mergedHumidity,
                    windSpeedMs = mergedWind,
                    currentPrecipitationMm = mergedPrecip,
                    condition = resolvedCondition,
                    maxTempC = jmaForecast?.maxTempC ?: baseWeather.maxTempC,
                    minTempC = jmaForecast?.minTempC ?: baseWeather.minTempC,
                    umbrellaLevel = mergedUmbrellaLevel,
                    umbrellaAdvice = mergedUmbrellaAdvice,
                    umbrellaReason = mergedUmbrellaReason,
                    rainStatusMessage = mergedRainStatus,
                    radar = jmaNowcast,
                    amedasStationName = amedas?.stationName.orEmpty(),
                    isAmedasLive = isAmedasLive,
                    jmaForecastText = jmaForecast?.weatherText.orEmpty()
                )
            }
        }

    suspend fun fetchRainRadar(lat: Double, lon: Double): RainRadarData? = withContext(Dispatchers.IO) {
        jmaSources.fetchJmaNowcastRadar(lat, lon)
    }

    internal fun parseRainViewerJson(json: JSONObject, lat: Double, lon: Double): RainRadarData? {
        val host = json.optString("host", "https://tilecache.rainviewer.com").trimEnd('/')
        val radarObj = json.optJSONObject("radar") ?: return null
        val pastArr = radarObj.optJSONArray("past") ?: JSONArray()
        val nowcastArr = radarObj.optJSONArray("nowcast") ?: JSONArray()

        val pastFrames = mutableListOf<RainRadarFrame>()
        for (i in 0 until pastArr.length()) {
            val item = pastArr.optJSONObject(i) ?: continue
            val path = item.optString("path")
            val time = item.optLong("time", 0L)
            if (path.isNotBlank() && time > 0L) {
                pastFrames.add(RainRadarFrame(time, path))
            }
        }
        val nowcastFrames = mutableListOf<RainRadarFrame>()
        for (i in 0 until nowcastArr.length()) {
            val item = nowcastArr.optJSONObject(i) ?: continue
            val path = item.optString("path")
            val time = item.optLong("time", 0L)
            if (path.isNotBlank() && time > 0L) {
                nowcastFrames.add(RainRadarFrame(time, path))
            }
        }
        val combined = pastFrames.takeLast(4) + nowcastFrames.take(3)
        if (combined.isEmpty()) return null
        return RainRadarData(
            host = host,
            frames = combined,
            centerLat = lat,
            centerLon = lon,
            zoom = 7
        )
    }

    suspend fun searchCities(query: String): List<WeatherCity> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=ja&format=json"
        val body = executeGet(url)
        parseGeocodingJson(JSONObject(body))
    }

    internal fun parseGeocodingJson(json: JSONObject): List<WeatherCity> {
        val results = json.optJSONArray("results") ?: return emptyList()
        val list = mutableListOf<WeatherCity>()
        for (i in 0 until results.length()) {
            val obj = results.getJSONObject(i)
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            val admin = obj.optString("admin1").trim()
            val country = obj.optString("country").trim()
            val displayName = when {
                country == "日本" || obj.optString("country_code") == "JP" -> name
                admin.isNotBlank() -> "$name ($admin)"
                else -> name
            }
            val lat = obj.optDouble("latitude", Double.NaN)
            val lon = obj.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            val key = "custom_${obj.optLong("id", i.toLong())}"
            list.add(WeatherCity(key = key, name = displayName, latitude = lat, longitude = lon))
        }
        return list
    }

    suspend fun fetchNews(feedUrl: String, workerUrl: String): List<NewsArticle> =
        withContext(Dispatchers.IO) {
            if (workerUrl.isNotBlank()) {
                val workerAttempt = runCatching {
                    val encoded = URLEncoder.encode(feedUrl, "UTF-8")
                    val body = executeGet("$workerUrl/api/news?feed=$encoded")
                    val root = JSONObject(body)
                    val arr = root.optJSONArray("articles") ?: JSONArray()
                    val list = mutableListOf<NewsArticle>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val rawThumb = obj.optString("thumbnailUrl")
                        list.add(
                            NewsArticle(
                                id = obj.optString("id", i.toString()),
                                title = obj.optString("title"),
                                summary = obj.optString("summary"),
                                link = obj.optString("link"),
                                pubDateLabel = formatRssDate(obj.optString("pubDate")),
                                sourceName = obj.optString("source", "ニュース"),
                                thumbnailUrl = if (isGenericPlaceholderImageUrl(rawThumb)) "" else rawThumb
                            )
                        )
                    }
                    list
                }
                if (workerAttempt.isSuccess && workerAttempt.getOrNull()?.isNotEmpty() == true) {
                    return@withContext workerAttempt.getOrThrow()
                }
            }

            // Direct RSS feed fallback
            val xml = executeGet(feedUrl)
            val parsed = parseRssXml(xml)
            enrichMissingThumbnails(parsed)
        }

    private suspend fun enrichMissingThumbnails(articles: List<NewsArticle>): List<NewsArticle> =
        coroutineScope {
            if (articles.none { it.thumbnailUrl.isBlank() && it.link.startsWith("http") }) {
                return@coroutineScope articles
            }
            val fetchTargets = articles.take(6).mapIndexed { idx, article ->
                async {
                    if (article.thumbnailUrl.isNotBlank() || !article.link.startsWith("http")) {
                        idx to ""
                    } else {
                        val img = fetchArticleOgImage(article.link)
                        idx to img
                    }
                }
            }.awaitAll().toMap()

            articles.mapIndexed { idx, article ->
                val found = fetchTargets[idx].orEmpty()
                if (article.thumbnailUrl.isBlank() && found.isNotBlank()) {
                    article.copy(thumbnailUrl = found)
                } else {
                    article
                }
            }
        }

    private fun fetchArticleOgImage(url: String): String = runCatching {
        val shortClient = client.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
        val req = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "ja,en;q=0.8")
            .get()
            .build()
        val html = shortClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@use ""
            // Only read first 100KB where <head> og:image & JSON-LD live
            val source = res.body?.source()
            if (source != null) {
                source.request(100_000L)
                source.buffer.clone().readUtf8()
            } else {
                ""
            }
        }
        extractOgImageUrl(html, url)
    }.getOrDefault("")

    suspend fun exchangeGoogleIdTokenWithWorker(
        idToken: String,
        workerUrl: String
    ): WorkerAuthResult? = withContext(Dispatchers.IO) {
        if (workerUrl.isBlank() || idToken.isBlank()) return@withContext null
        runCatching {
            val payload = JSONObject().put("idToken", idToken).toString()
            val req = Request.Builder()
                .url("$workerUrl/api/auth/google")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Worker auth error: ${res.code}")
                val body = res.body?.string().orEmpty()
                val json = JSONObject(body)
                WorkerAuthResult(sessionToken = json.optString("sessionToken"))
            }
        }.getOrNull()
    }

    suspend fun fetchGoogleUserProfile(accessToken: String): GoogleUserProfile? =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) return@withContext null
            runCatching {
                val body = executeAuthorizedGet(
                    "https://www.googleapis.com/oauth2/v3/userinfo",
                    accessToken
                )
                parseGoogleUserInfoJson(JSONObject(body))
            }.getOrNull()
        }

    internal fun parseGoogleUserInfoJson(json: JSONObject): GoogleUserProfile? {
        val email = json.optString("email").trim()
        if (email.isBlank()) return null
        val displayName = json.optString("name").trim().ifBlank { email }
        val photoUrl = json.optString("picture").trim()
        return GoogleUserProfile(
            email = email,
            displayName = displayName,
            photoUrl = photoUrl
        )
    }

    suspend fun syncPreferencesToWorker(
        workerUrl: String,
        sessionToken: String,
        city: WeatherCity,
        rssUrl: String,
        widgetConfig: WidgetConfig,
        alarmConfig: AlarmConfig
    ) = withContext(Dispatchers.IO) {
        if (workerUrl.isBlank() || sessionToken.isBlank()) return@withContext
        runCatching {
            val json = JSONObject().apply {
                put("cityName", city.name)
                put("latitude", city.latitude)
                put("longitude", city.longitude)
                put("rssFeedUrl", rssUrl)
                put("use24hClock", widgetConfig.use24HourClock)
                put("blinkColon", widgetConfig.blinkColon)
                put("showClock", widgetConfig.showClock)
                put("showSchedule", widgetConfig.showSchedule)
                put("showNews", widgetConfig.showNews)
                put("showWeather", widgetConfig.showWeather)
                put("swapColumns", widgetConfig.swapMainColumns)
                put("swapLeftRightBottom", widgetConfig.swapScheduleAndWeather)
                put("alarmMonth", alarmConfig.month)
                put("alarmDay", alarmConfig.day)
                put("alarmHour", alarmConfig.hour)
                put("alarmMinute", alarmConfig.minute)
                put("alarmEnabled", alarmConfig.enabled)
            }
            val req = Request.Builder()
                .url("$workerUrl/api/preferences")
                .header("Authorization", "Bearer $sessionToken")
                .put(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().close()
        }
    }

    suspend fun fetchCalendarAndTasks(
        accessToken: String,
        workerUrl: String
    ): CalendarSyncPayload = withContext(Dispatchers.IO) {
        val today = LocalDate.now(tokyoZone)
        val isWeekend = today.dayOfWeek == java.time.DayOfWeek.SATURDAY ||
            today.dayOfWeek == java.time.DayOfWeek.SUNDAY
        // On weekends, fetch NEXT week's Mon-Fri for timetable while keeping today for timeline
        val targetWeekMonday = if (isWeekend) {
            today.with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY))
        } else {
            today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        }
        val queryStartDate = minOf(today, targetWeekMonday)
        val queryEndDate = maxOf(today.plusDays(1), targetWeekMonday.plusDays(5))
        val timeMin = queryStartDate.atStartOfDay(tokyoZone).toInstant().toString()
        val timeMax = queryEndDate.atStartOfDay(tokyoZone).toInstant().toString()
        val todayIso = today.toString()

        if (workerUrl.isNotBlank()) {
            val workerAttempt = runCatching {
                val url = "$workerUrl/api/calendar/sync?timeMin=${URLEncoder.encode(timeMin, "UTF-8")}" +
                    "&timeMax=${URLEncoder.encode(timeMax, "UTF-8")}"
                val req = Request.Builder()
                    .url(url)
                    .header("X-Google-Access-Token", accessToken)
                    .get()
                    .build()
                val body = client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("Worker calendar sync error ${res.code}")
                    res.body?.string().orEmpty()
                }
                parseWorkerCalendarPayload(JSONObject(body))
            }
            if (workerAttempt.isSuccess) {
                return@withContext workerAttempt.getOrThrow()
            }
        }

        // Direct Google Calendar v3 across ALL visible/timetable calendars + Google Tasks v1
        val rawEvents = fetchAllGoogleCalendarEvents(accessToken, timeMin, timeMax)
        val partitioned = TimetableParser.partitionEvents(rawEvents, todayIsoDate = todayIso)

        val tasksResult = runCatching {
            fetchAllGoogleTasks(accessToken)
        }
        val tasks = tasksResult.getOrDefault(emptyList())
        val tasksError = tasksResult.exceptionOrNull()?.localizedMessage

        CalendarSyncPayload(
            parsed = partitioned,
            tasks = tasks,
            tasksLoadedSuccessfully = tasksResult.isSuccess,
            tasksErrorMessage = tasksError
        )
    }

    private data class CalendarMeta(
        val id: String,
        val summary: String,
        val backgroundColor: String
    )

    private fun fetchAllGoogleCalendarEvents(
        accessToken: String,
        timeMin: String,
        timeMax: String
    ): List<RawCalendarEvent> {
        val calendars = runCatching {
            val listBody = executeAuthorizedGet(
                "https://www.googleapis.com/calendar/v3/users/me/calendarList?minAccessRole=reader&maxResults=50",
                accessToken
            )
            val items = JSONObject(listBody).optJSONArray("items") ?: JSONArray()
            val list = mutableListOf<CalendarMeta>()
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val summary = obj.optString("summary").ifBlank { if (obj.optBoolean("primary", false)) "マイカレンダー" else "カレンダー" }
                val bgColor = obj.optString("backgroundColor").orEmpty()
                val isPrimary = obj.optBoolean("primary", false)
                val selected = obj.optBoolean("selected", true)
                val isHoliday = id.contains("holiday@group.v.calendar.google.com")
                val looksLikeTimetable = summary.contains("時間割") ||
                    summary.contains("学校") ||
                    summary.contains("授業") ||
                    summary.contains("大学") ||
                    summary.contains("高校") ||
                    summary.contains("中学") ||
                    summary.contains("School", ignoreCase = true)
                if (id.isNotBlank() && !isHoliday && (isPrimary || selected || looksLikeTimetable)) {
                    list.add(CalendarMeta(id = id, summary = summary, backgroundColor = bgColor))
                }
            }
            list
        }.getOrDefault(emptyList())

        val effectiveCalendars = if (calendars.isNotEmpty()) {
            calendars
        } else {
            listOf(CalendarMeta("primary", "カレンダー", ""))
        }
        val collected = mutableListOf<RawCalendarEvent>()
        val seenIds = mutableSetOf<String>()
        var anySuccess = false
        var lastError: Throwable? = null

        for (meta in effectiveCalendars) {
            val encodedCalId = URLEncoder.encode(meta.id, "UTF-8")
            val calUrl =
                "https://www.googleapis.com/calendar/v3/calendars/$encodedCalId/events" +
                    "?singleEvents=true&orderBy=startTime&maxResults=250" +
                    "&timeMin=${URLEncoder.encode(timeMin, "UTF-8")}" +
                    "&timeMax=${URLEncoder.encode(timeMax, "UTF-8")}"
            runCatching {
                val calBody = executeAuthorizedGet(calUrl, accessToken)
                parseGoogleCalendarEventsJson(
                    json = JSONObject(calBody),
                    calendarId = meta.id,
                    calendarName = meta.summary,
                    calendarColorHex = meta.backgroundColor
                )
            }.onSuccess { events ->
                anySuccess = true
                events.forEach { ev ->
                    val dedupKey = "${meta.id}_${ev.id}_${ev.isoDate}"
                    val globalDateKey = "${ev.id}_${ev.isoDate}"
                    if (seenIds.add(globalDateKey) && seenIds.add(dedupKey)) {
                        collected.add(ev)
                    }
                }
            }.onFailure { err ->
                lastError = err
            }
        }

        if (!anySuccess && lastError != null) {
            throw lastError
        }
        return collected
    }

    private fun fetchAllGoogleTasks(accessToken: String): List<TodoTask> {
        val taskLists = runCatching {
            val listsBody = executeAuthorizedGet(
                "https://tasks.googleapis.com/tasks/v1/users/@me/lists?maxResults=30",
                accessToken
            )
            val items = JSONObject(listsBody).optJSONArray("items") ?: JSONArray()
            val lists = mutableListOf<Pair<String, String>>()
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val title = obj.optString("title").trim().ifBlank { "タスク" }
                if (id.isNotBlank()) lists.add(id to title)
            }
            lists
        }.getOrDefault(emptyList())

        val effectiveLists = if (taskLists.isNotEmpty()) taskLists else listOf("@default" to "マイタスク")
        val collected = mutableListOf<TodoTask>()
        val seenIds = mutableSetOf<String>()
        var lastError: Throwable? = null
        var anySuccess = false

        for ((listId, listName) in effectiveLists) {
            val encodedId = URLEncoder.encode(listId, "UTF-8")
            val result = runCatching {
                val tasksBody = executeAuthorizedGet(
                    "https://tasks.googleapis.com/tasks/v1/lists/$encodedId/tasks?showCompleted=true&showHidden=true&maxResults=100",
                    accessToken
                )
                parseGoogleTasksJson(JSONObject(tasksBody), taskListId = listId, listName = listName)
            }
            result.onSuccess { listTasks ->
                anySuccess = true
                listTasks.forEach { task ->
                    if (seenIds.add(task.id)) collected.add(task)
                }
            }.onFailure { err ->
                lastError = err
            }
        }

        if (!anySuccess && lastError != null) {
            throw lastError
        }
        return sortTasksByDueDate(collected)
    }

    suspend fun toggleGoogleTaskCompletion(
        accessToken: String,
        taskId: String,
        completed: Boolean,
        taskListId: String = "@default"
    ) = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) return@withContext
        runCatching {
            val encodedList = URLEncoder.encode(taskListId.ifBlank { "@default" }, "UTF-8")
            val bodyJson = JSONObject()
                .put("status", if (completed) "completed" else "needsAction")
                .toString()
            val req = Request.Builder()
                .url("https://tasks.googleapis.com/tasks/v1/lists/$encodedList/tasks/$taskId")
                .header("Authorization", "Bearer $accessToken")
                .patch(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().close()
        }
    }

    suspend fun createGoogleTask(
        accessToken: String,
        title: String,
        notes: String = "",
        taskListId: String = "@default",
        listName: String = "タスク",
        dueIsoDate: String = "",
        dueTimeLabel: String = ""
    ): TodoTask? = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) return@withContext null
        runCatching {
            val encodedList = URLEncoder.encode(taskListId.ifBlank { "@default" }, "UTF-8")
            val enrichedNotes = if (dueTimeLabel.isNotBlank()) {
                val prefix = "時間: $dueTimeLabel"
                if (notes.isBlank()) prefix else "$prefix\n$notes"
            } else {
                notes
            }
            val bodyJson = JSONObject().apply {
                put("title", title)
                put("notes", enrichedNotes)
                if (dueIsoDate.length == 10) {
                    put("due", "${dueIsoDate}T00:00:00.000Z")
                }
            }.toString()
            val req = Request.Builder()
                .url("https://tasks.googleapis.com/tasks/v1/lists/$encodedList/tasks")
                .header("Authorization", "Bearer $accessToken")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val json = JSONObject(res.body?.string().orEmpty())
                val resolvedDueIso = if (dueIsoDate.length == 10) {
                    dueIsoDate
                } else {
                    json.optString("due").takeIf { it.length >= 10 }?.substring(0, 10).orEmpty()
                }
                val resolvedDueLabel = formatTaskDueLabel(resolvedDueIso, dueTimeLabel)
                TodoTask(
                    id = json.optString("id"),
                    title = json.optString("title", title),
                    dueLabel = resolvedDueLabel,
                    dueIsoDate = resolvedDueIso,
                    dueTimeLabel = dueTimeLabel,
                    notes = json.optString("notes", enrichedNotes),
                    completed = false,
                    isFromGoogleTasks = true,
                    taskListId = taskListId.ifBlank { "@default" },
                    listName = listName.ifBlank { "タスク" }
                )
            }
        }.getOrNull()
    }

    sealed class CalendarUpdateOutcome {
        data object Success : CalendarUpdateOutcome()
        data object InsufficientScope : CalendarUpdateOutcome()
        data class Failed(val message: String) : CalendarUpdateOutcome()
    }

    suspend fun updateGoogleCalendarEvent(
        accessToken: String,
        calendarId: String,
        eventId: String,
        title: String,
        location: String,
        description: String,
        isoDate: String,
        startTime: String,
        endTime: String,
        isAllDay: Boolean
    ): CalendarUpdateOutcome = withContext(Dispatchers.IO) {
        if (accessToken.isBlank() || eventId.isBlank()) {
            return@withContext CalendarUpdateOutcome.Failed("未連携のため端末内のみ更新しました")
        }
        val safeCalId = calendarId.ifBlank { "primary" }
        runCatching {
            val encodedCal = URLEncoder.encode(safeCalId, "UTF-8")
            val encodedEvent = URLEncoder.encode(eventId, "UTF-8")
            val bodyJson = JSONObject().apply {
                put("summary", title.trim())
                put("location", location.trim())
                put("description", description.trim())
                if (isoDate.length == 10 && !isAllDay &&
                    Regex("""\d{2}:\d{2}""").matches(startTime.trim()) &&
                    Regex("""\d{2}:\d{2}""").matches(endTime.trim())
                ) {
                    put("start", JSONObject().apply {
                        put("dateTime", "${isoDate}T${startTime.trim()}:00+09:00")
                        put("timeZone", "Asia/Tokyo")
                    })
                    put("end", JSONObject().apply {
                        put("dateTime", "${isoDate}T${endTime.trim()}:00+09:00")
                        put("timeZone", "Asia/Tokyo")
                    })
                }
            }.toString()
            val req = Request.Builder()
                .url("https://www.googleapis.com/calendar/v3/calendars/$encodedCal/events/$encodedEvent")
                .header("Authorization", "Bearer $accessToken")
                .patch(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { res ->
                when {
                    res.isSuccessful -> CalendarUpdateOutcome.Success
                    res.code == 403 || res.code == 401 -> CalendarUpdateOutcome.InsufficientScope
                    else -> CalendarUpdateOutcome.Failed("Googleカレンダーの更新に失敗しました (HTTP ${res.code})")
                }
            }
        }.getOrElse { err ->
            CalendarUpdateOutcome.Failed("更新エラー: ${err.message ?: "通信に失敗しました"}")
        }
    }

    private fun executeGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "DashBoardAndroid/1.0")
            .get()
            .build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code} for $url")
            res.body?.string() ?: ""
        }
    }

    private fun executeAuthorizedGet(url: String, accessToken: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("Google API HTTP ${res.code}")
            res.body?.string() ?: ""
        }
    }

    internal fun parseOpenMeteoJson(
        json: JSONObject,
        cityName: String,
        nowOverride: ZonedDateTime? = null
    ): WeatherData {
        val current = json.optJSONObject("current") ?: JSONObject()
        val daily = json.optJSONObject("daily") ?: JSONObject()
        val hourly = json.optJSONObject("hourly") ?: JSONObject()
        val minutely15 = json.optJSONObject("minutely_15")

        val currentTemp = current.optDouble("temperature_2m", 0.0).toInt()
        val apparentTemp = current.optDouble("apparent_temperature", currentTemp.toDouble()).toInt()
        val humidity = current.optInt("relative_humidity_2m", 0)
        val windSpeed = current.optDouble("wind_speed_10m", 0.0).toInt()
        val currentPrecipMm = current.optDouble("precipitation", 0.0)
        val currentCode = current.optInt("weather_code", 0)
        val currentCondition = mapWmoCode(currentCode)

        val maxArr = daily.optJSONArray("temperature_2m_max")
        val minArr = daily.optJSONArray("temperature_2m_min")
        val maxTemp = if (maxArr != null && maxArr.length() > 0) maxArr.optDouble(0).toInt() else currentTemp
        val minTemp = if (minArr != null && minArr.length() > 0) minArr.optDouble(0).toInt() else currentTemp

        val timeArr = hourly.optJSONArray("time")
        val tempArr = hourly.optJSONArray("temperature_2m")
        val precipProbArr = hourly.optJSONArray("precipitation_probability")
        val precipMmArr = hourly.optJSONArray("precipitation")
        val codeArr = hourly.optJSONArray("weather_code")
        val visArr = hourly.optJSONArray("visibility")

        val nowZdt = nowOverride ?: ZonedDateTime.now(tokyoZone)
        val nowHourStart = nowZdt.toLocalDateTime().withMinute(0).withSecond(0).withNano(0)
        val slots = mutableListOf<HourlyWeatherSlot>()
        val precipPoints = mutableListOf<HourlyPrecipPoint>()
        var visibilityKm = 10
        var currentIdx = 0

        if (timeArr != null && timeArr.length() > 0) {
            var matched = false
            for (i in 0 until timeArr.length()) {
                val parsed = runCatching { LocalDateTime.parse(timeArr.optString(i)) }.getOrNull()
                if (parsed != null && !parsed.isBefore(nowHourStart)) {
                    currentIdx = i
                    matched = true
                    break
                }
            }
            if (!matched) {
                currentIdx = 0
            }

            if (visArr != null && currentIdx < visArr.length()) {
                visibilityKm = (visArr.optDouble(currentIdx, 10000.0) / 1000.0).toInt().coerceAtLeast(1)
            }

            // Rolling 3-hour forecast starting from NOW in 24h format (今, +3h, +6h, +9h)
            val stepOffsets = listOf(0, 3, 6, 9)
            stepOffsets.forEachIndexed { idxInRow, hourOffset ->
                val idx = (currentIdx + hourOffset).coerceAtMost(timeArr.length() - 1)
                val parsed = runCatching { LocalDateTime.parse(timeArr.optString(idx)) }.getOrNull()
                val hourNum = parsed?.hour ?: ((nowZdt.hour + hourOffset) % 24)
                val label = if (idxInRow == 0) "今" else "${hourNum}時"
                slots.add(
                    HourlyWeatherSlot(
                        hourLabel = label,
                        condition = mapWmoCode(codeArr?.optInt(idx, 1) ?: 1),
                        precipitationProbability = precipProbArr?.optInt(idx, 0) ?: 0,
                        temperatureC = tempArr?.optDouble(idx, currentTemp.toDouble())?.toInt() ?: currentTemp
                    )
                )
            }

            // Next 12 hours precipitation probability curve
            val maxPoints = minOf(12, timeArr.length() - currentIdx)
            for (offset in 0 until maxPoints) {
                val idx = currentIdx + offset
                val parsed = runCatching { LocalDateTime.parse(timeArr.optString(idx)) }.getOrNull()
                val hourNum = parsed?.hour ?: ((nowZdt.hour + offset) % 24)
                val label = if (offset == 0) "今" else "${hourNum}時"
                precipPoints.add(
                    HourlyPrecipPoint(
                        hourLabel = label,
                        probability = precipProbArr?.optInt(idx, 0) ?: 0,
                        precipitationMm = precipMmArr?.optDouble(idx, 0.0) ?: 0.0
                    )
                )
            }
        }

        val isRainingNow = currentPrecipMm >= 0.1 ||
            currentCondition == WeatherCondition.RAIN ||
            currentCondition == WeatherCondition.STORM ||
            currentCondition == WeatherCondition.SNOW

        val peakProbPoint = precipPoints.maxByOrNull { it.probability }
        val peakMmPoint = precipPoints.maxByOrNull { it.precipitationMm }
        val maxProb12h = peakProbPoint?.probability ?: 0
        val maxMm12h = peakMmPoint?.precipitationMm ?: currentPrecipMm

        val (umbrellaLevel, umbrellaAdvice, umbrellaReason) = when {
            maxMm12h >= 1.5 || maxProb12h >= 60 || (isRainingNow && currentPrecipMm >= 0.5) -> {
                val reason = when {
                    isRainingNow && currentPrecipMm >= 0.5 ->
                        "現在${String.format(java.util.Locale.JAPAN, "%.1f", currentPrecipMm)}mm/hの雨が降っているためです。"
                    maxMm12h >= 1.5 && peakMmPoint != null ->
                        "${peakMmPoint.hourLabel}ごろに${String.format(java.util.Locale.JAPAN, "%.1f", maxMm12h)}mm/h前後の雨が予想されているためです。"
                    peakProbPoint != null ->
                        "${peakProbPoint.hourLabel}ごろの降水確率が${maxProb12h}%と高いためです。"
                    else ->
                        "今後12時間以内にしっかりとした雨が降る見込みのためです。"
                }
                Triple(UmbrellaLevel.FULL, "今日は傘を持っていきましょう", reason)
            }

            maxProb12h >= 30 || maxMm12h >= 0.1 || isRainingNow -> {
                val reason = when {
                    isRainingNow && currentPrecipMm >= 0.1 ->
                        "現在弱い雨（${String.format(java.util.Locale.JAPAN, "%.1f", currentPrecipMm)}mm/h）が降っているためです。"
                    maxMm12h >= 0.1 && peakMmPoint != null ->
                        "${peakMmPoint.hourLabel}ごろに小雨（${String.format(java.util.Locale.JAPAN, "%.1f", maxMm12h)}mm/h）の可能性があるためです。"
                    peakProbPoint != null && maxProb12h >= 30 ->
                        "${peakProbPoint.hourLabel}ごろの降水確率が${maxProb12h}%で、通り雨の可能性があるためです。"
                    else ->
                        "空模様が変わりやすく、一時的に雨が降る可能性があるためです。"
                }
                Triple(UmbrellaLevel.FOLDING, "折りたたみ傘があると安心です", reason)
            }

            else -> Triple(UmbrellaLevel.NONE, "", "")
        }

        val rainStatusMessage = computeRainStatusMessage(
            isRainingNow = isRainingNow,
            nowZdt = nowZdt,
            currentIdx = currentIdx,
            timeArr = timeArr,
            precipProbArr = precipProbArr,
            precipMmArr = precipMmArr,
            codeArr = codeArr,
            minutely15 = minutely15
        )

        return WeatherData(
            cityName = "${cityName}の天気",
            currentTempC = currentTemp,
            maxTempC = maxTemp,
            minTempC = minTemp,
            apparentTempC = apparentTemp,
            humidityPercent = humidity,
            windSpeedMs = windSpeed,
            visibilityKm = visibilityKm,
            condition = currentCondition,
            hourlySlots = slots,
            currentPrecipitationMm = currentPrecipMm,
            umbrellaLevel = umbrellaLevel,
            umbrellaAdvice = umbrellaAdvice,
            umbrellaReason = umbrellaReason,
            rainStatusMessage = rainStatusMessage,
            hourlyPrecipPoints = precipPoints,
            isLoading = false,
            errorMessage = null
        )
    }

    private fun computeRainStatusMessage(
        isRainingNow: Boolean,
        nowZdt: ZonedDateTime,
        currentIdx: Int,
        timeArr: JSONArray?,
        precipProbArr: JSONArray?,
        precipMmArr: JSONArray?,
        codeArr: JSONArray?,
        minutely15: JSONObject?
    ): String {
        if (isRainingNow) {
            // Try 15-minute resolution first for exact end time
            val minTimes = minutely15?.optJSONArray("time")
            val minPrecip = minutely15?.optJSONArray("precipitation")
            if (minTimes != null && minPrecip != null && minTimes.length() > 0) {
                val nowLocal = nowZdt.toLocalDateTime()
                var startIdx = -1
                for (i in 0 until minTimes.length()) {
                    val dt = runCatching { LocalDateTime.parse(minTimes.optString(i)) }.getOrNull() ?: continue
                    if (!dt.isBefore(nowLocal.minusMinutes(15))) {
                        startIdx = i
                        break
                    }
                }
                if (startIdx >= 0) {
                    var dryStreak = 0
                    for (i in startIdx until minOf(minTimes.length(), startIdx + 32)) {
                        val mm = minPrecip.optDouble(i, 0.0)
                        if (mm < 0.05) {
                            dryStreak++
                            if (dryStreak >= 2) {
                                val stopDt = runCatching {
                                    LocalDateTime.parse(minTimes.optString(i - 1))
                                }.getOrNull()
                                if (stopDt != null) {
                                    val hm = String.format("%d:%02d", stopDt.hour, stopDt.minute)
                                    return "現在雨・${hm}ごろまで降る見込み"
                                }
                                break
                            }
                        } else {
                            dryStreak = 0
                        }
                    }
                }
            }

            // Fallback to hourly resolution
            if (timeArr != null && timeArr.length() > currentIdx + 1) {
                for (i in (currentIdx + 1) until minOf(timeArr.length(), currentIdx + 18)) {
                    val mm = precipMmArr?.optDouble(i, 0.0) ?: 0.0
                    val prob = precipProbArr?.optInt(i, 0) ?: 0
                    val cond = mapWmoCode(codeArr?.optInt(i, 1) ?: 1)
                    val stillRainy = mm >= 0.1 || prob >= 40 ||
                        cond == WeatherCondition.RAIN ||
                        cond == WeatherCondition.STORM ||
                        cond == WeatherCondition.SNOW
                    if (!stillRainy) {
                        val stopDt = runCatching { LocalDateTime.parse(timeArr.optString(i)) }.getOrNull()
                        val stopHour = stopDt?.hour ?: ((nowZdt.hour + (i - currentIdx)) % 24)
                        return "現在雨・${stopHour}時ごろまで降る見込み"
                    }
                }
            }
            return "現在雨・しばらく降り続く見込み"
        }

        // Not raining right now: announce when rain is next expected within 12h
        if (timeArr != null && timeArr.length() > currentIdx + 1) {
            for (i in (currentIdx + 1) until minOf(timeArr.length(), currentIdx + 13)) {
                val mm = precipMmArr?.optDouble(i, 0.0) ?: 0.0
                val prob = precipProbArr?.optInt(i, 0) ?: 0
                val cond = mapWmoCode(codeArr?.optInt(i, 1) ?: 1)
                val willRain = mm >= 0.1 || prob >= 50 ||
                    cond == WeatherCondition.RAIN ||
                    cond == WeatherCondition.STORM
                if (willRain) {
                    val startDt = runCatching { LocalDateTime.parse(timeArr.optString(i)) }.getOrNull()
                    val startHour = startDt?.hour ?: ((nowZdt.hour + (i - currentIdx)) % 24)
                    return "${startHour}時ごろから雨の予報"
                }
            }
        }
        return ""
    }

    internal fun parseRssXml(xml: String): List<NewsArticle> {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var channelTitle = "ニュース"
        var insideItem = false
        var currentTag = ""
        var title = ""
        var description = ""
        var link = ""
        var pubDate = ""
        var thumb = ""
        val articles = mutableListOf<NewsArticle>()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.lowercase()
                    currentTag = name
                    if (name == "item" || name == "entry") {
                        insideItem = true
                        title = ""
                        description = ""
                        link = ""
                        pubDate = ""
                        thumb = ""
                    } else if (insideItem && (name == "media:thumbnail" || name == "media:content" || name == "enclosure")) {
                        val urlAttr = parser.getAttributeValue(null, "url")
                        if (!urlAttr.isNullOrBlank() && thumb.isBlank()) {
                            thumb = urlAttr
                        }
                    } else if (insideItem && name == "link") {
                        val href = parser.getAttributeValue(null, "href")
                        if (!href.isNullOrBlank()) link = href
                    }
                }

                XmlPullParser.TEXT -> {
                    val text = parser.text ?: ""
                    if (!insideItem && currentTag == "title" && text.isNotBlank() && channelTitle == "ニュース") {
                        channelTitle = cleanHtml(text)
                    } else if (insideItem) {
                        when (currentTag) {
                            "title" -> title += text
                            "description", "summary", "content:encoded" -> description += text
                            "link" -> if (link.isBlank()) link += text
                            "pubdate", "published", "updated" -> pubDate += text
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val name = parser.name.lowercase()
                    if (insideItem && (name == "item" || name == "entry")) {
                        if (title.isNotBlank()) {
                            val imgFromHtml = Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                                .find(description)?.groupValues?.getOrNull(1).orEmpty()
                            val candidateThumb = thumb.ifBlank { imgFromHtml }
                            articles.add(
                                NewsArticle(
                                    id = articles.size.toString(),
                                    title = cleanHtml(title),
                                    summary = cleanHtml(description),
                                    link = link.trim(),
                                    pubDateLabel = formatRssDate(pubDate.trim()),
                                    sourceName = channelTitle.take(22),
                                    thumbnailUrl = if (isGenericPlaceholderImageUrl(candidateThumb)) "" else candidateThumb
                                )
                            )
                        }
                        insideItem = false
                        if (articles.size >= 12) break
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return articles
    }

    private fun parseWorkerCalendarPayload(json: JSONObject): CalendarSyncPayload {
        val ttArr = json.optJSONArray("timetable") ?: JSONArray()
        val schArr = json.optJSONArray("schedule") ?: JSONArray()
        val taskArr = json.optJSONArray("tasks") ?: JSONArray()

        val rawEvents = mutableListOf<RawCalendarEvent>()
        for (i in 0 until ttArr.length()) {
            val obj = ttArr.getJSONObject(i)
            rawEvents.add(
                RawCalendarEvent(
                    id = obj.optString("id"),
                    summary = "${obj.optInt("period")}時間目 ${obj.optString("subject")}",
                    description = obj.optString("detail"),
                    location = "",
                    startTime = obj.optString("startTime"),
                    endTime = obj.optString("endTime"),
                    startMinutes = 0,
                    endMinutes = 0
                )
            )
        }
        for (i in 0 until schArr.length()) {
            val obj = schArr.getJSONObject(i)
            rawEvents.add(
                RawCalendarEvent(
                    id = obj.optString("id"),
                    summary = obj.optString("title"),
                    description = obj.optString("description"),
                    location = obj.optString("location"),
                    startTime = obj.optString("startTime"),
                    endTime = obj.optString("endTime"),
                    startMinutes = obj.optInt("startMinutes"),
                    endMinutes = obj.optInt("endMinutes")
                )
            )
        }

        val tasks = mutableListOf<TodoTask>()
        for (i in 0 until taskArr.length()) {
            val obj = taskArr.getJSONObject(i)
            tasks.add(
                TodoTask(
                    id = obj.optString("id"),
                    title = obj.optString("title"),
                    dueLabel = obj.optString("dueLabel", "今日"),
                    notes = obj.optString("notes"),
                    completed = obj.optBoolean("completed"),
                    isFromGoogleTasks = true
                )
            )
        }

        return CalendarSyncPayload(
            parsed = TimetableParser.partitionEvents(rawEvents),
            tasks = tasks
        )
    }

    internal fun parseGoogleCalendarEventsJson(
        json: JSONObject,
        calendarId: String = "primary",
        calendarName: String = "",
        calendarColorHex: String = ""
    ): List<RawCalendarEvent> {
        val items = json.optJSONArray("items") ?: return emptyList()
        val result = mutableListOf<RawCalendarEvent>()
        for (i in 0 until items.length()) {
            val obj = items.getJSONObject(i)
            if (obj.optString("status") == "cancelled") continue
            val startObj = obj.optJSONObject("start")
            val endObj = obj.optJSONObject("end")
            val startIso = startObj?.optString("dateTime").orEmpty().ifBlank { startObj?.optString("date").orEmpty() }
            val endIso = endObj?.optString("dateTime").orEmpty().ifBlank { endObj?.optString("date").orEmpty() }
            val (startHHMM, startMins) = extractTimeParts(startIso)
            val (endHHMM, endMins) = extractTimeParts(endIso)
            val (isoDate, dayOfWeek) = extractDateAndWeekday(startIso)
            val resolvedEndMins = resolveEventEndMinutes(startIso, endIso, startMins, endMins)

            // Video conference (Google Meet / Zoom / Teams)
            var confUrl = obj.optString("hangoutLink").trim()
            var confLabel = if (confUrl.isNotBlank()) "Google Meet" else ""
            val confData = obj.optJSONObject("conferenceData")
            if (confData != null) {
                val solutionName = confData.optJSONObject("conferenceSolution")?.optString("name").orEmpty()
                val entries = confData.optJSONArray("entryPoints")
                if (entries != null) {
                    for (e in 0 until entries.length()) {
                        val entry = entries.optJSONObject(e) ?: continue
                        val type = entry.optString("entryPointType")
                        val uri = entry.optString("uri").trim()
                        if (type == "video" && uri.isNotBlank()) {
                            confUrl = uri
                            confLabel = solutionName.trim().ifBlank { "ビデオ会議" }
                            break
                        }
                    }
                }
            }

            // Reminders
            val reminderLabels = mutableListOf<String>()
            val remindersObj = obj.optJSONObject("reminders")
            val overrides = remindersObj?.optJSONArray("overrides")
            if (overrides != null) {
                for (r in 0 until overrides.length()) {
                    val rem = overrides.optJSONObject(r) ?: continue
                    val mins = rem.optInt("minutes", -1)
                    if (mins >= 0) {
                        reminderLabels.add(formatReminderMinutes(mins))
                    }
                }
            }

            // Attendees / guests
            val attendeesList = mutableListOf<EventAttendee>()
            val attendeesArr = obj.optJSONArray("attendees")
            if (attendeesArr != null) {
                for (a in 0 until attendeesArr.length()) {
                    val att = attendeesArr.optJSONObject(a) ?: continue
                    val email = att.optString("email").trim()
                    if (email.isBlank()) continue
                    attendeesList.add(
                        EventAttendee(
                            email = email,
                            displayName = att.optString("displayName").trim(),
                            responseStatus = att.optString("responseStatus").trim()
                        )
                    )
                }
            }

            // Organizer / Creator
            val creatorObj = obj.optJSONObject("creator") ?: obj.optJSONObject("organizer")
            val orgName = creatorObj?.optString("displayName").orEmpty().trim()
            val orgEmail = creatorObj?.optString("email").orEmpty().trim()

            // Attachments (preserve fileUrl & mimeType so chips open the attached file)
            val attachTitles = mutableListOf<String>()
            val attachItems = mutableListOf<com.example.model.EventAttachment>()
            val attachArr = obj.optJSONArray("attachments")
            if (attachArr != null) {
                for (at in 0 until attachArr.length()) {
                    val attObj = attachArr.optJSONObject(at) ?: continue
                    val attTitle = attObj.optString("title").trim()
                    val fileUrl = attObj.optString("fileUrl").trim()
                    val mimeType = attObj.optString("mimeType").trim()
                    val resolvedTitle = attTitle.ifBlank { if (fileUrl.isNotBlank()) "添付ファイル" else "" }
                    if (resolvedTitle.isNotBlank()) {
                        attachTitles.add(resolvedTitle)
                        attachItems.add(
                            com.example.model.EventAttachment(
                                title = resolvedTitle,
                                fileUrl = fileUrl,
                                mimeType = mimeType
                            )
                        )
                    }
                }
            }

            result.add(
                RawCalendarEvent(
                    id = obj.optString("id", i.toString()),
                    summary = obj.optString("summary"),
                    description = obj.optString("description"),
                    location = obj.optString("location"),
                    startTime = startHHMM,
                    endTime = endHHMM,
                    startMinutes = startMins,
                    endMinutes = resolvedEndMins,
                    dayOfWeek = dayOfWeek,
                    isoDate = isoDate,
                    conferenceUrl = confUrl,
                    conferenceLabel = confLabel,
                    reminders = reminderLabels,
                    attendees = attendeesList,
                    organizerName = orgName,
                    organizerEmail = orgEmail,
                    attachmentTitles = attachTitles,
                    attachments = attachItems,
                    calendarId = calendarId.ifBlank { "primary" },
                    htmlLink = obj.optString("htmlLink").trim(),
                    calendarName = calendarName,
                    calendarColorHex = calendarColorHex
                )
            )
        }
        return result
    }

    internal fun parseGoogleTasksJson(
        json: JSONObject,
        taskListId: String = "@default",
        listName: String = "タスク"
    ): List<TodoTask> {
        val items = json.optJSONArray("items") ?: return emptyList()
        val tasks = mutableListOf<TodoTask>()
        for (i in 0 until items.length()) {
            val obj = items.getJSONObject(i)
            if (obj.optBoolean("deleted", false)) continue
            val title = obj.optString("title")
            if (title.isBlank()) continue
            val dueRaw = obj.optString("due")
            val dueIsoDate = if (dueRaw.length >= 10) dueRaw.substring(0, 10) else ""
            val notes = obj.optString("notes")
            val extractedTime = Regex("""時間:\s*(\d{1,2}:\d{2})""").find(notes)?.groupValues?.getOrNull(1).orEmpty()
            val dueLabel = formatTaskDueLabel(dueIsoDate, extractedTime)
            tasks.add(
                TodoTask(
                    id = obj.optString("id", i.toString()),
                    title = title,
                    dueLabel = dueLabel,
                    dueIsoDate = dueIsoDate,
                    dueTimeLabel = extractedTime,
                    notes = notes,
                    completed = obj.optString("status") == "completed",
                    isFromGoogleTasks = true,
                    taskListId = taskListId,
                    listName = listName.ifBlank { "タスク" }
                )
            )
        }
        return sortTasksByDueDate(tasks)
    }

    suspend fun fetchFullArticleContent(url: String): ExtractedArticleContent = withContext(Dispatchers.IO) {
        val trimmed = normalizeNhkUrl(url.trim())
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
            return@withContext ExtractedArticleContent()
        }
        runCatching {
            val req = Request.Builder()
                .url(trimmed)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "ja,en;q=0.8")
                .get()
                .build()
            var finalUrl = trimmed
            val html = client.newCall(req).execute().use { res ->
                finalUrl = normalizeNhkUrl(res.request.url.toString())
                if (!res.isSuccessful) return@use ""
                res.body?.string().orEmpty().take(900_000)
            }
            extractArticleContent(html, finalUrl)
        }.getOrDefault(ExtractedArticleContent())
    }

    suspend fun fetchFullArticleText(url: String): String = fetchFullArticleContent(url).bodyText

    companion object {
        fun normalizeNhkUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.startsWith("http://", ignoreCase = true)) {
                val withoutScheme = trimmed.substring(7)
                val host = withoutScheme.substringBefore('/').substringBefore('?').lowercase()
                if (host.endsWith("nhk.or.jp") || host.endsWith("news.web.nhk") || host == "nhk.jp") {
                    return "https://$withoutScheme"
                }
            }
            return trimmed
        }

        fun sortTasksByDueDate(tasks: List<TodoTask>): List<TodoTask> {
            return tasks.sortedWith(
                compareBy<TodoTask> { if (it.dueIsoDate.isBlank()) 1 else 0 }
                    .thenBy { it.dueIsoDate }
                    .thenBy { if (it.dueTimeLabel.isBlank()) 1 else 0 }
                    .thenBy { it.dueTimeLabel }
                    .thenBy { it.title }
            )
        }

        fun formatTaskDueLabel(dueIsoDate: String, dueTimeLabel: String = ""): String {
            val datePart = if (dueIsoDate.length == 10) {
                dueIsoDate.substring(5, 10).replace("-", "/")
            } else {
                ""
            }
            return when {
                datePart.isNotBlank() && dueTimeLabel.isNotBlank() -> "$datePart $dueTimeLabel"
                datePart.isNotBlank() -> datePart
                dueTimeLabel.isNotBlank() -> dueTimeLabel
                else -> "期限なし"
            }
        }

        internal fun formatReminderMinutes(minutes: Int): String = when {
            minutes == 0 -> "開始時刻"
            minutes < 60 -> "${minutes}分前"
            minutes % 1440 == 0 -> "${minutes / 1440}日前"
            minutes % 60 == 0 -> "${minutes / 60}時間前"
            else -> "${minutes / 60}時間${minutes % 60}分前"
        }

        /**
         * Extracts clean article body text AND lead photo URL (og:image / JSON-LD image).
         * - Filters NHK ONE client-side consent/wall boilerplate so terms prompts never leak as body.
         * - Uses dedicated BBC News block extraction so BBC articles keep full multi-paragraph prose.
         */
        internal fun extractArticleContent(rawHtml: String, pageUrl: String = ""): ExtractedArticleContent {
            if (rawHtml.isBlank()) return ExtractedArticleContent()
            val imageUrl = extractOgImageUrl(rawHtml, pageUrl)

            // Dedicated BBC News extractor preserves all text blocks, subheadings, inline photos, and inline-linked prose
            if (isBbcArticle(rawHtml, pageUrl)) {
                val bbcBody = extractBbcArticleBody(rawHtml, pageUrl)
                if (bbcBody.length >= 60) {
                    return ExtractedArticleContent(bodyText = bbcBody, imageUrl = imageUrl)
                }
            }

            // Priority 1: Structured JSON-LD articleBody (exact publisher body, zero related links)
            val jsonLdBody = extractJsonLdArticleBody(rawHtml)
            if (jsonLdBody.length >= 40 && !isConsentOrWallBoilerplate(jsonLdBody)) {
                return ExtractedArticleContent(bodyText = jsonLdBody, imageUrl = imageUrl)
            }

            // Priority 2: Next.js / NHK ONE embedded __NEXT_DATA__ article body
            val nextDataBody = extractNextDataArticleBody(rawHtml)
            if (nextDataBody.length >= 40 && !isConsentOrWallBoilerplate(nextDataBody)) {
                return ExtractedArticleContent(bodyText = nextDataBody, imageUrl = imageUrl)
            }

            // Priority 2b: Next.js App Router RSC flight payload (self.__next_f.push)
            val nextFlightBody = extractNextFlightArticleBody(rawHtml)
            if (nextFlightBody.length >= 60 && !isConsentOrWallBoilerplate(nextFlightBody)) {
                return ExtractedArticleContent(bodyText = nextFlightBody, imageUrl = imageUrl)
            }

            // Priority 3: Filtered HTML body paragraphs
            val htmlBody = extractArticleBodyText(rawHtml, pageUrl)
            return ExtractedArticleContent(bodyText = htmlBody, imageUrl = imageUrl)
        }

        private fun isBbcArticle(rawHtml: String, pageUrl: String): Boolean {
            return pageUrl.contains("bbc.", ignoreCase = true) ||
                rawHtml.contains("data-component=\"text-block\"", ignoreCase = true) ||
                rawHtml.contains("data-component='text-block'", ignoreCase = true)
        }

        internal fun isConsentOrWallBoilerplate(text: String): Boolean {
            if (text.isBlank()) return false
            val wallPhrases = listOf(
                "ご利用にあたって",
                "番組や記事を見るには",
                "下のボタンを押すと画面が表示されます",
                "確認のうえ、ご利用ください",
                "同意して進む",
                "サービスをご利用いただくには",
                "NHK ONEをご利用いただく",
                "ご利用同意",
                "ブラウザのJavaScriptを有効"
            )
            return wallPhrases.any { text.contains(it, ignoreCase = true) }
        }

        internal fun isLiveStubBoilerplate(text: String): Boolean {
            if (text.isBlank()) return false
            val hasLiveNotice = text.contains("リアルタイムで更新中") ||
                text.contains("随時更新しています")
            if (!hasLiveNotice) return false
            val stripped = text
                .replace("この記事は、現在リアルタイムで更新中です。", "")
                .replace("現在リアルタイムで更新中です。", "")
                .replace(Regex("\\s+"), "")
            return stripped.length < 120
        }

        internal fun hasInlineMediaMarkers(text: String): Boolean =
            text.contains("[[IMG:") || text.contains("[[VIDEO:")

        /**
         * Parses an inline image marker `[[IMG:https://...]]` or `[[IMG:https://...|caption]]`
         * into (url to caption), or returns null for regular text paragraphs.
         */
        internal fun parseInlineImageMarker(block: String): Pair<String, String>? {
            val trimmed = block.trim()
            if (!trimmed.startsWith("[[IMG:") || !trimmed.endsWith("]]")) return null
            val payload = trimmed.removePrefix("[[IMG:").removeSuffix("]]")
            val sepIdx = payload.indexOf('|')
            val url = (if (sepIdx >= 0) payload.substring(0, sepIdx) else payload).trim()
            if (!url.startsWith("https://") && !url.startsWith("http://")) return null
            val caption = if (sepIdx >= 0) payload.substring(sepIdx + 1).trim() else ""
            return url to caption
        }

        internal fun isUsableExternalVideoUrl(raw: String): Boolean {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return false
            val noQuery = trimmed.substringBefore("?").substringBefore("#")
            val schemeStripped = noQuery.substringAfter("://")
            val host = schemeStripped.substringBefore("/").lowercase()
            val path = "/" + schemeStripped.substringAfter("/", "")
            if ((host == "news.web.nhk" || host == "www3.nhk.or.jp") && (path == "/" || path.isBlank())) {
                return false
            }
            return true
        }

        /**
         * Parses an inline video marker `[[VIDEO:posterUrl|videoUrl|caption]]`
         * into Triple(posterUrl, videoUrl, caption), or returns null for non-video blocks.
         */
        internal fun parseInlineVideoMarker(block: String): Triple<String, String, String>? {
            val trimmed = block.trim()
            if (!trimmed.startsWith("[[VIDEO:") || !trimmed.endsWith("]]")) return null
            val payload = trimmed.removePrefix("[[VIDEO:").removeSuffix("]]")
            val parts = payload.split("|", limit = 3)
            val poster = parts.getOrNull(0)?.trim().orEmpty()
                .takeIf { it.startsWith("https://") || it.startsWith("http://") }.orEmpty()
            val videoUrl = parts.getOrNull(1)?.trim().orEmpty()
                .takeIf { isUsableExternalVideoUrl(it) }.orEmpty()
            val caption = parts.getOrNull(2)?.trim().orEmpty()
            if (poster.isBlank() && videoUrl.isBlank()) return null
            return Triple(poster, videoUrl, caption)
        }

        private val NHK_TAIL_CUTOFF_PHRASES = listOf(
            "あわせて読みたい",
            "あわせて読む",
            "最新・注目の動画",
            "注目の動画",
            "天気予報・防災情報",
            "各地のニュース",
            "地図から選ぶ",
            "関連ニュース",
            "関連記事",
            "関連する記事",
            "関連する番組",
            "よく読まれている",
            "アクセスランキング",
            "おすすめの記事",
            "このニュースをシェア",
            "SNSでシェア",
            "NHKニュース・防災アプリ",
            "最新ニュース一覧"
        )

        internal enum class RichTextKind {
            BODY,
            HEADING_LG,
            HEADING_MD,
            LARGE,
            BOLD
        }

        internal data class RichTextBlock(
            val kind: RichTextKind,
            val text: String
        )

        internal fun parseRichTextBlock(block: String): RichTextBlock {
            val trimmed = block.trim()
            return when {
                trimmed.startsWith("[[H2:") && trimmed.endsWith("]]") ->
                    RichTextBlock(RichTextKind.HEADING_LG, trimmed.removePrefix("[[H2:").removeSuffix("]]").trim())
                trimmed.startsWith("[[H3:") && trimmed.endsWith("]]") ->
                    RichTextBlock(RichTextKind.HEADING_MD, trimmed.removePrefix("[[H3:").removeSuffix("]]").trim())
                trimmed.startsWith("[[LARGE:") && trimmed.endsWith("]]") ->
                    RichTextBlock(RichTextKind.LARGE, trimmed.removePrefix("[[LARGE:").removeSuffix("]]").trim())
                trimmed.startsWith("[[BOLD:") && trimmed.endsWith("]]") ->
                    RichTextBlock(RichTextKind.BOLD, trimmed.removePrefix("[[BOLD:").removeSuffix("]]").trim())
                else -> RichTextBlock(RichTextKind.BODY, trimmed)
            }
        }

        internal fun stripTrailingNhkNoise(body: String): String {
            if (body.isBlank()) return body
            val blocks = body.split("\n\n")
            val kept = mutableListOf<String>()
            var proseChars = 0
            for (raw in blocks) {
                val trimmed = raw.trim()
                if (trimmed.isBlank()) continue
                if (trimmed.startsWith("[[IMG:") || trimmed.startsWith("[[VIDEO:")) {
                    kept.add(trimmed)
                    continue
                }
                val plain = parseRichTextBlock(trimmed).text.replace("**", "")
                val compact = plain.replace(Regex("\\s+"), "")
                val matchedIdx = if (proseChars >= 40) {
                    NHK_TAIL_CUTOFF_PHRASES
                        .map { compact.indexOf(it) }
                        .filter { it >= 0 }
                        .minOrNull() ?: -1
                } else -1
                if (matchedIdx == 0 || (matchedIdx >= 0 && compact.length <= 120)) {
                    break
                }
                if (matchedIdx > 0) {
                    val phrase = NHK_TAIL_CUTOFF_PHRASES.firstOrNull { plain.contains(it) }
                    if (phrase != null) {
                        val cut = plain.substringBefore(phrase).trim()
                        if (cut.length >= 6) kept.add(cut)
                        break
                    }
                }
                kept.add(trimmed)
                proseChars += plain.length
            }
            return kept.joinToString("\n\n").trim()
        }

        private fun formatInlineImageMarker(rawUrl: String, caption: String, pageUrl: String): String? {
            val resolved = resolveAbsoluteImageUrl(decodeHtmlEntities(rawUrl), pageUrl)
            if (resolved.isBlank()) return null
            val low = resolved.lowercase()
            if (low.contains("noimage") || low.contains("logo") || low.contains("icon") ||
                low.contains("sprite") || low.contains("avatar") || low.endsWith(".svg")
            ) {
                return null
            }
            val cleanCap = decodeHtmlEntities(caption.replace(Regex("<[^>]+>"), " "))
                .replace(Regex("\\s+"), " ")
                .replace("|", " ")
                .trim()
            return if (cleanCap.isNotBlank()) "[[IMG:$resolved|$cleanCap]]" else "[[IMG:$resolved]]"
        }

        private fun extractBbcArticleBody(rawHtml: String, pageUrl: String = ""): String {
            var cleaned = rawHtml
            val dropTags = listOf("script", "style", "noscript", "svg", "nav", "header", "footer", "aside", "form", "iframe")
            dropTags.forEach { tag ->
                cleaned = cleaned.replace(
                    Regex("<$tag\\b[^>]*>[\\s\\S]*?</$tag>", RegexOption.IGNORE_CASE),
                    " "
                )
            }

            val bbcBlocks = mutableListOf<String>()
            val seenImgs = mutableSetOf<String>()

            // 1) Collect all BBC data-component text-block, subheadline-block, image-block, and caption-block in reading order
            val componentRegex = Regex(
                """<(div|figure)[^>]+data-component=["'](?:text-block|subheadline-block|image-block|caption-block)["'][^>]*>([\s\S]*?)</\1>""",
                RegexOption.IGNORE_CASE
            )
            val componentMatches = componentRegex.findAll(cleaned).toList()
            if (componentMatches.isNotEmpty()) {
                componentMatches.forEach { m ->
                    val openTag = m.value.substringBefore('>')
                    val blockHtml = m.groupValues[2]
                    if (openTag.contains("image-block", ignoreCase = true)) {
                        val imgSrc = extractFirstImgSrc(blockHtml)
                        val cap = Regex("""<figcaption\b[^>]*>([\s\S]*?)</figcaption>""", RegexOption.IGNORE_CASE)
                            .find(blockHtml)?.groupValues?.getOrNull(1)
                            ?: extractImgAlt(blockHtml)
                        val marker = formatInlineImageMarker(imgSrc, cap, pageUrl)
                        val key = canonicalImageKey(imgSrc)
                        if (marker != null && key.isNotBlank() && seenImgs.add(key)) {
                            bbcBlocks.add(marker)
                        }
                        return@forEach
                    }
                    val innerPieces = Regex("""<(?:p|h2|h3|li)\b[^>]*>([\s\S]*?)</(?:p|h2|h3|li)>""", RegexOption.IGNORE_CASE)
                        .findAll(blockHtml)
                        .map { decodeHtmlEntities(it.groupValues[1].replace(Regex("<[^>]+>"), " ")).replace(Regex("\\s+"), " ").trim() }
                        .filter { it.isNotBlank() && !isBbcNoiseLine(it) && !isConsentOrWallBoilerplate(it) }
                        .toList()
                    if (innerPieces.isNotEmpty()) {
                        bbcBlocks.addAll(innerPieces)
                    } else {
                        val plain = decodeHtmlEntities(blockHtml.replace(Regex("<[^>]+>"), " "))
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        if (plain.length >= 6 && !isBbcNoiseLine(plain) && !isConsentOrWallBoilerplate(plain)) {
                            bbcBlocks.add(plain)
                        }
                    }
                }
            }

            // 2) Fallback/complement: extract full <article> or <main> prose + inline <figure>/<img> in reading order
            val proseLen = bbcBlocks.filterNot { it.startsWith("[[IMG:") }.joinToString("\n\n").length
            if (proseLen < 180) {
                val scope = Regex("""<article\b[^>]*>([\s\S]*?)</article>""", RegexOption.IGNORE_CASE).find(cleaned)?.groupValues?.getOrNull(1)
                    ?: Regex("""<main\b[^>]*>([\s\S]*?)</main>""", RegexOption.IGNORE_CASE).find(cleaned)?.groupValues?.getOrNull(1)
                    ?: cleaned
                val tokenRegex = Regex(
                    """(<figure\b[^>]*>[\s\S]*?</figure>)|(<(?:p|h2|h3|li)\b[^>]*>[\s\S]*?</(?:p|h2|h3|li)>)""",
                    RegexOption.IGNORE_CASE
                )
                val articlePieces = mutableListOf<String>()
                tokenRegex.findAll(scope).forEach { match ->
                    val fig = match.groupValues[1]
                    if (fig.isNotBlank()) {
                        val imgSrc = extractFirstImgSrc(fig)
                        val cap = Regex("""<figcaption\b[^>]*>([\s\S]*?)</figcaption>""", RegexOption.IGNORE_CASE)
                            .find(fig)?.groupValues?.getOrNull(1)
                            ?: extractImgAlt(fig)
                        val marker = formatInlineImageMarker(imgSrc, cap, pageUrl)
                        val key = canonicalImageKey(imgSrc)
                        if (marker != null && key.isNotBlank() && seenImgs.add(key)) {
                            articlePieces.add(marker)
                        }
                    } else {
                        val inner = match.groupValues[2].replace(Regex("^<[^>]+>|</[^>]+>$"), "")
                        val text = decodeHtmlEntities(inner.replace(Regex("<[^>]+>"), " "))
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        if (text.length >= 8 && !isBbcNoiseLine(text) && !isConsentOrWallBoilerplate(text)) {
                            articlePieces.add(text)
                        }
                    }
                }
                val fallbackProseLen = articlePieces.filterNot { it.startsWith("[[IMG:") }.joinToString("\n\n").length
                if (fallbackProseLen > proseLen) {
                    bbcBlocks.clear()
                    bbcBlocks.addAll(articlePieces)
                }
            }

            return bbcBlocks.distinct().take(140).joinToString("\n\n").trim()
        }

        private fun extractFirstImgSrc(html: String): String {
            val dataSrc = Regex("""<img[^>]+(?:data-src|data-original)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1).orEmpty()
            if (dataSrc.isNotBlank() && !dataSrc.startsWith("data:")) return dataSrc
            val src = Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1).orEmpty()
            return if (src.startsWith("data:")) "" else src
        }

        private fun extractImgAlt(html: String): String {
            return Regex("""<img[^>]+alt=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1).orEmpty()
        }

        private fun isBbcNoiseLine(text: String): Boolean {
            return text.contains("Cookie", ignoreCase = true) ||
                text.contains("JavaScript", ignoreCase = true) ||
                text.contains("プライバシーポリシー") ||
                text.contains("無断転載") ||
                text.contains("BBCは外部サイトの内容に責任を負いません") ||
                text.contains("BBC is not responsible for the content of external sites", ignoreCase = true) ||
                text.contains("提供元、") && text.length < 24 ||
                text.startsWith("©") ||
                text.startsWith("Copyright", ignoreCase = true) ||
                text == "もっと読む" ||
                text == "関連トピック" ||
                text == "トップストーリー"
        }

        internal fun canonicalImageKey(url: String): String {
            val clean = url.trim()
                .substringBefore('?')
                .substringBefore('#')
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .lowercase()
            if (clean.isBlank()) return ""
            // Normalize BBC ichef resized paths (e.g. /news/240/... vs /news/976/...) to the exact same asset ID
            return clean
                .replace(Regex("""(ichef\.bbci\.co\.uk/(?:news|ace/(?:ws|standard))/)(\d+)(/)"""), "$1SIZE$3")
                .replace(Regex("""(ichef\.bbci\.co\.uk/(?:news|ace/(?:ws|standard))/branded_[^/]+/)(\d+)(/)"""), "$1SIZE$3")
                .replace(Regex("""(/_next/image)"""), "$1")
        }

        internal fun imageWidthHint(url: String): Int {
            val bbcMatch = Regex("""ichef\.bbci\.co\.uk/(?:news|ace/(?:ws|standard))/(?:branded_[^/]+/)?(\d+)/""", RegexOption.IGNORE_CASE)
                .find(url)
            if (bbcMatch != null) return bbcMatch.groupValues[1].toIntOrNull() ?: 0
            val wParam = Regex("""[?&](?:w|width)=(\d+)""", RegexOption.IGNORE_CASE).find(url)
            if (wParam != null) return wParam.groupValues[1].toIntOrNull() ?: 0
            return 0
        }

        internal fun isGenericPlaceholderImageUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isBlank()) return true
            val low = trimmed.lowercase()
            return low.contains("noimage") ||
                low.contains("j6_cofbogxhri9im86438ligxce5nvh8zhulnw") ||
                low.contains("news.google.com/api/attachments") ||
                low.contains("gstatic.com/gnews") ||
                low.contains("google_news_logo") ||
                low.contains("gnews_logo") ||
                (low.contains("lh3.googleusercontent.com") && (low.contains("google-news") || low.contains("news_icon") || low.contains("w=100") || low.contains("s=100")))
        }

        internal fun extractOgImageUrl(rawHtml: String, pageUrl: String = ""): String {
            if (rawHtml.isBlank()) return ""
            val metaPatterns = listOf(
                Regex("""<meta[^>]+(?:property|name)=["']og:image(?::secure_url)?["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']og:image(?::secure_url)?["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+(?:property|name)=["']twitter:image(?::src)?["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']twitter:image(?::src)?["']""", RegexOption.IGNORE_CASE)
            )
            for (pat in metaPatterns) {
                val found = pat.find(rawHtml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val resolved = resolveAbsoluteImageUrl(decodeHtmlEntities(found), pageUrl)
                if (resolved.isNotBlank() && !isGenericPlaceholderImageUrl(resolved)) {
                    return resolved
                }
            }
            // Fallback: JSON-LD "image"
            val jsonLdMatches = Regex("""<script[^>]+type=["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
                .findAll(rawHtml)
            for (m in jsonLdMatches) {
                val url = extractImageFromJsonString(m.groupValues[1])
                val resolved = resolveAbsoluteImageUrl(url, pageUrl)
                if (resolved.isNotBlank() && !isGenericPlaceholderImageUrl(resolved)) return resolved
            }
            return ""
        }

        private fun resolveAbsoluteImageUrl(candidate: String, pageUrl: String): String {
            val clean = candidate.trim()
            if (clean.isBlank()) return ""
            if (clean.startsWith("https://") || clean.startsWith("http://")) return clean
            if (clean.startsWith("//")) return "https:$clean"
            if (clean.startsWith("/") && pageUrl.startsWith("http")) {
                val origin = Regex("""^(https?://[^/]+)""").find(pageUrl)?.groupValues?.getOrNull(1).orEmpty()
                if (origin.isNotBlank()) return "$origin$clean"
            }
            return ""
        }

        private fun extractImageFromJsonString(rawJson: String): String {
            return runCatching {
                val trimmed = rawJson.trim()
                val root: Any = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
                findImageInJson(root)
            }.getOrDefault("")
        }

        private fun findImageInJson(node: Any?): String {
            when (node) {
                is JSONObject -> {
                    val img = node.opt("image")
                    when (img) {
                        is String -> if (img.startsWith("http") || img.startsWith("//")) return img
                        is JSONObject -> {
                            val u = img.optString("url")
                            if (u.startsWith("http") || u.startsWith("//")) return u
                        }
                        is JSONArray -> {
                            for (i in 0 until img.length()) {
                                val found = findImageInJson(img.opt(i))
                                if (found.isNotBlank()) return found
                            }
                        }
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val found = findImageInJson(node.opt(keys.next()))
                        if (found.isNotBlank()) return found
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        val found = findImageInJson(node.opt(i))
                        if (found.isNotBlank()) return found
                    }
                }
            }
            return ""
        }

        private fun extractJsonLdArticleBody(rawHtml: String): String {
            val matches = Regex("""<script[^>]+type=["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
                .findAll(rawHtml)
            for (m in matches) {
                val found = runCatching {
                    val trimmed = m.groupValues[1].trim()
                    val root: Any = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
                    findJsonStringField(root, "articleBody")
                }.getOrDefault("")
                if (found.length >= 40) {
                    val cleaned = cleanParagraphBlocks(found)
                    if (cleaned.length >= 40 && !isConsentOrWallBoilerplate(cleaned)) {
                        return cleaned
                    }
                }
            }
            return ""
        }

        private fun extractNextDataArticleBody(rawHtml: String): String {
            val match = Regex("""<script[^>]+id=["']__NEXT_DATA__["'][^>]*>([\s\S]*?)</script>""", RegexOption.IGNORE_CASE)
                .find(rawHtml) ?: return ""
            return runCatching {
                val json = JSONObject(match.groupValues[1].trim())
                val body = findJsonStringField(json, "articleBody")
                    .ifBlank { findBestNhkBodyBlock(json) }
                if (body.length >= 40) {
                    val cleaned = cleanParagraphBlocks(body)
                    if (cleaned.length >= 40 && !isConsentOrWallBoilerplate(cleaned)) cleaned else ""
                } else {
                    ""
                }
            }.getOrDefault("")
        }

        private fun extractNextFlightArticleBody(rawHtml: String): String {
            if (!rawHtml.contains("__next_f")) return ""
            val pushRegex = Regex("""self\.__next_f\.push\(\[\d+,\s*"((?:\\.|[^"\\])*)"\]\)""")
            val keyValueRegex = Regex(""""(?:articleBody|body|detail|more|content|text)"\s*:\s*"((?:\\.|[^"\\]){45,})"""")
            var best = ""
            pushRegex.findAll(rawHtml).forEach { pushMatch ->
                val unescapedPayload = runCatching {
                    JSONArray("[\"${pushMatch.groupValues[1]}\"]").getString(0)
                }.getOrDefault("")
                if (unescapedPayload.isBlank()) return@forEach
                keyValueRegex.findAll(unescapedPayload).forEach { kv ->
                    val candidate = runCatching {
                        JSONArray("[\"${kv.groupValues[1]}\"]").getString(0)
                    }.getOrDefault("")
                    val cleaned = cleanParagraphBlocks(candidate)
                    if (cleaned.count { it == '。' } >= 2 &&
                        !isConsentOrWallBoilerplate(cleaned) &&
                        cleaned.length > best.length
                    ) {
                        best = cleaned
                    }
                }
            }
            return best
        }

        private fun findJsonStringField(node: Any?, targetKey: String): String {
            when (node) {
                is JSONObject -> {
                    if (node.has(targetKey)) {
                        val value = node.optString(targetKey).trim()
                        if (value.length >= 40 && !isConsentOrWallBoilerplate(value)) return value
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val next = node.opt(keys.next())
                        val res = findJsonStringField(next, targetKey)
                        if (res.length >= 40) return res
                    }
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        val res = findJsonStringField(node.opt(i), targetKey)
                        if (res.length >= 40) return res
                    }
                }
            }
            return ""
        }

        private fun findBestNhkBodyBlock(node: Any?): String {
            var best = ""
            fun walk(cur: Any?) {
                when (cur) {
                    is JSONObject -> {
                        val keys = cur.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = cur.opt(k)
                            if (v is String && (k == "body" || k == "detail" || k == "more" || k == "text")) {
                                val cleaned = decodeHtmlEntities(v.replace(Regex("<[^>]+>"), "\n"))
                                if (cleaned.count { it == '。' } >= 2 &&
                                    !isConsentOrWallBoilerplate(cleaned) &&
                                    cleaned.length > best.length
                                ) {
                                    best = cleaned
                                }
                            } else {
                                walk(v)
                            }
                        }
                    }
                    is JSONArray -> {
                        for (i in 0 until cur.length()) walk(cur.opt(i))
                    }
                }
            }
            walk(node)
            return best
        }

        private fun cleanParagraphBlocks(rawText: String): String {
            val normalized = decodeHtmlEntities(
                rawText
                    .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                    .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n\n")
                    .replace(Regex("<[^>]+>"), " ")
            )
            return normalized
                .split(Regex("\\n{2,}"))
                .map { block -> block.lines().map { it.trim() }.filter { it.isNotBlank() }.joinToString("\n") }
                .filter { it.length >= 10 && !isConsentOrWallBoilerplate(it) }
                .joinToString("\n\n")
                .trim()
        }

        /**
         * Extracts clean readable article paragraphs from HTML while discarding
         * navigation chrome, scripts, styles, consent walls, and related-article lists.
         */
        internal fun extractArticleBodyText(rawHtml: String, pageUrl: String = ""): String {
            if (rawHtml.isBlank()) return ""
            if (isBbcArticle(rawHtml, pageUrl)) {
                val bbc = extractBbcArticleBody(rawHtml, pageUrl)
                if (bbc.length >= 40) return bbc
            }

            val isNhk = pageUrl.contains("nhk", ignoreCase = true) || rawHtml.contains("nhk.or.jp", ignoreCase = true) || rawHtml.contains("news.web.nhk", ignoreCase = true)
            var cleaned = rawHtml
            val dropTags = buildList {
                addAll(listOf("script", "style", "noscript", "svg", "nav", "header", "footer", "aside", "form", "iframe"))
                if (isNhk) addAll(listOf("ul", "ol"))
            }
            dropTags.forEach { tag ->
                cleaned = cleaned.replace(
                    Regex("<$tag\\b[^>]*>[\\s\\S]*?</$tag>", RegexOption.IGNORE_CASE),
                    " "
                )
            }
            // Strip obvious related/ranking/recommend containers before paragraph extraction
            cleaned = cleaned.replace(
                Regex("""<(?:section|div)[^>]+(?:class|id)=["'][^"']*(?:related|relation|ranking|recommend|pickup|popular|sidebar|footer|share|sns|card-list|list-item)[^"']*["'][^>]*>[\s\S]*?</(?:section|div)>""", RegexOption.IGNORE_CASE),
                " "
            )
            // Drop anchor-wrapped paragraphs & linked thumbnail cards
            cleaned = cleaned.replace(
                Regex("""<a\b[^>]*>[\s\S]*?<p\b[^>]*>[\s\S]*?</p>[\s\S]*?</a>""", RegexOption.IGNORE_CASE),
                " "
            )
            cleaned = cleaned.replace(
                Regex("""<a\b[^>]*>\s*<img\b[^>]*>\s*</a>""", RegexOption.IGNORE_CASE),
                " "
            )

            // Prefer full semantic containers (<article>, then <main>) rather than non-greedy <div> regexes that truncate early
            val articleMatch = Regex("""<article\b[^>]*>([\s\S]*?)</article>""", RegexOption.IGNORE_CASE).find(cleaned)
                ?: Regex("""<main\b[^>]*>([\s\S]*?)</main>""", RegexOption.IGNORE_CASE).find(cleaned)
            val scoped = articleMatch?.groupValues?.getOrNull(1) ?: cleaned

            val tokenPattern = if (isNhk) {
                Regex("""(<figure\b[^>]*>[\s\S]*?</figure>)|(<p\b[^>]*>[\s\S]*?</p>)""", RegexOption.IGNORE_CASE)
            } else {
                Regex("""(<figure\b[^>]*>[\s\S]*?</figure>)|(<(?:p|h2|li)\b[^>]*>[\s\S]*?</(?:p|h2|li)>)""", RegexOption.IGNORE_CASE)
            }

            val seenImgs = mutableSetOf<String>()
            val blocks = tokenPattern
                .findAll(scoped)
                .mapNotNull { match ->
                    val fig = match.groupValues[1]
                    if (fig.isNotBlank()) {
                        val imgSrc = extractFirstImgSrc(fig)
                        val cap = Regex("""<figcaption\b[^>]*>([\s\S]*?)</figcaption>""", RegexOption.IGNORE_CASE)
                            .find(fig)?.groupValues?.getOrNull(1)
                            ?: extractImgAlt(fig)
                        val marker = formatInlineImageMarker(imgSrc, cap, pageUrl)
                        if (marker != null && seenImgs.add(imgSrc)) marker else null
                    } else {
                        val rawTag = match.groupValues[2]
                        val rawInner = rawTag.replace(Regex("^<[^>]+>|</[^>]+>$"), "")
                        val plain = decodeHtmlEntities(rawInner.replace(Regex("<[^>]+>"), " "))
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        if (plain.isBlank() || isConsentOrWallBoilerplate(plain)) return@mapNotNull null

                        // Reject link-heavy headline cards (e.g. related article links inside <p>)
                        val linkChars = Regex("<a\\b[^>]*>([\\s\\S]*?)</a>", RegexOption.IGNORE_CASE)
                            .findAll(rawInner)
                            .sumOf { decodeHtmlEntities(it.groupValues[1].replace(Regex("<[^>]+>"), "")).trim().length }
                        if (linkChars > 0 && linkChars.toFloat() / plain.length.toFloat() > (if (isNhk) 0.45f else 0.72f)) {
                            return@mapNotNull null
                        }

                        if (isNhk) {
                            val hasSentencePunctuation = plain.any { it == '。' || it == '！' || it == '？' || it == '.' || it == '▼' || it == '▽' }
                            if (!hasSentencePunctuation && plain.length < 55) {
                                return@mapNotNull null
                            }
                        }
                        plain
                    }
                }
                .filter { text ->
                    text.startsWith("[[IMG:") || (
                        text.length >= (if (isNhk) 18 else 12) &&
                            !isConsentOrWallBoilerplate(text) &&
                            !text.contains("Cookie", ignoreCase = true) &&
                            !text.contains("JavaScript", ignoreCase = true) &&
                            !text.contains("プライバシーポリシー") &&
                            !text.contains("無断転載") &&
                            !text.startsWith("©") &&
                            !text.startsWith("Copyright", ignoreCase = true)
                        )
                }
                .distinct()
                .take(100)
                .toList()

            val joined = blocks.joinToString(separator = "\n\n")
            return if (isNhk) stripTrailingNhkNoise(joined) else joined
        }

        private fun decodeHtmlEntities(input: String): String {
            var out = input
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&nbsp;", " ")
                .replace("&copy;", "©")
            out = Regex("&#(\\d+);").replace(out) { m ->
                m.groupValues[1].toIntOrNull()?.takeIf { it in 32..0x10FFFF }?.toChar()?.toString() ?: ""
            }
            out = Regex("&#x([0-9a-fA-F]+);").replace(out) { m ->
                m.groupValues[1].toIntOrNull(16)?.takeIf { it in 32..0x10FFFF }?.toChar()?.toString() ?: ""
            }
            return out
        }
    }

    private fun resolveEventEndMinutes(
        startIso: String,
        endIso: String,
        startMins: Int,
        endMins: Int
    ): Int {
        if (startIso.isBlank() || endIso.isBlank()) {
            return if (endMins > startMins) endMins else startMins
        }
        val isAllDay = !startIso.contains('T') && !endIso.contains('T')
        if (isAllDay) return endMins
        val parsedDuration = runCatching {
            val s = runCatching { Instant.parse(startIso) }
                .recoverCatching { ZonedDateTime.parse(startIso).toInstant() }
                .getOrThrow()
            val e = runCatching { Instant.parse(endIso) }
                .recoverCatching { ZonedDateTime.parse(endIso).toInstant() }
                .getOrThrow()
            ((e.epochSecond - s.epochSecond) / 60L).toInt()
        }.getOrNull()
        return when {
            parsedDuration != null && parsedDuration > 0 -> startMins + parsedDuration
            endMins < startMins -> endMins + 1440
            endMins > startMins -> endMins
            else -> startMins + 10
        }
    }

    private fun extractTimeParts(iso: String): Pair<String, Int> {
        if (iso.isBlank()) return "00:00" to 0
        return runCatching {
            val zdt = Instant.parse(iso).atZone(tokyoZone)
            val hhmm = String.format("%02d:%02d", zdt.hour, zdt.minute)
            hhmm to (zdt.hour * 60 + zdt.minute)
        }.recoverCatching {
            val zdt = ZonedDateTime.parse(iso).withZoneSameInstant(tokyoZone)
            val hhmm = String.format("%02d:%02d", zdt.hour, zdt.minute)
            hhmm to (zdt.hour * 60 + zdt.minute)
        }.getOrDefault("00:00" to 0)
    }

    private fun extractDateAndWeekday(iso: String): Pair<String, Int> {
        if (iso.isBlank()) return "" to 0
        return runCatching {
            val zdt = Instant.parse(iso).atZone(tokyoZone)
            zdt.toLocalDate().toString() to zdt.dayOfWeek.value
        }.recoverCatching {
            val zdt = ZonedDateTime.parse(iso).withZoneSameInstant(tokyoZone)
            zdt.toLocalDate().toString() to zdt.dayOfWeek.value
        }.recoverCatching {
            val date = LocalDate.parse(iso.take(10))
            date.toString() to date.dayOfWeek.value
        }.getOrDefault("" to 0)
    }

    private fun mapWmoCode(code: Int): WeatherCondition = when (code) {
        0 -> WeatherCondition.CLEAR
        1, 2 -> WeatherCondition.PARTLY_CLOUDY
        3, 45, 48 -> WeatherCondition.CLOUDY
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> WeatherCondition.RAIN
        71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW
        95, 96, 99 -> WeatherCondition.STORM
        else -> WeatherCondition.CLOUDY
    }

    private fun cleanHtml(raw: String): String =
        raw.replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun formatRssDate(raw: String): String {
        if (raw.isBlank()) return "今日"
        return runCatching {
            val zdt = ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME)
                .withZoneSameInstant(tokyoZone)
            "${zdt.monthValue}/${zdt.dayOfMonth}"
        }.recoverCatching {
            val zdt = Instant.parse(raw).atZone(tokyoZone)
            "${zdt.monthValue}/${zdt.dayOfMonth}"
        }.getOrDefault("今日")
    }
}
