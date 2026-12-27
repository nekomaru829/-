package com.example.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.roundToInt

data class StepTrackerSnapshot(
    val dateKey: String,
    val baselineSensorTotal: Long,
    val todaySteps: Int,
    val todayActiveMinutes: Int,
    val lastActiveMinuteEpoch: Long
)

class ActivityTracker(
    private val context: Context,
    private val onSnapshotUpdated: (StepTrackerSnapshot) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val stepCounterSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val stepDetectorSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    private var isListening = false
    private var currentSnapshot: StepTrackerSnapshot = StepTrackerSnapshot(
        dateKey = "",
        baselineSensorTotal = -1L,
        todaySteps = 0,
        todayActiveMinutes = 0,
        lastActiveMinuteEpoch = 0L
    )
    private var currentDateProvider: () -> String = { "" }

    val hasStepSensor: Boolean
        get() = stepCounterSensor != null || stepDetectorSensor != null

    fun restoreSnapshot(snapshot: StepTrackerSnapshot, dateProvider: () -> String) {
        currentSnapshot = snapshot
        currentDateProvider = dateProvider
    }

    fun startListening() {
        if (isListening || sensorManager == null) return
        val sensor = stepCounterSensor ?: stepDetectorSensor ?: return
        sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        isListening = true
    }

    fun stopListening() {
        if (!isListening || sensorManager == null) return
        sensorManager.unregisterListener(this)
        isListening = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        val todayKey = currentDateProvider()
        if (todayKey.isBlank()) return
        val nowMinuteEpoch = System.currentTimeMillis() / 60_000L

        val updated = when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val totalSinceBoot = event.values.firstOrNull()?.toLong() ?: return
                processStepCounterReading(
                    snapshot = currentSnapshot,
                    todayKey = todayKey,
                    totalSinceBoot = totalSinceBoot,
                    nowMinuteEpoch = nowMinuteEpoch
                )
            }

            Sensor.TYPE_STEP_DETECTOR -> {
                processSingleStep(
                    snapshot = currentSnapshot,
                    todayKey = todayKey,
                    nowMinuteEpoch = nowMinuteEpoch
                )
            }

            else -> return
        }

        if (updated != currentSnapshot) {
            currentSnapshot = updated
            onSnapshotUpdated(updated)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        const val KCAL_PER_STEP = 0.04

        fun estimateCaloriesKcal(steps: Int): Int =
            (steps.coerceAtLeast(0) * KCAL_PER_STEP).roundToInt()

        internal fun processStepCounterReading(
            snapshot: StepTrackerSnapshot,
            todayKey: String,
            totalSinceBoot: Long,
            nowMinuteEpoch: Long
        ): StepTrackerSnapshot {
            // New day or first reading ever or device rebooted (sensor reset lower than baseline)
            if (snapshot.dateKey != todayKey || snapshot.baselineSensorTotal < 0L) {
                return StepTrackerSnapshot(
                    dateKey = todayKey,
                    baselineSensorTotal = totalSinceBoot,
                    todaySteps = 0,
                    todayActiveMinutes = 0,
                    lastActiveMinuteEpoch = 0L
                )
            }

            val deltaSinceBaseline = totalSinceBoot - snapshot.baselineSensorTotal
            val newSteps = if (deltaSinceBaseline >= 0L) {
                deltaSinceBaseline.toInt()
            } else {
                // Device rebooted: keep today's accumulated steps and re-anchor baseline
                return snapshot.copy(
                    baselineSensorTotal = totalSinceBoot - snapshot.todaySteps.coerceAtLeast(0)
                )
            }

            val stepDiff = (newSteps - snapshot.todaySteps).coerceAtLeast(0)
            var activeMins = snapshot.todayActiveMinutes
            var lastEpoch = snapshot.lastActiveMinuteEpoch

            if (stepDiff > 0) {
                if (nowMinuteEpoch > lastEpoch) {
                    // Add 1 active minute for live stepping, or approximate from bulk jump while backgrounded
                    val estimatedBurst = if (stepDiff >= 80 && lastEpoch > 0L) {
                        (stepDiff / 100).coerceIn(1, (nowMinuteEpoch - lastEpoch).toInt().coerceAtLeast(1))
                    } else {
                        1
                    }
                    activeMins += estimatedBurst
                    lastEpoch = nowMinuteEpoch
                }
            }

            return StepTrackerSnapshot(
                dateKey = todayKey,
                baselineSensorTotal = snapshot.baselineSensorTotal,
                todaySteps = newSteps,
                todayActiveMinutes = activeMins,
                lastActiveMinuteEpoch = lastEpoch
            )
        }

        internal fun processSingleStep(
            snapshot: StepTrackerSnapshot,
            todayKey: String,
            nowMinuteEpoch: Long
        ): StepTrackerSnapshot {
            val base = if (snapshot.dateKey != todayKey) {
                StepTrackerSnapshot(todayKey, -1L, 0, 0, 0L)
            } else {
                snapshot
            }
            val addMinute = if (nowMinuteEpoch > base.lastActiveMinuteEpoch) 1 else 0
            return base.copy(
                todaySteps = base.todaySteps + 1,
                todayActiveMinutes = base.todayActiveMinutes + addMinute,
                lastActiveMinuteEpoch = if (addMinute > 0) nowMinuteEpoch else base.lastActiveMinuteEpoch
            )
        }
    }
}
