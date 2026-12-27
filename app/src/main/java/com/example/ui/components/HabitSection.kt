package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HabitAiRepository
import com.example.model.ActiveHabitSession
import com.example.model.HabitAiStreamStatus
import com.example.model.HabitConfig
import com.example.model.HabitShortcut
import com.example.model.HabitShortcutKind
import com.example.model.HabitStep
import com.example.model.HabitVerificationType
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun HabitSection(
    habitConfig: HabitConfig,
    activeSession: ActiveHabitSession?,
    isAiLoading: Boolean,
    aiStreamStatus: HabitAiStreamStatus = HabitAiStreamStatus(),
    aiError: String?,
    cardColor: Color,
    isActivityPermissionGranted: Boolean,
    onGenerateAiHabit: (emotionOrNote: String) -> Unit,
    onStartPresetRoutine: (routineId: String) -> Unit,
    onAdvanceStep: () -> Unit,
    onExitSession: () -> Unit,
    onRestartRoutine: () -> Unit,
    onClearError: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestActivityPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("habit_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Unified section pill header matching 予定 / 天気 / ニュース
        val headerBadge = when {
            activeSession?.isStreamingMore == true -> "作成中…"
            activeSession != null && !activeSession.isAllCompleted -> activeSession.routineTitle
            aiStreamStatus.isGenerating -> "思考中…"
            else -> null
        }
        PillSectionHeader(
            title = "習慣",
            trailingBadge = headerBadge
        )

        // Main Espresso Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardColor,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("habit_main_card")
        ) {
            val viewKey = when {
                activeSession != null && activeSession.isAllCompleted -> "done_${activeSession.routineTitle}"
                activeSession != null -> "active_${activeSession.routineTitle}"
                aiStreamStatus.isGenerating || isAiLoading -> "thinking"
                else -> "picker"
            }
            AnimatedContent(
                targetState = viewKey,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
                label = "habit_card_mode_transition"
            ) { key ->
                when {
                    key == "thinking" -> HabitAiThinkingContent(
                        streamStatus = aiStreamStatus,
                        onCancel = {
                            HapticUtils.tick(context)
                            onExitSession()
                        }
                    )

                    activeSession == null -> HabitPickerContent(
                        habitConfig = habitConfig,
                        isAiLoading = isAiLoading,
                        aiError = aiError,
                        onGenerateAiHabit = onGenerateAiHabit,
                        onStartPresetRoutine = onStartPresetRoutine,
                        onClearError = onClearError,
                        onOpenSettings = onOpenSettings
                    )

                    activeSession.isAllCompleted -> HabitCompletedContent(
                        session = activeSession,
                        onRestart = {
                            HapticUtils.click(context)
                            onRestartRoutine()
                        },
                        onClose = {
                            HapticUtils.tick(context)
                            onExitSession()
                        }
                    )

                    else -> {
                        val step = activeSession.steps.getOrNull(activeSession.currentStepIndex)
                        val nextStep = activeSession.steps.getOrNull(activeSession.currentStepIndex + 1)
                        if (step != null) {
                            HabitActiveStepContent(
                                session = activeSession,
                                step = step,
                                nextStepTitle = nextStep?.title,
                                isActivityPermissionGranted = isActivityPermissionGranted,
                                onStepCompleted = {
                                    HapticUtils.click(context)
                                    onAdvanceStep()
                                },
                                onExitSession = {
                                    HapticUtils.tick(context)
                                    onExitSession()
                                },
                                onRequestActivityPermission = onRequestActivityPermission
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitAiThinkingContent(
    streamStatus: HabitAiStreamStatus,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 22.dp)
            .testTag("habit_ai_thinking_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveShapeMorphLoader(
                color = MaterialTheme.colorScheme.primary,
                size = 32.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = streamStatus.phaseLabel.ifBlank { "思考中…" },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (streamStatus.streamedTitle.isNotBlank()) {
                    Text(
                        text = streamStatus.streamedTitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("habit_ai_cancel_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "キャンセル",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        if (streamStatus.loadedSources.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                streamStatus.loadedSources.forEach { source ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = source,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitPickerContent(
    habitConfig: HabitConfig,
    isAiLoading: Boolean,
    aiError: String?,
    onGenerateAiHabit: (String) -> Unit,
    onStartPresetRoutine: (String) -> Unit,
    onClearError: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var emotionText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Emotion input pill + おすすめ button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (emotionText.isEmpty()) {
                    Text(
                        text = "あなたの感情を書きましょう",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = emotionText,
                    onValueChange = {
                        emotionText = it
                        if (aiError != null) onClearError()
                    },
                    singleLine = true,
                    enabled = !isAiLoading,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (!isAiLoading) {
                                HapticUtils.click(context)
                                onGenerateAiHabit(emotionText.trim())
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_emotion_input")
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("habit_ai_recommend_button")
                    .clickable(enabled = !isAiLoading) {
                        HapticUtils.click(context)
                        onGenerateAiHabit(emotionText.trim())
                    }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "おすすめ",
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        // In-app notice indicating AI suggestions require Firebase (currently sample mode)
        Text(
            text = HabitAiRepository.FIREBASE_REQUIRED_NOTICE,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .testTag("habit_firebase_required_notice")
        )

        if (!aiError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = aiError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearError) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "エラーを閉じる",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Unlimited 2-column grid of shortcuts (emotions + fixed routines)
        val shortcuts = habitConfig.shortcuts
        if (shortcuts.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(onClick = onOpenSettings)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "設定から感情ショートカットや習慣を追加できます",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val rows = shortcuts.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEachIndexed { rowIdx, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { shortcut ->
                            HabitShortcutPill(
                                shortcut = shortcut,
                                enabled = !isAiLoading,
                                onClick = {
                                    HapticUtils.click(context)
                                    if (shortcut.kind == HabitShortcutKind.EMOTION) {
                                        val prompt = shortcut.promptHint.ifBlank { shortcut.label }
                                        emotionText = shortcut.label
                                        onGenerateAiHabit(prompt)
                                    } else {
                                        onStartPresetRoutine(shortcut.routineId)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1 && rowIdx == rows.lastIndex) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitShortcutPill(
    shortcut: HabitShortcut,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier
            .heightIn(min = 56.dp)
            .testTag("habit_shortcut_${shortcut.id}")
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Text(
                text = shortcut.label,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HabitActiveStepContent(
    session: ActiveHabitSession,
    step: HabitStep,
    nextStepTitle: String?,
    isActivityPermissionGranted: Boolean,
    onStepCompleted: () -> Unit,
    onExitSession: () -> Unit,
    onRequestActivityPermission: () -> Unit
) {
    val context = LocalContext.current
    val latestOnStepCompleted by rememberUpdatedState(onStepCompleted)
    var resetCounter by remember(step.id) { mutableIntStateOf(0) }

    // Progress tracking state per step
    var currentValue by remember(step.id, resetCounter) { mutableFloatStateOf(0f) }
    var isRunning by remember(step.id, resetCounter) {
        mutableStateOf(
            step.verificationType == HabitVerificationType.WALK_DISTANCE ||
                step.verificationType == HabitVerificationType.MOTION_RHYTHM ||
                step.verificationType == HabitVerificationType.TIMER
        )
    }
    var isHolding by remember(step.id, resetCounter) { mutableStateOf(false) }
    val completedRef = remember(step.id, resetCounter) { booleanArrayOf(false) }
    var sensorDetectedMotion by remember(step.id, resetCounter) { mutableStateOf(false) }
    var usingSensorFallback by remember(step.id, resetCounter) { mutableStateOf(false) }

    val targetFloat = step.targetValue.coerceAtLeast(1).toFloat()
    val rawProgress = when (step.verificationType) {
        HabitVerificationType.LONG_PRESS_HOLD -> currentValue.coerceIn(0f, 1f)
        else -> (currentValue / targetFloat).coerceIn(0f, 1f)
    }
    val isStepDone = rawProgress >= 0.999f
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = if (isHolding) 65 else 240),
        label = "habit_step_progress"
    )

    // Guaranteed auto-advance when progress reaches 100% (never cancel delay by flipping a key!)
    LaunchedEffect(step.id, resetCounter, isStepDone) {
        if (isStepDone && !completedRef[0]) {
            completedRef[0] = true
            isHolding = false
            isRunning = false
            delay(220L)
            latestOnStepCompleted()
        }
    }

    // 1) WALK_DISTANCE: Real step sensor (0.7m per step)
    if (step.verificationType == HabitVerificationType.WALK_DISTANCE) {
        DisposableEffect(context, step.id, resetCounter, isActivityPermissionGranted) {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val detector = sm?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
            val counter = sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            val activeSensor = detector ?: counter

            if (sm == null || activeSensor == null || !isActivityPermissionGranted) {
                usingSensorFallback = true
                onDispose {}
            } else {
                usingSensorFallback = false
                var initialCounter = -1f
                var stepCount = 0f
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
                            stepCount += event.values.firstOrNull() ?: 1f
                        } else if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
                            val total = event.values.firstOrNull() ?: return
                            if (initialCounter < 0f) initialCounter = total
                            stepCount = (total - initialCounter).coerceAtLeast(0f)
                        }
                        currentValue = (stepCount * 0.7f).coerceAtMost(targetFloat)
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sm.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_UI)
                onDispose { sm.unregisterListener(listener) }
            }
        }
    }

    // 2) MOTION_RHYTHM: Accelerometer delta detection
    if (step.verificationType == HabitVerificationType.MOTION_RHYTHM) {
        DisposableEffect(context, step.id, resetCounter) {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (accel == null) {
                usingSensorFallback = true
                onDispose {}
            } else {
                usingSensorFallback = false
                var lastMagnitude = 9.81f
                var lastMoveMs = 0L
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val x = event.values.getOrNull(0) ?: 0f
                        val y = event.values.getOrNull(1) ?: 0f
                        val z = event.values.getOrNull(2) ?: 0f
                        val mag = sqrt(x * x + y * y + z * z)
                        val delta = abs(mag - lastMagnitude)
                        lastMagnitude = mag
                        val now = System.currentTimeMillis()
                        if (delta > 1.15f) {
                            lastMoveMs = now
                            sensorDetectedMotion = true
                        } else if (now - lastMoveMs > 2500L) {
                            sensorDetectedMotion = false
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
                onDispose { sm.unregisterListener(listener) }
            }
        }
    }

    // Timer ticks for TIMER and MOTION_RHYTHM
    LaunchedEffect(step.id, resetCounter, isRunning, sensorDetectedMotion, usingSensorFallback, isStepDone) {
        if (isStepDone) return@LaunchedEffect
        if (step.verificationType == HabitVerificationType.TIMER) {
            while (isRunning && currentValue < targetFloat) {
                delay(1000L)
                currentValue = (currentValue + 1f).coerceAtMost(targetFloat)
            }
        } else if (step.verificationType == HabitVerificationType.MOTION_RHYTHM) {
            while (isRunning && currentValue < targetFloat) {
                delay(1000L)
                if (usingSensorFallback || sensorDetectedMotion) {
                    currentValue = (currentValue + 1f).coerceAtMost(targetFloat)
                }
            }
        }
    }

    // Hold-to-complete loop (1.8s) for LONG_PRESS_HOLD and fallback
    LaunchedEffect(isHolding, step.id, resetCounter, isStepDone) {
        if (isStepDone || completedRef[0]) return@LaunchedEffect
        if (isHolding) {
            val stepMs = 40L
            val holdDurationMs = 1800L
            val increment = stepMs.toFloat() / holdDurationMs.toFloat()
            val canHold = step.verificationType == HabitVerificationType.LONG_PRESS_HOLD || usingSensorFallback
            if (!canHold) return@LaunchedEffect
            var holdProgress = if (step.verificationType == HabitVerificationType.LONG_PRESS_HOLD) currentValue else 0f
            var lastPulseBucket = 0
            while (isHolding && holdProgress < 1f) {
                delay(stepMs)
                holdProgress = (holdProgress + increment).coerceAtMost(1f)
                currentValue = if (step.verificationType == HabitVerificationType.LONG_PRESS_HOLD) {
                    holdProgress
                } else {
                    holdProgress * targetFloat
                }
                val bucket = (holdProgress * 4f).toInt()
                if (bucket > lastPulseBucket && bucket < 4) {
                    lastPulseBucket = bucket
                    HapticUtils.tick(context)
                }
            }
            if (holdProgress >= 1f) {
                currentValue = if (step.verificationType == HabitVerificationType.LONG_PRESS_HOLD) 1f else targetFloat
            }
        } else if (step.verificationType == HabitVerificationType.LONG_PRESS_HOLD) {
            while (!isHolding && currentValue > 0f && !completedRef[0]) {
                delay(24L)
                currentValue = (currentValue - 0.05f).coerceAtLeast(0f)
            }
        }
    }

    val isHoldEnabled = step.verificationType == HabitVerificationType.LONG_PRESS_HOLD ||
        (step.verificationType == HabitVerificationType.WALK_DISTANCE && usingSensorFallback)

    val holdGestureModifier = if (isHoldEnabled) {
        Modifier.pointerInput(step.id, resetCounter, usingSensorFallback) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isHolding = true
                waitForUpOrCancellation()
                isHolding = false
            }
        }
    } else {
        Modifier
    }

    // Subtle pulsing indicator when more AI steps are still streaming in
    val streamPulseTransition = rememberInfiniteTransition(label = "habit_stream_pulse")
    val streamDotAlpha by streamPulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "stream_dot_alpha"
    )

    // Real sensor phase override for step-based walking/running/stairs
    val sensorPhaseOverride = if (step.verificationType == HabitVerificationType.WALK_DISTANCE &&
        !usingSensorFallback &&
        currentValue > 0f
    ) {
        (currentValue / 1.4f) % 1f
    } else {
        null
    }
    val isMotionPlaying = when (step.verificationType) {
        HabitVerificationType.WALK_DISTANCE -> isHolding || usingSensorFallback || currentValue > 0f
        HabitVerificationType.MOTION_RHYTHM -> isRunning && (sensorDetectedMotion || usingSensorFallback)
        HabitVerificationType.TIMER -> isRunning
        HabitVerificationType.LONG_PRESS_HOLD -> true
    }

    // Outer Box allows card-wide hold-to-complete while keeping × and ↻ buttons separate
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(holdGestureModifier)
            .testTag("habit_active_card_body")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Step counter (1/6) + NEXT > pill immediately to its right (matching photo!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${session.currentStepIndex + 1}/${session.steps.size}",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (session.isStreamingMore) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(streamDotAlpha)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.heightIn(min = 28.dp)
                ) {
                    Text(
                        text = when {
                            nextStepTitle != null -> "NEXT > $nextStepTitle"
                            session.isStreamingMore -> "NEXT > 生成中…"
                            else -> "LAST"
                        },
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            if (session.isFromAi) {
                Text(
                    text = HabitAiRepository.FIREBASE_REQUIRED_NOTICE,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("habit_active_firebase_notice")
                )
            }

            // Row 2: Action-only step title (left) + bold un-circled motion icon (right, directly above segmented bar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp, bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = step.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 22.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (step.verificationType == HabitVerificationType.WALK_DISTANCE && !isActivityPermissionGranted) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .clickable(onClick = onRequestActivityPermission)
                                .testTag("habit_grant_activity_permission_chip")
                        ) {
                            Text(
                                text = "歩数権限を許可",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .testTag("habit_motion_icon"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    HabitMotionIcon(
                        motionType = step.motionType,
                        tint = MaterialTheme.colorScheme.primary,
                        isPlaying = isMotionPlaying,
                        motionPhaseOverride = sensorPhaseOverride,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Row 3: Full-width segmented step bar (same color, alpha-only difference!)
            val totalSegments = session.steps.size.coerceAtLeast(1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_segmented_step_bar"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (idx in 0 until totalSegments) {
                    val segAlpha = when {
                        idx < session.currentStepIndex -> 1.0f
                        idx == session.currentStepIndex -> (0.28f + 0.72f * animatedProgress).coerceIn(0.28f, 1.0f)
                        else -> 0.28f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = segAlpha))
                    )
                }
            }

            // Row 4: Rectangular progress bar (with smooth dual-layer clipped text color transition) + × / ↻ right beside it
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val baseText = buildProgressAnnotatedLabel(
                    step = step,
                    currentValue = currentValue,
                    isRunning = isRunning,
                    isHolding = isHolding,
                    usingSensorFallback = usingSensorFallback,
                    sensorDetectedMotion = sensorDetectedMotion,
                    textColor = MaterialTheme.colorScheme.onSurface
                )
                val filledText = buildProgressAnnotatedLabel(
                    step = step,
                    currentValue = currentValue,
                    isRunning = isRunning,
                    isHolding = isHolding,
                    usingSensorFallback = usingSensorFallback,
                    sensorDetectedMotion = sensorDetectedMotion,
                    textColor = MaterialTheme.colorScheme.onPrimary
                )

                val progressToggleable = step.verificationType == HabitVerificationType.TIMER ||
                    step.verificationType == HabitVerificationType.MOTION_RHYTHM

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .testTag("habit_step_progress_bar")
                        .let { mod ->
                            if (progressToggleable) {
                                mod.clickable {
                                    HapticUtils.tick(context)
                                    isRunning = !isRunning
                                }
                            } else mod
                        },
                    contentAlignment = Alignment.CenterStart
                ) {
                    // Bottom layer: surface text on track
                    Text(
                        text = baseText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    // Top clipped layer: primary fill + onPrimary text clipped smoothly at exact progress edge!
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                val rightPx = size.width * animatedProgress.coerceIn(0f, 1f)
                                if (rightPx > 0.5f) {
                                    clipRect(right = rightPx) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                            }
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = filledText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }

                // Exit (×) & Retry (↻) buttons right beside the progress rectangle (48dp touch targets)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    IconButton(
                        onClick = onExitSession,
                        modifier = Modifier.testTag("habit_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "習慣を終了",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            HapticUtils.tick(context)
                            resetCounter += 1
                        },
                        modifier = Modifier.testTag("habit_retry_step_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "このステップをやり直す",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitCompletedContent(
    session: ActiveHabitSession,
    onRestart: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${session.routineTitle} 完了!",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "全${session.steps.size}ステップを達成しました。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp
        )
        if (session.isFromAi) {
            Text(
                text = HabitAiRepository.FIREBASE_REQUIRED_NOTICE,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("habit_completed_close_button")
                    .clickable(onClick = onClose)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Text("一覧へ戻る", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Medium)
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("habit_completed_restart_button")
                    .clickable(onClick = onRestart)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Text("もう一度", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

private fun buildProgressAnnotatedLabel(
    step: HabitStep,
    currentValue: Float,
    isRunning: Boolean,
    isHolding: Boolean,
    usingSensorFallback: Boolean,
    sensorDetectedMotion: Boolean,
    textColor: Color
) = buildAnnotatedString {
    when (step.verificationType) {
        HabitVerificationType.WALK_DISTANCE -> {
            val cur = currentValue.roundToInt().coerceIn(0, step.targetValue)
            withStyle(SpanStyle(color = textColor, fontSize = 23.sp, fontWeight = FontWeight.Medium)) {
                append("${cur}${step.unit}")
            }
            withStyle(SpanStyle(color = textColor.copy(alpha = 0.88f), fontSize = 17.sp)) {
                append("/${step.targetValue}${step.unit}")
            }
        }

        HabitVerificationType.TIMER, HabitVerificationType.MOTION_RHYTHM -> {
            val curSec = currentValue.roundToInt().coerceIn(0, step.targetValue)
            val totalSec = step.targetValue.coerceAtLeast(1)
            withStyle(SpanStyle(color = textColor, fontSize = 22.sp, fontWeight = FontWeight.Medium)) {
                append(formatMinutesSeconds(curSec))
            }
            withStyle(SpanStyle(color = textColor.copy(alpha = 0.88f), fontSize = 16.sp)) {
                append("/${formatMinutesSeconds(totalSec)}")
            }
            if (!isRunning) {
                withStyle(SpanStyle(color = textColor.copy(alpha = 0.78f), fontSize = 12.sp)) {
                    append(" 一時停止")
                }
            } else if (step.verificationType == HabitVerificationType.MOTION_RHYTHM && !usingSensorFallback && !sensorDetectedMotion) {
                withStyle(SpanStyle(color = textColor.copy(alpha = 0.78f), fontSize = 11.5.sp)) {
                    append(" 動き待ち")
                }
            }
        }

        HabitVerificationType.LONG_PRESS_HOLD -> {
            val pct = (currentValue * 100f).roundToInt().coerceIn(0, 100)
            withStyle(SpanStyle(color = textColor, fontSize = 17.sp, fontWeight = FontWeight.Medium)) {
                append(if (isHolding) "${pct}%" else "長押しで完了")
            }
        }
    }
}

private fun formatMinutesSeconds(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return String.format("%02d:%02d", m, s)
}
