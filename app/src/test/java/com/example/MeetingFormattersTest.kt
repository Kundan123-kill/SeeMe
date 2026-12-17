package com.example

import com.example.data.MeetingEntity
import com.example.util.IcsExporter
import com.example.util.MeetingFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeetingFormattersTest {
    @Test
    fun generateMeetingIdProducesTenDigits() {
        repeat(20) {
            val id = MeetingFormatters.generateMeetingId()
            assertEquals(10, id.length)
            assertTrue(id.all { it.isDigit() })
        }
    }

    @Test
    fun formatMeetingIdGroupsAs334() {
        assertEquals("482 910 3746", MeetingFormatters.formatMeetingId("4829103746"))
        assertEquals("482 910 3746", MeetingFormatters.formatMeetingId("482-910-3746"))
    }

    @Test
    fun extractMeetingIdHandlesRawGroupedAndLinks() {
        assertEquals("4829103746", MeetingFormatters.extractMeetingId("482 910 3746"))
        assertEquals("4829103746", MeetingFormatters.extractMeetingId("https://seeme.app/join/4829103746"))
        assertEquals("4829103746", MeetingFormatters.extractMeetingId("seeme://join/482-910-3746"))
        assertEquals("4829103746", MeetingFormatters.extractMeetingId("https://ksmeet.app/join/4829103746"))
        assertEquals("4829103746", MeetingFormatters.extractMeetingId("ksmeet://join/482-910-3746"))
        assertNull(MeetingFormatters.extractMeetingId("12345"))
    }

    @Test
    fun buildIcsContentIncludesRequiredVEventFields() {
        val meeting = MeetingEntity(
            id = "4829103746",
            title = "Design Review",
            description = "Walk through new mockups",
            scheduledStartMillis = 1_797_440_400_000L,
            durationMinutes = 45,
            waitingRoomEnabled = true,
            passcodeEnabled = true,
            passcode = "654321",
        )
        val ics = IcsExporter.buildIcsContent(meeting, "Kundan Sharma")
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("BEGIN:VEVENT"))
        assertTrue(ics.contains("SUMMARY:Design Review"))
        assertTrue(ics.contains("URL:seeme://join/4829103746"))
        assertTrue(ics.contains("Passcode: 654321"))
        assertTrue(ics.contains("END:VCALENDAR"))

        val icsCustom = IcsExporter.buildIcsContent(
            meeting,
            "Kundan Sharma",
            webBaseUrl = "https://meet.example.com",
        )
        assertTrue(icsCustom.contains("URL:https://meet.example.com/join/4829103746"))
    }
}
