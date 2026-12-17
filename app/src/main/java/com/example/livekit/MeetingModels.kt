package com.example.livekit

import io.livekit.android.room.track.VideoTrack

enum class MeetingLayoutMode {
    GRID,
    SPEAKER,
}

enum class ConnectionState {
    IDLE,
    CONNECTING,
    WAITING_FOR_HOST,
    CONNECTED,
    RECONNECTING,
    LOCAL_ONLY,
    DISCONNECTED,
}

enum class SignalQuality {
    GOOD,
    FAIR,
    POOR,
    UNKNOWN,
}

data class ParticipantUi(
    val identity: String,
    val name: String,
    val isLocal: Boolean,
    val isHost: Boolean,
    val isMicEnabled: Boolean,
    val isCameraEnabled: Boolean,
    val isScreenSharing: Boolean,
    val isSpeaking: Boolean,
    val isHandRaised: Boolean,
    val raisedHandAtMillis: Long? = null,
    val avatarPath: String? = null,
    val videoTrack: VideoTrack? = null,
    val screenShareTrack: VideoTrack? = null,
)

data class WaitingGuest(
    val identity: String,
    val name: String,
    val requestedAtMillis: Long = System.currentTimeMillis(),
)

data class FloatingReaction(
    val id: String,
    val emoji: String,
    val senderName: String,
    val horizontalFraction: Float,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

enum class MeetingPanel {
    NONE,
    PARTICIPANTS,
    CHAT,
    MORE,
    NOTES,
    AUDIO_OUTPUT,
    WHITEBOARD,
}
