package com.example.livekit

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Serializable
data class LiveKitVideoGrant(
    val room: String,
    val roomJoin: Boolean? = null,
    val canPublish: Boolean? = null,
    val canSubscribe: Boolean? = null,
    val canPublishData: Boolean? = null,
    val roomAdmin: Boolean? = null,
    val roomCreate: Boolean? = null,
    val roomList: Boolean? = null,
)

@Serializable
data class LiveKitParticipantMetadata(
    val isHost: Boolean,
)

@Serializable
private data class LiveKitJwtHeader(
    val alg: String = "HS256",
    val typ: String = "JWT",
)

@Serializable
private data class LiveKitJwtClaims(
    val exp: Long,
    val iat: Long,
    val nbf: Long,
    val iss: String,
    val sub: String? = null,
    val jti: String? = null,
    val name: String? = null,
    val metadata: String? = null,
    val video: LiveKitVideoGrant,
)

/**
 * Signs standard LiveKit HS256 access tokens for prototype builds when a backend
 * token server is not yet configured. Never logs keys, secrets, or signed tokens.
 */
object LiveKitTokenSigner {
    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
    }

    fun createRoomToken(
        apiKey: String,
        apiSecret: String,
        roomName: String,
        participantIdentity: String,
        participantName: String,
        isHost: Boolean,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
        ttlSeconds: Long = 14_400L,
    ): String {
        val safeKey = apiKey.trim()
        val safeSecret = apiSecret.trim()
        val safeRoom = roomName.trim()
        val safeIdentity = participantIdentity.trim().take(128)
        val safeName = participantName.trim().ifEmpty { "Guest" }.take(50)

        require(safeKey.isNotEmpty()) { "LiveKit API key is required." }
        require(safeSecret.isNotEmpty()) { "LiveKit API secret is required." }
        require(safeRoom.matches(Regex("^\\d{10}$"))) { "Meeting ID must be 10 digits." }
        require(safeIdentity.length >= 2) { "Participant identity is required." }

        val metadataJson = json.encodeToString(LiveKitParticipantMetadata(isHost = isHost))
        val claims = LiveKitJwtClaims(
            exp = nowEpochSeconds + ttlSeconds,
            iat = nowEpochSeconds,
            nbf = nowEpochSeconds - 5L,
            iss = safeKey,
            sub = safeIdentity,
            jti = safeIdentity,
            name = safeName,
            metadata = metadataJson,
            video = LiveKitVideoGrant(
                room = safeRoom,
                roomJoin = true,
                canPublish = true,
                canSubscribe = true,
                canPublishData = true,
                roomAdmin = isHost,
            ),
        )
        return sign(claims, safeSecret)
    }

    fun createAdminToken(
        apiKey: String,
        apiSecret: String,
        roomName: String,
        allowDelete: Boolean = false,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
        ttlSeconds: Long = 60L,
    ): String {
        val safeKey = apiKey.trim()
        val safeSecret = apiSecret.trim()
        val safeRoom = roomName.trim()
        require(safeKey.isNotEmpty()) { "LiveKit API key is required." }
        require(safeSecret.isNotEmpty()) { "LiveKit API secret is required." }
        require(safeRoom.matches(Regex("^\\d{10}$"))) { "Meeting ID must be 10 digits." }

        val claims = LiveKitJwtClaims(
            exp = nowEpochSeconds + ttlSeconds,
            iat = nowEpochSeconds,
            nbf = nowEpochSeconds - 5L,
            iss = safeKey,
            video = LiveKitVideoGrant(
                room = safeRoom,
                roomAdmin = if (allowDelete) null else true,
                roomCreate = if (allowDelete) true else null,
            ),
        )
        return sign(claims, safeSecret)
    }

    private fun sign(claims: LiveKitJwtClaims, secret: String): String {
        val headerEncoded = json.encodeToString(LiveKitJwtHeader())
            .encodeUtf8()
            .base64Url()
            .trimEnd('=')
        val payloadEncoded = json.encodeToString(claims)
            .encodeUtf8()
            .base64Url()
            .trimEnd('=')
        val signingInput = "$headerEncoded.$payloadEncoded"

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val signatureEncoded = mac.doFinal(signingInput.toByteArray(Charsets.UTF_8))
            .toByteString()
            .base64Url()
            .trimEnd('=')

        return "$signingInput.$signatureEncoded"
    }
}
