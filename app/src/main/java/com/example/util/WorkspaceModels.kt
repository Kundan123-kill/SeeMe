package com.example.util

import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val workspaceJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
enum class DocBlockType {
    PARAGRAPH,
    H1,
    H2,
    BULLET,
    NUMBERED,
    CHECKLIST,
}

@Serializable
data class DocBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: DocBlockType = DocBlockType.PARAGRAPH,
    val text: String = "",
    val checked: Boolean = false,
    val bold: Boolean = false,
    val italic: Boolean = false,
)

object DocCodec {
    fun decode(raw: String): List<DocBlock> {
        if (raw.isBlank()) return listOf(DocBlock())
        return runCatching {
            val decoded = workspaceJson.decodeFromString<List<DocBlock>>(raw)
            decoded.ifEmpty { listOf(DocBlock()) }
        }.getOrElse {
            listOf(DocBlock(text = raw))
        }
    }

    fun encode(blocks: List<DocBlock>): String {
        val safe = blocks.ifEmpty { listOf(DocBlock()) }
        return workspaceJson.encodeToString(safe)
    }

    fun toPreview(blocks: List<DocBlock>): String {
        return blocks
            .map { it.text.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?.take(140)
            .orEmpty()
    }

    fun toPlainText(title: String, blocks: List<DocBlock>): String {
        val sb = StringBuilder()
        val cleanTitle = title.trim().ifEmpty { "Untitled doc" }
        sb.appendLine(cleanTitle)
        sb.appendLine()
        var numberIndex = 1
        for (block in blocks) {
            if (block.type != DocBlockType.NUMBERED) {
                numberIndex = 1
            }
            val line = when (block.type) {
                DocBlockType.H1 -> "# ${block.text}"
                DocBlockType.H2 -> "## ${block.text}"
                DocBlockType.BULLET -> "• ${block.text}"
                DocBlockType.NUMBERED -> "${numberIndex++}. ${block.text}"
                DocBlockType.CHECKLIST -> "${if (block.checked) "[x]" else "[ ]"} ${block.text}"
                DocBlockType.PARAGRAPH -> block.text
            }
            sb.appendLine(line)
        }
        return sb.toString().trimEnd()
    }
}

@Serializable
enum class WbTool {
    PEN,
    HIGHLIGHTER,
    ERASER,
    RECT,
    CIRCLE,
    LINE,
    ARROW,
    STICKY,
    TEXT,
    PAN,
}

@Serializable
data class WbPoint(
    val x: Float,
    val y: Float,
)

@Serializable
data class WbStroke(
    val id: String = UUID.randomUUID().toString(),
    val tool: WbTool = WbTool.PEN,
    val colorArgb: Long = 0xFF111827L,
    val strokeWidth: Float = 5f,
    val points: List<WbPoint> = emptyList(),
)

@Serializable
data class WbShape(
    val id: String = UUID.randomUUID().toString(),
    val tool: WbTool = WbTool.RECT,
    val colorArgb: Long = 0xFF0B5CFFL,
    val strokeWidth: Float = 4f,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
)

@Serializable
data class WbSticky(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val colorArgb: Long = 0xFFFEF3C7L,
)

@Serializable
data class WbTextItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val text: String,
    val colorArgb: Long = 0xFF111827L,
)

@Serializable
data class WhiteboardDocument(
    val strokes: List<WbStroke> = emptyList(),
    val shapes: List<WbShape> = emptyList(),
    val stickies: List<WbSticky> = emptyList(),
    val texts: List<WbTextItem> = emptyList(),
) {
    val isEmpty: Boolean
        get() = strokes.isEmpty() && shapes.isEmpty() && stickies.isEmpty() && texts.isEmpty()
}

object WhiteboardCodec {
    fun decode(raw: String): WhiteboardDocument {
        if (raw.isBlank()) return WhiteboardDocument()
        return runCatching {
            workspaceJson.decodeFromString<WhiteboardDocument>(raw)
        }.getOrElse { WhiteboardDocument() }
    }

    fun encode(document: WhiteboardDocument): String {
        return workspaceJson.encodeToString(document)
    }
}
