package com.example.data

import com.example.model.EventAttachment
import com.example.model.EventAttendee
import com.example.model.ScheduleEvent
import com.example.model.TimetablePeriod

data class RawCalendarEvent(
    val id: String,
    val summary: String,
    val description: String,
    val location: String,
    val startTime: String,
    val endTime: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val dayOfWeek: Int = 0, // 1=Mon..7=Sun (ISO DayOfWeek), 0=unspecified
    val isoDate: String = "", // yyyy-MM-dd
    val conferenceUrl: String = "",
    val conferenceLabel: String = "",
    val reminders: List<String> = emptyList(),
    val attendees: List<EventAttendee> = emptyList(),
    val organizerName: String = "",
    val organizerEmail: String = "",
    val attachmentTitles: List<String> = emptyList(),
    val attachments: List<EventAttachment> = emptyList(),
    val calendarId: String = "primary",
    val htmlLink: String = "",
    val calendarName: String = "",
    val calendarColorHex: String = ""
)

data class ParsedCalendarResult(
    val timetable: List<TimetablePeriod>,
    val schedule: List<ScheduleEvent>,
    val timetableDayEvents: Map<Int, List<String>> = emptyMap()
)

object TimetableParser {
    // Matches "1時間目 数学", "２時間目　国語", "3時間目:理科", "4時間目英語", "5限 体育", "６限目・音楽", etc.
    private val TIMETABLE_REGEX = Regex("""^[【\[（(]?\s*([0-9０-９]+)\s*(?:時間目|限目|限)\s*[】\]）):：・\-／/\s　]*(.+)$""")
    private val SCHOOL_EVENT_TAG_REGEX = Regex("""[【\[]\s*行事\s*[】\]]\s*(.+)$""")
    private val SUBJECT_PAREN_REGEX = Regex("""^([^\s(（]+?)\s*[（(](.+?)[）)]\s*(.*)$""")
    private val SUBJECT_SEP_REGEX = Regex("""^([^\s:：\-－—｜|／/]+?)\s*[:：\-－—｜|／/　\s]+(.+)$""")

    /**
     * Extracts the label right of "【行事】" (e.g. "【行事】終業式" -> "終業式").
     */
    fun parseBracketedEventLabel(summary: String): String? {
        val match = SCHOOL_EVENT_TAG_REGEX.find(summary.trim()) ?: return null
        val label = match.groupValues[1].trim()
        return label.takeIf { it.isNotBlank() }
    }

    fun parseTitle(summary: String): Pair<Int, String>? {
        val trimmed = summary.trim()
        val match = TIMETABLE_REGEX.matchEntire(trimmed) ?: return null
        val normalizedDigits = buildString {
            for (ch in match.groupValues[1]) {
                if (ch in '０'..'９') {
                    append(('0'.code + (ch.code - '０'.code)).toChar())
                } else {
                    append(ch)
                }
            }
        }
        val period = normalizedDigits.toIntOrNull() ?: return null
        if (period <= 0 || period > 20) return null
        val subject = match.groupValues[2].trim()
        if (subject.isEmpty()) return null
        return period to subject
    }

    /**
     * Splits a raw timetable subject text such as "数学 プリント提出" or "英語（301教室）"
     * into (subject, summaryDetail) so extra details appear cleanly to the right of the subject.
     */
    internal fun splitSubjectAndDetail(rawSubject: String): Pair<String, String> {
        val trimmed = rawSubject.trim()
        val parenMatch = SUBJECT_PAREN_REGEX.matchEntire(trimmed)
        if (parenMatch != null) {
            val base = parenMatch.groupValues[1].trim()
            val inside = parenMatch.groupValues[2].trim()
            val tail = parenMatch.groupValues[3].trim()
            val detail = listOf(inside, tail).filter { it.isNotBlank() }.joinToString(" ")
            if (base.isNotBlank()) return base to detail
        }
        val sepMatch = SUBJECT_SEP_REGEX.matchEntire(trimmed)
        if (sepMatch != null) {
            val base = sepMatch.groupValues[1].trim()
            val extra = sepMatch.groupValues[2].trim()
            if (base.isNotBlank() && extra.isNotBlank()) return base to extra
        }
        return trimmed to ""
    }

