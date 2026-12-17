package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.AttendanceRecordEntity
import com.example.data.MeetingEntity
import com.example.data.MeetingStatus
import com.example.util.DocBlock
import com.example.util.DocCodec
import com.example.util.InviteCodeGenerator
import com.example.util.WhiteboardDocument
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore repository backed by the single named database declared in firebase_applet_config.xml.
 * Every payload matches firestore.rules 1:1 (no `@DocumentId` "id" field, nulls stripped, native Maps/Lists).
 */
class CloudSyncRepository(context: Context) {
    private val appContext = context.applicationContext
    private val databaseId: String = appContext.getString(R.string.firestore_database_id)
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid ?: throw IllegalStateException("Please sign in first.")

    private fun Map<String, Any?>.stripNulls(): Map<String, Any> =
        buildMap {
            for ((k, v) in this@stripNulls) {
                if (v != null) put(k, v)
            }
        }

    // --- User Profile ---

    fun observeUserProfile(uid: String): Flow<CloudUserProfile?> =
        db.collection("users").document(uid).snapshots().map { snap ->
            if (snap.exists()) FirestoreMappers.toUserProfile(snap) else null
        }

    suspend fun syncUserProfile(
        displayName: String,
        status: String = "AVAILABLE",
        avatarUrl: String? = null,
    ): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid"
        val cleanName = displayName.trim().ifBlank { "SEEME user" }.take(50)
        val cleanStatus = if (status in setOf("AVAILABLE", "BUSY", "AWAY")) status else "AVAILABLE"
        val cleanAvatar = avatarUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
        return try {
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "displayName" to cleanName,
                    "status" to cleanStatus,
                    "avatarUrl" to cleanAvatar,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).stripNulls()
                ref.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to cleanName,
                    "status" to cleanStatus,
                    "avatarUrl" to (cleanAvatar ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Team Chat Threads & Messages ---

    fun observeThreads(uid: String): Flow<List<CloudThread>> =
        db.collection("threads")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull(FirestoreMappers::toThread)
                    .sortedByDescending { maxOf(it.lastMessageAtMillis, it.updatedAtMillis, it.createdAtMillis) }
            }

