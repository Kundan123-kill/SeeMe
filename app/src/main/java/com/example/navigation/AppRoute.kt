package com.example.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable
    data object Onboarding : AppRoute

    @Serializable
    data object Home : AppRoute

    @Serializable
    data object TeamChat : AppRoute

    @Serializable
    data class TeamChatThread(
        val threadId: String,
    ) : AppRoute

    @Serializable
    data class TeamChatShortcut(
        val filter: String,
    ) : AppRoute

    @Serializable
    data class Docs(
        val initialSegment: Int = 0,
    ) : AppRoute

    @Serializable
    data class DocEditor(
        val docId: String,
    ) : AppRoute

    @Serializable
    data class WhiteboardEditor(
        val whiteboardId: String,
    ) : AppRoute

    @Serializable
    data object Calendar : AppRoute

    @Serializable
    data object More : AppRoute

    @Serializable
    data object MeetingHistory : AppRoute

    @Serializable
    data object MeetingNotes : AppRoute

    @Serializable
    data object StarredItems : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data class PreJoin(
        val meetingId: String,
        val isHost: Boolean = false,
        val initialTitle: String = "",
        val autoShareScreen: Boolean = false,
        val initialPasscode: String = "",
        val initialCameraOff: Boolean = false,
        val initialMicOff: Boolean = false,
        val overrideDisplayName: String = "",
    ) : AppRoute

    @Serializable
    data class InMeeting(
        val meetingId: String,
    ) : AppRoute

    @Serializable
    data class Schedule(
        val editMeetingId: String? = null,
        val initialDateMillis: Long? = null,
    ) : AppRoute

    @Serializable
    data object PrivacyPolicy : AppRoute

    @Serializable
    data object TermsOfService : AppRoute
}

enum class MainTab(val route: AppRoute) {
    HOME(AppRoute.Home),
    TEAM_CHAT(AppRoute.TeamChat),
    DOCS(AppRoute.Docs(initialSegment = 0)),
    CALENDAR(AppRoute.Calendar),
    MORE(AppRoute.More),
}
