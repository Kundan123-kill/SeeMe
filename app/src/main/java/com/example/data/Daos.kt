package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MeetingDao {
    @Query("SELECT * FROM meetings ORDER BY scheduledStartMillis ASC")
    fun observeAll(): Flow<List<MeetingEntity>>

    @Query("SELECT * FROM meetings WHERE isStarred = 1 ORDER BY scheduledStartMillis DESC")
    fun observeStarred(): Flow<List<MeetingEntity>>

    @Query("SELECT * FROM meetings WHERE status = 'UPCOMING' ORDER BY scheduledStartMillis ASC")
    fun observeUpcoming(): Flow<List<MeetingEntity>>

    @Query("SELECT * FROM meetings WHERE status = 'PAST' ORDER BY COALESCE(endedAtMillis, scheduledStartMillis) DESC")
    fun observePast(): Flow<List<MeetingEntity>>

    @Query("SELECT * FROM meetings WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MeetingEntity?

    @Query("SELECT * FROM meetings WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<MeetingEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(meeting: MeetingEntity)

    @Query("UPDATE meetings SET status = 'PAST', endedAtMillis = :endedAtMillis, durationMinutes = :durationMinutes WHERE id = :id")
    suspend fun markEnded(id: String, endedAtMillis: Long, durationMinutes: Int)

    @Query("UPDATE meetings SET isStarred = :starred WHERE id = :id")
    suspend fun setStarred(id: String, starred: Boolean)

    @Query("DELETE FROM meetings WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages WHERE meetingId = :meetingId ORDER BY timestampMillis ASC")
    fun observeMessagesForMeeting(meetingId: String): Flow<List<ChatMessageEntity>>

    @Query(
        """
        SELECT
            m.id AS meetingId,
            m.title AS meetingTitle,
            (SELECT c2.text FROM chat_messages c2 WHERE c2.meetingId = m.id ORDER BY c2.timestampMillis DESC LIMIT 1) AS lastMessageText,
            (SELECT c2.senderName FROM chat_messages c2 WHERE c2.meetingId = m.id ORDER BY c2.timestampMillis DESC LIMIT 1) AS lastSenderName,
            MAX(c.timestampMillis) AS lastTimestampMillis,
            COUNT(c.id) AS messageCount
        FROM chat_messages c
        INNER JOIN meetings m ON m.id = c.meetingId
        GROUP BY m.id
        ORDER BY lastTimestampMillis DESC
        """,
    )
    fun observeChatSummaries(): Flow<List<MeetingChatSummary>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE meetingId = :meetingId")
    suspend fun deleteForMeeting(meetingId: String)
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance_records WHERE meetingId = :meetingId ORDER BY joinedAtMillis ASC")
    fun observeForMeeting(meetingId: String): Flow<List<AttendanceRecordEntity>>

    @Query("SELECT * FROM attendance_records WHERE meetingId = :meetingId ORDER BY joinedAtMillis ASC")
    suspend fun getForMeeting(meetingId: String): List<AttendanceRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: AttendanceRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<AttendanceRecordEntity>)

    @Query("DELETE FROM attendance_records WHERE meetingId = :meetingId")
    suspend fun deleteForMeeting(meetingId: String)
}

