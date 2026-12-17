package com.example.cloud

import com.example.data.AttendanceRecordEntity
import com.example.data.MeetingEntity
import com.example.data.MeetingStatus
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
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import kotlin.math.roundToInt

enum class InviteTargetType {
    THREAD,
    DOC,
    WHITEBOARD,
    MEETING,
}

data class InviteRedeemResult(
    val targetType: InviteTargetType,
    val targetId: String,
    val alreadyMember: Boolean,
)

data class CloudUserProfile(
    val uid: String,
    val displayName: String,
    val status: String,
    val avatarUrl: String? = null,
)

data class CloudThread(
    val id: String,
    val title: String,
    val groupChat: Boolean,
    val ownerUid: String,
    val memberUids: List<String>,
    val memberNames: Map<String, String>,
    val joinCode: String?,
    val lastMessagePreview: String,
    val lastMessageAtMillis: Long,
    val starredByUids: List<String>,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

data class CloudMessage(
    val id: String,
    val threadId: String,
    val memberUids: List<String>,
    val senderUid: String,
    val senderName: String,
    val text: String,
    val replyToId: String?,
    val replyToPreview: String?,
    val attachmentLabel: String?,
    val reactions: Map<String, List<String>>,
    val starredByUids: List<String>,
    val edited: Boolean,
    val createdAtMillis: Long,
)

data class CloudDoc(
    val id: String,
    val title: String,
    val blocks: List<DocBlock>,
    val previewText: String,
    val ownerUid: String,
    val ownerName: String,
    val memberUids: List<String>,
    val joinCode: String?,
    val starredByUids: List<String>,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

data class CloudWhiteboard(
    val id: String,
    val title: String,
    val ownerUid: String,
    val ownerName: String,
    val document: WhiteboardDocument,
    val memberUids: List<String>,
    val joinCode: String?,
    val starredByUids: List<String>,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

data class CloudMeeting(
    val id: String,
    val title: String,
    val description: String,
    val scheduledStartMillis: Long,
    val durationMinutes: Int,
    val hostUid: String,
    val hostName: String,
    val memberUids: List<String>,
    val joinCode: String?,
    val waitingRoomEnabled: Boolean,
    val passcodeEnabled: Boolean,
    val status: MeetingStatus,
    val starredByUids: List<String>,
    val endedAtMillis: Long?,
    val createdAtMillis: Long,
)

object FirestoreMappers {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun Map<String, Any?>.str(key: String, default: String = ""): String =
        (this[key] as? String) ?: default

    private fun Map<String, Any?>.optStr(key: String): String? =
        (this[key] as? String)?.takeIf { it.isNotEmpty() }

    private fun Map<String, Any?>.bool(key: String, default: Boolean = false): Boolean =
        (this[key] as? Boolean) ?: default

    private fun Map<String, Any?>.longVal(key: String, default: Long = 0L): Long =
        (this[key] as? Number)?.toLong() ?: default

    private fun Map<String, Any?>.intVal(key: String, default: Int = 0): Int =
        (this[key] as? Number)?.toInt() ?: default

    private fun Map<String, Any?>.floatVal(key: String, default: Float = 0f): Float =
        (this[key] as? Number)?.toFloat() ?: default

    private fun Map<String, Any?>.tsMillis(key: String, default: Long = System.currentTimeMillis()): Long =
        when (val raw = this[key]) {
            is Timestamp -> raw.toDate().time
            is Number -> raw.toLong()
            else -> default
        }

    private fun Map<String, Any?>.strList(key: String): List<String> =
        (this[key] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

    fun toUserProfile(snap: DocumentSnapshot): CloudUserProfile? {
        val data = snap.getData(estimate) ?: return null
        return CloudUserProfile(
            uid = data.str("uid", snap.id),
            displayName = data.str("displayName"),
            status = data.str("status", "AVAILABLE"),
            avatarUrl = data.optStr("avatarUrl"),
        )
    }

    fun toThread(snap: DocumentSnapshot): CloudThread? {
        val data = snap.getData(estimate) ?: return null
        val namesRaw = data["memberNames"] as? Map<*, *> ?: emptyMap<Any?, Any?>()
        val names = buildMap<String, String> {
            namesRaw.forEach { (k, v) ->
                val ks = k as? String
                val vs = v as? String
                if (ks != null && vs != null) put(ks, vs)
            }
        }
        val created = data.tsMillis("createdAt")
        return CloudThread(
            id = snap.id,
            title = data.str("title", "Conversation"),
            groupChat = data.bool("groupChat", false),
            ownerUid = data.str("ownerUid"),
            memberUids = data.strList("memberUids"),
            memberNames = names,
            joinCode = data.optStr("joinCode"),
            lastMessagePreview = data.str("lastMessagePreview"),
            lastMessageAtMillis = data.tsMillis("lastMessageAt", 0L),
            starredByUids = data.strList("starredByUids"),
            createdAtMillis = created,
            updatedAtMillis = data.tsMillis("updatedAt", created),
        )
    }

    fun toMessage(snap: DocumentSnapshot): CloudMessage? {
        val data = snap.getData(estimate) ?: return null
        val reactionsRaw = data["reactions"] as? Map<*, *> ?: emptyMap<Any?, Any?>()
        val reactions = buildMap<String, List<String>> {
            reactionsRaw.forEach { (k, v) ->
                val emoji = k as? String ?: return@forEach
                val users = (v as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                if (users.isNotEmpty()) put(emoji, users)
            }
        }
        return CloudMessage(
            id = snap.id,
            threadId = data.str("threadId"),
            memberUids = data.strList("memberUids"),
            senderUid = data.str("senderUid"),
            senderName = data.str("senderName", "Member"),
            text = data.str("text"),
            replyToId = data.optStr("replyToId"),
            replyToPreview = data.optStr("replyToPreview"),
            attachmentLabel = data.optStr("attachmentLabel"),
            reactions = reactions,
            starredByUids = data.strList("starredByUids"),
            edited = data.bool("edited", false),
            createdAtMillis = data.tsMillis("createdAt"),
        )
    }

    fun docBlocksToMaps(blocks: List<DocBlock>): List<Map<String, Any>> =
        blocks.take(300).map { b ->
            mapOf(
                "id" to b.id,
                "type" to b.type.name,
                "text" to b.text,
                "checked" to b.checked,
                "bold" to b.bold,
                "italic" to b.italic,
            )
        }

    fun toDoc(snap: DocumentSnapshot): CloudDoc? {
        val data = snap.getData(estimate) ?: return null
        val rawBlocks = data["blocks"] as? List<*> ?: emptyList<Any?>()
        val blocks = rawBlocks.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            @Suppress("UNCHECKED_CAST")
            val typed = m as Map<String, Any?>
            val typeStr = typed.str("type", DocBlockType.PARAGRAPH.name)
            val type = enumValues<DocBlockType>().firstOrNull { it.name == typeStr } ?: DocBlockType.PARAGRAPH
            DocBlock(
                id = typed.str("id").ifBlank { java.util.UUID.randomUUID().toString() },
                type = type,
                text = typed.str("text"),
                checked = typed.bool("checked"),
                bold = typed.bool("bold"),
                italic = typed.bool("italic"),
            )
        }.ifEmpty { listOf(DocBlock()) }
        val created = data.tsMillis("createdAt")
        return CloudDoc(
            id = snap.id,
            title = data.str("title", "Untitled document"),
            blocks = blocks,
            previewText = data.str("previewText").ifBlank { DocCodec.toPreview(blocks) },
            ownerUid = data.str("ownerUid"),
            ownerName = data.str("ownerName", "Member"),
            memberUids = data.strList("memberUids"),
            joinCode = data.optStr("joinCode"),
            starredByUids = data.strList("starredByUids"),
            createdAtMillis = created,
            updatedAtMillis = data.tsMillis("updatedAt", created),
        )
    }

    fun whiteboardToFields(doc: WhiteboardDocument): Map<String, Any> {
        fun sample(points: List<WbPoint>, maxPts: Int = 120): List<WbPoint> {
            if (points.size <= maxPts) return points
            val step = (points.size - 1).toFloat() / (maxPts - 1).coerceAtLeast(1)
            return List(maxPts) { i -> points[(i * step).roundToInt().coerceIn(0, points.lastIndex)] }
        }
        val strokes = doc.strokes.takeLast(300).map { s ->
            val pts = sample(s.points, 120)
            mapOf(
                "id" to s.id,
                "tool" to s.tool.name,
                "colorArgb" to s.colorArgb,
                "strokeWidth" to s.strokeWidth.toDouble(),
                "xs" to pts.map { it.x.toDouble() },
                "ys" to pts.map { it.y.toDouble() },
            )
        }
        val shapes = doc.shapes.takeLast(200).map { sh ->
            mapOf(
                "id" to sh.id,
                "tool" to sh.tool.name,
                "colorArgb" to sh.colorArgb,
                "strokeWidth" to sh.strokeWidth.toDouble(),
                "startX" to sh.startX.toDouble(),
                "startY" to sh.startY.toDouble(),
                "endX" to sh.endX.toDouble(),
                "endY" to sh.endY.toDouble(),
            )
        }
        val stickies = doc.stickies.takeLast(100).map { st ->
            mapOf(
                "id" to st.id,
                "x" to st.x.toDouble(),
                "y" to st.y.toDouble(),
                "text" to st.text,
                "colorArgb" to st.colorArgb,
            )
        }
        val texts = doc.texts.takeLast(100).map { t ->
            mapOf(
                "id" to t.id,
                "x" to t.x.toDouble(),
                "y" to t.y.toDouble(),
                "text" to t.text,
                "colorArgb" to t.colorArgb,
            )
        }
        return mapOf(
            "strokes" to strokes,
            "shapes" to shapes,
            "stickies" to stickies,
            "texts" to texts,
        )
    }

    @Suppress("UNCHECKED_CAST")
    fun toWhiteboard(snap: DocumentSnapshot): CloudWhiteboard? {
        val data = snap.getData(estimate) ?: return null
        val strokes = (data["strokes"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            val tool = enumValues<WbTool>().firstOrNull { it.name == m.str("tool") } ?: WbTool.PEN
            val xs = (m["xs"] as? List<*>)?.mapNotNull { (it as? Number)?.toFloat() } ?: emptyList()
            val ys = (m["ys"] as? List<*>)?.mapNotNull { (it as? Number)?.toFloat() } ?: emptyList()
            val count = minOf(xs.size, ys.size)
            val points = List(count) { i -> WbPoint(xs[i], ys[i]) }
            WbStroke(
                id = m.str("id").ifBlank { java.util.UUID.randomUUID().toString() },
                tool = tool,
                colorArgb = m.longVal("colorArgb", 0xFF111827L),
                strokeWidth = m.floatVal("strokeWidth", 5f),
                points = points,
            )
        } ?: emptyList()

        val shapes = (data["shapes"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            val tool = enumValues<WbTool>().firstOrNull { it.name == m.str("tool") } ?: WbTool.RECT
            WbShape(
                id = m.str("id").ifBlank { java.util.UUID.randomUUID().toString() },
                tool = tool,
                colorArgb = m.longVal("colorArgb", 0xFF0B5CFFL),
                strokeWidth = m.floatVal("strokeWidth", 4f),
                startX = m.floatVal("startX"),
                startY = m.floatVal("startY"),
                endX = m.floatVal("endX"),
                endY = m.floatVal("endY"),
            )
        } ?: emptyList()

        val stickies = (data["stickies"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            WbSticky(
                id = m.str("id").ifBlank { java.util.UUID.randomUUID().toString() },
                x = m.floatVal("x"),
                y = m.floatVal("y"),
                text = m.str("text"),
                colorArgb = m.longVal("colorArgb", 0xFFFEF3C7L),
            )
        } ?: emptyList()

        val texts = (data["texts"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<String, Any?> ?: return@mapNotNull null
            WbTextItem(
                id = m.str("id").ifBlank { java.util.UUID.randomUUID().toString() },
                x = m.floatVal("x"),
                y = m.floatVal("y"),
                text = m.str("text"),
                colorArgb = m.longVal("colorArgb", 0xFF111827L),
            )
        } ?: emptyList()

        val created = data.tsMillis("createdAt")
        return CloudWhiteboard(
            id = snap.id,
            title = data.str("title", "Untitled whiteboard"),
            ownerUid = data.str("ownerUid"),
            ownerName = data.str("ownerName", "Member"),
            document = WhiteboardDocument(strokes, shapes, stickies, texts),
            memberUids = data.strList("memberUids"),
            joinCode = data.optStr("joinCode"),
            starredByUids = data.strList("starredByUids"),
            createdAtMillis = created,
            updatedAtMillis = data.tsMillis("updatedAt", created),
        )
    }

    fun toMeeting(snap: DocumentSnapshot): CloudMeeting? {
        val data = snap.getData(estimate) ?: return null
        val statusStr = data.str("status", MeetingStatus.UPCOMING.name)
        val status = enumValues<MeetingStatus>().firstOrNull { it.name == statusStr } ?: MeetingStatus.UPCOMING
        val endedRaw = data["endedAtMillis"] as? Number
        return CloudMeeting(
            id = snap.id,
            title = data.str("title", "SEEME meeting"),
            description = data.str("description"),
            scheduledStartMillis = data.longVal("scheduledStartMillis", System.currentTimeMillis()),
            durationMinutes = data.intVal("durationMinutes", 30).coerceIn(1, 1440),
            hostUid = data.str("hostUid"),
            hostName = data.str("hostName", "Host"),
            memberUids = data.strList("memberUids"),
            joinCode = data.optStr("joinCode"),
            waitingRoomEnabled = data.bool("waitingRoomEnabled"),
            passcodeEnabled = data.bool("passcodeEnabled"),
            status = status,
            starredByUids = data.strList("starredByUids"),
            endedAtMillis = endedRaw?.toLong(),
            createdAtMillis = data.tsMillis("createdAt"),
        )
    }

    fun toMeetingEntity(cloud: CloudMeeting, currentUid: String, localPasscode: String = ""): MeetingEntity =
        MeetingEntity(
            id = cloud.id,
            title = cloud.title,
            description = cloud.description,
            scheduledStartMillis = cloud.scheduledStartMillis,
            durationMinutes = cloud.durationMinutes,
            waitingRoomEnabled = cloud.waitingRoomEnabled,
            passcodeEnabled = cloud.passcodeEnabled,
            passcode = localPasscode,
            isHost = cloud.hostUid == currentUid,
            status = cloud.status.name,
            createdAtMillis = cloud.createdAtMillis,
            endedAtMillis = cloud.endedAtMillis,
            isStarred = currentUid in cloud.starredByUids,
        )

    fun toAttendanceEntity(snap: DocumentSnapshot): AttendanceRecordEntity? {
        val data = snap.getData(estimate) ?: return null
        val left = (data["leftAtMillis"] as? Number)?.toLong()
        return AttendanceRecordEntity(
            id = snap.id,
            meetingId = data.str("meetingId"),
            participantIdentity = data.str("participantIdentity"),
            participantName = data.str("participantName", "Participant"),
            joinedAtMillis = data.longVal("joinedAtMillis", System.currentTimeMillis()),
            leftAtMillis = left,
            durationSeconds = data.intVal("durationSeconds", 0).coerceAtLeast(0),
        )
    }

    fun encodeWhiteboardJson(doc: WhiteboardDocument): String = WhiteboardCodec.encode(doc)
}
