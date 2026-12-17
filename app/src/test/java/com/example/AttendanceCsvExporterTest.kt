package com.example

import com.example.data.AttendanceRecordEntity
import com.example.util.AttendanceCsvExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceCsvExporterTest {
    @Test
    fun escapeCsvCellNeutralizesFormulaPrefixes() {
        assertEquals("'=SUM(A1:A2)", AttendanceCsvExporter.escapeCsvCell("=SUM(A1:A2)"))
        assertEquals("'+1234", AttendanceCsvExporter.escapeCsvCell("+1234"))
        assertEquals("'-cmd", AttendanceCsvExporter.escapeCsvCell("-cmd"))
        assertEquals("'@user", AttendanceCsvExporter.escapeCsvCell("@user"))
        assertEquals("'\ttab", AttendanceCsvExporter.escapeCsvCell("\ttab"))
        assertEquals("\"'\rline\"", AttendanceCsvExporter.escapeCsvCell("\rline"))
    }

    @Test
    fun escapeCsvCellQuotesRfc4180SpecialCharacters() {
        assertEquals("Plain Name", AttendanceCsvExporter.escapeCsvCell("Plain Name"))
        assertEquals("\"Sharma, Kundan\"", AttendanceCsvExporter.escapeCsvCell("Sharma, Kundan"))
        assertEquals("\"He said \"\"hi\"\"\"", AttendanceCsvExporter.escapeCsvCell("He said \"hi\""))
        assertEquals("\"Line 1\nLine 2\"", AttendanceCsvExporter.escapeCsvCell("Line 1\nLine 2"))
        assertEquals("\"'=HYPERLINK(\"\"http://x\"\",\"\"y\"\")\"", AttendanceCsvExporter.escapeCsvCell("=HYPERLINK(\"http://x\",\"y\")"))
    }

    @Test
    fun buildCsvFormatsClosedAndOpenRowsInJoinOrder() {
        val base = 1_797_440_400_000L
        val openRecord = AttendanceRecordEntity(
            id = "r2",
            meetingId = "4829103746",
            participantIdentity = "p2",
            participantName = "Aarav",
            joinedAtMillis = base + 60_000L,
            leftAtMillis = null,
            durationSeconds = 0,
        )
        val closedRecord = AttendanceRecordEntity(
            id = "r1",
            meetingId = "4829103746",
            participantIdentity = "p1",
            participantName = "=Evil, Student",
            joinedAtMillis = base,
            leftAtMillis = base + 125_000L,
            durationSeconds = 125,
        )

        val csv = AttendanceCsvExporter.buildCsv(
            meetingTitle = "Physics, Batch A",
            meetingId = "4829103746",
            records = listOf(openRecord, closedRecord),
            nowMillis = base + 180_000L,
        )
        val lines = csv.trim().lines()
        assertEquals(3, lines.size)
        assertEquals(
            "Meeting Title,Meeting ID,Participant Name,Joined At,Left At,Duration (seconds),Duration",
            lines[0],
        )
        assertTrue(lines[1].startsWith("\"Physics, Batch A\",482 910 3746,\"'=Evil, Student\","))
        assertTrue(lines[1].endsWith(",125,02:05"))
        assertTrue(lines[2].startsWith("\"Physics, Batch A\",482 910 3746,Aarav,"))
        assertTrue(lines[2].endsWith(",In call,120,02:00"))
    }
}
