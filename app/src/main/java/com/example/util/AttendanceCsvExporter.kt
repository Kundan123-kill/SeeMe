package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.AttendanceRecordEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AttendanceCsvExporter {
    fun escapeCsvCell(raw: String): String {
        val neutralized = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        val needsQuotes = neutralized.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) {
            "\"${neutralized.replace("\"", "\"\"")}\""
        } else {
            neutralized
        }
    }

    fun buildCsv(
        meetingTitle: String,
        meetingId: String,
        records: List<AttendanceRecordEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        return buildString {
            appendLine("Meeting Title,Meeting ID,Participant Name,Joined At,Left At,Duration (seconds),Duration")
            for (record in records.sortedBy { it.joinedAtMillis }) {
                val joined = fmt.format(Date(record.joinedAtMillis))
                val left = record.leftAtMillis?.let { fmt.format(Date(it)) } ?: "In call"
                val seconds = record.leftAtMillis?.let { record.durationSeconds }
                    ?: HostPacketGuard.computeAttendanceDurationSeconds(record.joinedAtMillis, nowMillis)
                val formattedDur = MeetingFormatters.formatElapsed(seconds.toLong())
                appendLine(
                    listOf(
                        meetingTitle.ifBlank { "SEEME meeting" },
                        MeetingFormatters.formatMeetingId(meetingId),
                        record.participantName,
                        joined,
                        left,
                        seconds.toString(),
                        formattedDur,
                    ).joinToString(",") { escapeCsvCell(it) },
                )
            }
        }
    }

    fun exportAndShare(
        context: Context,
        meetingTitle: String,
        meetingId: String,
        records: List<AttendanceRecordEntity>,
    ): Boolean = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeId = meetingId.filter { it.isLetterOrDigit() }.ifBlank { "meeting" }
        val file = File(dir, "attendance_$safeId.csv")
        file.writeText(buildCsv(meetingTitle, meetingId, records), Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Attendance - ${meetingTitle.ifBlank { "SEEME meeting" }}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Export attendance CSV").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)
}