    fun observeMessages(threadId: String): Flow<List<CloudMessage>> =
        db.collection("threads")
            .document(threadId)
            .collection("messages")
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull(FirestoreMappers::toMessage)
                    .sortedBy { it.createdAtMillis }
            }

    suspend fun createThread(
        title: String,
        groupChat: Boolean,
        ownerName: String,
        extraMemberLabels: List<String> = emptyList(),
    ): Result<String> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val id = UUID.randomUUID().toString()
        val path = "threads/$id"
        return try {
            val names = linkedMapOf(uid to ownerName.trim().ifBlank { "You" }.take(50))
            extraMemberLabels.map { it.trim() }.filter { it.isNotEmpty() }.take(30).forEachIndexed { idx, label ->
                names["label_$idx"] = label.take(50)
            }
            val payload = mapOf(
                "title" to title.trim().ifBlank { "Conversation" }.take(80),
                "groupChat" to groupChat,
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "memberNames" to names,
                "lastMessagePreview" to "",
                "starredByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("threads").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        threadId: String,
        memberUids: List<String>,
        senderName: String,
        text: String,
        replyToId: String? = null,
        replyToPreview: String? = null,
        attachmentLabel: String? = null,
        messageId: String = UUID.randomUUID().toString(),
    ): Result<String> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "threads/$threadId/messages/$messageId"
        val cleanText = text.trim().take(4000)
        val cleanAttachment = attachmentLabel?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
        val members = (memberUids + uid).distinct().take(200)
        return try {
            val payload = mapOf(
                "threadId" to threadId,
                "memberUids" to members,
                "senderUid" to uid,
                "senderName" to senderName.trim().ifBlank { "You" }.take(50),
                "text" to cleanText,
                "replyToId" to replyToId?.take(128)?.takeIf { it.isNotEmpty() },
                "replyToPreview" to replyToPreview?.take(200)?.takeIf { it.isNotEmpty() },
                "attachmentLabel" to cleanAttachment,
                "reactions" to emptyMap<String, List<String>>(),
                "starredByUids" to emptyList<String>(),
                "edited" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).stripNulls()
            val preview = cleanText.ifBlank { cleanAttachment ?: "Attachment" }.take(200)
            val batch = db.batch()
            batch.set(db.collection("threads").document(threadId).collection("messages").document(messageId), payload)
            batch.update(
                db.collection("threads").document(threadId),
                mapOf(
                    "lastMessagePreview" to preview,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(messageId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(threadId: String, messageId: String, newText: String): Result<Unit> {
        val path = "threads/$threadId/messages/$messageId"
        return try {
            db.collection("threads").document(threadId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to newText.trim().take(4000),
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageReactions(
        threadId: String,
        messageId: String,
        reactions: Map<String, List<String>>,
    ): Result<Unit> {
        val path = "threads/$threadId/messages/$messageId"
        return try {
            val safe = reactions.entries.take(30).associate { (k, v) -> k to v.distinct().take(100) }
            db.collection("threads").document(threadId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "reactions" to safe,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setMessageStarred(threadId: String, messageId: String, starred: Boolean): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "threads/$threadId/messages/$messageId"
        return try {
            db.collection("threads").document(threadId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "starredByUids" to if (starred) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(threadId: String, messageId: String): Result<Unit> {
        val path = "threads/$threadId/messages/$messageId"
        return try {
            db.collection("threads").document(threadId).collection("messages").document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setThreadStarred(threadId: String, starred: Boolean): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        return updateStar("threads", threadId, uid, starred)
    }

    suspend fun updateThreadMemberLabels(threadId: String, currentNames: Map<String, String>, labels: List<String>): Result<Unit> {
        val path = "threads/$threadId"
        return try {
            val preserved = currentNames.filterKeys { !it.startsWith("label_") }.toMutableMap()
            labels.map { it.trim() }.filter { it.isNotEmpty() }.take(30).forEachIndexed { idx, label ->
                preserved["label_$idx"] = label.take(50)
            }
            db.collection("threads").document(threadId)
                .update(mapOf("memberNames" to preserved, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteThread(threadId: String): Result<Unit> = deleteOwned("threads", threadId)

    // --- Docs ---

    fun observeDocs(uid: String): Flow<List<CloudDoc>> =
        db.collection("docs")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull(FirestoreMappers::toDoc).sortedByDescending { it.updatedAtMillis } }

    suspend fun createDoc(
        ownerName: String,
        title: String = "Untitled document",
        blocks: List<DocBlock> = listOf(DocBlock()),
    ): Result<String> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val id = UUID.randomUUID().toString()
        val path = "docs/$id"
        return try {
            val safeBlocks = blocks.ifEmpty { listOf(DocBlock()) }
            val payload = mapOf(
                "title" to title.trim().ifBlank { "Untitled document" }.take(100),
                "blocks" to FirestoreMappers.docBlocksToMaps(safeBlocks),
                "previewText" to DocCodec.toPreview(safeBlocks).take(200),
                "ownerUid" to uid,
                "ownerName" to ownerName.trim().ifBlank { "You" }.take(50),
                "memberUids" to listOf(uid),
                "starredByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("docs").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDoc(docId: String, title: String, blocks: List<DocBlock>): Result<Unit> {
        val path = "docs/$docId"
        return try {
            val safeBlocks = blocks.ifEmpty { listOf(DocBlock()) }
            db.collection("docs").document(docId)
                .update(
                    mapOf(
                        "title" to title.trim().ifBlank { "Untitled document" }.take(100),
                        "blocks" to FirestoreMappers.docBlocksToMaps(safeBlocks),
                        "previewText" to DocCodec.toPreview(safeBlocks).take(200),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameDoc(docId: String, title: String): Result<Unit> {
        val path = "docs/$docId"
        return try {
            db.collection("docs").document(docId)
                .update(
                    mapOf(
                        "title" to title.trim().ifBlank { "Untitled document" }.take(100),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setDocStarred(docId: String, starred: Boolean): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        return updateStar("docs", docId, uid, starred)
    }

    suspend fun deleteDoc(docId: String): Result<Unit> = deleteOwned("docs", docId)

    // --- Whiteboards ---

    fun observeWhiteboards(uid: String): Flow<List<CloudWhiteboard>> =
        db.collection("whiteboards")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull(FirestoreMappers::toWhiteboard).sortedByDescending { it.updatedAtMillis } }

    suspend fun createWhiteboard(
        ownerName: String,
        title: String = "Untitled whiteboard",
        document: WhiteboardDocument = WhiteboardDocument(),
    ): Result<String> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val id = UUID.randomUUID().toString()
        val path = "whiteboards/$id"
        return try {
            val payload = mutableMapOf<String, Any>(
                "title" to title.trim().ifBlank { "Untitled whiteboard" }.take(100),
                "ownerUid" to uid,
                "ownerName" to ownerName.trim().ifBlank { "You" }.take(50),
                "memberUids" to listOf(uid),
                "starredByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            payload.putAll(FirestoreMappers.whiteboardToFields(document))
            db.collection("whiteboards").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveWhiteboard(boardId: String, title: String, document: WhiteboardDocument): Result<Unit> {
        val path = "whiteboards/$boardId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "title" to title.trim().ifBlank { "Untitled whiteboard" }.take(100),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            updates.putAll(FirestoreMappers.whiteboardToFields(document))
            db.collection("whiteboards").document(boardId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameWhiteboard(boardId: String, title: String): Result<Unit> {
        val path = "whiteboards/$boardId"
        return try {
            db.collection("whiteboards").document(boardId)
                .update(
                    mapOf(
                        "title" to title.trim().ifBlank { "Untitled whiteboard" }.take(100),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setWhiteboardStarred(boardId: String, starred: Boolean): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        return updateStar("whiteboards", boardId, uid, starred)
    }

    suspend fun deleteWhiteboard(boardId: String): Result<Unit> = deleteOwned("whiteboards", boardId)

    // --- Meetings & Attendance (NEVER writes plaintext passcode) ---

    fun observeMeetings(uid: String): Flow<List<CloudMeeting>> =
        db.collection("meetings")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull(FirestoreMappers::toMeeting).sortedBy { it.scheduledStartMillis } }

    suspend fun upsertMeeting(meeting: MeetingEntity, hostName: String): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "meetings/${meeting.id}"
        return try {
            val ref = db.collection("meetings").document(meeting.id)
            val snap = ref.get().await()
            val safeStart = meeting.scheduledStartMillis.coerceAtLeast(1L)
            val safeDur = meeting.durationMinutes.coerceIn(1, 1440)
            val safeStatus = meeting.meetingStatus.name
            if (!snap.exists()) {
                val payload = mapOf(
                    "title" to meeting.title.trim().ifBlank { "SEEME meeting" }.take(120),
                    "description" to meeting.description.trim().take(1000),
                    "scheduledStartMillis" to safeStart,
                    "durationMinutes" to safeDur,
                    "hostUid" to uid,
                    "hostName" to hostName.trim().ifBlank { "Host" }.take(50),
                    "memberUids" to listOf(uid),
                    "waitingRoomEnabled" to meeting.waitingRoomEnabled,
                    "passcodeEnabled" to meeting.passcodeEnabled,
                    "status" to safeStatus,
                    "starredByUids" to if (meeting.isStarred) listOf(uid) else emptyList(),
                    "endedAtMillis" to meeting.endedAtMillis?.takeIf { it > 0L },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).stripNulls()
                ref.set(payload).await()
            } else {
                val existingStatus = snap.getString("status") ?: MeetingStatus.UPCOMING.name
                val existingHost = snap.getString("hostUid")
                if (existingHost == uid && existingStatus == MeetingStatus.UPCOMING.name) {
                    val updates = mutableMapOf<String, Any>(
                        "title" to meeting.title.trim().ifBlank { "SEEME meeting" }.take(120),
                        "description" to meeting.description.trim().take(1000),
                        "scheduledStartMillis" to safeStart,
                        "durationMinutes" to safeDur,
                        "waitingRoomEnabled" to meeting.waitingRoomEnabled,
                        "passcodeEnabled" to meeting.passcodeEnabled,
                        "status" to safeStatus,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    meeting.endedAtMillis?.takeIf { it > 0L }?.let { updates["endedAtMillis"] = it }
                    ref.update(updates).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markMeetingEnded(meetingId: String, endedAtMillis: Long, durationMinutes: Int): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "meetings/$meetingId"
        return try {
            val ref = db.collection("meetings").document(meetingId)
            val snap = ref.get().await()
            if (snap.exists() && snap.getString("hostUid") == uid && snap.getString("status") == MeetingStatus.UPCOMING.name) {
                ref.update(
                    mapOf(
                        "status" to MeetingStatus.PAST.name,
                        "endedAtMillis" to endedAtMillis.coerceAtLeast(1L),
                        "durationMinutes" to durationMinutes.coerceIn(1, 1440),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setMeetingStarred(meetingId: String, starred: Boolean): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        return updateStar("meetings", meetingId, uid, starred)
    }

    suspend fun deleteMeeting(meetingId: String): Result<Unit> = deleteOwned("meetings", meetingId)

    fun observeAttendance(meetingId: String, hostUid: String): Flow<List<AttendanceRecordEntity>> =
        db.collection("meetings")
            .document(meetingId)
            .collection("attendance")
            .whereEqualTo("hostUid", hostUid)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull(FirestoreMappers::toAttendanceEntity).sortedBy { it.joinedAtMillis } }

    suspend fun upsertAttendance(record: AttendanceRecordEntity): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "meetings/${record.meetingId}/attendance/${record.id}"
        return try {
            val ref = db.collection("meetings").document(record.meetingId)
                .collection("attendance").document(record.id)
            val snap = ref.get().await()
            val safeLeft = record.leftAtMillis?.coerceAtLeast(record.joinedAtMillis)
            val safeDur = record.durationSeconds.coerceIn(0, 864_000)
            if (!snap.exists()) {
                val payload = mapOf(
                    "meetingId" to record.meetingId,
                    "hostUid" to uid,
                    "participantIdentity" to record.participantIdentity.take(128).ifBlank { "guest" },
                    "participantName" to record.participantName.take(80).ifBlank { "Participant" },
                    "joinedAtMillis" to record.joinedAtMillis.coerceAtLeast(1L),
                    "leftAtMillis" to safeLeft,
                    "durationSeconds" to safeDur,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).stripNulls()
                ref.set(payload).await()
            } else if (snap.getString("hostUid") == uid) {
                val updates = mutableMapOf<String, Any>(
                    "participantName" to record.participantName.take(80).ifBlank { "Participant" },
                    "durationSeconds" to safeDur,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                safeLeft?.let { updates["leftAtMillis"] = it }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Invite Codes (single-document lookup only) ---

    suspend fun createShareCode(
        targetType: InviteTargetType,
        targetId: String,
        existingCode: String? = null,
    ): Result<String> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val collection = collectionFor(targetType)
        val code = InviteCodeGenerator.generate(6)
        val path = "inviteCodes/$code"
        return try {
            val batch = db.batch()
            if (!existingCode.isNullOrBlank() && InviteCodeGenerator.isValid(existingCode)) {
                batch.delete(db.collection("inviteCodes").document(existingCode))
            }
            batch.set(
                db.collection("inviteCodes").document(code),
                mapOf(
                    "targetType" to targetType.name,
                    "targetId" to targetId,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                db.collection(collection).document(targetId),
                mapOf(
                    "joinCode" to code,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeShareCode(targetType: InviteTargetType, targetId: String, code: String): Result<Unit> {
        val collection = collectionFor(targetType)
        val path = "inviteCodes/$code"
        return try {
            val batch = db.batch()
            if (InviteCodeGenerator.isValid(code)) {
                batch.delete(db.collection("inviteCodes").document(code))
            }
            batch.update(
                db.collection(collection).document(targetId),
                mapOf(
                    "joinCode" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun redeemInviteCode(rawCode: String, displayName: String): Result<InviteRedeemResult> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val code = InviteCodeGenerator.normalize(rawCode)
        if (!InviteCodeGenerator.isValid(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character share code."))
        }
        val codePath = "inviteCodes/$code"
        return try {
            val codeSnap = db.collection("inviteCodes").document(code).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("Share code not found or revoked."))
            }
            val typeStr = codeSnap.getString("targetType") ?: return Result.failure(IllegalStateException("Invalid share code."))
            val targetType = enumValues<InviteTargetType>().firstOrNull { it.name == typeStr }
                ?: return Result.failure(IllegalStateException("Invalid share code."))
            val targetId = codeSnap.getString("targetId") ?: return Result.failure(IllegalStateException("Invalid share code."))
            val collection = collectionFor(targetType)
            val targetRef = db.collection(collection).document(targetId)

            val safeName = displayName.trim().ifBlank { "Member" }.take(50)
            val updates = mutableMapOf<String, Any>(
                "memberUids" to FieldValue.arrayUnion(uid),
                "lastJoinCode" to code,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (targetType == InviteTargetType.THREAD) {
                updates["memberNames.$uid"] = safeName
            }
            try {
                targetRef.update(updates).await()
                Result.success(InviteRedeemResult(targetType, targetId, alreadyMember = false))
            } catch (updateErr: Exception) {
                // If the caller is already a member, self-join rule fails; verify with a direct read.
                val existing = runCatching { targetRef.get().await() }.getOrNull()
                val members = (existing?.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                if (uid in members) {
                    Result.success(InviteRedeemResult(targetType, targetId, alreadyMember = true))
                } else {
                    throw updateErr
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, codePath)
            Result.failure(e)
        }
    }

    private fun collectionFor(type: InviteTargetType): String = when (type) {
        InviteTargetType.THREAD -> "threads"
        InviteTargetType.DOC -> "docs"
        InviteTargetType.WHITEBOARD -> "whiteboards"
        InviteTargetType.MEETING -> "meetings"
    }

    private suspend fun updateStar(collection: String, id: String, uid: String, starred: Boolean): Result<Unit> {
        val path = "$collection/$id"
        return try {
            db.collection(collection).document(id)
                .update(
                    mapOf(
                        "starredByUids" to if (starred) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteOwned(collection: String, id: String): Result<Unit> {
        val path = "$collection/$id"
        return try {
            db.collection(collection).document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
