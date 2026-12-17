package com.example.livekit

import kotlinx.serialization.Serializable

object SignalTopics {
    const val CHAT = "ksmeet.chat"
    const val REACTION = "ksmeet.reaction"
    const val HAND = "ksmeet.hand"
    const val ROOM_CONTROL = "ksmeet.control"
    const val WAITING = "ksmeet.waiting"
    const val WHITEBOARD = "seeme.whiteboard"
    const val CAPTIONS = "seeme.captions"
}

@Serializable
data class ChatPacket(
    val id: String,
    val senderIdentity: String,
    val senderName: String,
    val text: String,
    val timestampMillis: Long,
)

@Serializable
data class ReactionPacket(
    val id: String,
    val emoji: String,
    val senderName: String,
)

@Serializable
data class HandPacket(
    val raised: Boolean,
)

@Serializable
data class RoomControlPacket(
    val action: String, // "mute_all", "mute_one", "remove_one", "end_all", "lock_state", "waiting_state", "policy", "lower_hand", "lower_all_hands"
    val targetIdentity: String? = null,
    val enabled: Boolean? = null,
    val allowUnmute: Boolean? = null,
    val allowScreenShare: Boolean? = null,
    val allowChat: Boolean? = null,
)

@Serializable
data class WaitingPacket(
    val action: String, // "knock", "admit", "deny"
    val participantIdentity: String,
    val participantName: String,
)

@Serializable
data class WhiteboardSyncPacket(
    val action: String, // "open", "close", "snapshot", "sync_request", "permission"
    val version: Long = 0L,
    val editableByAll: Boolean = false,
    val documentJson: String? = null,
)

@Serializable
data class CaptionPacket(
    val speakerName: String,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
)

@Serializable
data class CreateRoomRequest(
    val roomName: String,
    val hostIdentity: String,
    val hostName: String,
    val passcodeEnabled: Boolean = false,
    val passcode: String? = null,
    val waitingRoomEnabled: Boolean = false,
    val locked: Boolean = false,
    val allowUnmute: Boolean = true,
    val allowScreenShare: Boolean = true,
    val allowChat: Boolean = true,
)

@Serializable
data class RoomPolicyRequest(
    val roomName: String,
    val hostIdentity: String,
    val locked: Boolean? = null,
    val waitingRoomEnabled: Boolean? = null,
    val allowUnmute: Boolean? = null,
    val allowScreenShare: Boolean? = null,
    val allowChat: Boolean? = null,
)

@Serializable
data class TokenRequest(
    val roomName: String,
    val participantIdentity: String,
    val participantName: String,
    val isHost: Boolean,
    val passcode: String? = null,
)

@Serializable
data class TokenResponse(
    val token: String = "",
    val url: String? = null,
    val hostToken: String? = null,
    val waiting: Boolean = false,
    val error: String? = null,
)

@Serializable
data class HostActionRequest(
    val roomName: String,
    val hostIdentity: String,
    val targetIdentity: String? = null,
)

@Serializable
data class WaitingGuestDto(
    val identity: String,
    val name: String,
    val requestedAt: Long = 0L,
)

@Serializable
data class WaitingListResponse(
    val guests: List<WaitingGuestDto> = emptyList(),
)

data class HealthCheckResult(
    val reachable: Boolean,
    val message: String,
    val latencyMs: Long? = null,
)

class TokenServerException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)
