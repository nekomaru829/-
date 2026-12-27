package com.example.data

import com.example.model.AirQualityData
import com.example.model.GdacsAlertItem
import com.example.model.JmaWarningItem
import com.example.model.RainRadarData
import com.example.model.RainRadarFrame
import com.example.model.SunTimes
import com.example.model.WeatherCondition
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class AmedasObservation(
    val stationName: String,
    val temperatureC: Double? = null,
    val humidityPercent: Int? = null,
    val windSpeedMs: Double? = null,
    val precipitation1hMm: Double? = null
)

data class JmaForecastSummary(
    val weatherText: String,
    val maxTempC: Int? = null,
    val minTempC: Int? = null,
    val condition: WeatherCondition? = null,
    val todayPopPercent: Int? = null
)

class JapaneseWeatherSources(private val client: OkHttpClient) {

    private val tokyoZone = ZoneId.of("Asia/Tokyo")

    @Volatile
    private var cachedAmedasTable: JSONObject? = null

    private fun get(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "DashBoardAndroid/1.0")
            .get()
            .build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            res.body?.string().orEmpty()
        }
    }

    /** 気象庁 (JMA) アメダス実測 */
    fun fetchAmedasObservation(lat: Double, lon: Double): AmedasObservation? = runCatching {
        val table = cachedAmedasTable ?: JSONObject(
            get("https://www.jma.go.jp/bosai/amedas/const/amedastable.json")
        ).also { cachedAmedasTable = it }

        val nearest = findNearestAmedasStation(table, lat, lon) ?: return@runCatching null
        val (stationId, stationName) = nearest

        val latestIso = get("https://www.jma.go.jp/bosai/amedas/data/latest_time.txt").trim()
        val zdt = runCatching { ZonedDateTime.parse(latestIso).withZoneSameInstant(tokyoZone) }
            .getOrElse { ZonedDateTime.now(tokyoZone) }
        val roundedMin = (zdt.minute / 10) * 10
        val ts = zdt.withMinute(roundedMin).withSecond(0)
            .format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))

        val mapJson = JSONObject(get("https://www.jma.go.jp/bosai/amedas/data/map/$ts.json"))
        val obs = mapJson.optJSONObject(stationId) ?: return@runCatching null
        parseAmedasObservation(obs, stationName)
    }.getOrNull()

    /** 気象庁 (JMA) 府県・週間予報 */
    fun fetchJmaForecast(lat: Double, lon: Double): JmaForecastSummary? = runCatching {
        val officeCode = findNearestJmaOfficeCode(lat, lon)
        val body = get("https://www.jma.go.jp/bosai/forecast/data/forecast/$officeCode.json")
        parseJmaForecastJson(JSONArray(body))
    }.getOrNull()

    /** 気象庁 (JMA) 防災気象情報（警報・注意報） */
    fun fetchJmaWarnings(lat: Double, lon: Double): List<JmaWarningItem> = runCatching {
        val officeCode = findNearestJmaOfficeCode(lat, lon)
        val body = get("https://www.jma.go.jp/bosai/warning/data/warning/$officeCode.json")
        parseJmaWarningsJson(JSONObject(body))
    }.getOrDefault(emptyList())

    /** 気象庁 (JMA) 高解像度降水ナウキャスト + 降水短時間予報 (最大+15時間) */
    fun fetchJmaNowcastRadar(lat: Double, lon: Double): RainRadarData? = runCatching {
        val n1Body = get("https://www.jma.go.jp/bosai/jmatile/data/nowc/targetTimes_N1.json")
        val n2Body = runCatching {
            get("https://www.jma.go.jp/bosai/jmatile/data/nowc/targetTimes_N2.json")
        }.getOrDefault("[]")
        val rasrfBody = runCatching {
            get("https://www.jma.go.jp/bosai/jmatile/data/rasrf/targetTimes.json")
        }.getOrDefault("[]")
        parseJmaNowcastTimes(
            pastArr = JSONArray(n1Body),
            forecastArr = JSONArray(n2Body),
            lat = lat,
            lon = lon,
            rasrfArr = runCatching { JSONArray(rasrfBody) }.getOrDefault(JSONArray())
        )
    }.getOrNull()

    /** 大気質 (AQI / PM2.5): Open-Meteo Air Quality */
    fun fetchAirQuality(lat: Double, lon: Double): AirQualityData? = runCatching {
        val url = "https://air-quality-api.open-meteo.com/v1/air-quality" +
            "?latitude=$lat&longitude=$lon" +
            "&current=european_aqi,pm2_5,pm10&timezone=Asia%2FTokyo"
        parseAirQualityJson(JSONObject(get(url)))
    }.getOrNull()

    /** 広域大規模自然災害警報: 国連/欧州委員会 GDACS */
    fun fetchGdacsAlerts(lat: Double, lon: Double): List<GdacsAlertItem> = runCatching {
        val body = get("https://www.gdacs.org/gdacsapi/api/events/geteventlist/MAP")
        parseGdacsJson(JSONObject(body), lat, lon)
    }.getOrDefault(emptyList())

    companion object {
        private val tokyoZoneStatic: ZoneId = ZoneId.of("Asia/Tokyo")

        private val JMA_OFFICE_COORDS = listOf(
            "016000" to (43.06 to 141.35), // 石狩・札幌
            "040000" to (38.27 to 140.87), // 宮城・仙台
            "080000" to (36.34 to 140.45), // 茨城・水戸
            "090000" to (36.57 to 139.88), // 栃木・宇都宮
            "100000" to (36.39 to 139.06), // 群馬・前橋
            "110000" to (35.86 to 139.65), // 埼玉・さいたま
            "120000" to (35.61 to 140.12), // 千葉
            "130000" to (35.68 to 139.65), // 東京
            "140000" to (35.44 to 139.64), // 神奈川・横浜
            "150000" to (37.92 to 139.04), // 新潟
            "170000" to (36.56 to 136.66), // 石川・金沢
            "190000" to (35.66 to 138.57), // 山梨・甲府
            "200000" to (36.65 to 138.18), // 長野
            "220000" to (34.98 to 138.38), // 静岡
            "230000" to (35.18 to 136.91), // 愛知・名古屋
            "250000" to (35.00 to 135.87), // 滋賀・大津
            "260000" to (35.01 to 135.77), // 京都
            "270000" to (34.69 to 135.50), // 大阪
            "280000" to (34.69 to 135.20), // 兵庫・神戸
            "290000" to (34.69 to 135.80), // 奈良
            "330000" to (34.66 to 133.93), // 岡山
            "340000" to (34.39 to 132.46), // 広島
            "370000" to (34.34 to 134.05), // 香川・高松
            "400000" to (33.59 to 130.40), // 福岡
            "430000" to (32.79 to 130.74), // 熊本
            "460100" to (31.60 to 130.56), // 鹿児島
            "471000" to (26.21 to 127.68)  // 沖縄本島・那覇
        )

        private val JMA_WARNING_CODE_MAP = mapOf(
            "02" to ("暴風雪警報" to true),
            "03" to ("大雨警報" to true),
            "04" to ("洪水警報" to true),
            "05" to ("暴風警報" to true),
            "06" to ("大雪警報" to true),
            "07" to ("波浪警報" to true),
            "08" to ("高潮警報" to true),
            "10" to ("大雨注意報" to false),
            "12" to ("大雪注意報" to false),
            "13" to ("風雪注意報" to false),
            "14" to ("雷注意報" to false),
            "15" to ("強風注意報" to false),
            "16" to ("波浪注意報" to false),
            "17" to ("融雪注意報" to false),
            "18" to ("洪水注意報" to false),
            "19" to ("高潮注意報" to false),
            "20" to ("濃霧注意報" to false),
            "21" to ("乾燥注意報" to false),
            "22" to ("なだれ注意報" to false),
            "23" to ("低温注意報" to false),
            "24" to ("霜注意報" to false),
            "25" to ("着氷注意報" to false),
            "26" to ("着雪注意報" to false),
            "32" to ("暴風雪特別警報" to true),
            "33" to ("大雨特別警報" to true),
            "35" to ("暴風特別警報" to true),
            "36" to ("大雪特別警報" to true),
            "37" to ("波浪特別警報" to true),
            "38" to ("高潮特別警報" to true)
        )

        internal fun findNearestJmaOfficeCode(lat: Double, lon: Double): String {
            return JMA_OFFICE_COORDS.minByOrNull { (_, coords) ->
                haversineKm(lat, lon, coords.first, coords.second)
            }?.first ?: "130000"
        }

        internal fun findNearestAmedasStation(
            table: JSONObject,
            lat: Double,
            lon: Double
        ): Pair<String, String>? {
            var bestId: String? = null
            var bestName = ""
            var bestDist = Double.MAX_VALUE
            val keys = table.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val obj = table.optJSONObject(id) ?: continue
                val latArr = obj.optJSONArray("lat") ?: continue
                val lonArr = obj.optJSONArray("lon") ?: continue
                if (latArr.length() < 2 || lonArr.length() < 2) continue
                val sLat = latArr.optDouble(0) + latArr.optDouble(1) / 60.0
                val sLon = lonArr.optDouble(0) + lonArr.optDouble(1) / 60.0
                val dist = haversineKm(lat, lon, sLat, sLon)
                if (dist < bestDist) {
                    bestDist = dist
                    bestId = id
                    bestName = obj.optString("kjName", id)
                }
            }
            return bestId?.let { it to bestName }
        }

        internal fun parseAmedasObservation(obs: JSONObject, stationName: String): AmedasObservation {
            val tempArr = obs.optJSONArray("temp")
            val humArr = obs.optJSONArray("humidity")
            val windArr = obs.optJSONArray("wind")
            val precipArr = obs.optJSONArray("precipitation1h")
            return AmedasObservation(
                stationName = stationName,
                temperatureC = if (tempArr != null && !tempArr.isNull(0)) tempArr.optDouble(0) else null,
                humidityPercent = if (humArr != null && !humArr.isNull(0)) humArr.optInt(0) else null,
                windSpeedMs = if (windArr != null && !windArr.isNull(0)) windArr.optDouble(0) else null,
                precipitation1hMm = if (precipArr != null && !precipArr.isNull(0)) precipArr.optDouble(0) else null
            )
        }

        internal fun mapJmaWeatherTextToCondition(text: String): WeatherCondition? {
            if (text.isBlank()) return null
            // Focus on the first primary segment (before 夜/夕方/所により) so later rain doesn't override now
            val primary = text
                .substringBefore("夜")
                .substringBefore("夕方")
                .substringBefore("所により")
                .substringBefore("のち")
                .trim()
                .ifBlank { text }
            val hasSun = primary.contains("晴")
            val hasCloud = primary.contains("くもり") || primary.contains("曇")
            val hasRain = primary.contains("雨")
            val hasSnow = primary.contains("雪") || primary.contains("みぞれ")
            val hasThunder = primary.contains("雷")
            return when {
                hasThunder -> WeatherCondition.STORM
                hasSnow -> WeatherCondition.SNOW
                hasRain -> WeatherCondition.RAIN
                hasSun && hasCloud -> WeatherCondition.PARTLY_CLOUDY
                hasCloud -> WeatherCondition.CLOUDY
                hasSun -> WeatherCondition.CLEAR
                else -> null
            }
        }

        internal fun parseJmaForecastJson(root: JSONArray): JmaForecastSummary? {
            if (root.length() == 0) return null
            val first = root.optJSONObject(0) ?: return null
            val timeSeries = first.optJSONArray("timeSeries") ?: return null
            var weatherText = ""
            if (timeSeries.length() > 0) {
                val areas = timeSeries.optJSONObject(0)?.optJSONArray("areas")
                val weathers = areas?.optJSONObject(0)?.optJSONArray("weathers")
                if (weathers != null && weathers.length() > 0) {
                    weatherText = weathers.optString(0).replace("　", " ").replace(Regex("\\s+"), " ").trim()
                }
            }
            var todayPop: Int? = null
            if (timeSeries.length() > 1) {
                val pops = timeSeries.optJSONObject(1)?.optJSONArray("areas")?.optJSONObject(0)?.optJSONArray("pops")
                if (pops != null && pops.length() > 0) {
                    val values = (0 until minOf(pops.length(), 4)).mapNotNull { pops.optString(it).toIntOrNull() }
                    todayPop = values.maxOrNull()
                }
            }
            var maxTemp: Int? = null
            var minTemp: Int? = null
            if (timeSeries.length() > 2) {
                val tempsArr = timeSeries.optJSONObject(2)?.optJSONArray("areas")?.optJSONObject(0)?.optJSONArray("temps")
                if (tempsArr != null && tempsArr.length() >= 2) {
                    val values = (0 until tempsArr.length()).mapNotNull { tempsArr.optString(it).toIntOrNull() }
                    if (values.isNotEmpty()) {
                        minTemp = values.minOrNull()
                        maxTemp = values.maxOrNull()
                    }
                }
            }
            // Supplement min/max temps from weekly forecast (root[1]) if short-term lacks min temp
            if ((minTemp == null || maxTemp == null) && root.length() > 1) {
                val weeklySeries = root.optJSONObject(1)?.optJSONArray("timeSeries")
                if (weeklySeries != null && weeklySeries.length() > 1) {
                    val tempArea = weeklySeries.optJSONObject(1)?.optJSONArray("areas")?.optJSONObject(0)
                    val wMin = tempArea?.optJSONArray("tempsMin")?.optString(1)?.toIntOrNull()
                    val wMax = tempArea?.optJSONArray("tempsMax")?.optString(1)?.toIntOrNull()
                    if (minTemp == null) minTemp = wMin
                    if (maxTemp == null) maxTemp = wMax
                }
            }
            return if (weatherText.isNotBlank() || maxTemp != null) {
                JmaForecastSummary(
                    weatherText = weatherText,
                    maxTempC = maxTemp,
                    minTempC = minTemp,
                    condition = mapJmaWeatherTextToCondition(weatherText),
                    todayPopPercent = todayPop
                )
            } else {
                null
            }
        }

        internal fun parseJmaWarningsJson(root: JSONObject): List<JmaWarningItem> {
            val found = linkedMapOf<String, JmaWarningItem>()
            val areaTypes = root.optJSONArray("areaTypes") ?: return emptyList()
            for (t in 0 until areaTypes.length()) {
                val areas = areaTypes.optJSONObject(t)?.optJSONArray("areas") ?: continue
                for (a in 0 until areas.length()) {
                    val warnings = areas.optJSONObject(a)?.optJSONArray("warnings") ?: continue
                    for (w in 0 until warnings.length()) {
                        val warnObj = warnings.optJSONObject(w) ?: continue
                        val status = warnObj.optString("status")
                        if (status == "解除" || status == "発表なし") continue
                        val code = warnObj.optString("code")
                        val info = JMA_WARNING_CODE_MAP[code] ?: continue
                        val isSpecial = code.startsWith("3")
                        found[info.first] = JmaWarningItem(
                            name = info.first,
                            isSpecial = isSpecial,
                            isWarning = info.second
                        )
                    }
                }
            }
            return found.values
                .sortedWith(compareByDescending<JmaWarningItem> { it.isSpecial }.thenByDescending { it.isWarning })
                .take(6)
        }

        internal fun parseJmaNowcastTimes(
            pastArr: JSONArray,
            forecastArr: JSONArray,
            lat: Double,
            lon: Double,
            rasrfArr: JSONArray = JSONArray()
        ): RainRadarData? {
            val fmt = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            fun parseItem(obj: JSONObject?, layer: String, host: String): RainRadarFrame? {
                if (obj == null) return null
                val base = obj.optString("basetime")
                val valid = obj.optString("validtime")
                if (base.length < 14 || valid.length < 14) return null
                val epoch = runCatching {
                    LocalDateTime.parse(valid, fmt).toInstant(ZoneOffset.UTC).epochSecond
                }.getOrNull() ?: return null
                return RainRadarFrame(
                    timeEpochSec = epoch,
                    path = "",
                    baseTime = base,
                    validTime = valid,
                    tileLayer = layer,
                    frameHost = host
                )
            }

            val nowcHost = "https://www.jma.go.jp/bosai/jmatile/data/nowc"
            val rasrfHost = "https://www.jma.go.jp/bosai/jmatile/data/rasrf"

            // JMA targetTimes arrays are usually newest-first; sort ascending for smooth timeline scrubbing
            val past = (0 until pastArr.length())
                .mapNotNull { parseItem(pastArr.optJSONObject(it), "hrpns", nowcHost) }
                .distinctBy { it.timeEpochSec }
                .sortedBy { it.timeEpochSec }
                .takeLast(6)
            val forecastNowc = (0 until forecastArr.length())
                .mapNotNull { parseItem(forecastArr.optJSONObject(it), "hrpns", nowcHost) }
                .distinctBy { it.timeEpochSec }
                .sortedBy { it.timeEpochSec }
                .take(18)

            val lastNowcEpoch = (past + forecastNowc).maxOfOrNull { it.timeEpochSec } ?: Long.MIN_VALUE

            // Append extended JMA precipitation forecast (rasrf: hourly +1h .. +15h) strictly beyond nowcast
            val extendedForecast = (0 until rasrfArr.length())
                .mapNotNull { parseItem(rasrfArr.optJSONObject(it), "rasrf", rasrfHost) }
                .filter { it.timeEpochSec > lastNowcEpoch + 60 }
                .distinctBy { it.timeEpochSec }
                .sortedBy { it.timeEpochSec }
                .take(14)

            val frames = (past + forecastNowc + extendedForecast)
                .distinctBy { it.timeEpochSec }
                .sortedBy { it.timeEpochSec }
            if (frames.isEmpty()) return null
            return RainRadarData(
                host = nowcHost,
                frames = frames,
                centerLat = lat,
                centerLon = lon,
                // JMA hrpns/rasrf tiles are published at even zoom levels (4, 6, 8, 10).
                zoom = 8,
                isJmaNowcast = true
            )
        }

        internal fun parseAirQualityJson(root: JSONObject): AirQualityData? {
            val current = root.optJSONObject("current") ?: return null
            if (current.isNull("european_aqi") && current.isNull("pm2_5")) return null
            val aqi = current.optInt("european_aqi", 0)
            val pm25 = current.optDouble("pm2_5", 0.0)
            val pm10 = current.optDouble("pm10", 0.0)
            val label = when {
                aqi <= 20 -> "良好"
                aqi <= 40 -> "やや良好"
                aqi <= 60 -> "普通"
                aqi <= 80 -> "やや不良"
                else -> "注意"
            }
            return AirQualityData(aqi = aqi, pm25 = pm25, pm10 = pm10, label = label)
        }

        internal fun parseGdacsJson(root: JSONObject, lat: Double, lon: Double): List<GdacsAlertItem> {
            val features = root.optJSONArray("features") ?: return emptyList()
            val results = mutableListOf<GdacsAlertItem>()
            for (i in 0 until features.length()) {
                val feat = features.optJSONObject(i) ?: continue
                val props = feat.optJSONObject("properties") ?: continue
                val alertLevel = props.optString("alertlevel", "Green")
                if (alertLevel.equals("Green", ignoreCase = true)) continue
                val geom = feat.optJSONObject("geometry") ?: continue
                val coords = geom.optJSONArray("coordinates") ?: continue
                if (coords.length() < 2) continue
                val eLon = coords.optDouble(0, Double.NaN)
                val eLat = coords.optDouble(1, Double.NaN)
                if (eLat.isNaN() || eLon.isNaN()) continue
                val distKm = haversineKm(lat, lon, eLat, eLon).roundToInt()
                if (distKm <= 2500) {
                    val name = props.optString("eventname").ifBlank { props.optString("name", "災害情報") }
                    val type = props.optString("eventtype", "")
                    results.add(
                        GdacsAlertItem(
                            title = name,
                            eventType = type,
                            alertLevel = alertLevel,
                            distanceKm = distKm
                        )
                    )
                }
            }
            return results.sortedBy { it.distanceKm }.take(2)
        }

        /** NOAA 天文学算式 (端末独自計算) で日の出・日の入り時刻(JST)を算出 */
        fun calculateNoaaSunTimes(
            date: LocalDate = LocalDate.now(tokyoZoneStatic),
            latDeg: Double,
            lonDeg: Double,
            tzOffsetHours: Double = 9.0
        ): SunTimes {
            val sunriseMin = computeSolarEventMinutes(date, latDeg, lonDeg, tzOffsetHours, isSunrise = true)
            val sunsetMin = computeSolarEventMinutes(date, latDeg, lonDeg, tzOffsetHours, isSunrise = false)
            return SunTimes(
                sunrise = formatMinutesHHmm(sunriseMin),
                sunset = formatMinutesHHmm(sunsetMin)
            )
        }

        private fun computeSolarEventMinutes(
            date: LocalDate,
            latDeg: Double,
            lonDeg: Double,
            tzOffsetHours: Double,
            isSunrise: Boolean
        ): Double {
            val n = date.dayOfYear.toDouble()
            val gamma = 2.0 * PI / 365.0 * (n - 1.0)
            val eqTime = 229.18 * (
                0.000075 +
                    0.001868 * cos(gamma) -
                    0.032077 * sin(gamma) -
                    0.014615 * cos(2.0 * gamma) -
                    0.040849 * sin(2.0 * gamma)
                )
            val decl = 0.006918 -
                0.399912 * cos(gamma) +
                0.070257 * sin(gamma) -
                0.006758 * cos(2.0 * gamma) +
                0.000907 * sin(2.0 * gamma) -
                0.002697 * cos(3.0 * gamma) +
                0.00148 * sin(3.0 * gamma)

            val latRad = Math.toRadians(latDeg)
            val zenith = Math.toRadians(90.833)
            val cosHa = (cos(zenith) / (cos(latRad) * cos(decl)) - tan(latRad) * tan(decl))
                .coerceIn(-1.0, 1.0)
            val haDeg = Math.toDegrees(acos(cosHa))
            val solarOffset = if (isSunrise) -haDeg else haDeg
            return 720.0 - 4.0 * (lonDeg + solarOffset) - eqTime + tzOffsetHours * 60.0
        }

        private fun formatMinutesHHmm(rawMinutes: Double): String {
            val rounded = ((rawMinutes.roundToInt() % 1440) + 1440) % 1440
            return String.format("%02d:%02d", rounded / 60, rounded % 60)
        }

        private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).let { it * it } +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2).let { it * it }
            return r * 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        }
    }
}
