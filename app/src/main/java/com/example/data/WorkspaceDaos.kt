package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TeamChatDao {
    @Query(
        """
        SELECT * FROM team_threads
        ORDER BY CASE WHEN lastMessageTimeMillis > 0 THEN lastMessageTimeMillis ELSE createdAtMillis END DESC
        """,
    )
    fun observeThreads(): Flow<List<TeamChatThreadEntity>>

    @Query("SELECT * FROM team_threads WHERE id = :id LIMIT 1")
    fun observeThread(id: String): Flow<TeamChatThreadEntity?>

    @Query("SELECT * FROM team_threads WHERE id = :id LIMIT 1")
    suspend fun getThread(id: String): TeamChatThreadEntity?

    @Query("SELECT COALESCE(SUM(unreadCount), 0) FROM team_threads")
    fun observeTotalUnread(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(thread: TeamChatThreadEntity)

    @Query("UPDATE team_threads SET draftText = :draft WHERE id = :threadId")
    suspend fun updateDraft(threadId: String, draft: String)

    @Query("UPDATE team_threads SET isStarred = :starred WHERE id = :threadId")
    suspend fun setThreadStarred(threadId: String, starred: Boolean)

    @Query("UPDATE team_threads SET unreadCount = 0 WHERE id = :threadId")
    suspend fun clearUnread(threadId: String)

    @Query("UPDATE team_threads SET folderId = :folderId WHERE id = :threadId")
    suspend fun setThreadFolder(threadId: String, folderId: String?)

    @Query("UPDATE team_threads SET membersJson = :membersJson, isGroup = :isGroup WHERE id = :threadId")
    suspend fun updateMembers(threadId: String, membersJson: String, isGroup: Boolean)

    @Query("DELETE FROM team_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: String)

    @Query("SELECT * FROM team_messages WHERE threadId = :threadId ORDER BY timestampMillis ASC")
    fun observeMessages(threadId: String): Flow<List<TeamChatMessageEntity>>

    @Query("SELECT * FROM team_messages WHERE isStarred = 1 ORDER BY timestampMillis DESC")
    fun observeStarredMessages(): Flow<List<TeamChatMessageEntity>>

    @Query("SELECT * FROM team_messages WHERE attachmentPath IS NOT NULL AND attachmentPath != '' ORDER BY timestampMillis DESC")
    fun observeFileMessages(): Flow<List<TeamChatMessageEntity>>

    @Query("SELECT * FROM team_messages WHERE threadId = :threadId ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun getLatestMessage(threadId: String): TeamChatMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: TeamChatMessageEntity)

    @Query("UPDATE team_messages SET text = :text, isEdited = 1 WHERE id = :messageId")
    suspend fun editMessage(messageId: String, text: String)

    @Query("UPDATE team_messages SET isStarred = :starred WHERE id = :messageId")
    suspend fun setMessageStarred(messageId: String, starred: Boolean)

    @Query("UPDATE team_messages SET reactionsJson = :reactionsJson WHERE id = :messageId")
    suspend fun updateReactions(messageId: String, reactionsJson: String)

    @Query("DELETE FROM team_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)

    @Query("SELECT * FROM team_folders ORDER BY name COLLATE NOCASE ASC")
    fun observeFolders(): Flow<List<TeamFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: TeamFolderEntity)

    @Query("UPDATE team_threads SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderFromThreads(folderId: String)

    @Query("DELETE FROM team_folders WHERE id = :folderId")
    suspend fun deleteFolder(folderId: String)

    @Query("SELECT * FROM chat_bookmarks ORDER BY createdAtMillis DESC")
    fun observeBookmarks(): Flow<List<ChatBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: ChatBookmarkEntity)

    @Query("DELETE FROM chat_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: String)
}

@Dao
interface WorkspaceDocDao {
    @Query("SELECT * FROM workspace_docs ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<WorkspaceDocEntity>>

    @Query("SELECT * FROM workspace_docs WHERE isStarred = 1 ORDER BY updatedAtMillis DESC")
    fun observeStarred(): Flow<List<WorkspaceDocEntity>>

    @Query("SELECT * FROM workspace_docs WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<WorkspaceDocEntity?>

    @Query("SELECT * FROM workspace_docs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WorkspaceDocEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(doc: WorkspaceDocEntity)

    @Query("UPDATE workspace_docs SET isStarred = :starred WHERE id = :id")
    suspend fun setStarred(id: String, starred: Boolean)

    @Query("UPDATE workspace_docs SET title = :title, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun rename(id: String, title: String, updatedAt: Long)

    @Query("DELETE FROM workspace_docs WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface WhiteboardDao {
    @Query("SELECT * FROM whiteboards ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<WhiteboardEntity>>

    @Query("SELECT * FROM whiteboards WHERE isStarred = 1 ORDER BY updatedAtMillis DESC")
    fun observeStarred(): Flow<List<WhiteboardEntity>>

    @Query("SELECT * FROM whiteboards WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<WhiteboardEntity?>

    @Query("SELECT * FROM whiteboards WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WhiteboardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(board: WhiteboardEntity)

    @Query("UPDATE whiteboards SET isStarred = :starred WHERE id = :id")
    suspend fun setStarred(id: String, starred: Boolean)

    @Query("UPDATE whiteboards SET title = :title, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun rename(id: String, title: String, updatedAt: Long)

    @Query("DELETE FROM whiteboards WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MeetingNoteDao {
    @Query("SELECT * FROM meeting_notes ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<MeetingNoteEntity>>

    @Query("SELECT * FROM meeting_notes WHERE meetingId = :meetingId ORDER BY updatedAtMillis DESC LIMIT 1")
    suspend fun getLatestForMeeting(meetingId: String): MeetingNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: MeetingNoteEntity)

    @Query("DELETE FROM meeting_notes WHERE id = :id")
    suspend fun deleteById(id: String)
}
