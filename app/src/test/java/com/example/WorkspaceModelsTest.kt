package com.example

import com.example.util.DocBlock
import com.example.util.DocBlockType
import com.example.util.DocCodec
import com.example.util.WbPoint
import com.example.util.WbShape
import com.example.util.WbSticky
import com.example.util.WbStroke
import com.example.util.WbTextItem
import com.example.util.WbTool
import com.example.util.WhiteboardCodec
import com.example.util.WhiteboardDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceModelsTest {
    @Test
    fun docCodecRoundTripsAllBlockTypesAndStyles() {
        val blocks = listOf(
            DocBlock(id = "b1", type = DocBlockType.H1, text = "Roadmap", bold = true),
            DocBlock(id = "b2", type = DocBlockType.H2, text = "Q1 Goals", italic = true),
            DocBlock(id = "b3", type = DocBlockType.PARAGRAPH, text = "Launch SEEME workspace."),
            DocBlock(id = "b4", type = DocBlockType.BULLET, text = "Meetings"),
            DocBlock(id = "b5", type = DocBlockType.NUMBERED, text = "First item"),
            DocBlock(id = "b6", type = DocBlockType.NUMBERED, text = "Second item"),
            DocBlock(id = "b7", type = DocBlockType.CHECKLIST, text = "Verify export", checked = true),
            DocBlock(id = "b8", type = DocBlockType.CHECKLIST, text = "Share invite", checked = false),
        )

        val encoded = DocCodec.encode(blocks)
        val decoded = DocCodec.decode(encoded)

        assertEquals(blocks, decoded)
        assertEquals("Roadmap", DocCodec.toPreview(decoded))

        val plain = DocCodec.toPlainText("Product Plan", decoded)
        assertTrue(plain.contains("Product Plan"))
        assertTrue(plain.contains("# Roadmap"))
        assertTrue(plain.contains("## Q1 Goals"))
        assertTrue(plain.contains("• Meetings"))
        assertTrue(plain.contains("1. First item"))
        assertTrue(plain.contains("2. Second item"))
        assertTrue(plain.contains("[x] Verify export"))
        assertTrue(plain.contains("[ ] Share invite"))
    }

    @Test
    fun docCodecHandlesBlankAndLegacyPlainText() {
        assertEquals(1, DocCodec.decode("").size)
        val fallback = DocCodec.decode("Plain legacy line")
        assertEquals(1, fallback.size)
        assertEquals("Plain legacy line", fallback.first().text)
    }

    @Test
    fun whiteboardCodecRoundTripsStrokesShapesStickiesAndText() {
        assertTrue(WhiteboardDocument().isEmpty)

        val doc = WhiteboardDocument(
            strokes = listOf(
                WbStroke(
                    id = "s1",
                    tool = WbTool.HIGHLIGHTER,
                    colorArgb = 0xFF0B5CFFL,
                    strokeWidth = 14f,
                    points = listOf(WbPoint(10f, 20f), WbPoint(35.5f, 48.25f)),
                ),
            ),
            shapes = listOf(
                WbShape(
                    id = "sh1",
                    tool = WbTool.ARROW,
                    colorArgb = 0xFFE5484DL,
                    strokeWidth = 4f,
                    startX = 0f,
                    startY = 0f,
                    endX = 120f,
                    endY = 80f,
                ),
            ),
            stickies = listOf(
                WbSticky(
                    id = "st1",
                    x = 200f,
                    y = 150f,
                    text = "Action item",
                    colorArgb = 0xFFFFF3C4L,
                ),
            ),
            texts = listOf(
                WbTextItem(
                    id = "t1",
                    x = 50f,
                    y = 300f,
                    text = "Architecture",
                    colorArgb = 0xFF0A1633L,
                ),
            ),
        )

        assertFalse(doc.isEmpty)
        val decoded = WhiteboardCodec.decode(WhiteboardCodec.encode(doc))
        assertEquals(doc, decoded)
    }

    @Test
    fun whiteboardCodecHandlesBlankAndMalformedJson() {
        assertTrue(WhiteboardCodec.decode("").isEmpty)
        assertTrue(WhiteboardCodec.decode("not-json").isEmpty)
    }
}
