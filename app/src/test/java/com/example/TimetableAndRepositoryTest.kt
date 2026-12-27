package com.example

import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.data.ActivityTracker
import com.example.data.AppSignatureHelper
import com.example.data.DashboardNetworkRepository
import com.example.data.GoogleAuthManager
import com.example.data.HealthConnectRepository
import com.example.data.JapaneseWeatherSources
import com.example.data.PreferencesRepository
import com.example.data.RawCalendarEvent
import com.example.data.StepTrackerSnapshot
import com.example.data.TimetableParser
import com.example.model.UmbrellaLevel
import com.example.model.WeatherCondition
import com.example.ui.components.mapRealIndexToDotIndex
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TimetableAndRepositoryTest {

    @Test
    fun `timetable parser isolates period events strictly from schedule`() {
        val raw = listOf(
            RawCalendarEvent(
                id = "t1",
                summary = "1時間目 数学",
                description = "コンパスいります！",
                location = "",
                startTime = "08:50",
                endTime = "09:40",
                startMinutes = 530,
                endMinutes = 580
            ),
            RawCalendarEvent(
                id = "t2",
                summary = "２時間目　国語",
                description = "小テスト",
                location = "",
                startTime = "09:50",
                endTime = "10:40",
                startMinutes = 590,
                endMinutes = 640
            ),
            RawCalendarEvent(
                id = "s1",
                summary = "ららぽーとに行く",
                description = "買い物メモ",
                location = "ららぽーと",
                startTime = "19:10",
                endTime = "20:00",
                startMinutes = 1150,
                endMinutes = 1200
            )
        )

        val result = TimetableParser.partitionEvents(raw)

        assertEquals(2, result.timetable.size)
        assertEquals(1, result.timetable[0].period)
        assertEquals("数学", result.timetable[0].subject)
        assertEquals("コンパスいります！", result.timetable[0].detail)

        assertEquals(2, result.timetable[1].period)
        assertEquals("国語", result.timetable[1].subject)
        assertEquals("小テスト", result.timetable[1].detail)

        assertEquals(1, result.schedule.size)
        assertEquals("ららぽーとに行く", result.schedule[0].title)
        assertTrue(result.schedule[0].hasNotes)
        assertTrue(result.schedule[0].hasLocation)
        assertFalse(result.schedule.any { it.title.contains("時間目") })
    }

    @Test
    fun `open meteo parser maps current weather and hourly slots`() {
        val sampleJson = """
            {
              "current": {
                "temperature_2m": 9.4,
                "relative_humidity_2m": 52,
                "apparent_temperature": 7.2,
                "weather_code": 0,
                "wind_speed_10m": 4.1
              },
              "hourly": {
                "time": [
                  "2026-12-18T00:00", "2026-12-18T03:00", "2026-12-18T06:00",
                  "2026-12-18T09:00", "2026-12-18T12:00", "2026-12-18T15:00",
                  "2026-12-18T18:00", "2026-12-18T21:00", "2026-12-19T00:00",
                  "2026-12-19T03:00", "2026-12-19T06:00", "2026-12-19T09:00",
                  "2026-12-19T12:00", "2026-12-19T15:00", "2026-12-19T18:00",
                  "2026-12-19T21:00", "2026-12-20T00:00", "2026-12-20T03:00",
                  "2026-12-20T06:00", "2026-12-20T09:00", "2026-12-20T12:00"
                ],
                "temperature_2m": [8, 9, 10, 11, 12, 11, 10, 9, 8, 9, 10, 11, 12, 11, 10, 9, 8, 9, 10, 11, 12],
                "precipitation_probability": [0, 50, 20, 10, 0, 0, 10, 20, 30, 40, 10, 0, 0, 0, 10, 20, 0, 0, 0, 0, 0],
                "weather_code": [0, 61, 3, 2, 0, 0, 1, 2, 3, 61, 1, 0, 0, 1, 2, 3, 0, 0, 0, 1, 0],
                "visibility": [12000, 9000, 10000, 15000, 20000, 18000, 14000, 11000, 10000, 9000, 11000, 12000, 15000, 14000, 12000, 10000, 10000, 10000, 10000, 10000, 10000]
              },
              "daily": {
                "temperature_2m_max": [14.2],
                "temperature_2m_min": [4.8]
              }
            }
        """.trimIndent()

        val repo = DashboardNetworkRepository()
        val parsed = repo.parseOpenMeteoJson(JSONObject(sampleJson), "東京")

        assertEquals("東京の天気", parsed.cityName)
        assertEquals(9, parsed.currentTempC)
        assertEquals(14, parsed.maxTempC)
        assertEquals(4, parsed.minTempC)
        assertEquals(7, parsed.apparentTempC)
        assertEquals(52, parsed.humidityPercent)
        assertEquals(4, parsed.windSpeedMs)
        assertEquals(WeatherCondition.CLEAR, parsed.condition)
        assertEquals(4, parsed.hourlySlots.size)
    }

    @Test
    fun `rss xml parser extracts headline summary thumbnail and source`() {
        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <title>BBC News - 日本語</title>
                <item>
                  <title><![CDATA[テスト見出しニュース]]></title>
                  <description><![CDATA[<p>これは記事の要約テストです。</p>]]></description>
                  <link>https://example.com/news/1</link>
                  <pubDate>Fri, 18 Dec 2026 09:00:00 +0900</pubDate>
                  <media:thumbnail url="https://example.com/thumb.jpg" />
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val repo = DashboardNetworkRepository()
        val articles = repo.parseRssXml(sampleRss)

        assertEquals(1, articles.size)
        assertEquals("テスト見出しニュース", articles[0].title)
        assertEquals("これは記事の要約テストです。", articles[0].summary)
        assertEquals("https://example.com/thumb.jpg", articles[0].thumbnailUrl)
        assertEquals("BBC News - 日本語", articles[0].sourceName)
    }

    @Test
    fun `account reauth failed triggers direct auth fallback and friendly japanese explanation`() {
        val reauthException = GetCredentialCancellationException("[16] Account reauth failed.")
        assertFalse(GoogleAuthManager.isUserManualCancellation(reauthException))
        assertTrue(GoogleAuthManager.shouldFallbackToDirectAuthorization(reauthException))

        val message = GoogleAuthManager.formatFriendlyAuthError(reauthException)
        assertTrue(message.contains("エラー16"))
        assertTrue(message.contains("Playストア"))

        val manualCancel = GetCredentialCancellationException("Activity is cancelled by the user.")
        assertTrue(GoogleAuthManager.isUserManualCancellation(manualCancel))
        assertFalse(GoogleAuthManager.shouldFallbackToDirectAuthorization(manualCancel))
    }

    @Test
    fun `google userinfo json parser extracts email display name and picture`() {
        val repo = DashboardNetworkRepository()
        val json = JSONObject(
            """
            {
              "sub": "12345",
              "email": "user@example.com",
              "name": "山田 太郎",
              "picture": "https://example.com/avatar.png"
            }
            """.trimIndent()
        )
        val profile = repo.parseGoogleUserInfoJson(json)
        assertNotNull(profile)
        assertEquals("user@example.com", profile?.email)
        assertEquals("山田 太郎", profile?.displayName)
        assertEquals("https://example.com/avatar.png", profile?.photoUrl)
    }

    @Test
    fun `unregistered api console error guides user to built in sha1 copy button`() {
        val err = RuntimeException("8: [8] Unknown error [status=UNREGISTERED_ON_API_CONSOLE].")
        val msg = GoogleAuthManager.formatFriendlyAuthError(err)
        assertTrue(msg.contains("SHA-1"))
        assertTrue(msg.contains("コピー"))
    }

    @Test
    fun `app signature helper formats sha1 digest as colon separated uppercase hex`() {
        val formatted = AppSignatureHelper.formatSha1Bytes("test-cert".toByteArray())
        assertTrue(Regex("^([0-9A-F]{2}:){19}[0-9A-F]{2}$").matches(formatted))
    }

    @Test
    fun `open meteo geocoding parser extracts Japanese city candidates`() {
        val repo = DashboardNetworkRepository()
        val json = JSONObject(
            """
            {
              "results": [
                {
                  "id": 2111149,
                  "name": "仙台市",
                  "admin1": "宮城県",
                  "country": "日本",
                  "country_code": "JP",
                  "latitude": 38.2682,
                  "longitude": 140.8694
                },
                {
                  "id": 5128581,
                  "name": "ニューヨーク",
                  "admin1": "ニューヨーク州",
                  "country": "アメリカ",
                  "country_code": "US",
                  "latitude": 40.7143,
                  "longitude": -74.006
                }
              ]
            }
            """.trimIndent()
        )
        val results = repo.parseGeocodingJson(json)
        assertEquals(2, results.size)
        assertEquals("仙台市", results[0].name)
        assertEquals(38.2682, results[0].latitude, 0.001)
        assertEquals("ニューヨーク (ニューヨーク州)", results[1].name)
    }

    @Test
    fun `news page dot mapping places first on first dot and last on last dot`() {
        assertEquals(0, mapRealIndexToDotIndex(realIndex = 0, totalCount = 12, maxDots = 12))
        assertEquals(11, mapRealIndexToDotIndex(realIndex = 11, totalCount = 12, maxDots = 12))
        assertEquals(0, mapRealIndexToDotIndex(realIndex = 0, totalCount = 20, maxDots = 12))
        assertEquals(11, mapRealIndexToDotIndex(realIndex = 19, totalCount = 20, maxDots = 12))
    }

    @Test
    fun `resolveWebClientId prefers google services default and rejects old project ids`() {
        val firebaseWebId =
            "710051240178-6hh5l0vbv4oavfegdqir451q5nio2jm6.apps.googleusercontent.com"
        val oldProjectId =
            "543593259196-f90b5jg0evj6a9p7tcmog0iapqb7m5up.apps.googleusercontent.com"
        val oldAndroidId =
            "543593259196-39shlpn91190cre10k5fqafob92e4usa.apps.googleusercontent.com"

        assertEquals(
            firebaseWebId,
            PreferencesRepository.resolveWebClientId(
                savedClientId = oldAndroidId,
                buildConfigClientId = oldProjectId,
                googleServicesDefaultClientId = firebaseWebId
            )
        )
        assertEquals(
            firebaseWebId,
            PreferencesRepository.resolveWebClientId(
                savedClientId = "",
                buildConfigClientId = "MY_GOOGLE_WEB_CLIENT_ID",
                googleServicesDefaultClientId = firebaseWebId
            )
        )
        assertEquals(
            firebaseWebId,
            PreferencesRepository.resolveWebClientId(
                savedClientId = firebaseWebId,
                buildConfigClientId = "",
                googleServicesDefaultClientId = firebaseWebId
            )
        )
    }

    @Test
    fun `calendar parser preserves overnight duration and exact 10-minute short events`() {
        val repo = DashboardNetworkRepository()
        val json = JSONObject(
            """
            {
              "items": [
                {
                  "id": "sleep_overnight",
                  "summary": "睡眠",
                  "start": { "dateTime": "2026-12-21T23:00:00+09:00" },
                  "end": { "dateTime": "2026-12-22T06:35:00+09:00" }
                },
                {
                  "id": "short_1",
                  "summary": "タスクを消化する",
                  "start": { "dateTime": "2026-12-21T23:10:00+09:00" },
                  "end": { "dateTime": "2026-12-21T23:20:00+09:00" }
                },
                {
                  "id": "short_2",
                  "summary": "つたれたぽよ",
                  "start": { "dateTime": "2026-12-21T23:20:00+09:00" },
                  "end": { "dateTime": "2026-12-21T23:30:00+09:00" }
                }
              ]
            }
            """.trimIndent()
        )
        val parsed = TimetableParser.partitionEvents(
            repo.parseGoogleCalendarEventsJson(json),
            todayIsoDate = "2026-12-21"
        )
        assertEquals(3, parsed.schedule.size)
        val sleep = parsed.schedule.first { it.id == "sleep_overnight" }
        assertEquals(23 * 60, sleep.startMinutes)
        assertEquals(23 * 60 + 455, sleep.endMinutes)
        val t1 = parsed.schedule.first { it.id == "short_1" }
        assertEquals(23 * 60 + 10, t1.startMinutes)
        assertEquals(23 * 60 + 20, t1.endMinutes)
        val t2 = parsed.schedule.first { it.id == "short_2" }
        assertEquals(23 * 60 + 20, t2.startMinutes)
        assertEquals(23 * 60 + 30, t2.endMinutes)
    }

    @Test
    fun `nhk inline video url filter rejects bare root and allows specific pages`() {
        assertFalse(DashboardNetworkRepository.isUsableExternalVideoUrl("https://news.web.nhk"))
        assertFalse(DashboardNetworkRepository.isUsableExternalVideoUrl("https://news.web.nhk/"))
        assertFalse(DashboardNetworkRepository.isUsableExternalVideoUrl("blob:https://news.web.nhk/123"))
        assertTrue(DashboardNetworkRepository.isUsableExternalVideoUrl("https://news.web.nhk/newsweb/na/na-k1001234567"))
        val marker = DashboardNetworkRepository.parseInlineVideoMarker("[[VIDEO:https://img.example/p.jpg|https://news.web.nhk/|動画]]")
        assertNotNull(marker)
        assertEquals("", marker!!.second)
    }

    @Test
    fun `timetable parser accepts colon no-space and gen variants`() {
        assertEquals(1 to "数学", TimetableParser.parseTitle("1時間目:数学"))
        assertEquals(2 to "英語", TimetableParser.parseTitle("２限 英語"))
        assertEquals(3 to "理科", TimetableParser.parseTitle("3時間目理科"))
        assertEquals(4 to "体育", TimetableParser.parseTitle("４限目・体育"))
        assertEquals(null, TimetableParser.parseTitle("ららぽーとに行く"))
    }

    @Test
    fun `weather parser computes rolling 3h 24h slots umbrella advice and rain end time`() {
        val json = JSONObject(
            """
            {
              "current": {
                "temperature_2m": 15.0,
                "relative_humidity_2m": 88,
                "apparent_temperature": 14.0,
                "precipitation": 1.2,
                "weather_code": 61,
                "wind_speed_10m": 3.0
              },
              "hourly": {
                "time": [
                  "2026-12-20T14:00", "2026-12-20T15:00", "2026-12-20T16:00",
                  "2026-12-20T17:00", "2026-12-20T18:00", "2026-12-20T19:00",
                  "2026-12-20T20:00", "2026-12-20T21:00", "2026-12-20T22:00",
                  "2026-12-20T23:00", "2026-12-21T00:00"
                ],
                "temperature_2m": [15, 14, 14, 13, 12, 12, 11, 10, 10, 9, 9],
                "precipitation_probability": [80, 70, 50, 10, 0, 0, 0, 0, 0, 0, 0],
                "precipitation": [1.2, 0.8, 0.2, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                "weather_code": [61, 61, 51, 2, 1, 0, 0, 0, 0, 0, 0],
                "visibility": [5000, 6000, 8000, 10000, 12000, 12000, 12000, 12000, 12000, 12000, 12000]
              },
              "daily": {
                "temperature_2m_max": [16.0],
                "temperature_2m_min": [9.0]
              }
            }
            """.trimIndent()
        )
        val repo = DashboardNetworkRepository()
        val now = ZonedDateTime.of(2026, 12, 20, 14, 10, 0, 0, ZoneId.of("Asia/Tokyo"))
        val weather = repo.parseOpenMeteoJson(json, "東京", nowOverride = now)

        assertEquals(UmbrellaLevel.FULL, weather.umbrellaLevel)
        assertEquals("今日は傘を持っていきましょう", weather.umbrellaAdvice)
        assertEquals("現在雨・17時ごろまで降る見込み", weather.rainStatusMessage)
        assertEquals(listOf("今", "17時", "20時", "23時"), weather.hourlySlots.map { it.hourLabel })
        assertEquals(11, weather.hourlyPrecipPoints.size)
    }

    @Test
    fun `rainviewer parser extracts past and nowcast frames`() {
        val json = JSONObject(
            """
            {
              "host": "https://tilecache.rainviewer.com",
              "radar": {
                "past": [
                  { "time": 1700000000, "path": "/v2/radar/a" },
                  { "time": 1700000600, "path": "/v2/radar/b" }
                ],
                "nowcast": [
                  { "time": 1700001200, "path": "/v2/radar/c" }
                ]
              }
            }
            """.trimIndent()
        )
        val radar = DashboardNetworkRepository().parseRainViewerJson(json, 35.68, 139.65)
        assertNotNull(radar)
        assertEquals(3, radar?.frames?.size)
        assertEquals("/v2/radar/c", radar?.frames?.last()?.path)
    }

    @Test
    fun `google tasks parser sorts chronologically and keeps category listName`() {
        val json = JSONObject(
            """
            {
              "items": [
                { "id": "t_none", "title": "いつか読む本", "status": "needsAction" },
                { "id": "t_late", "title": "提出物", "due": "2026-12-25T00:00:00.000Z", "status": "needsAction" },
                { "id": "t_early", "title": "買い物", "due": "2026-12-20T00:00:00.000Z", "status": "completed" }
              ]
            }
            """.trimIndent()
        )
        val tasks = DashboardNetworkRepository().parseGoogleTasksJson(json, taskListId = "list_1", listName = "学校")
        assertEquals(listOf("t_early", "t_late", "t_none"), tasks.map { it.id })
        assertTrue(tasks.all { it.listName == "学校" })
        assertEquals("12/20", tasks[0].dueLabel)
        assertEquals("期限なし", tasks[2].dueLabel)
    }

    @Test
    fun `activity tracker computes steps calories and resets on new day`() {
        val day1Init = ActivityTracker.processStepCounterReading(
            snapshot = StepTrackerSnapshot("", -1L, 0, 0, 0L),
            todayKey = "2026-12-20",
            totalSinceBoot = 1000L,
            nowMinuteEpoch = 100L
        )
        assertEquals(0, day1Init.todaySteps)
        assertEquals(1000L, day1Init.baselineSensorTotal)

        val day1Walk = ActivityTracker.processStepCounterReading(
            snapshot = day1Init,
            todayKey = "2026-12-20",
            totalSinceBoot = 1250L,
            nowMinuteEpoch = 102L
        )
        assertEquals(250, day1Walk.todaySteps)
        assertEquals(10, ActivityTracker.estimateCaloriesKcal(day1Walk.todaySteps))
        assertTrue(day1Walk.todayActiveMinutes >= 1)

        val day2Reset = ActivityTracker.processStepCounterReading(
            snapshot = day1Walk,
            todayKey = "2026-12-21",
            totalSinceBoot = 1300L,
            nowMinuteEpoch = 500L
        )
        assertEquals(0, day2Reset.todaySteps)
        assertEquals(1300L, day2Reset.baselineSensorTotal)
    }

    @Test
    fun `jma sources parse amedas forecast warnings nowcast aqi gdacs and noaa sun times`() {
        val amedas = JapaneseWeatherSources.parseAmedasObservation(
            JSONObject("""{"temp":[12.4,0],"humidity":[64,0],"wind":[3.2,0],"precipitation1h":[0.5,0]}"""),
            "東京"
        )
        assertEquals("東京", amedas.stationName)
        assertEquals(12.4, amedas.temperatureC ?: 0.0, 0.01)
        assertEquals(64, amedas.humidityPercent)
        assertEquals(0.5, amedas.precipitation1hMm ?: 0.0, 0.01)

        val forecast = JapaneseWeatherSources.parseJmaForecastJson(
            JSONArray(
                """
                [
                  {
                    "timeSeries": [
                      { "areas": [ { "weathers": ["晴れ　時々　くもり"] } ] },
                      { "areas": [ { "pops": ["10", "20"] } ] },
                      { "areas": [ { "temps": ["6", "14"] } ] }
                    ]
                  }
                ]
                """.trimIndent()
            )
        )
        assertEquals("晴れ 時々 くもり", forecast?.weatherText)
        assertEquals(6, forecast?.minTempC)
        assertEquals(14, forecast?.maxTempC)

        val warnings = JapaneseWeatherSources.parseJmaWarningsJson(
            JSONObject(
                """
                {
                  "areaTypes": [
                    {
                      "areas": [
                        {
                          "warnings": [
                            { "code": "03", "status": "発表" },
                            { "code": "14", "status": "継続" },
                            { "code": "10", "status": "解除" }
                          ]
                        }
                      ]
                    }
                  ]
                }
                """.trimIndent()
            )
        )
        assertEquals(listOf("大雨警報", "雷注意報"), warnings.map { it.name })
        assertTrue(warnings[0].isWarning)
        assertFalse(warnings[1].isWarning)

        val nowcast = JapaneseWeatherSources.parseJmaNowcastTimes(
            pastArr = JSONArray("""[{"basetime":"20261220050000","validtime":"20261220050000"}]"""),
            forecastArr = JSONArray("""[{"basetime":"20261220050000","validtime":"20261220051000"}]"""),
            lat = 35.68,
            lon = 139.65
        )
        assertTrue(nowcast?.isJmaNowcast == true)
        assertEquals(8, nowcast?.zoom)
        assertEquals(2, nowcast?.frames?.size)

        val aqi = JapaneseWeatherSources.parseAirQualityJson(
            JSONObject("""{"current":{"european_aqi":24,"pm2_5":6.8,"pm10":12.1}}""")
        )
        assertEquals(24, aqi?.aqi)
        assertEquals("やや良好", aqi?.label)

        val gdacs = JapaneseWeatherSources.parseGdacsJson(
            JSONObject(
                """
                {
                  "features": [
                    {
                      "properties": { "eventname": "Test EQ", "eventtype": "EQ", "alertlevel": "Orange" },
                      "geometry": { "coordinates": [139.7, 35.7] }
                    },
                    {
                      "properties": { "eventname": "Green Event", "eventtype": "EQ", "alertlevel": "Green" },
                      "geometry": { "coordinates": [139.7, 35.7] }
                    }
                  ]
                }
                """.trimIndent()
            ),
            lat = 35.68,
            lon = 139.65
        )
        assertEquals(1, gdacs.size)
        assertEquals("Orange", gdacs[0].alertLevel)

        val sun = JapaneseWeatherSources.calculateNoaaSunTimes(
            date = LocalDate.of(2026, 12, 20),
            latDeg = 35.6762,
            lonDeg = 139.6503
        )
        assertTrue(Regex("""^\d{2}:\d{2}$""").matches(sun.sunrise))
        assertTrue(Regex("""^\d{2}:\d{2}$""").matches(sun.sunset))
    }

    @Test
    fun `health connect repository resolves calories and active minutes fallbacks cleanly`() {
        assertEquals(
            420,
            HealthConnectRepository.resolveCaloriesKcal(activeCaloriesKcal = 419.6, totalCaloriesKcal = 1850.0)
        )
        assertEquals(
            1850,
            HealthConnectRepository.resolveCaloriesKcal(activeCaloriesKcal = 0.0, totalCaloriesKcal = 1850.2)
        )
        assertEquals(
            0,
            HealthConnectRepository.resolveCaloriesKcal(activeCaloriesKcal = null, totalCaloriesKcal = null)
        )
        assertEquals(
            35,
            HealthConnectRepository.resolveActiveMinutes(
                healthConnectExerciseMinutes = 35,
                hasExercisePermission = true,
                sensorActiveMinutes = 12
            )
        )
        assertEquals(
            18,
            HealthConnectRepository.resolveActiveMinutes(
                healthConnectExerciseMinutes = 0,
                hasExercisePermission = true,
                sensorActiveMinutes = 18
            )
        )
        assertEquals(5, HealthConnectRepository.REQUIRED_PERMISSIONS.size)
        assertTrue(HealthConnectRepository.PERM_READ_STEPS in HealthConnectRepository.REQUIRED_PERMISSIONS)
        assertTrue(HealthConnectRepository.PERM_READ_SLEEP in HealthConnectRepository.REQUIRED_PERMISSIONS)
    }

    @Test
    fun `sleep duration formatter renders clean japanese hours and minutes`() {
        assertEquals("7時間", HealthConnectRepository.formatSleepDuration(420))
        assertEquals("6時間35分", HealthConnectRepository.formatSleepDuration(395))
        assertEquals("45分", HealthConnectRepository.formatSleepDuration(45))
        assertEquals("0分", HealthConnectRepository.formatSleepDuration(-10))
    }

    @Test
    fun `article body extractor strips chrome and returns clean paragraphs`() {
        val html = """
            <html>
              <head><style>body { color: red; }</style><script>alert(1);</script></head>
              <body>
                <nav><p>メニュー項目の長いナビゲーションテキストです。</p></nav>
                <article>
                  <p>東京で新しい都市公園が開園し、朝から多くの市民が訪れて散策を楽しみました。</p>
                  <p>Cookie の使用に同意してください。</p>
                  <p>公園内にはカフェや読書スペースも設けられ、休日をゆっくり過ごせる空間となっています。</p>
                </article>
                <footer><p>Copyright 2026 Example News All Rights Reserved.</p></footer>
              </body>
            </html>
        """.trimIndent()
        val body = DashboardNetworkRepository.extractArticleBodyText(html)
        assertTrue(body.contains("東京で新しい都市公園が開園"))
        assertTrue(body.contains("公園内にはカフェや読書スペース"))
        assertFalse(body.contains("メニュー項目"))
        assertFalse(body.contains("Cookie"))
        assertFalse(body.contains("Copyright"))
    }

    @Test
    fun `weekly timetable preserves dayOfWeek while filtering schedule to today`() {
        val raw = listOf(
            RawCalendarEvent("m1", "1時間目 数学", "", "", "08:50", "09:40", 530, 580, dayOfWeek = 1, isoDate = "2026-12-14"),
            RawCalendarEvent("t1", "1時間目 英語", "", "", "08:50", "09:40", 530, 580, dayOfWeek = 2, isoDate = "2026-12-15"),
            RawCalendarEvent("e_today", "歯医者", "", "", "16:00", "17:00", 960, 1020, dayOfWeek = 1, isoDate = "2026-12-14"),
            RawCalendarEvent("e_other", "会議", "", "", "10:00", "11:00", 600, 660, dayOfWeek = 2, isoDate = "2026-12-15")
        )
        val result = TimetableParser.partitionEvents(raw, todayIsoDate = "2026-12-14")
        assertEquals(2, result.timetable.size)
        assertEquals(1, result.timetable.first { it.subject == "数学" }.dayOfWeek)
        assertEquals(2, result.timetable.first { it.subject == "英語" }.dayOfWeek)
        assertEquals(listOf("歯医者"), result.schedule.map { it.title })
    }

    @Test
    fun `nhk one extractor reads json-ld body and og image while rejecting related link cards`() {
        val nhkHtml = """
            <html>
              <head>
                <meta property="og:image" content="https://www3.nhk.or.jp/news/html/20261219/test.jpg" />
                <script type="application/ld+json">
                  {
                    "@context": "https://schema.org",
                    "@type": "NewsArticle",
                    "articleBody": "本州の南を進む低気圧の影響で、長野県や関東北部の山沿いでは雪が強まっていて、関東南部の平地でも雪が降っているところがあります。\n\n気象庁は、積雪や路面の凍結による交通への影響に十分注意するよう呼びかけています。"
                  }
                </script>
              </head>
              <body>
                <section class="related-articles">
                  <p><a href="/a">東日本で大雪のおそれ【東京など各地の映像】</a></p>
                  <p><a href="/b">大雪に備える“転倒事故”を防ぐ 注意点は？</a></p>
                </section>
              </body>
            </html>
        """.trimIndent()
        val extracted = DashboardNetworkRepository.extractArticleContent(nhkHtml, "https://news.web.nhk/newsweb/na/nd-20261219de94382")
        assertTrue(extracted.bodyText.contains("本州の南を進む低気圧の影響で"))
        assertTrue(extracted.bodyText.contains("気象庁は、積雪や路面の凍結"))
        assertFalse(extracted.bodyText.contains("東日本で大雪のおそれ"))
        assertFalse(extracted.bodyText.contains("転倒事故"))
        assertEquals("https://www3.nhk.or.jp/news/html/20261219/test.jpg", extracted.imageUrl)

        // Pure HTML fallback must also reject anchor-wrapped related headline <p> cards
        val fallbackHtml = """
            <html>
              <body>
                <main>
                  <p><a href="/related1">大雪対策「車に乗る時」タイヤ確認や給油の方法</a></p>
                  <p><a href="/related2">市長の“産休”舞台裏 取材で見えたものは？</a></p>
                  <p>21日朝にかけては、関東甲信や静岡県の山沿いを中心に大雪となって、東京23区を含む関東南部の平地でも雪が積もるおそれがあります。</p>
                </main>
              </body>
            </html>
        """.trimIndent()
        val fallback = DashboardNetworkRepository.extractArticleContent(fallbackHtml)
        assertTrue(fallback.bodyText.contains("東京23区を含む関東南部の平地でも雪が積もるおそれがあります。"))
        assertFalse(fallback.bodyText.contains("タイヤ確認"))
        assertFalse(fallback.bodyText.contains("市長の“産休”"))
    }

    @Test
    fun `google calendar parser extracts conference reminders attendees organizer attachments and calendar meta`() {
        val eventsJson = JSONObject(
            """
            {
              "items": [
                {
                  "id": "ev_rich",
                  "summary": "定例ミーティング",
                  "description": "資料を確認してください。",
                  "location": "名古屋駅",
                  "start": { "dateTime": "2026-12-20T16:00:00+09:00" },
                  "end": { "dateTime": "2026-12-20T17:00:00+09:00" },
                  "htmlLink": "https://calendar.google.com/calendar/event?eid=xyz",
                  "conferenceData": {
                    "conferenceSolution": { "name": "Google Meet" },
                    "entryPoints": [
                      { "entryPointType": "video", "uri": "https://meet.google.com/abc-defg-hij" }
                    ]
                  },
                  "reminders": { "overrides": [ { "method": "popup", "minutes": 5 } ] },
                  "attendees": [
                    { "email": "guest@example.com", "displayName": "田中さん", "responseStatus": "needsAction" }
                  ],
                  "creator": { "displayName": "kaisei", "email": "kaisei@example.com" },
                  "attachments": [
                    {
                      "title": "議事録.pdf",
                      "fileUrl": "https://drive.google.com/file/d/12345/view",
                      "mimeType": "application/pdf"
                    }
                  ]
                }
              ]
            }
            """.trimIndent()
        )
        val raw = DashboardNetworkRepository().parseGoogleCalendarEventsJson(
            json = eventsJson,
            calendarId = "school@group.calendar.google.com",
            calendarName = "School",
            calendarColorHex = "#BEB09B"
        )
        val partitioned = TimetableParser.partitionEvents(raw, todayIsoDate = "2026-12-20")
        assertEquals(1, partitioned.schedule.size)
        val ev = partitioned.schedule.first()
        assertEquals("https://meet.google.com/abc-defg-hij", ev.conferenceUrl)
        assertEquals("Google Meet", ev.conferenceLabel)
        assertEquals(listOf("5分前"), ev.reminders)
        assertEquals(1, ev.attendees.size)
        assertEquals("田中さん", ev.attendees.first().displayName)
        assertEquals("kaisei", ev.organizerName)
        assertEquals("kaisei@example.com", ev.organizerEmail)
        assertEquals(listOf("議事録.pdf"), ev.attachmentTitles)
        assertEquals(1, ev.attachments.size)
        assertEquals("https://drive.google.com/file/d/12345/view", ev.attachments.first().fileUrl)
        assertEquals("application/pdf", ev.attachments.first().mimeType)
        assertEquals("school@group.calendar.google.com", ev.calendarId)
        assertEquals("https://calendar.google.com/calendar/event?eid=xyz", ev.htmlLink)
        assertEquals("School", ev.calendarName)
        assertEquals("#BEB09B", ev.calendarColorHex)
    }

    @Test
    fun `timetable parser extracts summary detail next to subject`() {
        val raw = listOf(
            RawCalendarEvent("t1", "1時間目 数学 プリント提出", "P.20", "", "08:50", "09:40", 530, 580, dayOfWeek = 1),
            RawCalendarEvent("t2", "2時間目 英語（301教室）", "", "", "09:50", "10:40", 590, 640, dayOfWeek = 1),
            RawCalendarEvent("t3", "3時間目 理科: 実験", "", "", "10:50", "11:40", 650, 700, dayOfWeek = 1)
        )
        val result = TimetableParser.partitionEvents(raw)
        assertEquals(3, result.timetable.size)
        assertEquals("数学", result.timetable[0].subject)
        assertEquals("プリント提出 ・ P.20", result.timetable[0].detail)
        assertEquals("英語", result.timetable[1].subject)
        assertEquals("301教室", result.timetable[1].detail)
        assertEquals("理科", result.timetable[2].subject)
        assertEquals("実験", result.timetable[2].detail)
    }

    @Test
    fun `task due formatter and sorter handle due time labels cleanly`() {
        assertEquals("12/20 09:30", DashboardNetworkRepository.formatTaskDueLabel("2026-12-20", "09:30"))
        assertEquals("12/20", DashboardNetworkRepository.formatTaskDueLabel("2026-12-20", ""))
        assertEquals("09:30", DashboardNetworkRepository.formatTaskDueLabel("", "09:30"))
        assertEquals("期限なし", DashboardNetworkRepository.formatTaskDueLabel("", ""))

        val json = JSONObject(
            """
            {
              "items": [
                { "id": "late", "title": "午後", "due": "2026-12-20T00:00:00.000Z", "notes": "時間: 15:00", "status": "needsAction" },
                { "id": "early", "title": "午前", "due": "2026-12-20T00:00:00.000Z", "notes": "時間: 09:00", "status": "needsAction" }
              ]
            }
            """.trimIndent()
        )
        val parsed = DashboardNetworkRepository().parseGoogleTasksJson(json, taskListId = "l1", listName = "予定")
        assertEquals(listOf("early", "late"), parsed.map { it.id })
        assertEquals("09:00", parsed[0].dueTimeLabel)
        assertEquals("12/20 09:00", parsed[0].dueLabel)
    }

    @Test
    fun `nhk consent wall text is excluded while keeping og image`() {
        val wallHtml = """
            <html>
              <head>
                <meta property="og:image" content="https://www3.nhk.or.jp/news/html/20261219/snow.jpg" />
                <script type="application/ld+json">
                  {
                    "@type": "NewsArticle",
                    "articleBody": "番組や記事を見るには「ご利用にあたって」をご確認ください。下のボタンを押すと画面が表示されます。"
                  }
                </script>
              </head>
              <body>
                <main>
                  <p>番組や記事を見るには「ご利用にあたって」をご確認ください。下のボタンを押すと画面が表示されます。</p>
                </main>
              </body>
            </html>
        """.trimIndent()
        val extracted = DashboardNetworkRepository.extractArticleContent(
            wallHtml,
            "https://news.web.nhk/newsweb/na/nd-20261219de94382"
        )
        assertEquals("", extracted.bodyText)
        assertEquals("https://www3.nhk.or.jp/news/html/20261219/snow.jpg", extracted.imageUrl)
    }

    @Test
    fun `bbc news extractor preserves full multi-block article body including short paragraphs and inline links`() {
        val bbcHtml = """
            <html>
              <head>
                <meta property="og:image" content="https://ichef.bbci.co.uk/news/1024/cpsprodpb/test.jpg" />
              </head>
              <body>
                <main>
                  <div class="article-body">
                    <div class="nested-wrapper">
                      <div data-component="text-block"><p>ロンドン中心部で新たな公共交通計画が発表されました。</p></div>
                    </div>
                    <div data-component="subheadline-block"><h2>主な変更点</h2></div>
                    <div data-component="text-block"><p>詳細は<a href="https://www.bbc.com/japanese/example">公式発表のページ</a>でも確認できます。</p></div>
                    <div data-component="text-block"><p>来春から順次運行を開始し、通勤時の混雑緩和と環境負荷の低減を目指すとしています。</p></div>
                  </div>
                </main>
              </body>
            </html>
        """.trimIndent()
        val extracted = DashboardNetworkRepository.extractArticleContent(
            bbcHtml,
            "https://www.bbc.com/japanese/articles/c123456"
        )
        assertTrue(extracted.bodyText.contains("ロンドン中心部で新たな公共交通計画"))
        assertTrue(extracted.bodyText.contains("主な変更点"))
        assertTrue(extracted.bodyText.contains("公式発表のページ"))
        assertTrue(extracted.bodyText.contains("来春から順次運行を開始"))
        assertEquals("https://ichef.bbci.co.uk/news/1024/cpsprodpb/test.jpg", extracted.imageUrl)
    }

    @Test
    fun `next flight payload extractor reads full nhk prose while skipping consent boilerplate`() {
        val flightHtml = """
            <html>
              <head>
                <meta property="og:image" content="https://www3.nhk.or.jp/news/html/20261219/flight.jpg" />
              </head>
              <body>
                <script>self.__next_f.push([1,"{\"articleBody\":\"本州の南を進む低気圧の影響で、長野県や関東北部の山沿いでは雪が強まっています。気象庁は積雪や路面の凍結による交通への影響に十分注意するよう呼びかけています。\"}"])</script>
                <script>self.__next_f.push([1,"{\"body\":\"番組や記事を見るには「ご利用にあたって」をご確認ください。下のボタンを押すと画面が表示されます。\"}"])</script>
              </body>
            </html>
        """.trimIndent()
        val extracted = DashboardNetworkRepository.extractArticleContent(
            flightHtml,
            "https://news.web.nhk/newsweb/na/nd-20261219de94382"
        )
        assertTrue(extracted.bodyText.contains("本州の南を進む低気圧の影響で"))
        assertFalse(extracted.bodyText.contains("ご利用にあたって"))
        assertEquals("https://www3.nhk.or.jp/news/html/20261219/flight.jpg", extracted.imageUrl)
    }

    @Test
    fun `inline photos and captions are preserved in exact reading order between paragraphs`() {
        val html = """
            <html>
              <body>
                <main>
                  <div data-component="text-block"><p>最初の段落です。発表の概要を説明します。</p></div>
                  <figure data-component="image-block">
                    <img src="https://ichef.bbci.co.uk/news/1024/inline_1.jpg" alt="会場の様子" />
                    <figcaption>発表会場のようす</figcaption>
                  </figure>
                  <div data-component="text-block"><p>続いて詳細なスケジュールと背景を紹介します。</p></div>
                </main>
              </body>
            </html>
        """.trimIndent()
        val extracted = DashboardNetworkRepository.extractArticleContent(
            html,
            "https://www.bbc.com/japanese/articles/inline-test"
        )
        val blocks = extracted.bodyText.split("\n\n")
        assertEquals(3, blocks.size)
        assertTrue(blocks[0].contains("最初の段落"))
        val parsedImg = DashboardNetworkRepository.parseInlineImageMarker(blocks[1])
        assertEquals("https://ichef.bbci.co.uk/news/1024/inline_1.jpg", parsedImg?.first)
        assertEquals("発表会場のようす", parsedImg?.second)
        assertTrue(blocks[2].contains("続いて詳細なスケジュール"))
    }
}



