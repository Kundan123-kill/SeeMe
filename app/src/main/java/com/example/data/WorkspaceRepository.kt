package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class WorkspaceRepository(
    private val teamChatDao: TeamChatDao,
    private val docDao: WorkspaceDocDao,
    private val whiteboardDao: WhiteboardDao,
    private val meetingNoteDao: MeetingNoteDao,
) {
    private val json = Json { ignoreUnknownKeys = true }

    // Team Chat
    val threads: Flow<List<TeamChatThreadEntity>> = teamChatDao.observeThreads()
    val totalUnread: Flow<Int> = teamChatDao.observeTotalUnread()
    val starredMessages: Flow<List<TeamChatMessageEntity>> = teamChatDao.observeStarredMessages()
    val fileMessages: Flow<List<TeamChatMessageEntity>> = teamChatDao.observeFileMessages()
    val folders: Flow<List<TeamFolderEntity>> = teamChatDao.observeFolders()
    val bookmarks: Flow<List<ChatBookmarkEntity>> = teamChatDao.observeBookmarks()

    fun observeThread(id: String): Flow<TeamChatThreadEntity?> = teamChatDao.observeThread(id)
    fun observeMessages(threadId: String): Flow<List<TeamChatMessageEntity>> = teamChatDao.observeMessages(threadId)

    suspend fun createThread(title: String, isGroup: Boolean, members: List<String>, folderId: String? = null): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val cleanMembers = members.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        teamChatDao.upsertThread(
            TeamChatThreadEntity(
                id = id,
                title = title.trim().take(80),
                isGroup = isGroup || cleanMembers.size > 1,
                membersJson = json.encodeToString(cleanMembers),
                folderId = folderId,
                createdAtMillis = now,
            ),
        )
        return id
    }

    suspend fun sendMessage(
        threadId: String,
        senderName: String,
        text: String,
        attachmentPath: String? = null,
        attachmentName: String? = null,
        attachmentMime: String? = null,
        replyToId: String? = null,
        replyToPreview: String? = null,
    ) {
        val thread = teamChatDao.getThread(threadId) ?: return
        val now = System.currentTimeMillis()
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachmentPath.isNullOrBlank()) return
        val message = TeamChatMessageEntity(
            id = UUID.randomUUID().toString(),
            threadId = threadId,
            senderName = senderName.ifBlank { "You" },
            isLocal = true,
            text = trimmed,
            attachmentPath = attachmentPath,
            attachmentName = attachmentName,
            attachmentMime = attachmentMime,
            replyToId = replyToId,
            replyToPreview = replyToPreview,
            timestampMillis = now,
        )
        teamChatDao.upsertMessage(message)
        val isImage = message.isImageAttachment
        val preview = when {
            trimmed.isNotEmpty() -> trimmed.take(120)
            isImage -> "Photo"
            !attachmentName.isNullOrBlank() -> attachmentName
            else -> "Attachment"
        }
        teamChatDao.upsertThread(
            thread.copy(
                draftText = "",
                unreadCount = 0,
                lastMessagePreview = preview,
                lastMessageHasImage = isImage,
                lastMessageTimeMillis = now,
            ),
        )
    }

    suspend fun updateDraft(threadId: String, draft: String) = teamChatDao.updateDraft(threadId, draft)
    suspend fun clearUnread(threadId: String) = teamChatDao.clearUnread(threadId)
    suspend fun setThreadStarred(threadId: String, starred: Boolean) = teamChatDao.setThreadStarred(threadId, starred)
    suspend fun setThreadFolder(threadId: String, folderId: String?) = teamChatDao.setThreadFolder(threadId, folderId)

    suspend fun updateThreadMembers(threadId: String, members: List<String>) {
        val clean = members.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        teamChatDao.updateMembers(threadId, json.encodeToString(clean), clean.size > 1)
    }

    suspend fun deleteThread(threadId: String) = teamChatDao.deleteThread(threadId)

    suspend fun ensureLocalThreadCache(
        threadId: String,
        title: String,
        isGroup: Boolean = false,
        createdAtMillis: Long = System.currentTimeMillis(),
    ) {
        val existing = teamChatDao.getThread(threadId)
        if (existing == null) {
            teamChatDao.upsertThread(
                TeamChatThreadEntity(
                    id = threadId,
                    title = title.trim().ifBlank { "Conversation" }.take(80),
                    isGroup = isGroup,
                    createdAtMillis = createdAtMillis,
                ),
            )
        }
    }

    suspend fun cacheLocalAttachmentMessage(message: TeamChatMessageEntity, threadTitle: String = "Conversation") {
        ensureLocalThreadCache(message.threadId, threadTitle, createdAtMillis = message.timestampMillis)
        teamChatDao.upsertMessage(message)
    }

    suspend fun saveLocalWhiteboardThumbnail(
        boardId: String,
        title: String,
        ownerName: String,
        thumbPath: String?,
        isSharedWithMe: Boolean = false,
    ) {
        val existing = whiteboardDao.getById(boardId)
        val now = System.currentTimeMillis()
        whiteboardDao.upsert(
            (existing ?: WhiteboardEntity(
                id = boardId,
                title = title.trim().ifEmpty { "Untitled whiteboard" },
                ownerName = ownerName.ifBlank { "You" },
                isSharedWithMe = isSharedWithMe,
                createdAtMillis = now,
                updatedAtMillis = now,
            )).copy(
                title = title.trim().ifEmpty { "Untitled whiteboard" },
                thumbnailPath = thumbPath,
                updatedAtMillis = now,
            ),
        )
    }

    suspend fun editMessage(threadId: String, messageId: String, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        teamChatDao.editMessage(messageId, trimmed)
        refreshThreadPreview(threadId)
    }

    suspend fun setMessageStarred(messageId: String, starred: Boolean) =
        teamChatDao.setMessageStarred(messageId, starred)

    suspend fun toggleMessageReaction(message: TeamChatMessageEntity, emoji: String, userName: String) {
        val map = runCatching {
            json.decodeFromString<Map<String, List<String>>>(message.reactionsJson)
        }.getOrDefault(emptyMap()).toMutableMap()
        val current = map[emoji].orEmpty().toMutableList()
        if (userName in current) current.remove(userName) else current.add(userName)
        if (current.isEmpty()) map.remove(emoji) else map[emoji] = current
        teamChatDao.updateReactions(message.id, json.encodeToString(map))
    }

    suspend fun deleteMessage(threadId: String, message: TeamChatMessageEntity) {
        message.attachmentPath?.let { path -> runCatching { File(path).delete() } }
        teamChatDao.deleteMessage(message.id)
        refreshThreadPreview(threadId)
    }

    private suspend fun refreshThreadPreview(threadId: String) {
        val thread = teamChatDao.getThread(threadId) ?: return
        val latest = teamChatDao.getLatestMessage(threadId)
        val preview = when {
            latest == null -> ""
            latest.text.isNotBlank() -> latest.text.take(120)
            latest.isImageAttachment -> "Photo"
            !latest.attachmentName.isNullOrBlank() -> latest.attachmentName
            else -> "Attachment"
        }
        teamChatDao.upsertThread(
            thread.copy(
                lastMessagePreview = preview,
                lastMessageHasImage = latest?.isImageAttachment == true,
                lastMessageTimeMillis = latest?.timestampMillis ?: 0L,
            ),
        )
    }

    suspend fun createFolder(name: String) {
        val trimmed = name.trim().take(40)
        if (trimmed.isEmpty()) return
        teamChatDao.upsertFolder(
            TeamFolderEntity(
                id = UUID.randomUUID().toString(),
                name = trimmed,
                createdAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteFolder(folderId: String) {
        teamChatDao.clearFolderFromThreads(folderId)
        teamChatDao.deleteFolder(folderId)
    }

    suspend fun createBookmark(title: String, detail: String, threadId: String? = null) {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) return
        teamChatDao.upsertBookmark(
            ChatBookmarkEntity(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                detail = detail.trim().take(300),
                threadId = threadId,
                createdAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteBookmark(bookmarkId: String) = teamChatDao.deleteBookmark(bookmarkId)

    // Docs
    val docs: Flow<List<WorkspaceDocEntity>> = docDao.observeAll()
    val starredDocs: Flow<List<WorkspaceDocEntity>> = docDao.observeStarred()
    fun observeDoc(id: String): Flow<WorkspaceDocEntity?> = docDao.observeById(id)
    suspend fun getDoc(id: String): WorkspaceDocEntity? = docDao.getById(id)

    suspend fun createDoc(ownerName: String, title: String = "Untitled document"): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        docDao.upsert(
            WorkspaceDocEntity(
                id = id,
                title = title.trim().ifEmpty { "Untitled document" },
                ownerName = ownerName.ifBlank { "You" },
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
        return id
    }

    suspend fun saveDoc(doc: WorkspaceDocEntity) =
        docDao.upsert(doc.copy(updatedAtMillis = System.currentTimeMillis()))

    suspend fun setDocStarred(id: String, starred: Boolean) = docDao.setStarred(id, starred)

    suspend fun renameDoc(id: String, title: String) {
        val clean = title.trim().take(100)
        if (clean.isEmpty()) return
        docDao.rename(id, clean, System.currentTimeMillis())
    }

    suspend fun duplicateDoc(id: String): String? {
        val source = docDao.getById(id) ?: return null
        val copyId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        docDao.upsert(
            source.copy(
                id = copyId,
                title = "${source.title} (Copy)".take(100),
                isStarred = false,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
        return copyId
    }

    suspend fun deleteDoc(id: String) = docDao.deleteById(id)

    // Whiteboards
    val whiteboards: Flow<List<WhiteboardEntity>> = whiteboardDao.observeAll()
    val starredWhiteboards: Flow<List<WhiteboardEntity>> = whiteboardDao.observeStarred()
    fun observeWhiteboard(id: String): Flow<WhiteboardEntity?> = whiteboardDao.observeById(id)
    suspend fun getWhiteboard(id: String): WhiteboardEntity? = whiteboardDao.getById(id)

    suspend fun createWhiteboard(ownerName: String, title: String = "Untitled whiteboard"): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        whiteboardDao.upsert(
            WhiteboardEntity(
                id = id,
                title = title.trim().ifEmpty { "Untitled whiteboard" },
                ownerName = ownerName.ifBlank { "You" },
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
        return id
    }

    suspend fun saveWhiteboard(board: WhiteboardEntity) =
        whiteboardDao.upsert(board.copy(updatedAtMillis = System.currentTimeMillis()))

    suspend fun setWhiteboardStarred(id: String, starred: Boolean) = whiteboardDao.setStarred(id, starred)

    suspend fun renameWhiteboard(id: String, title: String) {
        val clean = title.trim().take(100)
        if (clean.isEmpty()) return
        whiteboardDao.rename(id, clean, System.currentTimeMillis())
    }

    suspend fun duplicateWhiteboard(id: String): String? {
        val source = whiteboardDao.getById(id) ?: return null
        val copyId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        whiteboardDao.upsert(
            source.copy(
                id = copyId,
                title = "${source.title} (Copy)".take(100),
                isStarred = false,
                thumbnailPath = null,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
        return copyId
    }

    suspend fun deleteWhiteboard(board: WhiteboardEntity) {
        board.thumbnailPath?.let { path -> runCatching { File(path).delete() } }
        whiteboardDao.deleteById(board.id)
    }

    // Meeting Notes
    val meetingNotes: Flow<List<MeetingNoteEntity>> = meetingNoteDao.observeAll()
    suspend fun getLatestNoteForMeeting(meetingId: String): MeetingNoteEntity? =
        meetingNoteDao.getLatestForMeeting(meetingId)

    suspend fun saveMeetingNote(note: MeetingNoteEntity) =
        meetingNoteDao.upsert(note.copy(updatedAtMillis = System.currentTimeMillis()))

    suspend fun deleteMeetingNote(id: String) = meetingNoteDao.deleteById(id)
}
