package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cloud.CloudDoc
import com.example.cloud.CloudMessage
import com.example.cloud.CloudSyncRepository
import com.example.cloud.CloudThread
import com.example.cloud.CloudWhiteboard
import com.example.cloud.FirestoreErrorHandler
import com.example.cloud.InviteRedeemResult
import com.example.cloud.InviteTargetType
import com.example.data.ChatBookmarkEntity
import com.example.data.MeetingNoteEntity
import com.example.data.TeamChatMessageEntity
import com.example.data.TeamChatThreadEntity
import com.example.data.TeamFolderEntity
import com.example.data.WhiteboardEntity
import com.example.data.WorkspaceDocEntity
import com.example.data.WorkspaceRepository
import com.example.util.DocBlock
import com.example.util.DocCodec
import com.example.util.WhiteboardCodec
import com.example.util.WhiteboardDocument
import com.example.util.WorkspaceStorage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class WorkspaceViewModel(
    val currentUserId: String,
    private val repository: WorkspaceRepository,
    private val cloudSync: CloudSyncRepository,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _incomingChatAlert = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val incomingChatAlert: SharedFlow<String> = _incomingChatAlert.asSharedFlow()

    private val _cloudThreads = MutableStateFlow<List<CloudThread>>(emptyList())
    private val _cloudDocs = MutableStateFlow<List<CloudDoc>>(emptyList())
    private val _cloudWhiteboards = MutableStateFlow<List<CloudWhiteboard>>(emptyList())

    private val _unreadByThread = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val _observedStarredByThread = MutableStateFlow<Map<String, List<TeamChatMessageEntity>>>(emptyMap())
    private val messageThreadLookup = mutableMapOf<String, String>()
    private val lastSeenMessageAt = mutableMapOf<String, Long>()
    private val lastSentPreviewByThread = mutableMapOf<String, String>()
    private var threadsInitialized = false
    private var activeThreadId: String? = null

    val threads: StateFlow<List<TeamChatThreadEntity>> = combine(
        _cloudThreads,
        repository.threads,
        _unreadByThread,
    ) { cloud, local, unreadMap ->
        val localById = local.associateBy { it.id }
        cloud.map { ct ->
            val overlay = localById[ct.id]
            val memberLabels = ct.memberNames.values.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            TeamChatThreadEntity(
                id = ct.id,
                title = ct.title,
                isGroup = ct.groupChat,
                membersJson = json.encodeToString(memberLabels),
                folderId = overlay?.folderId,
                draftText = overlay?.draftText.orEmpty(),
                isStarred = currentUserId in ct.starredByUids,
                unreadCount = unreadMap[ct.id] ?: 0,
                lastMessagePreview = ct.lastMessagePreview,
                lastMessageHasImage = ct.lastMessagePreview.equals("Photo", ignoreCase = true),
                lastMessageTimeMillis = ct.lastMessageAtMillis,
                createdAtMillis = ct.createdAtMillis,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val totalUnread: StateFlow<Int> = _unreadByThread
        .map { it.values.sum() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val starredMessages: StateFlow<List<TeamChatMessageEntity>> = combine(
        _observedStarredByThread,
        repository.starredMessages,
    ) { byThread, localStarred ->
        val map = linkedMapOf<String, TeamChatMessageEntity>()
        localStarred.forEach { map[it.id] = it }
        byThread.values.flatten().forEach { map[it.id] = it }
        map.values.sortedByDescending { it.timestampMillis }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val fileMessages: StateFlow<List<TeamChatMessageEntity>> = repository.fileMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<TeamFolderEntity>> = repository.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bookmarks: StateFlow<List<ChatBookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val docs: StateFlow<List<WorkspaceDocEntity>> = _cloudDocs
        .map { list ->
            list.map { cd ->
                WorkspaceDocEntity(
                    id = cd.id,
                    title = cd.title,
                    blocksJson = DocCodec.encode(cd.blocks),
                    previewText = cd.previewText,
                    ownerName = cd.ownerName,
                    isStarred = currentUserId in cd.starredByUids,
                    createdAtMillis = cd.createdAtMillis,
                    updatedAtMillis = cd.updatedAtMillis,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val starredDocs: StateFlow<List<WorkspaceDocEntity>> = docs
        .map { list -> list.filter { it.isStarred } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val whiteboards: StateFlow<List<WhiteboardEntity>> = combine(
        _cloudWhiteboards,
        repository.whiteboards,
    ) { cloud, local ->
        val localById = local.associateBy { it.id }
        cloud.map { cw ->
            WhiteboardEntity(
                id = cw.id,
                title = cw.title,
                ownerName = cw.ownerName,
                canvasJson = WhiteboardCodec.encode(cw.document),
                thumbnailPath = localById[cw.id]?.thumbnailPath,
                isStarred = currentUserId in cw.starredByUids,
                isSharedWithMe = cw.ownerUid.isNotBlank() && cw.ownerUid != currentUserId,
                createdAtMillis = cw.createdAtMillis,
                updatedAtMillis = cw.updatedAtMillis,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val starredWhiteboards: StateFlow<List<WhiteboardEntity>> = whiteboards
        .map { list -> list.filter { it.isStarred } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val joinCodes: StateFlow<Map<String, String>> = combine(
        _cloudThreads,
        _cloudDocs,
        _cloudWhiteboards,
    ) { threadsList, docsList, boardsList ->
        buildMap {
            threadsList.forEach { it.joinCode?.takeIf(String::isNotBlank)?.let { c -> put(it.id, c) } }
            docsList.forEach { it.joinCode?.takeIf(String::isNotBlank)?.let { c -> put(it.id, c) } }
            boardsList.forEach { it.joinCode?.takeIf(String::isNotBlank)?.let { c -> put(it.id, c) } }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val ownerUids: StateFlow<Map<String, String>> = combine(
        _cloudThreads,
        _cloudDocs,
        _cloudWhiteboards,
    ) { threadsList, docsList, boardsList ->
        buildMap {
            threadsList.forEach { put(it.id, it.ownerUid) }
            docsList.forEach { put(it.id, it.ownerUid) }
            boardsList.forEach { put(it.id, it.ownerUid) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val meetingNotes: StateFlow<List<MeetingNoteEntity>> = repository.meetingNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            cloudSync.observeThreads(currentUserId)
                .catch { error ->
                    val fs = FirestoreErrorHandler.unwrapFirestoreException(error)
                    if (fs != null) {
                        _syncError.value = FirestoreErrorHandler.toUserMessage(fs)
                    } else if (error is CancellationException) {
                        throw error
                    } else {
                        _syncError.value = FirestoreErrorHandler.toUserMessage(error)
                    }
                    emit(emptyList())
                }
                .collect { list ->
                    if (threadsInitialized) {
                        list.forEach { thread ->
                            val prev = lastSeenMessageAt[thread.id] ?: 0L
                            val sentPreview = lastSentPreviewByThread[thread.id]
                            if (thread.lastMessageAtMillis > prev &&
                                thread.lastMessagePreview.isNotBlank() &&
                                thread.id != activeThreadId &&
                                thread.lastMessagePreview != sentPreview
                            ) {
                                _unreadByThread.update { map ->
                                    map + (thread.id to ((map[thread.id] ?: 0) + 1))
                                }
                                _incomingChatAlert.tryEmit("${thread.title}: ${thread.lastMessagePreview}")
                            }
                            if (thread.lastMessagePreview == sentPreview) {
                                lastSentPreviewByThread.remove(thread.id)
                            }
                            lastSeenMessageAt[thread.id] = maxOf(prev, thread.lastMessageAtMillis)
                        }
                    } else {
                        list.forEach { thread ->
                            lastSeenMessageAt[thread.id] = thread.lastMessageAtMillis
                        }
                        threadsInitialized = true
                    }
                    _cloudThreads.value = list
                }
        }

        viewModelScope.launch {
            cloudSync.observeDocs(currentUserId)
                .catch { error ->
                    val fs = FirestoreErrorHandler.unwrapFirestoreException(error)
                    if (fs != null) {
                        _syncError.value = FirestoreErrorHandler.toUserMessage(fs)
                    } else if (error is CancellationException) {
                        throw error
                    } else {
                        _syncError.value = FirestoreErrorHandler.toUserMessage(error)
                    }
                    emit(emptyList())
                }
                .collect { _cloudDocs.value = it }
        }

        viewModelScope.launch {
            cloudSync.observeWhiteboards(currentUserId)
                .catch { error ->
                    val fs = FirestoreErrorHandler.unwrapFirestoreException(error)
                    if (fs != null) {
                        _syncError.value = FirestoreErrorHandler.toUserMessage(fs)
                    } else if (error is CancellationException) {
                        throw error
                    } else {
                        _syncError.value = FirestoreErrorHandler.toUserMessage(error)
                    }
                    emit(emptyList())
                }
                .collect { _cloudWhiteboards.value = it }
        }
    }

    fun consumeSyncError() {
        _syncError.value = null
    }

    fun setActiveThreadId(threadId: String?) {
        activeThreadId = threadId
        if (threadId != null) {
            clearUnread(threadId)
        }
    }

    fun isOwnerOf(id: String): Boolean {
        val owner = ownerUids.value[id] ?: return true
        return owner == currentUserId
    }

    fun observeThread(id: String): Flow<TeamChatThreadEntity?> =
        threads.map { list -> list.firstOrNull { it.id == id } }

    fun observeMessages(threadId: String): Flow<List<TeamChatMessageEntity>> {
        val remoteFlow = cloudSync.observeMessages(threadId)
            .catch { error ->
                val fs = FirestoreErrorHandler.unwrapFirestoreException(error)
                if (fs != null) {
                    _syncError.value = FirestoreErrorHandler.toUserMessage(fs)
                } else if (error is CancellationException) {
                    throw error
                } else {
                    _syncError.value = FirestoreErrorHandler.toUserMessage(error)
                }
                emit(emptyList())
            }
        return combine(remoteFlow, repository.observeMessages(threadId)) { remote, local ->
            val localById = local.associateBy { it.id }
            remote.map { cm -> mapCloudMessage(cm, localById[cm.id]) }
        }.onEach { mapped ->
            mapped.forEach { messageThreadLookup[it.id] = threadId }
            val starred = mapped.filter { it.isStarred }
            _observedStarredByThread.update { current ->
                if (starred.isEmpty()) current - threadId else current + (threadId to starred)
            }
        }
    }

    private fun mapCloudMessage(cm: CloudMessage, local: TeamChatMessageEntity?): TeamChatMessageEntity {
        val hasLocalFile = !local?.attachmentPath.isNullOrBlank()
        val displayText = when {
            cm.text.isNotBlank() && !hasLocalFile && !cm.attachmentLabel.isNullOrBlank() ->
                "${cm.text}\n(Attachment on sender's device: ${cm.attachmentLabel})"
            cm.text.isBlank() && !hasLocalFile && !cm.attachmentLabel.isNullOrBlank() ->
                "Attachment (on sender's device): ${cm.attachmentLabel}"
            else -> cm.text
        }
        return TeamChatMessageEntity(
            id = cm.id,
            threadId = cm.threadId,
            senderName = cm.senderName,
            isLocal = cm.senderUid == currentUserId,
            text = displayText,
            attachmentPath = local?.attachmentPath,
            attachmentName = local?.attachmentName,
            attachmentMime = local?.attachmentMime,
            replyToId = cm.replyToId,
            replyToPreview = cm.replyToPreview,
            reactionsJson = json.encodeToString(cm.reactions),
            isStarred = currentUserId in cm.starredByUids,
            isEdited = cm.edited,
            timestampMillis = cm.createdAtMillis,
        )
    }

    fun observeDoc(id: String): Flow<WorkspaceDocEntity?> =
        docs.map { list -> list.firstOrNull { it.id == id } }

    fun observeWhiteboard(id: String): Flow<WhiteboardEntity?> = combine(
        whiteboards.map { list -> list.firstOrNull { it.id == id } },
        repository.observeWhiteboard(id),
    ) { cloud, local ->
        cloud ?: local
    }

    // Team Chat
    fun createThread(
        title: String,
        isGroup: Boolean,
        members: List<String>,
        folderId: String? = null,
        ownerName: String = "",
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val resolvedOwner = ownerName.trim().ifBlank {
                Firebase.auth.currentUser?.displayName.orEmpty().ifBlank { "You" }
            }
            cloudSync.createThread(
                title = title,
                groupChat = isGroup || members.size > 1,
                ownerName = resolvedOwner,
                extraMemberLabels = members,
            ).onSuccess { id ->
                if (folderId != null) {
                    repository.ensureLocalThreadCache(id, title, isGroup)
                    repository.setThreadFolder(id, folderId)
                }
                onCreated(id)
            }.onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun sendMessage(
        threadId: String,
        senderName: String,
        text: String,
        replyToId: String? = null,
        replyToPreview: String? = null,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val memberUids = _cloudThreads.value.firstOrNull { it.id == threadId }?.memberUids.orEmpty()
            lastSentPreviewByThread[threadId] = trimmed.take(200)
            cloudSync.sendMessage(
                threadId = threadId,
                memberUids = memberUids,
                senderName = senderName,
                text = trimmed,
                replyToId = replyToId,
                replyToPreview = replyToPreview,
            ).onFailure { err ->
                lastSentPreviewByThread.remove(threadId)
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
            repository.updateDraft(threadId, "")
        }
    }

    fun sendAttachment(
        context: Context,
        threadId: String,
        senderName: String,
        uri: Uri,
        caption: String = "",
        fallbackName: String = "attachment",
        onResult: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val saved = WorkspaceStorage.copyAttachmentFromUri(context, uri, fallbackName)
            if (saved == null) {
                onResult(false)
                return@launch
            }
            val msgId = UUID.randomUUID().toString()
            val thread = _cloudThreads.value.firstOrNull { it.id == threadId }
            val now = System.currentTimeMillis()
            val isImage = saved.mime.startsWith("image/", ignoreCase = true)
            val label = if (isImage) "Photo" else saved.name
            repository.cacheLocalAttachmentMessage(
                message = TeamChatMessageEntity(
                    id = msgId,
                    threadId = threadId,
                    senderName = senderName.ifBlank { "You" },
                    isLocal = true,
                    text = caption.trim(),
                    attachmentPath = saved.path,
                    attachmentName = saved.name,
                    attachmentMime = saved.mime,
                    timestampMillis = now,
                ),
                threadTitle = thread?.title ?: "Conversation",
            )
            val preview = caption.trim().ifBlank { label }.take(200)
            lastSentPreviewByThread[threadId] = preview
            cloudSync.sendMessage(
                threadId = threadId,
                memberUids = thread?.memberUids.orEmpty(),
                senderName = senderName,
                text = caption.trim(),
                attachmentLabel = label,
                messageId = msgId,
            ).onFailure { err ->
                lastSentPreviewByThread.remove(threadId)
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
            onResult(true)
        }
    }

    fun updateDraft(threadId: String, draft: String) {
        viewModelScope.launch {
            val thread = _cloudThreads.value.firstOrNull { it.id == threadId }
            if (draft.isNotEmpty() && thread != null) {
                repository.ensureLocalThreadCache(threadId, thread.title, thread.groupChat, thread.createdAtMillis)
            }
            repository.updateDraft(threadId, draft)
        }
    }

    fun clearUnread(threadId: String) {
        _unreadByThread.update { it - threadId }
        viewModelScope.launch { repository.clearUnread(threadId) }
    }

    fun setThreadStarred(threadId: String, starred: Boolean) {
        viewModelScope.launch {
            cloudSync.setThreadStarred(threadId, starred).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun setThreadFolder(threadId: String, folderId: String?) {
        viewModelScope.launch {
            val thread = _cloudThreads.value.firstOrNull { it.id == threadId }
            if (thread != null) {
                repository.ensureLocalThreadCache(threadId, thread.title, thread.groupChat, thread.createdAtMillis)
            }
            repository.setThreadFolder(threadId, folderId)
        }
    }

    fun updateThreadMembers(threadId: String, members: List<String>) {
        viewModelScope.launch {
            val thread = _cloudThreads.value.firstOrNull { it.id == threadId }
            if (thread != null) {
                cloudSync.updateThreadMemberLabels(threadId, thread.memberNames, members).onFailure { err ->
                    _syncError.value = FirestoreErrorHandler.toUserMessage(err)
                }
            } else {
                repository.updateThreadMembers(threadId, members)
            }
        }
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            cloudSync.deleteThread(threadId).onSuccess {
                repository.deleteThread(threadId)
            }.onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun editMessage(threadId: String, messageId: String, newText: String) {
        if (newText.trim().isEmpty()) return
        viewModelScope.launch {
            cloudSync.editMessage(threadId, messageId, newText).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun setMessageStarred(messageId: String, starred: Boolean, threadId: String = "") {
        viewModelScope.launch {
            val resolvedThread = threadId.ifBlank { messageThreadLookup[messageId].orEmpty() }
            if (resolvedThread.isNotBlank()) {
                cloudSync.setMessageStarred(resolvedThread, messageId, starred).onFailure { err ->
                    _syncError.value = FirestoreErrorHandler.toUserMessage(err)
                }
            }
            repository.setMessageStarred(messageId, starred)
        }
    }

    fun toggleMessageReaction(message: TeamChatMessageEntity, emoji: String, userName: String) {
        viewModelScope.launch {
            val map = runCatching {
                json.decodeFromString<Map<String, List<String>>>(message.reactionsJson)
            }.getOrDefault(emptyMap()).toMutableMap()
            val current = map[emoji].orEmpty().toMutableList()
            if (userName in current) current.remove(userName) else current.add(userName)
            if (current.isEmpty()) map.remove(emoji) else map[emoji] = current
            cloudSync.updateMessageReactions(message.threadId, message.id, map).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun deleteMessage(threadId: String, message: TeamChatMessageEntity) {
        viewModelScope.launch {
            cloudSync.deleteMessage(threadId, message.id).onSuccess {
                repository.deleteMessage(threadId, message)
            }.onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch { repository.createFolder(name) }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch { repository.deleteFolder(folderId) }
    }

    fun createBookmark(title: String, detail: String, threadId: String? = null) {
        viewModelScope.launch { repository.createBookmark(title, detail, threadId) }
    }

    fun deleteBookmark(bookmarkId: String) {
        viewModelScope.launch { repository.deleteBookmark(bookmarkId) }
    }

    // Docs
    fun createDoc(ownerName: String, title: String = "Untitled document", onCreated: (String) -> Unit) {
        viewModelScope.launch {
            cloudSync.createDoc(ownerName, title).onSuccess(onCreated).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun saveDoc(doc: WorkspaceDocEntity, title: String, blocks: List<DocBlock>) {
        viewModelScope.launch {
            cloudSync.saveDoc(doc.id, title, blocks).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun setDocStarred(id: String, starred: Boolean) {
        viewModelScope.launch {
            cloudSync.setDocStarred(id, starred).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun renameDoc(id: String, title: String) {
        if (title.trim().isEmpty()) return
        viewModelScope.launch {
            cloudSync.renameDoc(id, title).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun duplicateDoc(id: String) {
        viewModelScope.launch {
            val source = _cloudDocs.value.firstOrNull { it.id == id } ?: return@launch
            cloudSync.createDoc(
                ownerName = source.ownerName,
                title = "${source.title} (Copy)".take(100),
                blocks = source.blocks,
            ).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun deleteDoc(id: String) {
        viewModelScope.launch {
            cloudSync.deleteDoc(id).onSuccess {
                repository.deleteDoc(id)
            }.onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    // Whiteboards
    fun createWhiteboard(ownerName: String, title: String = "Untitled whiteboard", onCreated: (String) -> Unit) {
        viewModelScope.launch {
            cloudSync.createWhiteboard(ownerName, title).onSuccess(onCreated).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun saveWhiteboardWithThumbnail(
        context: Context,
        board: WhiteboardEntity,
        title: String,
        document: WhiteboardDocument,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            val cleanTitle = title.trim().ifEmpty { "Untitled whiteboard" }
            val thumbPath = if (document.isEmpty) {
                WorkspaceStorage.deleteFileIfExists(board.thumbnailPath)
                null
            } else {
                WorkspaceStorage.saveWhiteboardThumbnail(context.applicationContext, board.id, document)
            }
            val resolvedThumb = thumbPath ?: board.thumbnailPath.takeUnless { document.isEmpty }
            val existsInCloud = _cloudWhiteboards.value.any { it.id == board.id }
            if (existsInCloud) {
                repository.saveLocalWhiteboardThumbnail(
                    boardId = board.id,
                    title = cleanTitle,
                    ownerName = board.ownerName,
                    thumbPath = resolvedThumb,
                    isSharedWithMe = board.isSharedWithMe,
                )
                cloudSync.saveWhiteboard(board.id, cleanTitle, document).onFailure { err ->
                    _syncError.value = FirestoreErrorHandler.toUserMessage(err)
                }
            } else {
                repository.saveWhiteboard(
                    board.copy(
                        title = cleanTitle,
                        canvasJson = WhiteboardCodec.encode(document),
                        thumbnailPath = resolvedThumb,
                    ),
                )
            }
            onSaved()
        }
    }

    fun setWhiteboardStarred(id: String, starred: Boolean) {
        viewModelScope.launch {
            if (_cloudWhiteboards.value.any { it.id == id }) {
                cloudSync.setWhiteboardStarred(id, starred).onFailure { err ->
                    _syncError.value = FirestoreErrorHandler.toUserMessage(err)
                }
            } else {
                repository.setWhiteboardStarred(id, starred)
            }
        }
    }

    fun renameWhiteboard(id: String, title: String) {
        if (title.trim().isEmpty()) return
        viewModelScope.launch {
            cloudSync.renameWhiteboard(id, title).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun duplicateWhiteboard(id: String) {
        viewModelScope.launch {
            val source = _cloudWhiteboards.value.firstOrNull { it.id == id } ?: return@launch
            cloudSync.createWhiteboard(
                ownerName = source.ownerName,
                title = "${source.title} (Copy)".take(100),
                document = source.document,
            ).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
        }
    }

    fun deleteWhiteboard(board: WhiteboardEntity) {
        viewModelScope.launch {
            if (_cloudWhiteboards.value.any { it.id == board.id }) {
                cloudSync.deleteWhiteboard(board.id).onSuccess {
                    repository.deleteWhiteboard(board)
                }.onFailure { err ->
                    _syncError.value = FirestoreErrorHandler.toUserMessage(err)
                }
            } else {
                repository.deleteWhiteboard(board)
            }
        }
    }

    fun createShareCode(targetType: InviteTargetType, targetId: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val existing = joinCodes.value[targetId]
            onResult(cloudSync.createShareCode(targetType, targetId, existing))
        }
    }

    fun revokeShareCode(targetType: InviteTargetType, targetId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val code = joinCodes.value[targetId]
            if (code.isNullOrBlank()) {
                onResult(Result.success(Unit))
                return@launch
            }
            onResult(cloudSync.revokeShareCode(targetType, targetId, code))
        }
    }

    fun redeemShareCode(rawCode: String, displayName: String, onResult: (Result<InviteRedeemResult>) -> Unit) {
        viewModelScope.launch {
            val safe = displayName.trim().ifBlank {
                Firebase.auth.currentUser?.displayName.orEmpty().ifBlank { "Member" }
            }
            onResult(cloudSync.redeemInviteCode(rawCode, safe))
        }
    }

    fun exportWhiteboardPng(context: Context, title: String, document: WhiteboardDocument, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = WorkspaceStorage.exportWhiteboardPng(context, title, document)
            onResult(ok)
        }
    }

    fun exportTextFile(context: Context, title: String, content: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = WorkspaceStorage.exportTextFile(context, title, content)
            onResult(ok)
        }
    }

    // Meeting notes (local only)
    fun deleteMeetingNote(id: String) {
        viewModelScope.launch { repository.deleteMeetingNote(id) }
    }

    fun updateMeetingNote(note: MeetingNoteEntity, newContent: String) {
        viewModelScope.launch { repository.saveMeetingNote(note.copy(content = newContent)) }
    }

    companion object {
        fun factory(
            currentUserId: String,
            repository: WorkspaceRepository,
            cloudSync: CloudSyncRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                WorkspaceViewModel(currentUserId, repository, cloudSync) as T
        }
    }
}
