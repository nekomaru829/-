package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HabitAiRepository
import com.example.data.ScreenTimeHelper
import com.example.model.HabitConfig
import com.example.model.HabitContextConfig
import com.example.model.HabitMotionType
import com.example.model.HabitRoutine
import com.example.model.HabitShortcut
import com.example.model.HabitShortcutKind
import com.example.model.HabitStep
import com.example.model.HabitVerificationType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitSettingsSheet(
    habitConfig: HabitConfig,
    todayScreenTimeMinutes: Int?,
    onSaveConfig: ((HabitConfig) -> HabitConfig) -> Unit,
    onSuggestStepWithAi: suspend (String) -> Result<HabitStep> = {
        Result.failure(IllegalStateException("AI設定は現在利用できません。"))
    },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasUsageAccess = remember(todayScreenTimeMinutes) { ScreenTimeHelper.hasUsageAccess(context) }

    var activeTab by remember { mutableIntStateOf(0) } // 0=ショートカット, 1=固定習慣, 2=AI参照データ

    // Shortcut draft state
    var newShortcutLabel by remember { mutableStateOf("") }
    var newShortcutHint by remember { mutableStateOf("") }
    var newShortcutKind by remember { mutableStateOf(HabitShortcutKind.EMOTION) }
    var selectedRoutineForShortcut by remember(habitConfig.routines) {
        mutableStateOf(habitConfig.routines.firstOrNull()?.id.orEmpty())
    }

    // Routine draft state
    var newRoutineTitle by remember { mutableStateOf("") }
    var expandedRoutineId by remember { mutableStateOf(habitConfig.routines.firstOrNull()?.id) }

    // Step draft state
    var newStepAiPrompt by remember { mutableStateOf("") }
    var isSuggestingStep by remember { mutableStateOf(false) }
    var stepAiError by remember { mutableStateOf<String?>(null) }
    var newStepTitle by remember { mutableStateOf("") }
    var newStepMotion by remember { mutableStateOf(HabitMotionType.BRUSH_TEETH) }
    var newStepVerif by remember { mutableStateOf(HabitVerificationType.MOTION_RHYTHM) }
    var newStepTarget by remember { mutableStateOf("60") }
    var newStepUnit by remember { mutableStateOf("秒") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.testTag("habit_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "習慣・AI設定",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Tab selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ボタン一覧", "固定の習慣", "AIデータ参照").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("habit_settings_tab_$idx")
                    )
                }
            }

            when (activeTab) {
                0 -> {
                    Text(
                        text = "感情ショートカットや固定習慣ボタンを好きな数だけ追加・削除できます。",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    habitConfig.shortcuts.forEach { shortcut ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = shortcut.label,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    val sub = if (shortcut.kind == HabitShortcutKind.EMOTION) {
                                        "感情 → AI: ${shortcut.promptHint.ifBlank { shortcut.label }}"
                                    } else {
                                        val rTitle = habitConfig.routines.firstOrNull { it.id == shortcut.routineId }?.title ?: "習慣"
                                        "固定習慣 → $rTitle"
                                    }
                                    Text(
                                        text = sub,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onSaveConfig { cfg ->
                                            cfg.copy(shortcuts = cfg.shortcuts.filterNot { it.id == shortcut.id })
                                        }
                                    },
                                    modifier = Modifier.testTag("delete_shortcut_${shortcut.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "${shortcut.label}を削除",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = "新しいボタンを追加",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val warmChipColors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = newShortcutKind == HabitShortcutKind.EMOTION,
                            onClick = { newShortcutKind = HabitShortcutKind.EMOTION },
                            label = { Text("感情(AI)") },
                            colors = warmChipColors
                        )
                        FilterChip(
                            selected = newShortcutKind == HabitShortcutKind.ROUTINE,
                            onClick = { newShortcutKind = HabitShortcutKind.ROUTINE },
                            label = { Text("固定習慣") },
                            colors = warmChipColors
                        )
                    }

                    OutlinedTextField(
                        value = newShortcutLabel,
                        onValueChange = { newShortcutLabel = it },
                        label = { Text("表示名（例: 集中したい, 夜の習慣）") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_shortcut_label_input")
                    )

                    if (newShortcutKind == HabitShortcutKind.EMOTION) {
                        OutlinedTextField(
                            value = newShortcutHint,
                            onValueChange = { newShortcutHint = it },
                            label = { Text("AIに伝える補足（空欄なら表示名を使用）") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (habitConfig.routines.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            habitConfig.routines.forEach { r ->
                                FilterChip(
                                    selected = selectedRoutineForShortcut == r.id,
                                    onClick = { selectedRoutineForShortcut = r.id },
                                    label = { Text(r.title) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        labelColor = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("add_shortcut_button")
                            .clickable {
                                val cleanLabel = newShortcutLabel.trim()
                                if (cleanLabel.isEmpty()) return@clickable
                                val targetRoutineId = selectedRoutineForShortcut
                                    .ifBlank { habitConfig.routines.firstOrNull()?.id.orEmpty() }
                                if (newShortcutKind == HabitShortcutKind.ROUTINE && targetRoutineId.isEmpty()) return@clickable
                                val item = HabitShortcut(
                                    id = "sc_${System.currentTimeMillis()}",
                                    label = cleanLabel,
                                    kind = newShortcutKind,
                                    promptHint = newShortcutHint.trim(),
                                    routineId = if (newShortcutKind == HabitShortcutKind.ROUTINE) targetRoutineId else ""
                                )
                                onSaveConfig { cfg -> cfg.copy(shortcuts = cfg.shortcuts + item) }
                                newShortcutLabel = ""
                                newShortcutHint = ""
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ボタンを追加", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                1 -> {
                    Text(
                        text = "固定の習慣ルーティンと各ステップのモーション・判定方式を自由に作成できます。",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newRoutineTitle,
                            onValueChange = { newRoutineTitle = it },
                            label = { Text("新しい習慣名（例: 夜の習慣）") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_routine_title_input")
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_routine_button")
                                .clickable {
                                    val clean = newRoutineTitle.trim()
                                    if (clean.isEmpty()) return@clickable
                                    val newId = "rt_${System.currentTimeMillis()}"
                                    val newRoutine = HabitRoutine(id = newId, title = clean, steps = emptyList())
                                    onSaveConfig { cfg ->
                                        cfg.copy(
                                            routines = cfg.routines + newRoutine,
                                            shortcuts = cfg.shortcuts + HabitShortcut(
                                                id = "sc_$newId",
                                                label = clean,
                                                kind = HabitShortcutKind.ROUTINE,
                                                routineId = newId
                                            )
                                        )
                                    }
                                    expandedRoutineId = newId
                                    newRoutineTitle = ""
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                Text("追加", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    habitConfig.routines.forEach { routine ->
                        val isExpanded = expandedRoutineId == routine.id
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedRoutineId = if (isExpanded) null else routine.id
                                        },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = routine.title,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            text = "${routine.steps.size}ステップ（タップで編集）",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 12.sp
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onSaveConfig { cfg ->
                                                cfg.copy(
                                                    routines = cfg.routines.filterNot { it.id == routine.id },
                                                    shortcuts = cfg.shortcuts.filterNot {
                                                        it.kind == HabitShortcutKind.ROUTINE && it.routineId == routine.id
                                                    }
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "習慣を削除", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }

                                if (isExpanded) {
                                    routine.steps.forEachIndexed { idx, step ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                HabitMotionIcon(
                                                    motionType = step.motionType,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    isPlaying = false,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${idx + 1}. ${step.title}",
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = "${step.motionType.displayLabel} / ${step.verificationType.displayLabel} (${step.targetValue}${step.unit})",
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontSize = 11.5.sp
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        onSaveConfig { cfg ->
                                                            cfg.copy(
                                                                routines = cfg.routines.map { r ->
                                                                    if (r.id == routine.id) {
                                                                        r.copy(steps = r.steps.filterNot { it.id == step.id })
                                                                    } else r
                                                                }
                                                            )
                                                        }
                                                    }
                                                ) {
                                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "ステップを削除", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    val warmFieldColors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val warmChipColors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        labelColor = MaterialTheme.colorScheme.onSurface
                                    )
                                    var selectedMotionCategory by remember { mutableStateOf<com.example.model.HabitMotionCategory?>(null) }
                                    Text("ステップを追加", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)

                                    // Natural-language AI auto-config box
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "文章で入力してAIに自動設定させる",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = HabitAiRepository.FIREBASE_REQUIRED_NOTICE,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.testTag("habit_settings_firebase_notice")
                                            )
                                            OutlinedTextField(
                                                value = newStepAiPrompt,
                                                onValueChange = {
                                                    newStepAiPrompt = it
                                                    stepAiError = null
                                                },
                                                placeholder = {
                                                    Text("例: 寝る前にスマホを机に置いて1分深呼吸", fontSize = 12.5.sp)
                                                },
                                                maxLines = 2,
                                                colors = warmFieldColors,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("ai_step_description_input")
                                            )
                                            if (!stepAiError.isNullOrBlank()) {
                                                Text(
                                                    text = stepAiError.orEmpty(),
                                                    fontSize = 11.5.sp,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clickable(enabled = !isSuggestingStep && newStepAiPrompt.isNotBlank()) {
                                                        val promptText = newStepAiPrompt.trim()
                                                        if (promptText.isEmpty()) return@clickable
                                                        HapticUtils.click(context)
                                                        isSuggestingStep = true
                                                        stepAiError = null
                                                        coroutineScope.launch {
                                                            val res = onSuggestStepWithAi(promptText)
                                                            isSuggestingStep = false
                                                            res.onSuccess { suggested ->
                                                                newStepTitle = suggested.title
                                                                newStepMotion = suggested.motionType
                                                                selectedMotionCategory = suggested.motionType.category
                                                                newStepVerif = suggested.verificationType
                                                                newStepTarget = suggested.targetValue.toString()
                                                                newStepUnit = suggested.unit
                                                            }.onFailure { err ->
                                                                stepAiError = err.message ?: "AI設定を取得できませんでした。"
                                                            }
                                                        }
                                                    }
                                                    .testTag("ai_step_suggest_button")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (isSuggestingStep) {
                                                        CircularProgressIndicator(
                                                            color = MaterialTheme.colorScheme.onPrimary,
                                                            strokeWidth = 2.dp,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Text("AIが設定中...", color = MaterialTheme.colorScheme.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                                    } else {
                                                        Text("AIで設定を決める", color = MaterialTheme.colorScheme.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Live preview of chosen pictogram + title
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.size(50.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(7.dp)) {
                                                HabitMotionIcon(
                                                    motionType = newStepMotion,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    isPlaying = true,
                                                    modifier = Modifier.size(34.dp)
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = newStepTitle,
                                            onValueChange = { newStepTitle = it },
                                            label = { Text("行動タイトル（例: 歯磨きする）") },
                                            singleLine = true,
                                            colors = warmFieldColors,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Text("モーション", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = selectedMotionCategory == null,
                                            onClick = { selectedMotionCategory = null },
                                            label = { Text("すべて", fontSize = 11.5.sp) },
                                            colors = warmChipColors
                                        )
                                        com.example.model.HabitMotionCategory.entries.forEach { cat ->
                                            FilterChip(
                                                selected = selectedMotionCategory == cat,
                                                onClick = { selectedMotionCategory = cat },
                                                label = { Text(cat.label, fontSize = 11.5.sp) },
                                                colors = warmChipColors
                                            )
                                        }
                                    }
                                    val filteredMotions = remember(selectedMotionCategory) {
                                        if (selectedMotionCategory == null) HabitMotionType.entries
                                        else HabitMotionType.entries.filter { it.category == selectedMotionCategory }
                                    }
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        filteredMotions.forEach { motion ->
                                            FilterChip(
                                                selected = newStepMotion == motion,
                                                onClick = {
                                                    newStepMotion = motion
                                                    newStepVerif = motion.defaultVerification
                                                    when (motion.defaultVerification) {
                                                        HabitVerificationType.WALK_DISTANCE -> { newStepTarget = "100"; newStepUnit = "m" }
                                                        HabitVerificationType.TIMER, HabitVerificationType.MOTION_RHYTHM -> { newStepTarget = "60"; newStepUnit = "秒" }
                                                        HabitVerificationType.LONG_PRESS_HOLD -> { newStepTarget = "1"; newStepUnit = "回" }
                                                    }
                                                },
                                                label = { Text(motion.displayLabel, fontSize = 12.sp) },
                                                colors = warmChipColors
                                            )
                                        }
                                    }
                                    Text("完了判定（カメラ不要）", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        HabitVerificationType.entries.forEach { v ->
                                            FilterChip(
                                                selected = newStepVerif == v,
                                                onClick = { newStepVerif = v },
                                                label = { Text(v.displayLabel, fontSize = 12.sp) },
                                                colors = warmChipColors
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = newStepTarget,
                                            onValueChange = { newStepTarget = it.filter(Char::isDigit) },
                                            label = { Text("目標値") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            colors = warmFieldColors,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = newStepUnit,
                                            onValueChange = { newStepUnit = it },
                                            label = { Text("単位") },
                                            singleLine = true,
                                            colors = warmFieldColors,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable {
                                                val title = newStepTitle.trim()
                                                if (title.isEmpty()) return@clickable
                                                val target = (newStepTarget.toIntOrNull() ?: 60).coerceAtLeast(1)
                                                val step = HabitStep(
                                                    id = "st_${System.currentTimeMillis()}",
                                                    title = title,
                                                    motionType = newStepMotion,
                                                    verificationType = newStepVerif,
                                                    targetValue = target,
                                                    unit = newStepUnit.trim().ifBlank { "回" }
                                                )
                                                onSaveConfig { cfg ->
                                                    cfg.copy(
                                                        routines = cfg.routines.map { r ->
                                                            if (r.id == routine.id) r.copy(steps = r.steps + step) else r
                                                        }
                                                    )
                                                }
                                                newStepTitle = ""
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                            Text("この習慣にステップを追加", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val ctx = habitConfig.contextConfig
                    Text(
                        text = "AIに読み込ませるデータの種類と詳しさを選べます。",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ContextToggleRow(
                        label = "天気・気温・予報",
                        checked = ctx.includeWeather,
                        tag = "habit_ctx_weather",
                        onToggle = { updateContext(onSaveConfig) { it.copy(includeWeather = !it.includeWeather) } }
                    )
                    ContextToggleRow(
                        label = "時間割",
                        checked = ctx.includeTimetable,
                        tag = "habit_ctx_timetable",
                        onToggle = { updateContext(onSaveConfig) { it.copy(includeTimetable = !it.includeTimetable) } }
                    )
                    ContextToggleRow(
                        label = "予定・タスク",
                        checked = ctx.includeScheduleAndTasks,
                        tag = "habit_ctx_schedule",
                        onToggle = { updateContext(onSaveConfig) { it.copy(includeScheduleAndTasks = !it.includeScheduleAndTasks) } }
                    )
                    ContextToggleRow(
                        label = "アクティビティ・睡眠",
                        checked = ctx.includeActivity,
                        tag = "habit_ctx_activity",
                        onToggle = { updateContext(onSaveConfig) { it.copy(includeActivity = !it.includeActivity) } }
                    )
                    ContextToggleRow(
                        label = "スクリーンタイム",
                        checked = ctx.includeScreenTime,
                        tag = "habit_ctx_screen_time",
                        onToggle = { updateContext(onSaveConfig) { it.copy(includeScreenTime = !it.includeScreenTime) } }
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (hasUsageAccess) {
                                    val mins = todayScreenTimeMinutes ?: 0
                                    "本日のスクリーンタイム: ${mins / 60}時間${mins % 60}分"
                                } else {
                                    "スクリーンタイムを読み込むには端末設定で「使用状況へのアクセス」を許可してください。"
                                },
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("open_usage_access_settings_button")
                                    .clickable { ScreenTimeHelper.openUsageAccessSettings(context) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Outlined.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (hasUsageAccess) "使用状況アクセス設定を開く" else "使用状況アクセスを許可",
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Text("データの読み込み度", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "最小", 1 to "標準", 2 to "詳細").forEach { (level, label) ->
                            FilterChip(
                                selected = ctx.detailLevel == level,
                                onClick = { updateContext(onSaveConfig) { it.copy(detailLevel = level) } },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.testTag("habit_detail_level_$level")
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun updateContext(
    onSaveConfig: ((HabitConfig) -> HabitConfig) -> Unit,
    transform: (HabitContextConfig) -> HabitContextConfig
) {
    onSaveConfig { cfg -> cfg.copy(contextConfig = transform(cfg.contextConfig)) }
}

@Composable
private fun ContextToggleRow(
    label: String,
    checked: Boolean,
    tag: String,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
        }
    }
}
