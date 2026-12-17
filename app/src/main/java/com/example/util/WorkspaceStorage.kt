package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SavedAttachment(
    val path: String,
    val name: String,
    val mime: String,
)

object WorkspaceStorage {
    private const val ATTACHMENTS_DIR = "attachments"
    private const val EXPORTS_DIR = "exports"
    private const val THUMBS_DIR = "whiteboard_thumbs"
    private const val STICKY_WIDTH = 220f
    private const val STICKY_HEIGHT = 170f

    suspend fun copyAttachmentFromUri(
        context: Context,
        uri: Uri,
        fallbackName: String = "attachment",
    ): SavedAttachment? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            var displayName = fallbackName
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val queried = cursor.getString(idx)
                        if (!queried.isNullOrBlank()) displayName = queried
                    }
                }
            }
            val safeName = displayName.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(80).ifBlank { fallbackName }
            val dir = File(context.filesDir, ATTACHMENTS_DIR).apply { mkdirs() }
            val outFile = File(dir, "${UUID.randomUUID()}_$safeName")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching null
            SavedAttachment(path = outFile.absolutePath, name = displayName, mime = mime)
        }.getOrNull()
    }

    fun openAttachment(context: Context, path: String, mime: String?): Boolean {
        val file = File(path)
        if (!file.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime?.ifBlank { "*/*" } ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    fun deleteFileIfExists(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    fun renderWhiteboardToBitmap(
        document: WhiteboardDocument,
        width: Int,
        height: Int,
        backgroundColor: Int = Color.WHITE,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(max(1, width), max(1, height), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(backgroundColor)

        if (document.isEmpty) {
            return bitmap
        }

        // Compute content bounds to center and scale neatly into the output bitmap.
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        fun include(x: Float, y: Float, pad: Float = 0f) {
            minX = min(minX, x - pad)
            minY = min(minY, y - pad)
            maxX = max(maxX, x + pad)
            maxY = max(maxY, y + pad)
        }

        document.strokes.forEach { stroke ->
            if (stroke.tool != WbTool.ERASER) {
                stroke.points.forEach { include(it.x, it.y, stroke.strokeWidth) }
            }
        }
        document.shapes.forEach { shape ->
            include(shape.startX, shape.startY, shape.strokeWidth + 16f)
            include(shape.endX, shape.endY, shape.strokeWidth + 16f)
        }
        document.stickies.forEach { sticky ->
            include(sticky.x, sticky.y)
            include(sticky.x + STICKY_WIDTH, sticky.y + STICKY_HEIGHT)
        }
        document.texts.forEach { item ->
            include(item.x, item.y - 28f)
            include(item.x + max(120f, item.text.length * 16f), item.y + 20f)
        }

        if (!minX.isFinite() || !maxX.isFinite()) {
            return bitmap
        }

        val contentW = max(120f, maxX - minX)
        val contentH = max(120f, maxY - minY)
        val margin = min(width, height) * 0.08f
        val availW = max(1f, width - margin * 2f)
        val availH = max(1f, height - margin * 2f)
        val scale = min(availW / contentW, availH / contentH).coerceIn(0.05f, 3f)
        val offsetX = (width - contentW * scale) / 2f - minX * scale
        val offsetY = (height - contentH * scale) / 2f - minY * scale

        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(scale, scale)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        document.strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke.strokeWidth
            when (stroke.tool) {
                WbTool.HIGHLIGHTER -> {
                    paint.color = stroke.colorArgb.toInt()
                    paint.alpha = 90
                }
                WbTool.ERASER -> {
                    paint.color = backgroundColor
                    paint.alpha = 255
                }
                else -> {
                    paint.color = stroke.colorArgb.toInt()
                    paint.alpha = 255
                }
            }
            if (stroke.points.size == 1) {
                val p = stroke.points.first()
                canvas.drawPoint(p.x, p.y, paint)
            } else {
                val path = Path().apply {
                    moveTo(stroke.points.first().x, stroke.points.first().y)
                    for (i in 1 until stroke.points.size) {
                        val p = stroke.points[i]
                        lineTo(p.x, p.y)
                    }
                }
                canvas.drawPath(path, paint)
            }
        }

        document.shapes.forEach { shape ->
            paint.style = Paint.Style.STROKE
            paint.color = shape.colorArgb.toInt()
            paint.alpha = 255
            paint.strokeWidth = shape.strokeWidth
            val left = min(shape.startX, shape.endX)
            val top = min(shape.startY, shape.endY)
            val right = max(shape.startX, shape.endX)
            val bottom = max(shape.startY, shape.endY)
            when (shape.tool) {
                WbTool.RECT -> canvas.drawRoundRect(RectF(left, top, right, bottom), 10f, 10f, paint)
                WbTool.CIRCLE -> canvas.drawOval(RectF(left, top, right, bottom), paint)
                WbTool.LINE -> canvas.drawLine(shape.startX, shape.startY, shape.endX, shape.endY, paint)
                WbTool.ARROW -> {
                    canvas.drawLine(shape.startX, shape.startY, shape.endX, shape.endY, paint)
                    val angle = atan2((shape.endY - shape.startY).toDouble(), (shape.endX - shape.startX).toDouble())
                    val headLen = max(18f, shape.strokeWidth * 4.5f)
                    val spread = Math.PI / 6.0
                    val x1 = (shape.endX - headLen * cos(angle - spread)).toFloat()
                    val y1 = (shape.endY - headLen * sin(angle - spread)).toFloat()
                    val x2 = (shape.endX - headLen * cos(angle + spread)).toFloat()
                    val y2 = (shape.endY - headLen * sin(angle + spread)).toFloat()
                    canvas.drawLine(shape.endX, shape.endY, x1, y1, paint)
                    canvas.drawLine(shape.endX, shape.endY, x2, y2, paint)
                }
                else -> Unit
            }
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 24f
            color = 0xFF111827.toInt()
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0x26000000
        }

        document.stickies.forEach { sticky ->
            val rect = RectF(sticky.x, sticky.y, sticky.x + STICKY_WIDTH, sticky.y + STICKY_HEIGHT)
            paint.style = Paint.Style.FILL
            paint.color = sticky.colorArgb.toInt()
            paint.alpha = 255
            canvas.drawRoundRect(rect, 14f, 14f, paint)
            canvas.drawRoundRect(rect, 14f, 14f, borderPaint)
            textPaint.color = 0xFF111827.toInt()
            textPaint.textSize = 20f
            drawWrappedText(canvas, sticky.text, sticky.x + 16f, sticky.y + 34f, STICKY_WIDTH - 32f, 26f, 5, textPaint)
        }

        document.texts.forEach { item ->
            textPaint.color = item.colorArgb.toInt()
            textPaint.textSize = 28f
            canvas.drawText(item.text, item.x, item.y, textPaint)
        }

        canvas.restore()
        return bitmap
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        maxLines: Int,
        paint: Paint,
    ) {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        var currentLine = ""
        var lineCount = 0
        for (word in words) {
            val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (paint.measureText(candidate) <= maxWidth) {
                currentLine = candidate
            } else {
                if (currentLine.isNotEmpty()) {
                    canvas.drawText(currentLine, x, startY + lineCount * lineHeight, paint)
                    lineCount++
                    if (lineCount >= maxLines) return
                }
                currentLine = word
            }
        }
        if (currentLine.isNotEmpty() && lineCount < maxLines) {
            canvas.drawText(currentLine, x, startY + lineCount * lineHeight, paint)
        }
    }

    suspend fun saveWhiteboardThumbnail(
        context: Context,
        boardId: String,
        document: WhiteboardDocument,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, THUMBS_DIR).apply { mkdirs() }
            val outFile = File(dir, "$boardId.png")
            val bitmap = renderWhiteboardToBitmap(document, width = 320, height = 240, backgroundColor = Color.WHITE)
            FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
            bitmap.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    suspend fun exportWhiteboardPng(
        context: Context,
        title: String,
        document: WhiteboardDocument,
    ): Boolean = withContext(Dispatchers.IO) {
        val file = runCatching {
            val safeTitle = sanitizeFileName(title, "whiteboard")
            val dir = File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }
            val outFile = File(dir, "$safeTitle.png")
            val bitmap = renderWhiteboardToBitmap(document, width = 1600, height = 1200, backgroundColor = Color.WHITE)
            FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            outFile
        }.getOrNull() ?: return@withContext false

        withContext(Dispatchers.Main) {
            shareFile(context, file, "image/png", title.ifBlank { "Whiteboard" })
        }
    }

    suspend fun exportTextFile(
        context: Context,
        title: String,
        content: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val file = runCatching {
            val safeTitle = sanitizeFileName(title, "notes")
            val dir = File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }
            val outFile = File(dir, "$safeTitle.txt")
            outFile.writeText(content)
            outFile
        }.getOrNull() ?: return@withContext false

        withContext(Dispatchers.Main) {
            shareFile(context, file, "text/plain", title.ifBlank { "Notes" })
        }
    }

    private fun shareFile(context: Context, file: File, mime: String, subject: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    private fun sanitizeFileName(raw: String, fallback: String): String {
        return raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").take(48).ifBlank { fallback }
    }
}
