package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EventAttachment
import com.example.model.EventAttendee
import com.example.model.ScheduleEvent
import kotlin.math.abs

/**
 * Google Calendar-style rich event detail bottom sheet.
 * Each section (video meeting, location, reminders, guests, organizer, description,
 * attachments, calendar name) is rendered ONLY when populated on the event.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventDetailSheet(
    event: ScheduleEvent?,
    onDismiss: () -> Unit,
    onEditEvent: (
        eventId: String,
        title: String,
        location: String,
        description: String,
        startTime: String,
        endTime: String
    ) -> Unit = { _, _, _, _, _, _ -> }
) {
    if (event == null) return
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showEditDialog by remember(event.id) { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val dotColor = remember(event.calendarColorHex, colorScheme.primary) {
        parseEventColorHex(event.calendarColorHex) ?: colorScheme.primary
    }
    val timeSubtitle = remember(event.startTime, event.endTime) {
        formatJapaneseEventTime(event.startTime, event.endTime)
    }
    val safeConferenceUrl = remember(event.conferenceUrl) {
        val trimmed = event.conferenceUrl.trim()
        if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) trimmed else ""
    }
    val safeHtmlLink = remember(event.htmlLink) {
        val trimmed = event.htmlLink.trim()
        if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) trimmed else ""
    }
    val resolvedAttachments = remember(event.attachments, event.attachmentTitles) {
        if (event.attachments.isNotEmpty()) {
            event.attachments
        } else {
            event.attachmentTitles.map { EventAttachment(title = it) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow,
        contentColor = colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp)
                .testTag("event_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header row: color dot + title + time subtitle + edit + close icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .size(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface,
                        lineHeight = 30.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = timeSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        HapticUtils.tick(context)
                        openGoogleCalendarEventEdit(context, event, safeHtmlLink)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("edit_event_detail_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Googleカレンダーで編集",
                        tint = colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = {
                        HapticUtils.tick(context)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("close_event_detail_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "閉じる",
                        tint = colorScheme.onSurface
                    )
                }
            }

            // Video conference row (Google Meet / Zoom / Teams etc.)
            if (safeConferenceUrl.isNotBlank()) {
                val rawLabel = event.conferenceLabel
                    .trim()
                    .removeSuffix("で参加")
                    .removeSuffix("に参加")
                    .trim()
                val cleanLabel = rawLabel.ifBlank { "ビデオ会議" }
                val displayUrl = safeConferenceUrl
                    .removePrefix("https://")
                    .removePrefix("http://")
                    .trimEnd('/')
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            HapticUtils.tick(context)
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(safeConferenceUrl))
                                )
                            }
                        }
                        .padding(vertical = 4.dp)
                        .testTag("event_detail_conference"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Videocam,
                        contentDescription = "ビデオ会議",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$cleanLabel で参加",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = displayUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            HapticUtils.tick(context)
                            runCatching {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "${event.title}\n$safeConferenceUrl")
                                }
                                context.startActivity(Intent.createChooser(share, "会議リンクを共有"))
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "リンクを共有",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Location row (clickable to open directions from current location)
            if (event.location.isNotBlank()) {
                val lines = event.location.split("\n", limit = 2)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            HapticUtils.tick(context)
                            val encodedDest = Uri.encode(event.location.replace("\n", " ").trim())
                            val directionsIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$encodedDest")
                            )
                            val geoFallbackIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("geo:0,0?q=$encodedDest")
                            )
                            val opened = runCatching {
                                context.startActivity(directionsIntent)
                                true
                            }.getOrDefault(false)
                            if (!opened) {
                                runCatching { context.startActivity(geoFallbackIntent) }
                            }
                        }
                        .padding(vertical = 6.dp)
                        .testTag("event_detail_location"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = "場所",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = lines.first(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        if (lines.size > 1 && lines[1].isNotBlank()) {
                            Text(
                                text = lines[1],
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "タップして現在地からの経路を表示",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.primary.copy(alpha = 0.85f)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Outlined.Directions,
                        contentDescription = "経路案内",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Reminders row
            if (event.reminders.isNotEmpty()) {
                EventDetailInfoRow(
                    icon = Icons.Outlined.Notifications,
                    iconDescription = "通知",
                    modifier = Modifier.testTag("event_detail_reminders")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        event.reminders.forEach { rem ->
                            Text(
                                text = rem,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Guests / Attendees row
            if (event.attendees.isNotEmpty()) {
                val needsActionCount = event.attendees.count {
                    it.responseStatus == "needsAction" || it.responseStatus.isBlank()
                }
                val acceptedCount = event.attendees.count { it.responseStatus == "accepted" }
                val declinedCount = event.attendees.count { it.responseStatus == "declined" }
                val summaryLine = buildList {
                    if (acceptedCount > 0) add("参加 ${acceptedCount}人")
                    if (needsActionCount > 0) add("返答待ち ${needsActionCount}人")
                    if (declinedCount > 0) add("不参加 ${declinedCount}人")
                }.joinToString("・")

                EventDetailInfoRow(
                    icon = Icons.Outlined.Group,
                    iconDescription = "ゲスト",
                    modifier = Modifier.testTag("event_detail_attendees")
                ) {
                    Text(
                        text = "ゲスト ${event.attendees.size}人",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    if (summaryLine.isNotBlank()) {
                        Text(
                            text = summaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        event.attendees.forEach { attendee ->
                            AttendeeRow(attendee)
                        }
                    }
                }
            }

            // Organizer / Creator row
            if (event.organizerName.isNotBlank() || event.organizerEmail.isNotBlank()) {
                val creatorLabel = event.organizerName.ifBlank { event.organizerEmail }
                EventDetailInfoRow(
                    icon = Icons.Outlined.Person,
                    iconDescription = "作成者",
                    modifier = Modifier.testTag("event_detail_organizer")
                ) {
                    Text(
                        text = "作成者: $creatorLabel",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurface
                    )
                    if (event.organizerName.isNotBlank() &&
                        event.organizerEmail.isNotBlank() &&
                        event.organizerName != event.organizerEmail
                    ) {
                        Text(
                            text = event.organizerEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Description / Notes row
            if (event.description.isNotBlank()) {
                EventDetailInfoRow(
                    icon = Icons.AutoMirrored.Outlined.Notes,
                    iconDescription = "説明",
                    modifier = Modifier.testTag("event_detail_description")
                ) {
                    Text(
                        text = event.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurface.copy(alpha = 0.90f),
                        lineHeight = 22.sp
                    )
                }
            }

            // Attachment chips row (clickable to open attached Drive / web files)
            if (resolvedAttachments.isNotEmpty()) {
                EventDetailInfoRow(
                    icon = Icons.Outlined.AttachFile,
                    iconDescription = "添付ファイル",
                    modifier = Modifier.testTag("event_detail_attachments")
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        resolvedAttachments.forEach { attachment ->
                            val safeFileUrl = attachment.fileUrl.trim().takeIf {
                                it.startsWith("https://") || it.startsWith("http://")
                            }.orEmpty()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (safeFileUrl.isNotBlank()) colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
                                border = BorderStroke(
                                    1.dp,
                                    if (safeFileUrl.isNotBlank()) colorScheme.primary.copy(alpha = 0.45f) else colorScheme.outlineVariant
                                ),
                                modifier = if (safeFileUrl.isNotBlank()) {
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            HapticUtils.tick(context)
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(safeFileUrl))
                                                )
                                            }
                                        }
                                        .testTag("event_attachment_open_button")
                                } else {
                                    Modifier
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = if (safeFileUrl.isNotBlank()) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = attachment.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (safeFileUrl.isNotBlank()) colorScheme.primary else colorScheme.onSurface,
                                        fontWeight = if (safeFileUrl.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (safeFileUrl.isNotBlank()) {
                                        Icon(
                                            imageVector = Icons.Outlined.OpenInNew,
                                            contentDescription = "ファイルを開く",
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Calendar source row
            if (event.calendarName.isNotBlank()) {
                EventDetailInfoRow(
                    icon = Icons.Outlined.CalendarToday,
                    iconDescription = "カレンダー",
                    modifier = Modifier.testTag("event_detail_calendar")
                ) {
                    Text(
                        text = event.calendarName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurface
                    )
                    if (event.organizerEmail.isNotBlank() &&
                        event.calendarName != event.organizerEmail
                    ) {
                        Text(
                            text = event.organizerEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        val isAllDay = event.startTime == "00:00" && event.endTime == "00:00"
        var titleText by remember(event.id) { mutableStateOf(event.title) }
        var startText by remember(event.id) { mutableStateOf(event.startTime) }
        var endText by remember(event.id) { mutableStateOf(event.endTime) }
        var locationText by remember(event.id) { mutableStateOf(event.location) }
        var descriptionText by remember(event.id) { mutableStateOf(event.description) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = colorScheme.surfaceContainerHigh,
            titleContentColor = colorScheme.onSurface,
            textContentColor = colorScheme.onSurface,
            title = {
                Text(
                    text = "予定を編集",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = titleText,
                        onValueChange = { titleText = it },
                        label = { Text("件名") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_event_title_input")
                    )
                    if (!isAllDay) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = startText,
                                onValueChange = { startText = it },
                                label = { Text("開始 (HH:mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endText,
                                onValueChange = { endText = it },
                                label = { Text("終了 (HH:mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = locationText,
                        onValueChange = { locationText = it },
                        label = { Text("場所") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = descriptionText,
                        onValueChange = { descriptionText = it },
                        label = { Text("説明") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (safeHtmlLink.isNotBlank()) {
                        TextButton(
                            onClick = {
                                HapticUtils.tick(context)
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(safeHtmlLink))
                                    )
                                }
                            },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Googleカレンダーで開く")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        HapticUtils.tick(context)
                        onEditEvent(
                            event.id,
                            titleText,
                            locationText,
                            descriptionText,
                            startText,
                            endText
                        )
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("save_event_edit_button")
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("キャンセル", color = colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun EventDetailInfoRow(
    icon: ImageVector,
    iconDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = iconDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(21.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun AttendeeRow(attendee: EventAttendee) {
    val label = attendee.displayName.ifBlank { attendee.email }
    val initial = label.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val colorScheme = MaterialTheme.colorScheme
    val avatarPalette = listOf(
        colorScheme.primaryContainer to colorScheme.onPrimaryContainer,
        colorScheme.secondaryContainer to colorScheme.onSecondaryContainer,
        colorScheme.tertiaryContainer to colorScheme.onTertiaryContainer,
        colorScheme.surfaceContainerHighest to colorScheme.onSurfaceVariant
    )
    val (avatarBg, avatarFg) = avatarPalette[abs(label.hashCode()) % avatarPalette.size]
    val statusText = when (attendee.responseStatus) {
        "accepted" -> "参加"
        "declined" -> "不参加"
        "tentative" -> "未定"
        else -> ""
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(avatarBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                color = avatarFg,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (attendee.displayName.isNotBlank() &&
                attendee.email.isNotBlank() &&
                attendee.displayName != attendee.email
            ) {
                Text(
                    text = attendee.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (statusText.isNotBlank()) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatJapaneseEventTime(startTime: String, endTime: String): String {
    if (startTime == "00:00" && endTime == "00:00") return "今日 • 終日"
    fun toJa(hhmm: String): String {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return hhmm
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return "${h}時${String.format("%02d", m)}分"
    }
    return "今日 • ${toJa(startTime)}〜${toJa(endTime)}"
}

private fun parseEventColorHex(hex: String): Color? {
    val clean = hex.trim()
    if (clean.isBlank()) return null
    return runCatching {
        Color(android.graphics.Color.parseColor(clean))
    }.getOrNull()
}

private fun openGoogleCalendarEventEdit(
    context: android.content.Context,
    event: ScheduleEvent,
    safeHtmlLink: String
) {
    val eid = if (safeHtmlLink.isNotBlank()) {
        runCatching { Uri.parse(safeHtmlLink).getQueryParameter("eid").orEmpty() }.getOrDefault("")
    } else {
        ""
    }
    val targetUrl = when {
        eid.isNotBlank() -> "https://calendar.google.com/calendar/u/0/r/eventedit/${Uri.encode(eid)}"
        safeHtmlLink.isNotBlank() -> safeHtmlLink
        else -> "https://calendar.google.com/calendar/u/0/r/eventedit"
    }
    val uri = Uri.parse(targetUrl)
    val appIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.google.android.calendar")
    }
    val launchedApp = runCatching {
        context.startActivity(appIntent)
        true
    }.getOrDefault(false)
    if (!launchedApp) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
    }
}
