package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MeetingEntity::class,
        ChatMessageEntity::class,
        TeamFolderEntity::class,
        TeamChatThreadEntity::class,
        TeamChatMessageEntity::class,
        ChatBookmarkEntity::class,
        WorkspaceDocEntity::class,
        WhiteboardEntity::class,
        MeetingNoteEntity::class,
        AttendanceRecordEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun meetingDao(): MeetingDao
    abstract fun chatDao(): ChatDao
    abstract fun teamChatDao(): TeamChatDao
    abstract fun workspaceDocDao(): WorkspaceDocDao
    abstract fun whiteboardDao(): WhiteboardDao
    abstract fun meetingNoteDao(): MeetingNoteDao
    abstract fun attendanceDao(): AttendanceDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meetings ADD COLUMN isStarred INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS team_folders (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS team_threads (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        isGroup INTEGER NOT NULL,
                        membersJson TEXT NOT NULL,
                        folderId TEXT,
                        draftText TEXT NOT NULL,
                        isStarred INTEGER NOT NULL,
                        unreadCount INTEGER NOT NULL,
                        lastMessagePreview TEXT NOT NULL,
                        lastMessageHasImage INTEGER NOT NULL,
                        lastMessageTimeMillis INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_team_threads_folderId ON team_threads(folderId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS team_messages (
                        id TEXT NOT NULL PRIMARY KEY,
                        threadId TEXT NOT NULL,
                        senderName TEXT NOT NULL,
                        isLocal INTEGER NOT NULL,
                        text TEXT NOT NULL,
                        attachmentPath TEXT,
                        attachmentName TEXT,
                        attachmentMime TEXT,
                        replyToId TEXT,
                        replyToPreview TEXT,
                        reactionsJson TEXT NOT NULL,
                        isStarred INTEGER NOT NULL,
                        isEdited INTEGER NOT NULL,
                        timestampMillis INTEGER NOT NULL,
                        FOREIGN KEY(threadId) REFERENCES team_threads(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_team_messages_threadId ON team_messages(threadId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_bookmarks (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        detail TEXT NOT NULL,
                        threadId TEXT,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS workspace_docs (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        blocksJson TEXT NOT NULL,
                        previewText TEXT NOT NULL,
                        ownerName TEXT NOT NULL,
                        isStarred INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS whiteboards (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        ownerName TEXT NOT NULL,
                        canvasJson TEXT NOT NULL,
                        thumbnailPath TEXT,
                        isStarred INTEGER NOT NULL,
                        isSharedWithMe INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS meeting_notes (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        meetingTitle TEXT NOT NULL,
                        content TEXT NOT NULL,
                        usedCaptionsTranscript INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_meeting_notes_meetingId ON meeting_notes(meetingId)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS attendance_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        participantIdentity TEXT NOT NULL,
                        participantName TEXT NOT NULL,
                        joinedAtMillis INTEGER NOT NULL,
                        leftAtMillis INTEGER,
                        durationSeconds INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attendance_records_meetingId ON attendance_records(meetingId)")
            }
        }

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ks_meet.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
    }
}
