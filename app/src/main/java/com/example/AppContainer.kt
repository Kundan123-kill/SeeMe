package com.example

import android.content.Context
import com.example.cloud.CloudSyncRepository
import com.example.data.AppDatabase
import com.example.data.MeetingRepository
import com.example.data.UserPreferencesRepository
import com.example.data.WorkspaceRepository
import com.example.livekit.LiveKitRoomController
import com.example.livekit.LiveKitTokenClient
import com.example.media.LiveCaptionsController
import com.example.media.MeetingReminderScheduler
import com.example.media.MicLevelMonitor

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val meetingRepository: MeetingRepository = MeetingRepository(
        meetingDao = database.meetingDao(),
        chatDao = database.chatDao(),
        attendanceDao = database.attendanceDao(),
    )
    val workspaceRepository: WorkspaceRepository = WorkspaceRepository(
        teamChatDao = database.teamChatDao(),
        docDao = database.workspaceDocDao(),
        whiteboardDao = database.whiteboardDao(),
        meetingNoteDao = database.meetingNoteDao(),
    )
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val tokenClient: LiveKitTokenClient = LiveKitTokenClient()
    val roomController: LiveKitRoomController = LiveKitRoomController(appContext)
    val micLevelMonitor: MicLevelMonitor = MicLevelMonitor()
    val captionsController: LiveCaptionsController = LiveCaptionsController(appContext)
    val reminderScheduler: MeetingReminderScheduler = MeetingReminderScheduler(appContext)
    val cloudSync: CloudSyncRepository by lazy { CloudSyncRepository(appContext) }
}
