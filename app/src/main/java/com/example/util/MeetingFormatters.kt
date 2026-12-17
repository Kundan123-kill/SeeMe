package com.example.util

import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object AppConfig {
    const val JOIN_BASE_URL = "https://seeme.app/join"
    const val MAX_PARTICIPANTS_GRID = 100
    val REACTION_EMOJIS = listOf("\uD83D\uDC4D", "\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDE2E", "\uD83C\uDF89", "\uD83D\uDC4F")
    val DURATION_OPTIONS = listOf(15, 30, 45, 60, 90, 120)
}

object MeetingFormatters {
    private val random = SecureRandom()

    fun generateMeetingId(): String {
        val sb = StringBuilder(10)
        sb.append(random.nextInt(9) + 1)
        repeat(9) { sb.append(random.nextInt(10)) }
        return sb.toString()
    }

    fun generatePasscode(): String {
        val sb = StringBuilder(6)
        repeat(6) { sb.append(random.nextInt(10)) }
        return sb.toString()
    }

    fun formatMeetingId(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.length != 10) return raw.trim()
        return "${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6, 10)}"
    }

    fun extractMeetingId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val match = Regex("(?:join/|join\\?id=)(\\d[\\d\\s-]{8,14})").find(trimmed)
        val candidate = match?.groupValues?.getOrNull(1) ?: trimmed
        val digits = candidate.filter { it.isDigit() }
        return digits.takeIf { it.length == 10 }
    }

    fun deepLink(meetingId: String): String = "seeme://join/${meetingId.filter { it.isDigit() }}"

    fun joinLink(meetingId: String, webBaseUrl: String = ""): String {
        val digits = meetingId.filter { it.isDigit() }
        val custom = webBaseUrl.trim().trimEnd('/')
        return if (custom.startsWith("https://") || custom.startsWith("http://")) {
            "$custom/join/$digits"
        } else {
            deepLink(digits)
        }
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
            else -> "${parts.first().first()}${parts.last().first()}".uppercase(Locale.getDefault())
        }
    }

    fun formatElapsed(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hrs = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatDuration(minutes: Int): String {
        val hrs = minutes / 60
        val rem = minutes % 60
        return when {
            hrs == 0 -> "$minutes min"
            rem == 0 -> if (hrs == 1) "1 hr" else "$hrs hr"
            else -> "${hrs}h ${rem}m"
        }
    }

    fun formatDateTime(millis: Long): String =
        SimpleDateFormat("EEE, MMM d · h:mm a", Locale.getDefault()).format(Date(millis))

    fun formatDateOnly(millis: Long): String =
        SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(Date(millis))

    fun formatShortDate(millis: Long): String =
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))

    fun formatMonthYear(millis: Long): String =
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(millis))

    fun formatTimeOnly(millis: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))

    fun formatCompactTimestamp(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when {
            isSameDay(target, now) -> formatTimeOnly(millis)
            target.get(Calendar.YEAR) == now.get(Calendar.YEAR) ->
                SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
            else -> SimpleDateFormat("MMM d, yy", Locale.getDefault()).format(Date(millis))
        }
    }

    fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    fun isSameDayMillis(aMillis: Long, bMillis: Long): Boolean {
        val a = Calendar.getInstance().apply { timeInMillis = aMillis }
        val b = Calendar.getInstance().apply { timeInMillis = bMillis }
        return isSameDay(a, b)
    }

    fun startOfDayMillis(millis: Long): Long =
        Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun buildInvitationText(
        title: String,
        meetingId: String,
        scheduledStartMillis: Long?,
        durationMinutes: Int?,
        passcode: String?,
        description: String?,
        hostName: String,
        webBaseUrl: String = "",
    ): String = buildString {
        appendLine("$hostName is inviting you to a SEEME meeting.")
        appendLine()
        appendLine("Topic: $title")
        if (scheduledStartMillis != null) {
            val dur = durationMinutes?.let { " (${formatDuration(it)})" } ?: ""
            appendLine("Time: ${formatDateTime(scheduledStartMillis)}$dur")
        }
        appendLine("Meeting ID: ${formatMeetingId(meetingId)}")
        if (!passcode.isNullOrBlank()) {
            appendLine("Passcode: $passcode")
        }
        appendLine("Open in SEEME: ${deepLink(meetingId)}")
        val custom = webBaseUrl.trim().trimEnd('/')
        if (custom.startsWith("https://") || custom.startsWith("http://")) {
            appendLine("Web link: $custom/join/${meetingId.filter { it.isDigit() }}")
        }
        if (!description.isNullOrBlank()) {
            appendLine()
            appendLine(description.trim())
        }
    }.trim()
}
