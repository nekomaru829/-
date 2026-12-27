package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HabitAiRepository
import com.example.data.formatReflectionKeepTitle
import com.example.model.DailyReflectionState
import com.example.model.ReflectionMood
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Active window for the nightly reflection card: 22:00 through 04:59 (minimum until 05:00).
 */
fun isReflectionWindowActive(hourOfDay: Int): Boolean = hourOfDay >= 22 || hourOfDay < 5

/**
 * Returns the logical date the reflection belongs to: after midnight (00:00..04:59),
 * it still refers to yesterday's date.
 */
fun resolveReflectionDate(now: ZonedDateTime): LocalDate =
    if (now.hour < 5) now.toLocalDate().minusDays(1) else now.toLocalDate()

@Composable
fun DailyReflectionSection(
    reflection: DailyReflectionState,
    currentMinutesOfDay: Int,
    logicalReflectionDate: LocalDate,
    isGenerating: Boolean,
    statusText: String,
    errorMessage: String?,
    cardColor: Color,
    onUpdateDraft: (
        mood: ReflectionMood,
        doneNote: String,
        undoneNote: String,
        tomorrowGoalsInput: String
    ) -> Unit,
    onGenerateReflection: () -> Unit,
    onMarkExportedToKeep: () -> Unit,
    onDismissForTonight: () -> Unit,
    onReopenForTonight: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentHour = (currentMinutesOfDay / 60).coerceIn(0, 23)
    if (!isReflectionWindowActive(currentHour)) {
        return
    }

    val context = LocalContext.current
    val expectedTitle = formatReflectionKeepTitle(logicalReflectionDate)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_reflection_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PillSectionHeader(
            title = "今日の振り返り",
            trailingBadge = "22:00〜5:00"
        )

        if (reflection.isBedtimeDismissed) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        HapticUtils.click(context)
                        onReopenForTonight()
                    }
                    .testTag("reflection_reopen_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = "振り返りをもう一度開く",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "振り返りをもう一度開く",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            return@Column
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = cardColor,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "タイトル: $expectedTitle",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = "夜の振り返り",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Mood chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "今日の気分",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReflectionMood.entries.forEach { mood ->
                            val selected = reflection.mood == mood
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                border = if (selected) {
                                    null
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        HapticUtils.click(context)
                                        onUpdateDraft(
                                            mood,
                                            reflection.doneNote,
                                            reflection.undoneNote,
                                            reflection.tomorrowGoalsInput
                                        )
                                    }
                                    .testTag("reflection_mood_${mood.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mood.label,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        fontSize = 13.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                val textFieldColors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = reflection.doneNote,
                    onValueChange = {
                        onUpdateDraft(reflection.mood, it, reflection.undoneNote, reflection.tomorrowGoalsInput)
                    },
                    label = { Text("できたこと・気づき") },
                    placeholder = { Text("今日よかったことをひとこと") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = textFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_done_input")
                )

                OutlinedTextField(
                    value = reflection.undoneNote,
                    onValueChange = {
                        onUpdateDraft(reflection.mood, reflection.doneNote, it, reflection.tomorrowGoalsInput)
                    },
                    label = { Text("今日できなかったこと") },
                    placeholder = { Text("残ったことや明日へ回すこと") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = textFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_undone_input")
                )

                OutlinedTextField(
                    value = reflection.tomorrowGoalsInput,
                    onValueChange = {
                        onUpdateDraft(reflection.mood, reflection.doneNote, reflection.undoneNote, it)
                    },
                    label = { Text("明日の目標（1行に1つ）") },
                    placeholder = { Text("例:\nレポートを仕上げる\n30分歩く") },
                    supportingText = {
                        Text("出力すると「今日の目標」カードに6:30までにAIが並べて配置します")
                    },
                    minLines = 2,
                    maxLines = 6,
                    shape = RoundedCornerShape(16.dp),
                    colors = textFieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reflection_tomorrow_goals_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        HapticUtils.click(context)
                        onGenerateReflection()
                    },
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("reflection_generate_button")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusText.ifBlank { "データ読み込み中…" },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "データを読み込んで振り返りを出力",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (reflection.generatedSummary.isNotBlank()) {
                    val outputTitle = reflection.generatedTitle.ifBlank { expectedTitle }
                    val outputBody = reflection.generatedKeepBody.ifBlank { reflection.generatedSummary }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reflection_output_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = outputTitle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (reflection.generatedAtLabel.isNotBlank()) {
                                    Text(
                                        text = reflection.generatedAtLabel,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }

                            if (reflection.loadedSources.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    reflection.loadedSources.forEach { src ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = src,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = reflection.generatedSummary,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp
                            )

                            Text(
                                text = HabitAiRepository.FIREBASE_REQUIRED_NOTICE,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Button(
                                onClick = {
                                    HapticUtils.click(context)
                                    shareReflectionToKeep(context, outputTitle, outputBody)
                                    onMarkExportedToKeep()
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("reflection_export_keep_button")
                            ) {
                                Icon(
                                    imageVector = if (reflection.exportedToKeep) Icons.Outlined.Check else Icons.Outlined.Share,
                                    contentDescription = "Google Keepに保存",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (reflection.exportedToKeep) {
                                        "Keepメモへ送信済み（もう一度送る）"
                                    } else {
                                        "Keepメモに保存"
                                    },
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "※ 個人用GoogleアカウントではKeep APIが使えないため、クリップボードコピー＋Keep共有シートで保存します。",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        HapticUtils.click(context)
                        onDismissForTonight()
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("reflection_bedtime_dismiss_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bedtime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "今日はもう寝る（閉じる）",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

private fun shareReflectionToKeep(context: Context, title: String, body: String) {
    val fullCopy = "$title\n\n$body"
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(title, fullCopy))

    val keepIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, body)
        setPackage("com.google.android.keep")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    val pm = context.packageManager
    val canOpenKeep = keepIntent.resolveActivity(pm) != null
    if (canOpenKeep) {
        runCatching {
            context.startActivity(keepIntent)
        }.onSuccess {
            Toast.makeText(context, "クリップボードにコピーし、Keepを開きました", Toast.LENGTH_SHORT).show()
        }.onFailure {
            openGenericShareChooser(context, title, body)
        }
    } else {
        openGenericShareChooser(context, title, body)
    }
}

private fun openGenericShareChooser(context: Context, title: String, body: String) {
    val genericIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    val chooser = Intent.createChooser(genericIntent, "メモアプリで保存").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(chooser)
        Toast.makeText(context, "Keepが見つからないため共有シートを開きました（コピー済み）", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "クリップボードにコピーしました", Toast.LENGTH_SHORT).show()
    }
}
