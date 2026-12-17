package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MeetingStatus {
    UPCOMING,
    PAST,
}

@Entity(tableName = "meetings")
data class MeetingEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    val scheduledStartMillis: Long,
    val durationMinutes: Int = 30,
    val waitingRoomEnabled: Boolean = false,
    val passcodeEnabled: Boolean = false,
    val passcode: String = "",
    val isHost: Boolean = true,
    val status: String = MeetingStatus.UPCOMING.name,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val endedAtMillis: Long? = null,
    @ColumnInfo(defaultValue = "0") val isStarred: Boolean = false,
) {
    val meetingStatus: MeetingStatus
        get() = runCatching { MeetingStatus.valueOf(status) }.getOrDefault(MeetingStatus.UPCOMING)
}

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["meetingId"])],
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val senderIdentity: String,
    val senderName: String,
    val text: String,
    val timestampMillis: Long,
    val isLocal: Boolean,
)

data class MeetingChatSummary(
    val meetingId: String,
    val meetingTitle: String,
    val lastMessageText: String,
    val lastSenderName: String,
    val lastTimestampMillis: Long,
    val messageCount: Int,
)

@Entity(
    tableName = "attendance_records",
    indices = [Index(value = ["meetingId"])],
)
data class AttendanceRecordEntity(
    @PrimaryKey val id: String,
    val meetingId: String,
    val participantIdentity: String,
    val participantName: String,
    val joinedAtMillis: Long,
    val leftAtMillis: Long? = null,
    val durationSeconds: Int = 0,
)

