package com.example.data

import kotlinx.coroutines.flow.Flow

class MeetingRepository(
    private val meetingDao: MeetingDao,
    private val chatDao: ChatDao,
    private val attendanceDao: AttendanceDao,
) {
    val allMeetings: Flow<List<MeetingEntity>> = meetingDao.observeAll()
    val starredMeetings: Flow<List<MeetingEntity>> = meetingDao.observeStarred()
    val upcomingMeetings: Flow<List<MeetingEntity>> = meetingDao.observeUpcoming()
    val pastMeetings: Flow<List<MeetingEntity>> = meetingDao.observePast()
    val chatSummaries: Flow<List<MeetingChatSummary>> = chatDao.observeChatSummaries()

    fun observeMeeting(id: String): Flow<MeetingEntity?> = meetingDao.observeById(id)

    suspend fun getMeeting(id: String): MeetingEntity? = meetingDao.getById(id)

    suspend fun upsertMeeting(meeting: MeetingEntity) = meetingDao.upsert(meeting)

    suspend fun ensureMeetingExists(
        id: String,
        title: String,
        isHost: Boolean,
        waitingRoomEnabled: Boolean,
        passcodeEnabled: Boolean,
        passcode: String,
    ) {
        val existing = meetingDao.getById(id)
        if (existing == null) {
            meetingDao.upsert(
                MeetingEntity(
                    id = id,
                    title = title,
                    scheduledStartMillis = System.currentTimeMillis(),
                    durationMinutes = 1,
                    waitingRoomEnabled = waitingRoomEnabled,
                    passcodeEnabled = passcodeEnabled,
                    passcode = passcode,
                    isHost = isHost,
                    status = MeetingStatus.PAST.name,
                ),
            )
        }
    }

    suspend fun markMeetingEnded(id: String, startedAtMillis: Long, endedAtMillis: Long) {
        val elapsedMinutes = ((endedAtMillis - startedAtMillis) / 60_000L).toInt().coerceAtLeast(1)
        meetingDao.markEnded(id, endedAtMillis, elapsedMinutes)
    }

    suspend fun deleteMeeting(id: String) = meetingDao.deleteById(id)

    suspend fun setMeetingStarred(id: String, starred: Boolean) = meetingDao.setStarred(id, starred)

    fun observeChatMessages(meetingId: String): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessagesForMeeting(meetingId)

    suspend fun addChatMessage(message: ChatMessageEntity) = chatDao.insert(message)

    suspend fun deleteChatHistory(meetingId: String) = chatDao.deleteForMeeting(meetingId)

    fun observeAttendance(meetingId: String): Flow<List<AttendanceRecordEntity>> =
        attendanceDao.observeForMeeting(meetingId)

    suspend fun getAttendance(meetingId: String): List<AttendanceRecordEntity> =
        attendanceDao.getForMeeting(meetingId)

    suspend fun upsertAttendance(record: AttendanceRecordEntity) = attendanceDao.upsert(record)

    suspend fun upsertAttendanceAll(records: List<AttendanceRecordEntity>) = attendanceDao.upsertAll(records)

    suspend fun deleteAttendance(meetingId: String) = attendanceDao.deleteForMeeting(meetingId)
}
