package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.model.DailyStepPoint
import com.example.model.HealthConnectStatus
import com.example.model.SleepDetailSummary
import com.example.model.SleepStageSegment
import com.example.model.SleepStageType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.roundToInt

data class HealthConnectDailySummary(
    val steps: Int,
    val caloriesKcal: Int,
    val activeMinutes: Int,
    val weeklySteps: List<DailyStepPoint> = emptyList(),
    val lastNightSleepMinutes: Int = 0,
    val lastNightSleepDetail: SleepDetailSummary = SleepDetailSummary(),
    val hasStepsPermission: Boolean,
    val hasCaloriesPermission: Boolean,
    val hasExercisePermission: Boolean,
    val hasSleepPermission: Boolean = false
)

class HealthConnectRepository(private val context: Context) {

    fun getAvailabilityStatus(): HealthConnectStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectStatus.UNAVAILABLE
        }
        return runCatching {
            when (HealthConnectClient.getSdkStatus(context, HEALTH_CONNECT_PACKAGE)) {
                HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE_NOT_CONNECTED
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.UPDATE_REQUIRED
                else -> HealthConnectStatus.UNAVAILABLE
            }
        }.getOrDefault(HealthConnectStatus.UNAVAILABLE)
    }

    private fun getClientOrNull(): HealthConnectClient? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return runCatching {
            if (HealthConnectClient.getSdkStatus(context, HEALTH_CONNECT_PACKAGE) == HealthConnectClient.SDK_AVAILABLE) {
                HealthConnectClient.getOrCreate(context)
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun getGrantedHealthPermissions(): Set<String> = withContext(Dispatchers.IO) {
        val client = getClientOrNull() ?: return@withContext emptySet()
        runCatching {
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())
    }

    suspend fun resolveConnectionStatus(): HealthConnectStatus = withContext(Dispatchers.IO) {
        val availability = getAvailabilityStatus()
        if (availability != HealthConnectStatus.AVAILABLE_NOT_CONNECTED) {
            return@withContext availability
        }
        val granted = getGrantedHealthPermissions()
        if (granted.any { it in REQUIRED_PERMISSIONS }) {
            HealthConnectStatus.CONNECTED
        } else {
            HealthConnectStatus.AVAILABLE_NOT_CONNECTED
        }
    }

    suspend fun readTodaySummary(
        zoneId: ZoneId = ZoneId.of("Asia/Tokyo")
    ): HealthConnectDailySummary? = withContext(Dispatchers.IO) {
        val client = getClientOrNull() ?: return@withContext null
        val granted = runCatching {
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())

        val canReadSteps = PERM_READ_STEPS in granted
        val canReadActiveCalories = PERM_READ_ACTIVE_CALORIES in granted
        val canReadTotalCalories = PERM_READ_TOTAL_CALORIES in granted
        val canReadExercise = PERM_READ_EXERCISE in granted
        val canReadSleep = PERM_READ_SLEEP in granted

        if (!canReadSteps && !canReadActiveCalories && !canReadTotalCalories && !canReadExercise && !canReadSleep) {
            return@withContext null
        }

        val now = ZonedDateTime.now(zoneId)
        val today = now.toLocalDate()
        val startOfDay: Instant = today.atStartOfDay(zoneId).toInstant()
        val endTime: Instant = now.toInstant()
        if (!endTime.isAfter(startOfDay)) {
            return@withContext HealthConnectDailySummary(
                steps = 0,
                caloriesKcal = 0,
                activeMinutes = 0,
                weeklySteps = emptyWeekSeries(today),
                lastNightSleepMinutes = 0,
                hasStepsPermission = canReadSteps,
                hasCaloriesPermission = canReadActiveCalories || canReadTotalCalories,
                hasExercisePermission = canReadExercise,
                hasSleepPermission = canReadSleep
            )
        }

        val timeRange = TimeRangeFilter.between(startOfDay, endTime)

        val stepsTotal: Long = if (canReadSteps) {
            runCatching {
                val res = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = timeRange
                    )
                )
                res[StepsRecord.COUNT_TOTAL] ?: 0L
            }.getOrDefault(0L)
        } else {
            0L
        }

        val weeklySteps: List<DailyStepPoint> = if (canReadSteps) {
            val startDay = today.minusDays(6)
            val bucketsByDate = runCatching {
                val response = client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(
                            startDay.atStartOfDay(),
                            today.plusDays(1).atStartOfDay()
                        ),
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
                response.associate { bucket ->
                    bucket.startTime.toLocalDate() to (bucket.result[StepsRecord.COUNT_TOTAL] ?: 0L)
                        .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                }
            }.getOrDefault(emptyMap())

            (0L..6L).map { offset ->
                val d = startDay.plusDays(offset)
                val dayCount = bucketsByDate[d] ?: if (d == today) stepsTotal.toInt() else 0
                DailyStepPoint(
                    isoDate = d.toString(),
                    dayLabel = japaneseShortWeekday(d.dayOfWeek),
                    steps = dayCount,
                    isToday = d == today
                )
            }
        } else {
            emptyWeekSeries(today)
        }

        val activeCaloriesKcal: Double? = if (canReadActiveCalories) {
            runCatching {
                val res = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                        timeRangeFilter = timeRange
                    )
                )
                res[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
            }.getOrNull()
        } else {
            null
        }

        val totalCaloriesKcal: Double? = if (canReadTotalCalories) {
            runCatching {
                val res = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL),
                        timeRangeFilter = timeRange
                    )
                )
                res[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
            }.getOrNull()
        } else {
            null
        }

        val exerciseMinutes: Long = if (canReadExercise) {
            runCatching {
                val res = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL),
                        timeRangeFilter = timeRange
                    )
                )
                res[ExerciseSessionRecord.EXERCISE_DURATION_TOTAL]?.toMinutes() ?: 0L
            }.getOrDefault(0L)
        } else {
            0L
        }

        // Last night's sleep window: yesterday 18:00 -> min(now, today 15:00)
        var sleepDetail = SleepDetailSummary()
        val sleepMinutes: Int = if (canReadSleep) {
            val sleepStart = today.minusDays(1).atTime(18, 0).atZone(zoneId).toInstant()
            val sleepCap = today.atTime(15, 0).atZone(zoneId).toInstant()
            val sleepEnd = if (endTime.isBefore(sleepCap)) endTime else sleepCap
            if (sleepEnd.isAfter(sleepStart)) {
                val sleepFilter = TimeRangeFilter.between(sleepStart, sleepEnd)
                val aggMinutes = runCatching {
                    val res = client.aggregate(
                        AggregateRequest(
                            metrics = setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL),
                            timeRangeFilter = sleepFilter
                        )
                    )
                    (res[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes() ?: 0L)
                        .coerceIn(0L, 1440L).toInt()
                }.getOrDefault(0)

                val records = runCatching {
                    client.readRecords(
                        ReadRecordsRequest(
                            recordType = SleepSessionRecord::class,
                            timeRangeFilter = sleepFilter
                        )
                    ).records
                }.getOrDefault(emptyList())

                sleepDetail = buildSleepDetail(
                    records = records,
                    fallbackTotalMinutes = aggMinutes,
                    zoneId = zoneId
                )
                if (aggMinutes > 0) aggMinutes else sleepDetail.totalMinutes
            } else {
                0
            }
        } else {
            0
        }

        val resolvedCalories = resolveCaloriesKcal(
            activeCaloriesKcal = activeCaloriesKcal,
            totalCaloriesKcal = totalCaloriesKcal
        )

        HealthConnectDailySummary(
            steps = stepsTotal.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
            caloriesKcal = resolvedCalories,
            activeMinutes = exerciseMinutes.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
            weeklySteps = weeklySteps,
            lastNightSleepMinutes = sleepMinutes,
            lastNightSleepDetail = sleepDetail.copy(totalMinutes = sleepMinutes),
            hasStepsPermission = canReadSteps,
            hasCaloriesPermission = canReadActiveCalories || canReadTotalCalories,
            hasExercisePermission = canReadExercise,
            hasSleepPermission = canReadSleep
        )
    }

    private fun buildSleepDetail(
        records: List<SleepSessionRecord>,
        fallbackTotalMinutes: Int,
        zoneId: ZoneId
    ): SleepDetailSummary {
        if (records.isEmpty()) {
            return SleepDetailSummary(totalMinutes = fallbackTotalMinutes)
        }
        val sortedSessions = records.sortedBy { it.startTime }
        val firstStart = sortedSessions.first().startTime
        val lastEnd = sortedSessions.maxOf { it.endTime }

        val segments = sortedSessions
            .flatMap { session -> session.stages }
            .filter { it.endTime.isAfter(it.startTime) }
            .sortedBy { it.startTime }
            .map { st ->
                SleepStageSegment(
                    stage = mapSleepStage(st.stage),
                    startEpochSec = st.startTime.epochSecond,
                    endEpochSec = st.endTime.epochSecond
                )
            }

        var remSec = 0L
        var lightSec = 0L
        var deepSec = 0L
        var awakeSec = 0L
        segments.forEach { seg ->
            val dur = (seg.endEpochSec - seg.startEpochSec).coerceAtLeast(0L)
            when (seg.stage) {
                SleepStageType.REM -> remSec += dur
                SleepStageType.LIGHT -> lightSec += dur
                SleepStageType.DEEP -> deepSec += dur
                SleepStageType.AWAKE -> awakeSec += dur
                SleepStageType.UNKNOWN -> Unit
            }
        }

        val sessionTotalMin = sortedSessions.sumOf { s ->
            Duration.between(s.startTime, s.endTime).toMinutes().coerceAtLeast(0L)
        }.coerceIn(0L, 1440L).toInt()

        val bedZdt = firstStart.atZone(zoneId)
        val wakeZdt = lastEnd.atZone(zoneId)

        return SleepDetailSummary(
            totalMinutes = if (fallbackTotalMinutes > 0) fallbackTotalMinutes else sessionTotalMin,
            bedTimeLabel = String.format("%02d:%02d", bedZdt.hour, bedZdt.minute),
            wakeTimeLabel = String.format("%02d:%02d", wakeZdt.hour, wakeZdt.minute),
            remMinutes = (remSec / 60L).toInt(),
            lightMinutes = (lightSec / 60L).toInt(),
            deepMinutes = (deepSec / 60L).toInt(),
            awakeMinutes = (awakeSec / 60L).toInt(),
            segments = segments
        )
    }

    private fun mapSleepStage(stage: Int): SleepStageType = when (stage) {
        SleepSessionRecord.STAGE_TYPE_AWAKE,
        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStageType.AWAKE
        SleepSessionRecord.STAGE_TYPE_REM -> SleepStageType.REM
        SleepSessionRecord.STAGE_TYPE_LIGHT,
        SleepSessionRecord.STAGE_TYPE_SLEEPING -> SleepStageType.LIGHT
        SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStageType.DEEP
        else -> SleepStageType.UNKNOWN
    }

    private fun emptyWeekSeries(today: LocalDate): List<DailyStepPoint> {
        val start = today.minusDays(6)
        return (0L..6L).map { offset ->
            val d = start.plusDays(offset)
            DailyStepPoint(
                isoDate = d.toString(),
                dayLabel = japaneseShortWeekday(d.dayOfWeek),
                steps = 0,
                isToday = d == today
            )
        }
    }

    private fun japaneseShortWeekday(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "月"
        DayOfWeek.TUESDAY -> "火"
        DayOfWeek.WEDNESDAY -> "水"
        DayOfWeek.THURSDAY -> "木"
        DayOfWeek.FRIDAY -> "金"
        DayOfWeek.SATURDAY -> "土"
        DayOfWeek.SUNDAY -> "日"
    }

    fun openInstallOrUpdatePage(activityContext: Context) {
        val marketIntent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("market://details?id=$HEALTH_CONNECT_PACKAGE&url=healthconnect%3A%2F%2Fonboarding")
            setPackage("com.android.vending")
            putExtra("overlay", true)
            putExtra("callerId", activityContext.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { activityContext.startActivity(marketIntent) }.isSuccess
        if (!opened) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PACKAGE")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { activityContext.startActivity(webIntent) }
        }
    }

    fun openSettings(activityContext: Context) {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS
        } else {
            "androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"
        }
        val opened = runCatching {
            activityContext.startActivity(
                Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.isSuccess
        if (!opened) {
            runCatching {
                activityContext.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", activityContext.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    companion object {
        const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"

        val PERM_READ_STEPS: String = HealthPermission.getReadPermission(StepsRecord::class)
        val PERM_READ_ACTIVE_CALORIES: String =
            HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
        val PERM_READ_TOTAL_CALORIES: String =
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
        val PERM_READ_EXERCISE: String =
            HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        val PERM_READ_SLEEP: String =
            HealthPermission.getReadPermission(SleepSessionRecord::class)

        val REQUIRED_PERMISSIONS: Set<String> = setOf(
            PERM_READ_STEPS,
            PERM_READ_ACTIVE_CALORIES,
            PERM_READ_TOTAL_CALORIES,
            PERM_READ_EXERCISE,
            PERM_READ_SLEEP
        )

        internal fun resolveCaloriesKcal(
            activeCaloriesKcal: Double?,
            totalCaloriesKcal: Double?
        ): Int {
            val active = activeCaloriesKcal?.takeIf { it > 0.0 }
            val chosen = active ?: totalCaloriesKcal?.takeIf { it > 0.0 } ?: 0.0
            return chosen.roundToInt().coerceAtLeast(0)
        }

        internal fun resolveActiveMinutes(
            healthConnectExerciseMinutes: Int,
            hasExercisePermission: Boolean,
            sensorActiveMinutes: Int
        ): Int {
            return if (hasExercisePermission && healthConnectExerciseMinutes > 0) {
                healthConnectExerciseMinutes
            } else {
                maxOf(healthConnectExerciseMinutes, sensorActiveMinutes)
            }
        }

        /** Formats sleep duration in Japanese (`"7時間30分"`, `"7時間"`, `"45分"`). */
        internal fun formatSleepDuration(totalMinutes: Int): String {
            val clamped = totalMinutes.coerceAtLeast(0)
            val hours = clamped / 60
            val mins = clamped % 60
            return when {
                hours > 0 && mins > 0 -> "${hours}時間${mins}分"
                hours > 0 -> "${hours}時間"
                else -> "${mins}分"
            }
        }
    }
}
