package com.example

import com.example.util.HostPacketGuard
import com.example.util.WbPoint
import com.example.util.WbStroke
import com.example.util.WhiteboardCodec
import com.example.util.WhiteboardDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostPacketGuardTest {
    @Test
    fun parseIsHostMetadataRequiresStrictBooleanJsonField() {
        assertTrue(HostPacketGuard.parseIsHostMetadata("""{"isHost":true}"""))
        assertTrue(HostPacketGuard.parseIsHostMetadata("""  {"role":"host","isHost":true}  """))
        assertFalse(HostPacketGuard.parseIsHostMetadata(null))
        assertFalse(HostPacketGuard.parseIsHostMetadata(""))
        assertFalse(HostPacketGuard.parseIsHostMetadata("not-json"))
        assertFalse(HostPacketGuard.parseIsHostMetadata("""{"isHost":false}"""))
        assertFalse(HostPacketGuard.parseIsHostMetadata("""{"isHost":"true"}"""))
        assertFalse(HostPacketGuard.parseIsHostMetadata("""{"isHost":1}"""))
        assertFalse(HostPacketGuard.parseIsHostMetadata("""{"name":"{\"isHost\":true}"}"""))
        assertFalse(HostPacketGuard.parseIsHostMetadata("""["isHost",true]"""))
    }

    @Test
    fun isAuthorizedHostSenderRejectsSpoofedBlankAndLocalSenders() {
        val hosts = setOf("host-1", "cohost-2")
        assertTrue(HostPacketGuard.isAuthorizedHostSender("host-1", hosts, "student-9"))
        assertTrue(HostPacketGuard.isAuthorizedHostSender(" cohost-2 ", hosts, null))
        assertFalse(HostPacketGuard.isAuthorizedHostSender("student-3", hosts, "student-9"))
        assertFalse(HostPacketGuard.isAuthorizedHostSender("host-1", hosts, "host-1"))
        assertFalse(HostPacketGuard.isAuthorizedHostSender("", hosts, "student-9"))
        assertFalse(HostPacketGuard.isAuthorizedHostSender("   ", hosts, "student-9"))
        assertFalse(HostPacketGuard.isAuthorizedHostSender(null, hosts, "student-9"))
        assertFalse(HostPacketGuard.isAuthorizedHostSender("host-1", emptySet(), "student-9"))
    }

    @Test
    fun resolveToggleStateAppliesDesiredOnlyOnSuccess() {
        assertTrue(HostPacketGuard.resolveToggleState(desired = true, previous = false, succeeded = true))
        assertFalse(HostPacketGuard.resolveToggleState(desired = false, previous = true, succeeded = true))
        assertFalse(HostPacketGuard.resolveToggleState(desired = true, previous = false, succeeded = false))
        assertTrue(HostPacketGuard.resolveToggleState(desired = false, previous = true, succeeded = false))
    }

    @Test
    fun computeAttendanceDurationSecondsHandlesBoundariesAndClamps() {
        assertEquals(0, HostPacketGuard.computeAttendanceDurationSeconds(10_000L, 10_000L))
        assertEquals(0, HostPacketGuard.computeAttendanceDurationSeconds(20_000L, 10_000L))
        assertEquals(90, HostPacketGuard.computeAttendanceDurationSeconds(1_000L, 91_000L))
        assertEquals(864_000, HostPacketGuard.computeAttendanceDurationSeconds(0L, 9_999_999_999L))
    }

    @Test
    fun pruneWhiteboardForSyncDownsamplesAndEnforcesByteBudget() {
        val densePoints = (0 until 200).map { i -> WbPoint(i * 1.5f, i * 2.0f) }
        val strokes = (0 until 40).map { idx ->
            WbStroke(id = "s$idx", points = densePoints)
        }
        val doc = WhiteboardDocument(strokes = strokes)
        val pruned = HostPacketGuard.pruneWhiteboardForSync(doc, maxBytes = 8_000)

        assertTrue(pruned.strokes.isNotEmpty())
        assertTrue(pruned.strokes.all { it.points.size <= 80 })
        val encodedBytes = WhiteboardCodec.encode(pruned).toByteArray(Charsets.UTF_8).size
        assertTrue("Expected <= 8000 bytes but was $encodedBytes", encodedBytes <= 8_000)
    }
}
