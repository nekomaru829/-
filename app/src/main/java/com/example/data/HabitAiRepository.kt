package com.example.data

import com.example.model.DashboardUiState
import com.example.model.HabitContextConfig
import com.example.model.HabitMotionType
import com.example.model.HabitRoutine
import com.example.model.HabitStep
import com.example.model.HabitVerificationType
import com.example.model.ReflectionMood
import com.example.model.ScheduleEvent
import com.example.model.TimetablePeriod
import com.example.model.TodayGoalItem
import com.example.model.TodoTask
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlinx.coroutines.TimeoutCancellationException
import org.json.JSONObject

private val PARTIAL_TITLE_REGEX = Regex(""""routineTitle"\s*:\s*"((?:\\.|[^"\\])*)"""")
private val PARTIAL_STEP_OBJ_REGEX = Regex("""\{[^{}]*"title"\s*:\s*"(?:\\.|[^"\\])*"[^{}]*\}""")

data class StreamedHabitSnapshot(
    val routineTitle: String,
    val steps: List<HabitStep>,
    val isFinal: Boolean
)

/**
 * Unified, permission-filtered snapshot of ALL dashboard data that every AI feature
 * (Habit AI, Daily Reflection AI, Today's Goals Ordering AI) is allowed to read.
 * Disabled sources are strictly excluded (empty lists / nulls / false).
 */
data class AuthorizedAiContext(
    val loadedSources: List<String>,
    val weatherSummary: String? = null,
    val umbrellaAdvice: String? = null,
    val umbrellaReason: String? = null,
    val forecastText: String? = null,
    val warnings: List<String> = emptyList(),
    val timetablePeriods: List<TimetablePeriod> = emptyList(),
    val timetableDayEvents: Map<Int, List<String>> = emptyMap(),
    val scheduleEvents: List<ScheduleEvent> = emptyList(),
    val pendingTasks: List<TodoTask> = emptyList(),
    val completedTasks: List<TodoTask> = emptyList(),
    val assignmentPacingLines: List<String> = emptyList(),
    val steps: Int? = null,
    val stepsGoal: Int? = null,
    val caloriesKcal: Int? = null,
    val caloriesGoalKcal: Int? = null,
    val activeMinutes: Int? = null,
    val activeMinutesGoal: Int? = null,
    val sleepMinutes: Int? = null,
    val sleepGoalMinutes: Int? = null,
    val bedTimeLabel: String? = null,
    val wakeTimeLabel: String? = null,
    val weeklyStepsTotal: Int? = null,
    val screenTimeMinutes: Int? = null
) {
    fun toPromptText(referenceDate: LocalDate = LocalDate.now(ZoneId.of("Asia/Tokyo"))): String {
        val sb = StringBuilder()
        if (weatherSummary != null) {
            sb.appendLine("天気: $weatherSummary")
            if (!umbrellaAdvice.isNullOrBlank()) {
                val reasonSuffix = umbrellaReason?.takeIf { it.isNotBlank() }?.let { "（理由: $it）" }.orEmpty()
                sb.appendLine("傘の目安: $umbrellaAdvice$reasonSuffix")
            }
            if (!forecastText.isNullOrBlank()) sb.appendLine("予報: $forecastText")
            if (warnings.isNotEmpty()) sb.appendLine("警報・注意報: ${warnings.joinToString("・")}")
        }

        if (timetablePeriods.isNotEmpty() || timetableDayEvents.isNotEmpty()) {
            val dayLabels = mapOf(1 to "月", 2 to "火", 3 to "水", 4 to "木", 5 to "金", 6 to "土", 7 to "日")
            if (timetablePeriods.isNotEmpty()) {
                sb.appendLine("時間割(${timetablePeriods.size}件):")
                timetablePeriods.forEach { p ->
                    val day = dayLabels[p.dayOfWeek].orEmpty()
                    val time = if (p.startTime.isNotBlank() && p.endTime.isNotBlank()) " ${p.startTime}-${p.endTime}" else ""
                    val detail = p.detail.trim().takeIf { it.isNotBlank() }?.let { " [$it]" }.orEmpty()
                    sb.appendLine("- ${day}${p.period}限$time: ${p.subject}$detail")
                }
            }
            if (timetableDayEvents.isNotEmpty()) {
                val evLine = timetableDayEvents.entries.sortedBy { it.key }.joinToString(" / ") { (day, list) ->
                    "${dayLabels[day] ?: ""}:${list.joinToString(",")}"
                }
                sb.appendLine("時間割行事: $evLine")
            }
        }

        if (scheduleEvents.isNotEmpty()) {
            sb.appendLine("予定(${scheduleEvents.size}件):")
            scheduleEvents.forEach { ev ->
                val datePart = ev.isoDate.takeIf { it.isNotBlank() }?.let { "$it " }.orEmpty()
                val calPart = ev.calendarName.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
                val locPart = ev.location.takeIf { it.isNotBlank() }?.let { " 場所:${it}" }.orEmpty()
                val descPart = ev.description.trim().takeIf { it.isNotBlank() }?.let { " メモ:${it}" }.orEmpty()
                val remPart = ev.reminders.takeIf { it.isNotEmpty() }?.let { " 通知:${it.joinToString(",")}" }.orEmpty()
                sb.appendLine("- $calPart$datePart${ev.startTime}-${ev.endTime} ${ev.title}$locPart$descPart$remPart")
            }
        }

        if (pendingTasks.isNotEmpty()) {
            sb.appendLine("未完了タスク(${pendingTasks.size}件):")
            pendingTasks.forEach { task ->
                val listPart = task.listName.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
                val due = listOf(task.dueIsoDate, task.dueTimeLabel).filter { it.isNotBlank() }.joinToString(" ")
                    .ifBlank { task.dueLabel }
                val note = task.notes.trim().takeIf { it.isNotBlank() }?.let { " メモ:$it" }.orEmpty()
                sb.appendLine("- $listPart${task.title} (期限:$due)$note")
            }
        }

        if (completedTasks.isNotEmpty()) {
            sb.appendLine("完了済みタスク(${completedTasks.size}件):")
            completedTasks.forEach { task ->
                val listPart = task.listName.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
                sb.appendLine("- $listPart${task.title}")
            }
        }

        if (assignmentPacingLines.isNotEmpty()) {
            sb.appendLine("課題・締切ペース目安 (${referenceDate}):")
            assignmentPacingLines.forEach { sb.appendLine("- $it") }
        }

        if (steps != null) {
            val sleepText = sleepMinutes?.let { "${it / 60}h${it % 60}m" }.orEmpty()
            val sleepGoalText = sleepGoalMinutes?.let { "/${it / 60}h${it % 60}m" }.orEmpty()
            val bedWake = listOfNotNull(
                bedTimeLabel?.takeIf { it.isNotBlank() }?.let { "就寝$it" },
                wakeTimeLabel?.takeIf { it.isNotBlank() }?.let { "起床$it" }
            ).joinToString("・")
            val bedWakeSuffix = if (bedWake.isNotBlank()) "($bedWake)" else ""
            val weeklyPart = weeklyStepsTotal?.let { " 週間歩数:$it" }.orEmpty()
            sb.appendLine(
                "活動: 歩数${steps}/${stepsGoal ?: 0} 消費${caloriesKcal ?: 0}/${caloriesGoalKcal ?: 0}kcal " +
                    "運動${activeMinutes ?: 0}/${activeMinutesGoal ?: 0}分 " +
                    "睡眠${sleepText}${sleepGoalText}$bedWakeSuffix$weeklyPart"
            )
        }

        if (screenTimeMinutes != null) {
            sb.appendLine("スクリーンタイム: ${screenTimeMinutes / 60}時間${screenTimeMinutes % 60}分")
        }

        return sb.toString().trim()
    }
}

data class DailyReflectionResult(
    val keepTitle: String,
    val summary: String,
    val keepBody: String,
    val loadedSources: List<String>
)

data class GoalsArrangementResult(
    val arrangedGoals: List<TodayGoalItem>,
    val arrangementNote: String,
    val loadedSources: List<String>
)

fun buildAuthorizedAiContext(
    uiState: DashboardUiState,
    cfg: HabitContextConfig,
    screenTimeMinutes: Int?,
    referenceDate: LocalDate = LocalDate.now(ZoneId.of("Asia/Tokyo"))
): AuthorizedAiContext {
    val sources = mutableListOf<String>()

    val weatherSummary: String?
    val umbrellaAdvice: String?
    val umbrellaReason: String?
    val forecastText: String?
    val warnings: List<String>
    if (cfg.includeWeather) {
        val w = uiState.weather
        weatherSummary = "${w.cityName} ${w.currentTempC}℃（最高${w.maxTempC}℃/最低${w.minTempC}℃）降水${w.currentPrecipitationMm}mm ${w.condition.name}"
        umbrellaAdvice = w.umbrellaAdvice
        umbrellaReason = w.umbrellaReason
        forecastText = w.jmaForecastText
        warnings = w.warnings.map { it.name }
        val warnSuffix = if (warnings.isNotEmpty()) "・注意報${warnings.size}" else ""
        sources.add("天気 ${w.currentTempC}℃$warnSuffix")
    } else {
        weatherSummary = null
        umbrellaAdvice = null
        umbrellaReason = null
        forecastText = null
        warnings = emptyList()
    }

    val timetablePeriods: List<TimetablePeriod>
    val timetableDayEvents: Map<Int, List<String>>
    if (cfg.includeTimetable) {
        timetablePeriods = uiState.timetablePeriods
        timetableDayEvents = uiState.timetableDayEvents
        if (timetablePeriods.isNotEmpty() || timetableDayEvents.isNotEmpty()) {
            val evCount = timetableDayEvents.values.sumOf { it.size }
            val evSuffix = if (evCount > 0) "・行事${evCount}件" else ""
            sources.add("時間割 ${timetablePeriods.size}件$evSuffix")
        }
    } else {
        timetablePeriods = emptyList()
        timetableDayEvents = emptyMap()
    }

    val scheduleEvents: List<ScheduleEvent>
    val pendingTasks: List<TodoTask>
    val completedTasks: List<TodoTask>
    val assignmentLines: List<String>
    if (cfg.includeScheduleAndTasks) {
        scheduleEvents = uiState.scheduleEvents
        pendingTasks = uiState.tasks.filter { !it.completed }
        completedTasks = uiState.tasks.filter { it.completed }
        assignmentLines = HabitAiRepository.buildAssignmentPacingSummary(
            tasks = pendingTasks,
            events = scheduleEvents,
            today = referenceDate
        )
        if (scheduleEvents.isNotEmpty() || pendingTasks.isNotEmpty() || completedTasks.isNotEmpty()) {
            val doneSuffix = if (completedTasks.isNotEmpty()) "(完了${completedTasks.size})" else ""
            sources.add("予定${scheduleEvents.size}・タスク${pendingTasks.size}$doneSuffix")
        }
    } else {
        scheduleEvents = emptyList()
        pendingTasks = emptyList()
        completedTasks = emptyList()
        assignmentLines = emptyList()
    }

    val steps: Int?
    val stepsGoal: Int?
    val caloriesKcal: Int?
    val caloriesGoalKcal: Int?
    val activeMinutes: Int?
    val activeMinutesGoal: Int?
    val sleepMinutes: Int?
    val sleepGoalMinutes: Int?
    val bedTimeLabel: String?
    val wakeTimeLabel: String?
    val weeklyStepsTotal: Int?
    if (cfg.includeActivity) {
        val a = uiState.activityStats
        steps = a.steps
        stepsGoal = a.stepsGoal
        caloriesKcal = a.caloriesKcal
        caloriesGoalKcal = a.caloriesGoalKcal
        activeMinutes = a.activeMinutes
        activeMinutesGoal = a.activeMinutesGoal
        sleepMinutes = a.lastNightSleepMinutes
        sleepGoalMinutes = a.sleepGoalMinutes
        bedTimeLabel = a.lastNightSleepDetail.bedTimeLabel
        wakeTimeLabel = a.lastNightSleepDetail.wakeTimeLabel
        weeklyStepsTotal = a.weeklySteps.takeIf { it.isNotEmpty() }?.sumOf { it.steps }
        val sleepSuffix = if (a.lastNightSleepMinutes > 0) "・睡眠${a.lastNightSleepMinutes / 60}h${a.lastNightSleepMinutes % 60}m" else ""
        val activeSuffix = if (a.activeMinutes > 0) "・運動${a.activeMinutes}分" else ""
        sources.add("歩数 ${a.steps}$activeSuffix$sleepSuffix")
    } else {
        steps = null
        stepsGoal = null
        caloriesKcal = null
        caloriesGoalKcal = null
        activeMinutes = null
        activeMinutesGoal = null
        sleepMinutes = null
        sleepGoalMinutes = null
        bedTimeLabel = null
        wakeTimeLabel = null
        weeklyStepsTotal = null
    }

    val resolvedScreenTime = if (cfg.includeScreenTime) screenTimeMinutes else null
    if (resolvedScreenTime != null) {
        sources.add("画面 ${resolvedScreenTime / 60}h${resolvedScreenTime % 60}m")
    }

    return AuthorizedAiContext(
        loadedSources = sources,
        weatherSummary = weatherSummary,
        umbrellaAdvice = umbrellaAdvice,
        umbrellaReason = umbrellaReason,
        forecastText = forecastText,
        warnings = warnings,
        timetablePeriods = timetablePeriods,
        timetableDayEvents = timetableDayEvents,
        scheduleEvents = scheduleEvents,
        pendingTasks = pendingTasks,
        completedTasks = completedTasks,
        assignmentPacingLines = assignmentLines,
        steps = steps,
        stepsGoal = stepsGoal,
        caloriesKcal = caloriesKcal,
        caloriesGoalKcal = caloriesGoalKcal,
        activeMinutes = activeMinutes,
        activeMinutesGoal = activeMinutesGoal,
        sleepMinutes = sleepMinutes,
        sleepGoalMinutes = sleepGoalMinutes,
        bedTimeLabel = bedTimeLabel,
        wakeTimeLabel = wakeTimeLabel,
        weeklyStepsTotal = weeklyStepsTotal,
        screenTimeMinutes = resolvedScreenTime
    )
}

fun weekdayJapaneseShort(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "月"
    DayOfWeek.TUESDAY -> "火"
    DayOfWeek.WEDNESDAY -> "水"
    DayOfWeek.THURSDAY -> "木"
    DayOfWeek.FRIDAY -> "金"
    DayOfWeek.SATURDAY -> "土"
    DayOfWeek.SUNDAY -> "日"
}

/**
 * Formats the Google Keep note title in the requested Japanese date format:
 * e.g. "2026/12/23（水）。"
 */
fun formatReflectionKeepTitle(date: LocalDate): String =
    "${date.year}/${date.monthValue}/${date.dayOfMonth}（${weekdayJapaneseShort(date.dayOfWeek)}）。"

fun buildReflectionKeepBody(
    mood: ReflectionMood,
    doneNote: String,
    undoneNote: String,
    tomorrowGoals: List<String>,
    summary: String,
    ctx: AuthorizedAiContext
): String = buildString {
    appendLine("■ 今日の気分: ${mood.label}")
    if (summary.isNotBlank()) {
        appendLine()
        appendLine("■ 振り返りまとめ")
        appendLine(summary.trim())
    }
    if (doneNote.isNotBlank()) {
        appendLine()
        appendLine("■ できたこと・気づき")
        appendLine(doneNote.trim())
    }
    if (undoneNote.isNotBlank()) {
        appendLine()
        appendLine("■ 今日できなかったこと")
        appendLine(undoneNote.trim())
    }
    if (tomorrowGoals.isNotEmpty()) {
        appendLine()
        appendLine("■ 明日の目標")
        tomorrowGoals.forEach { appendLine("・$it") }
    }
    if (ctx.loadedSources.isNotEmpty()) {
        appendLine()
        appendLine("■ 参照データ（AI設定に沿って取得）")
        ctx.screenTimeMinutes?.let {
            appendLine("・スクリーンタイム: ${it / 60}時間${it % 60}分")
        }
        ctx.steps?.let { st ->
            val active = ctx.activeMinutes?.let { " / 運動${it}分" }.orEmpty()
            val sleep = ctx.sleepMinutes?.takeIf { it > 0 }?.let { " / 睡眠${it / 60}h${it % 60}m" }.orEmpty()
            appendLine("・活動: ${st}歩$active$sleep")
        }
        ctx.weatherSummary?.let {
            val umb = ctx.umbrellaAdvice?.takeIf { a -> a.isNotBlank() }?.let { a -> " / $a" }.orEmpty()
            appendLine("・天気: $it$umb")
        }
        if (ctx.scheduleEvents.isNotEmpty() || ctx.pendingTasks.isNotEmpty() || ctx.completedTasks.isNotEmpty()) {
            appendLine("・予定${ctx.scheduleEvents.size}件 / 未完了タスク${ctx.pendingTasks.size}件 / 完了タスク${ctx.completedTasks.size}件")
        }
        if (ctx.timetablePeriods.isNotEmpty() || ctx.timetableDayEvents.isNotEmpty()) {
            val evCount = ctx.timetableDayEvents.values.sumOf { it.size }
            val evSuffix = if (evCount > 0) " / 行事${evCount}件" else ""
            appendLine("・時間割: ${ctx.timetablePeriods.size}件$evSuffix")
        }
    }
    appendLine()
    append("※ ${HabitAiRepository.FIREBASE_REQUIRED_NOTICE}")
}

interface HabitAiService {
    fun resolveLoadedSourcesList(
        uiState: DashboardUiState,
        cfg: HabitContextConfig,
        screenTimeMinutes: Int?
    ): List<String>

    suspend fun generateHabitRoutineStream(
        emotionOrNote: String,
        uiState: DashboardUiState,
        contextConfig: HabitContextConfig,
        screenTimeMinutes: Int?,
        onStreamUpdate: (StreamedHabitSnapshot) -> Unit
    ): HabitRoutine

    suspend fun suggestHabitStepFromText(description: String): HabitStep

    suspend fun generateDailyReflection(
        reflectionDateIso: String,
        mood: ReflectionMood,
        doneNote: String,
        undoneNote: String,
        tomorrowGoalsInput: String,
        uiState: DashboardUiState,
        contextConfig: HabitContextConfig,
        screenTimeMinutes: Int?
    ): DailyReflectionResult

    suspend fun arrangeDailyGoals(
        targetDateIso: String,
        rawGoals: List<String>,
        uiState: DashboardUiState,
        contextConfig: HabitContextConfig,
        screenTimeMinutes: Int?
    ): GoalsArrangementResult
}

/**
 * Placeholder implementation used when Firebase has not been enabled.
 * Returns fast, clearly labeled sample/rule-based suggestions with no network or API key calls,
 * strictly honoring [HabitContextConfig] via [buildAuthorizedAiContext].
 */
class PlaceholderHabitAiService : HabitAiService {

    override fun resolveLoadedSourcesList(
        uiState: DashboardUiState,
        cfg: HabitContextConfig,
        screenTimeMinutes: Int?
    ): List<String> = buildAuthorizedAiContext(uiState, cfg, screenTimeMinutes).loadedSources

    override suspend fun generateHabitRoutineStream(
        emotionOrNote: String,
        uiState: DashboardUiState,
        contextConfig: HabitContextConfig,
        screenTimeMinutes: Int?,
        onStreamUpdate: (StreamedHabitSnapshot) -> Unit
    ): HabitRoutine {
        val ctx = buildAuthorizedAiContext(uiState, contextConfig, screenTimeMinutes)
        val sessionTag = System.currentTimeMillis()
        val note = emotionOrNote.trim()
        val hasUrgentTask = ctx.pendingTasks.isNotEmpty()
        val (title, steps) = when {
            note.contains("眠") || note.contains("寝") || note.contains("夜") -> {
                "サンプル: 夜リセット" to listOf(
                    HabitStep("sample_${sessionTag}_0", "スマホを置く", HabitMotionType.PHONE_PUT_AWAY, HabitVerificationType.LONG_PRESS_HOLD, 1, "回"),
                    HabitStep("sample_${sessionTag}_1", "1分深呼吸", HabitMotionType.BREATHE, HabitVerificationType.TIMER, 60, "秒"),
                    HabitStep("sample_${sessionTag}_2", "2分歯磨き", HabitMotionType.BRUSH_TEETH, HabitVerificationType.MOTION_RHYTHM, 120, "秒")
                )
            }
            note.contains("集中") || note.contains("勉強") || note.contains("課題") || hasUrgentTask -> {
                "サンプル: 集中スタート" to listOf(
                    HabitStep("sample_${sessionTag}_0", "机を整える", HabitMotionType.DESK_TIDY, HabitVerificationType.MOTION_RHYTHM, 60, "秒"),
                    HabitStep("sample_${sessionTag}_1", "水を1杯飲む", HabitMotionType.DRINK_WATER, HabitVerificationType.LONG_PRESS_HOLD, 1, "回"),
                    HabitStep("sample_${sessionTag}_2", "15分集中", HabitMotionType.POMODORO, HabitVerificationType.TIMER, 900, "秒")
                )
            }
            else -> {
                "サンプル: 気分リセット" to listOf(
                    HabitStep("sample_${sessionTag}_0", "水を1杯飲む", HabitMotionType.DRINK_WATER, HabitVerificationType.LONG_PRESS_HOLD, 1, "回"),
                    HabitStep("sample_${sessionTag}_1", "窓を開けて換気", HabitMotionType.OPEN_WINDOW, HabitVerificationType.LONG_PRESS_HOLD, 1, "回"),
                    HabitStep("sample_${sessionTag}_2", "1分ストレッチ", HabitMotionType.STRETCH, HabitVerificationType.MOTION_RHYTHM, 60, "秒"),
                    HabitStep("sample_${sessionTag}_3", "100m歩く", HabitMotionType.WALK, HabitVerificationType.WALK_DISTANCE, 100, "m")
                )
            }
        }

        onStreamUpdate(
            StreamedHabitSnapshot(
                routineTitle = title,
                steps = steps,
                isFinal = true
            )
        )
        return HabitRoutine(
            id = "sample_$sessionTag",
            title = title,
            steps = steps
        )
    }

    override suspend fun suggestHabitStepFromText(description: String): HabitStep {
        val clean = description.trim()
        require(clean.isNotBlank()) { "追加したい動作を文章で入力してください。" }
        val motion = HabitMotionType.fromNameOrKeyword("", clean)
        val verif = motion.defaultVerification
        val (target, unit) = when (verif) {
            HabitVerificationType.WALK_DISTANCE -> 100 to "m"
            HabitVerificationType.TIMER, HabitVerificationType.MOTION_RHYTHM -> 60 to "秒"
            HabitVerificationType.LONG_PRESS_HOLD -> 1 to "回"
        }
        return HabitStep(
            id = "sample_step_${System.currentTimeMillis()}",
            title = clean.take(12),
            motionType = motion,
            verificationType = verif,
            targetValue = target,
            unit = unit
        )
    }

    override suspend fun generateDailyReflection(
        reflectionDateIso: String,
        mood: ReflectionMood,
        doneNote: String,
        undoneNote: String,
        tomorrowGoalsInput: String,
        uiState: DashboardUiState,
        contextConfig: HabitContextConfig,
        screenTimeMinutes: Int?
    ): DailyReflectionResult {
        val date = runCatching { LocalDate.parse(reflectionDateIso) }
            .getOrElse { LocalDate.now(ZoneId.of("Asia/Tokyo")) }
        val ctx = buildAuthorizedAiContext(uiState, contextConfig, screenTimeMinutes, referenceDate = date)
        val keepTitle = formatReflectionKeepTitle(date)
        val tomorrowGoals = tomorrowGoalsInput
            .lines()
            .map { it.trim().removePrefix("・").removePrefix("-").removePrefix("•").trim() }
            .filter { it.isNotBlank() }

        val insights = buildList {
            add("今日は「${mood.label}」の一日でした。")
            if (doneNote.isNotBlank()) {
                add("できたこと: 「${doneNote.trim().take(60)}」を残せていて良い流れです。")
            }
            if (ctx.completedTasks.isNotEmpty()) {
                add("完了タスクは${ctx.completedTasks.size}件（例: ${ctx.completedTasks.first().title}）でした。")
            }
            if (ctx.pendingTasks.isNotEmpty()) {
                val urgent = ctx.assignmentPacingLines.firstOrNull()
                if (urgent != null) {
                    add("残りのタスクは${ctx.pendingTasks.size}件。$urgent")
                } else {
                    add("残りのタスクは${ctx.pendingTasks.size}件です。")
                }
            }
            if (undoneNote.isNotBlank()) {
                add("できなかったこと「${undoneNote.trim().take(60)}」は、明日の最初の一歩に小さく分けると着手しやすくなります。")
            }
            ctx.screenTimeMinutes?.let { mins ->
                val h = mins / 60
                val m = mins % 60
                add(
                    if (mins >= 240) {
                        "スクリーンタイムは${h}時間${m}分でした。寝る前は画面から少し離れて休むのがおすすめです。"
                    } else {
                        "スクリーンタイムは${h}時間${m}分で、バランスよく過ごせています。"
                    }
                )
            }
            ctx.steps?.let { steps ->
                val goal = ctx.stepsGoal ?: 8000
                val sleepPart = ctx.sleepMinutes?.takeIf { it > 0 }?.let { "、睡眠は${it / 60}時間${it % 60}分" }.orEmpty()
                val activePart = ctx.activeMinutes?.takeIf { it > 0 }?.let { "、運動${it}分" }.orEmpty()
                val reach = if (steps >= goal) "目標達成です" else "あと${goal - steps}歩"
                add("歩数は${steps}歩（${reach}）$activePart$sleepPart。")
            }
            if (ctx.scheduleEvents.isNotEmpty() || ctx.timetablePeriods.isNotEmpty() || ctx.timetableDayEvents.isNotEmpty()) {
                val ttCount = ctx.timetablePeriods.size
                val evCount = ctx.scheduleEvents.size
                val ttEvCount = ctx.timetableDayEvents.values.sumOf { it.size }
                val parts = buildList {
                    if (evCount > 0) add("予定${evCount}件")
                    if (ttCount > 0) add("時間割${ttCount}件")
                    if (ttEvCount > 0) add("行事${ttEvCount}件")
                }
                if (parts.isNotEmpty()) add("確認したスケジュール: ${parts.joinToString("・")}。")
            }
            if (tomorrowGoals.isNotEmpty()) {
                add("明日の目標${tomorrowGoals.size}件は「今日の目標」カードへ並べて準備します。")
            }
        }

        val summary = insights.joinToString(" ")
        val keepBody = buildReflectionKeepBody(
            mood = mood,
            doneNote = doneNote,
            undoneNote = undoneNote,
            tomorrowGoals = tomorrowGoals,
            summary = summary,
            ctx = ctx
        )
        return DailyReflectionResult(
            keepTitle = keepTitle,
            summary = summary,
            keepBody = keepBody,
            loadedSources = ctx.loadedSources
        )
    }

    override suspend fun arrangeDailyGoals(
        targetDateIso: String,
        rawGoals: List<String>,
        uiState: DashboardUiState,
        contextConfig: HabitContextConfig,
        screenTimeMinutes: Int?
    ): GoalsArrangementResult {
        val targetDate = runCatching { LocalDate.parse(targetDateIso) }
            .getOrElse { LocalDate.now(ZoneId.of("Asia/Tokyo")) }
        val ctx = buildAuthorizedAiContext(uiState, contextConfig, screenTimeMinutes, referenceDate = targetDate)
        val cleanGoals = rawGoals
            .map { it.trim().removePrefix("・").removePrefix("-").removePrefix("•").trim() }
            .filter { it.isNotBlank() }

        val targetDayEvents = ctx.scheduleEvents.filter { it.isoDate.isBlank() || it.isoDate == targetDateIso }
        val targetDayIsoDow = targetDate.dayOfWeek.value
        val targetTimetable = ctx.timetablePeriods.filter { it.dayOfWeek == 0 || it.dayOfWeek == targetDayIsoDow }
        val hasMorningBusy = targetDayEvents.any { it.startMinutes in 360..660 } ||
            targetTimetable.any { it.period in 1..2 }
        val isRainy = ctx.weatherSummary?.contains("RAIN") == true ||
            ctx.weatherSummary?.contains("STORM") == true ||
            ctx.umbrellaAdvice?.contains("傘") == true
        val lowSleep = ctx.sleepMinutes != null && ctx.sleepMinutes in 1 until 360

        val urgentKeywords = listOf("提出", "締切", "締め切り", "課題", "レポート", "試験", "テスト", "連絡", "返信", "朝", "午前", "優先", "必ず", "今日中")
        val outdoorKeywords = listOf("歩", "走", "ジム", "外出", "買", "運動", "ランニング", "散歩")
        val nightKeywords = listOf("夜", "寝", "振り返り", "日記", "風呂", "ストレッチ", "整理", "準備", "片付け")

        data class ScoredGoal(
            val originalIndex: Int,
            val text: String,
            val score: Int,
            val slot: String,
            val reason: String
        )

        val scored = cleanGoals.mapIndexed { idx, goal ->
            val matchesUrgent = urgentKeywords.any { goal.contains(it, ignoreCase = true) }
            val matchesTask = ctx.pendingTasks.any { task ->
                val token = task.title.take(4)
                token.length >= 2 && goal.contains(token, ignoreCase = true)
            }
            val matchesOutdoor = outdoorKeywords.any { goal.contains(it, ignoreCase = true) }
            val matchesNight = nightKeywords.any { goal.contains(it, ignoreCase = true) }

            val score = when {
                matchesUrgent && matchesTask -> 100
                matchesUrgent -> 85
                matchesTask -> 75
                matchesNight -> 25
                matchesOutdoor && isRainy -> 35
                matchesOutdoor -> 55
                else -> 50
            } - idx

            val slot = when {
                matchesNight -> "夜・就寝前"
                matchesUrgent || matchesTask -> if (hasMorningBusy) "スキマ時間・早朝" else "午前（最優先）"
                matchesOutdoor && isRainy -> "雨が弱まる時間帯 / 室内代替"
                matchesOutdoor -> "夕方・移動ついで"
                lowSleep && idx >= 2 -> "午後（負担軽め）"
                else -> if (hasMorningBusy) "午後・予定後" else "朝〜午前"
            }

            val reason = when {
                matchesTask && matchesUrgent -> "未完了タスクと重なる締切・優先項目のため上位に配置"
                matchesTask -> "未完了タスクに関連するため早めの着手が安心"
                matchesUrgent -> "優先度・期限性の高い目標として先頭に配置"
                matchesOutdoor && isRainy -> "天気（${ctx.umbrellaAdvice?.ifBlank { "降水注意" } ?: "降水注意"}）を考慮し後ろに調整"
                matchesNight -> "一日の締めくくりに向く内容のため後半に配置"
                lowSleep -> "睡眠時間を考慮し無理なく進められる順に整理"
                hasMorningBusy -> "午前は予定/時間割があるため空き時間に配置"
                else -> "取り組みやすい順序に整理"
            }

            ScoredGoal(idx, goal, score, slot, reason)
        }.sortedByDescending { it.score }

        val nowTag = System.currentTimeMillis()
        val arranged = scored.mapIndexed { newIdx, item ->
            TodayGoalItem(
                id = "goal_${nowTag}_$newIdx",
                text = item.text,
                suggestedSlot = item.slot,
                reason = item.reason,
                completed = false,
                priorityOrder = newIdx
            )
        }

        val contextNote = if (ctx.loadedSources.isNotEmpty()) {
            "参照: ${ctx.loadedSources.joinToString("・")}"
        } else {
            "AI設定で有効な外部データはありません（入力内容のみで整理）"
        }

        return GoalsArrangementResult(
            arrangedGoals = arranged,
            arrangementNote = "6:30までに整理済み ・ $contextNote",
            loadedSources = ctx.loadedSources
        )
    }
}

class HabitAiRepository(
    private val delegate: HabitAiService = PlaceholderHabitAiService()
) : HabitAiService {

    override fun resolveLoadedSourcesList(
        uiState: DashboardUiState,
        cfg: HabitContextConfig,
        screenTimeMinutes: Int?
    ): List<String> = delegate.resolveLoadedSourcesList(uiState, cfg, screenTimeMinutes)

    override suspend fun generateHabitRoutineStream(
        emotionOrNote: String,
        uiState: DashboardUiState,
        contextConfig: HabitContextConfig,
        screenTimeMinutes: Int?,
        onStreamUpdate: (StreamedHabitSnapshot) -> Unit
    ): HabitRoutine = delegate.generateHabitRoutineStream(
        emotionOrNote = emotionOrNote,
        uiState = uiState,
        contextConfig = contextConfig,
        screenTimeMinutes = screenTimeMinutes,
        onStreamUpdate = onStreamUpdate
    )

    override suspend fun suggestHabitStepFromText(description: String): HabitStep =
        delegate.suggestHabitStepFromText(description)

    override suspend fun generateDailyReflection(
        reflectionDateIso: String,
        mood: ReflectionMood,
        doneNote: String,
        undoneNote: String,
        tomorrowGoalsInput: String,
        uiState: DashboardUiState,
        contextConfig: HabitContextConfig,
        screenTimeMinutes: Int?
    ): DailyReflectionResult = delegate.generateDailyReflection(
        reflectionDateIso = reflectionDateIso,
        mood = mood,
        doneNote = doneNote,
        undoneNote = undoneNote,
        tomorrowGoalsInput = tomorrowGoalsInput,
        uiState = uiState,
        contextConfig = contextConfig,
        screenTimeMinutes = screenTimeMinutes
    )

    override suspend fun arrangeDailyGoals(
        targetDateIso: String,
        rawGoals: List<String>,
        uiState: DashboardUiState,
        contextConfig: HabitContextConfig,
        screenTimeMinutes: Int?
    ): GoalsArrangementResult = delegate.arrangeDailyGoals(
        targetDateIso = targetDateIso,
        rawGoals = rawGoals,
        uiState = uiState,
        contextConfig = contextConfig,
        screenTimeMinutes = screenTimeMinutes
    )

    internal fun parseSingleStepJson(rawJson: String, sessionTag: Long = System.currentTimeMillis()): HabitStep {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonSlice = cleaned.indexOf('{').takeIf { it >= 0 }?.let { start ->
            val end = cleaned.lastIndexOf('}')
            if (end > start) cleaned.substring(start, end + 1) else cleaned
        } ?: cleaned
        val obj = runCatching { JSONObject(jsonSlice) }.getOrElse {
            error("AIのステップ設定を読み取れませんでした。もう一度お試しください。")
        }
        return parseStepObject(obj, sessionTag, 0)
            ?: error("有効なステップ設定を生成できませんでした。")
    }

    internal fun extractPartialSnapshot(partialJson: String, sessionTag: Long): StreamedHabitSnapshot {
        val title = PARTIAL_TITLE_REGEX.find(partialJson)
            ?.groupValues?.getOrNull(1)
            ?.replace("\\\"", "\"")
            ?.trim()
            .orEmpty()
        val steps = mutableListOf<HabitStep>()
        PARTIAL_STEP_OBJ_REGEX.findAll(partialJson).forEachIndexed { idx, match ->
            val obj = runCatching { JSONObject(match.value) }.getOrNull() ?: return@forEachIndexed
            parseStepObject(obj, sessionTag, idx)?.let { steps.add(it) }
        }
        return StreamedHabitSnapshot(
            routineTitle = title,
            steps = steps,
            isFinal = false
        )
    }

    internal fun parseHabitRoutineJson(
        rawJson: String,
        sessionTag: Long = System.currentTimeMillis()
    ): HabitRoutine {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonSlice = cleaned.indexOf('{').takeIf { it >= 0 }?.let { start ->
            val end = cleaned.lastIndexOf('}')
            if (end > start) cleaned.substring(start, end + 1) else cleaned
        } ?: cleaned

        val root = runCatching { JSONObject(jsonSlice) }.getOrElse {
            error("AI応答の形式を確認できませんでした。もう一度お試しください。")
        }
        val routineTitle = root.optString("routineTitle", "おすすめの習慣")
            .trim()
            .ifBlank { "おすすめの習慣" }
            .take(16)
        val stepsArray = root.optJSONArray("steps")
        val steps = mutableListOf<HabitStep>()
        if (stepsArray != null) {
            for (i in 0 until stepsArray.length()) {
                val obj = stepsArray.optJSONObject(i) ?: continue
                parseStepObject(obj, sessionTag, i)?.let { steps.add(it) }
            }
        }
        if (steps.isEmpty()) {
            error("有効なステップを生成できませんでした。もう一度お試しください。")
        }
        return HabitRoutine(
            id = "ai_$sessionTag",
            title = routineTitle,
            steps = steps
        )
    }

    private fun parseStepObject(obj: JSONObject, sessionTag: Long, index: Int): HabitStep? {
        val rawTitle = obj.optString("title", "").trim()
        val title = rawTitle
            .substringBefore("（")
            .substringBefore("(")
            .substringBefore("。")
            .trim()
            .take(16)
        if (title.isBlank()) return null

        val motionType = HabitMotionType.fromNameOrKeyword(
            raw = obj.optString("motionType", ""),
            fallbackTitle = title
        )
        val verificationType = HabitVerificationType.fromNameOrDefault(
            obj.optString("verificationType", motionType.defaultVerification.name)
        )
        val rawTarget = obj.optInt("targetValue", 60)
        val clampedTarget = when (verificationType) {
            HabitVerificationType.WALK_DISTANCE -> rawTarget.coerceIn(20, 1000)
            HabitVerificationType.TIMER, HabitVerificationType.MOTION_RHYTHM -> rawTarget.coerceIn(15, 1800)
            HabitVerificationType.LONG_PRESS_HOLD -> rawTarget.coerceIn(1, 20)
        }
        val defaultUnit = when (verificationType) {
            HabitVerificationType.WALK_DISTANCE -> "m"
            HabitVerificationType.TIMER, HabitVerificationType.MOTION_RHYTHM -> "秒"
            HabitVerificationType.LONG_PRESS_HOLD -> "回"
        }
        val unit = obj.optString("unit", defaultUnit).trim().ifBlank { defaultUnit }
        return HabitStep(
            id = "ai_${sessionTag}_$index",
            title = title,
            motionType = motionType,
            verificationType = verificationType,
            targetValue = clampedTarget,
            unit = unit
        )
    }

    companion object {
        const val FIREBASE_REQUIRED_NOTICE = "AI機能の利用にはFirebaseの有効化が必要です（現在はサンプル表示）"

        private val ASSIGNMENT_KEYWORDS = listOf(
            "課題", "レポート", "宿題", "提出", "プリント", "ワーク", "ドリル",
            "試験", "テスト", "小テスト", "発表", "プレゼン", "締切", "締め切り", "期限",
            "予習", "復習", "homework", "assignment", "report", "exam", "quiz", "deadline"
        )

        fun buildTimetableDetailSummary(
            periods: List<TimetablePeriod>,
            dayEvents: Map<Int, List<String>>,
            maxItems: Int = periods.size
        ): String {
            val dayLabels = mapOf(1 to "月", 2 to "火", 3 to "水", 4 to "木", 5 to "金", 6 to "土", 7 to "日")
            val periodPart = periods.take(maxItems.coerceAtLeast(1)).joinToString(" / ") { p ->
                val day = dayLabels[p.dayOfWeek].orEmpty()
                val time = if (p.startTime.isNotBlank() && p.endTime.isNotBlank()) "(${p.startTime}-${p.endTime})" else ""
                val detailText = p.detail.trim().take(36).let { if (it.isNotBlank()) "[$it]" else "" }
                "${day}${p.period}限$time:${p.subject}$detailText"
            }
            val eventPart = dayEvents.entries.sortedBy { it.key }.joinToString(" / ") { (day, list) ->
                "${dayLabels[day] ?: ""}:${list.joinToString(",")}"
            }
            return listOf(periodPart, if (eventPart.isNotBlank()) "行事($eventPart)" else "")
                .filter { it.isNotBlank() }
                .joinToString(" | ")
        }

        fun buildAssignmentPacingSummary(
            tasks: List<TodoTask>,
            events: List<ScheduleEvent>,
            today: LocalDate
        ): List<String> {
            val results = mutableListOf<String>()
            tasks.forEach { task ->
                val dueDate = runCatching {
                    if (task.dueIsoDate.length >= 10) LocalDate.parse(task.dueIsoDate.take(10)) else null
                }.getOrNull()
                val isAssignment = ASSIGNMENT_KEYWORDS.any { kw ->
                    task.title.contains(kw, ignoreCase = true) || task.notes.contains(kw, ignoreCase = true)
                }
                if (isAssignment || dueDate != null) {
                    val pacing = if (dueDate != null) {
                        val daysLeft = ChronoUnit.DAYS.between(today, dueDate).toInt()
                        when {
                            daysLeft < 0 -> "締切超過(${-daysLeft}日遅れ)→最優先で今日中に完了"
                            daysLeft == 0 -> "今日締切→今日中に提出まで完了"
                            daysLeft == 1 -> "あと1日(明日締切)→今日ほぼ仕上げる"
                            else -> {
                                val todayPct = ceil(100.0 / daysLeft.toDouble()).toInt().coerceIn(10, 100)
                                "あと${daysLeft}日(${dueDate.monthValue}/${dueDate.dayOfMonth}締切)→今日${todayPct}%相当進める目安"
                            }
                        }
                    } else {
                        "期限未設定→まず15〜20分着手"
                    }
                    val note = task.notes.trim().take(24).let { if (it.isNotBlank()) " メモ:$it" else "" }
                    results.add("${task.title}: $pacing$note")
                }
            }
            events.forEach { ev ->
                val isAssignment = ASSIGNMENT_KEYWORDS.any { kw ->
                    ev.title.contains(kw, ignoreCase = true) || ev.description.contains(kw, ignoreCase = true)
                }
                if (isAssignment) {
                    val dueDate = runCatching {
                        if (ev.isoDate.length >= 10) LocalDate.parse(ev.isoDate.take(10)) else null
                    }.getOrNull()
                    val daysInfo = if (dueDate != null) {
                        val d = ChronoUnit.DAYS.between(today, dueDate).toInt()
                        when {
                            d < 0 -> "${-d}日超過"
                            d == 0 -> "本日"
                            d == 1 -> "明日"
                            else -> "あと${d}日"
                        }
                    } else ev.startTime
                    val desc = ev.description.trim().take(24).let { if (it.isNotBlank()) " ($it)" else "" }
                    results.add("予定[$daysInfo] ${ev.title}$desc")
                }
            }
            return results
        }

        fun toUserFriendlyAiError(error: Throwable): String {
            val raw = error.message.orEmpty().trim()
            val lower = raw.lowercase()
            return when {
                error is TimeoutCancellationException || "timeout" in lower || "deadline" in lower ->
                    "AIの応答がタイムアウトしました。もう一度お試しください。"
                "quota" in lower || "429" in lower || "rate limit" in lower ->
                    "少し混雑しています。数秒おいてからもう一度お試しください。"
                "app check" in lower || "401" in lower || "403" in lower ->
                    "AI接続の認証を確認できませんでした。少しおいて再試行してください。"
                "unexpected" in lower || "internal" in lower ->
                    "AIとの通信が一時的に不安定でした。もう一度お試しください。"
                "network" in lower || "host" in lower || "connection" in lower || "offline" in lower ->
                    "ネットワークに接続できません。通信状況を確認してください。"
                raw.any { it.code > 127 } -> raw
                else -> "AIの提案を作成できませんでした。もう一度お試しください。"
            }
        }
    }
}
