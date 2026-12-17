package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "team_folders")
data class TeamFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "team_threads",
    indices = [Index(value = ["folderId"])],
)
data class TeamChatThreadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val isGroup: Boolean = false,
    val membersJson: String = "[]",
    val folderId: String? = null,
    val draftText: String = "",
    val isStarred: Boolean = false,
    val unreadCount: Int = 0,
    val lastMessagePreview: String = "",
    val lastMessageHasImage: Boolean = false,
    val lastMessageTimeMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "team_messages",
    foreignKeys = [
        ForeignKey(
            entity = TeamChatThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["threadId"])],
)
data class TeamChatMessageEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val senderName: String,
    val isLocal: Boolean = true,
    val text: String = "",
    val attachmentPath: String? = null,
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val replyToId: String? = null,
    val replyToPreview: String? = null,
    val reactionsJson: String = "{}",
    val isStarred: Boolean = false,
    val isEdited: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
) {
    val isImageAttachment: Boolean
        get() = !attachmentPath.isNullOrBlank() &&
            attachmentMime?.startsWith("image/", ignoreCase = true) == true

    val hasAnyAttachment: Boolean
        get() = !attachmentPath.isNullOrBlank()
}

@Entity(tableName = "chat_bookmarks")
data class ChatBookmarkEntity(
    @PrimaryKey val id: String,
    val title: String,
    val detail: String,
    val threadId: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "workspace_docs")
data class WorkspaceDocEntity(
    @PrimaryKey val id: String,
    val title: String,
    val blocksJson: String = "[]",
    val previewText: String = "",
    val ownerName: String = "",
    val isStarred: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "whiteboards")
data class WhiteboardEntity(
    @PrimaryKey val id: String,
    val title: String,
    val ownerName: String = "",
    val canvasJson: String = "{}",
    val thumbnailPath: String? = null,
    val isStarred: Boolean = false,
    val isSharedWithMe: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "meeting_notes",
    indices = [Index(value = ["meetingId"])],
)
data class MeetingNoteEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val meetingTitle: String,
    val content: String = "",
    val usedCaptionsTranscript: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)
