package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.MeetingEntity
import com.example.livekit.LiveKitConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object IcsExporter {
    fun buildIcsContent(
        meeting: MeetingEntity,
        hostName: String,
        webBaseUrl: String = "",
    ): String {
        val utc = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val now = utc.format(Date())
        val start = utc.format(Date(meeting.scheduledStartMillis))
        val end = utc.format(Date(meeting.scheduledStartMillis + meeting.durationMinutes * 60_000L))
        val link = MeetingFormatters.joinLink(meeting.id, webBaseUrl = webBaseUrl)
        val desc = buildString {
            if (meeting.description.isNotBlank()) {
                append(meeting.description.trim())
                append("\n\n")
            }
            append("Hosted by $hostName on SEEME\n")
            append("Meeting ID: ${MeetingFormatters.formatMeetingId(meeting.id)}\n")
            if (meeting.passcodeEnabled && meeting.passcode.isNotBlank()) {
                append("Passcode: ${meeting.passcode}\n")
            }
            append("Join link: $link")
        }
        return listOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//Kundan Sharma//SEEME//EN",
            "CALSCALE:GREGORIAN",
            "METHOD:PUBLISH",
            "BEGIN:VEVENT",
            "UID:seeme-${meeting.id}@seeme.app",
            "DTSTAMP:$now",
            "DTSTART:$start",
            "DTEND:$end",
            "SUMMARY:${escapeIcs(meeting.title)}",
            "DESCRIPTION:${escapeIcs(desc)}",
            "LOCATION:${escapeIcs(link)}",
            "URL:${escapeIcs(link)}",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n") + "\r\n"
    }

    fun exportAndShare(context: Context, meeting: MeetingEntity, hostName: String): Boolean =
        runCatching {
            val dir = File(context.cacheDir, "calendar").apply { mkdirs() }
            val file = File(dir, "seeme-${meeting.id}.ics")
            file.writeText(
                buildIcsContent(meeting, hostName, webBaseUrl = LiveKitConfig.joinBaseUrl),
                Charsets.UTF_8,
            )
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/calendar")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/calendar"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, meeting.title)
                clipData = ClipData.newRawUri("Calendar invite", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = if (viewIntent.resolveActivity(context.packageManager) != null) {
                Intent.createChooser(viewIntent, "Add to calendar").apply {
                    putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(shareIntent))
                }
            } else {
                Intent.createChooser(shareIntent, "Export calendar invite (.ics)")
            }
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)

    private fun escapeIcs(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
}