    /**
     * Partitions raw Google Calendar events so that "〇時間目 〇〇" events go
     * EXCLUSIVELY into [ParsedCalendarResult.timetable] (preserving description and summary detail),
     * and are NEVER included in [ParsedCalendarResult.schedule].
     * When [todayIsoDate] is non-blank, [ParsedCalendarResult.schedule] keeps only events matching today.
     */
    fun partitionEvents(
        rawEvents: List<RawCalendarEvent>,
        todayIsoDate: String = ""
    ): ParsedCalendarResult {
        val timetable = mutableListOf<TimetablePeriod>()
        val schedule = mutableListOf<ScheduleEvent>()
        val dayEvents = linkedMapOf<Int, MutableList<String>>()

        for (event in rawEvents) {
            val parsed = parseTitle(event.summary)
            if (parsed != null) {
                val (subject, summaryDetail) = splitSubjectAndDetail(parsed.second)
                val combinedDetail = listOf(summaryDetail, event.description.trim())
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" ・ ")
                timetable.add(
                    TimetablePeriod(
                        id = event.id,
                        period = parsed.first,
                        subject = subject,
                        detail = combinedDetail,
                        startTime = event.startTime,
                        endTime = event.endTime,
                        dayOfWeek = event.dayOfWeek
                    )
                )
            } else {
                val eventLabel = parseBracketedEventLabel(event.summary)
                if (eventLabel != null && event.dayOfWeek in 1..5) {
                    val list = dayEvents.getOrPut(event.dayOfWeek) { mutableListOf() }
                    if (eventLabel !in list) list.add(eventLabel)
                }
                val isTodayOrUnspecified = todayIsoDate.isBlank() ||
                    event.isoDate.isBlank() ||
                    event.isoDate == todayIsoDate
                if (isTodayOrUnspecified) {
                    val resolvedAttachments = if (event.attachments.isNotEmpty()) {
                        event.attachments
                    } else {
                        event.attachmentTitles.map { EventAttachment(title = it) }
                    }
                    schedule.add(
                        ScheduleEvent(
                            id = event.id,
                            title = event.summary.ifBlank { "(無題)" },
                            startTime = event.startTime,
                            endTime = event.endTime,
                            startMinutes = event.startMinutes,
                            endMinutes = when {
                                event.endMinutes > event.startMinutes -> event.endMinutes
                                event.startTime == "00:00" && event.endTime == "00:00" -> event.endMinutes
                                else -> event.startMinutes + 10
                            },
                            description = event.description.trim(),
                            location = event.location.trim(),
                            hasNotes = event.description.isNotBlank(),
                            hasLocation = event.location.isNotBlank(),
                            conferenceUrl = event.conferenceUrl,
                            conferenceLabel = event.conferenceLabel,
                            reminders = event.reminders,
                            attendees = event.attendees,
                            organizerName = event.organizerName,
                            organizerEmail = event.organizerEmail,
                            attachmentTitles = event.attachmentTitles,
                            attachments = resolvedAttachments,
                            calendarId = event.calendarId.ifBlank { "primary" },
                            htmlLink = event.htmlLink,
                            isoDate = event.isoDate,
                            calendarName = event.calendarName,
                            calendarColorHex = event.calendarColorHex
                        )
                    )
                }
            }
        }

        return ParsedCalendarResult(
            timetable = timetable.sortedWith(compareBy<TimetablePeriod> { it.dayOfWeek }.thenBy { it.period }),
            schedule = schedule.sortedBy { it.startMinutes },
            timetableDayEvents = dayEvents.mapValues { it.value.toList() }
        )
    }
}
