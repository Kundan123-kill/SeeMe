package com.example.livekit

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
private data class TwirpRoomRequest(
    val room: String,
    val identity: String? = null,
    @SerialName("track_sid") val trackSid: String? = null,
    val muted: Boolean? = null,
)

@Serializable
private data class TwirpListParticipantsResponse(
    val participants: List<TwirpParticipant> = emptyList(),
)

@Serializable
private data class TwirpParticipant(
    val identity: String = "",
    val tracks: List<TwirpTrack> = emptyList(),
)

@Serializable
private data class TwirpTrack(
    val sid: String = "",
    val type: JsonPrimitive? = null,
    val muted: Boolean = false,
)

@Serializable
private data class ErrorEnvelope(
    val error: String? = null,
)

class LiveKitTokenClient {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val healthClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun createRoom(
        request: CreateRoomRequest,
        existingHostToken: String? = null,
    ): Result<TokenResponse> = withContext(Dispatchers.IO) {
        when (LiveKitConfig.authMode) {
            LiveKitAuthMode.TOKEN_SERVER -> runCatching {
                val url = LiveKitConfig.adminEndpoint("create")
                    ?: throw IllegalStateException("Token server create endpoint unavailable.")
                val payload = json.encodeToString(request)
                val builder = Request.Builder()
                    .url(url)
                    .post(payload.toRequestBody(jsonMediaType))
                    .header("Accept", "application/json")
                if (!existingHostToken.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $existingHostToken")
                }
                client.newCall(builder.build()).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val serverMsg = parseErrorMessage(body)
                        throw TokenServerException(
                            response.code,
                            serverMsg ?: defaultHttpMessage(response.code),
                        )
                    }
                    val parsed = json.decodeFromString<TokenResponse>(body)
                    if (parsed.token.isBlank()) {
                        throw IOException("Token server returned an empty access token.")
                    }
                    parsed
                }
            }
            LiveKitAuthMode.DIRECT_PROTOTYPE -> fetchToken(
                TokenRequest(
                    roomName = request.roomName,
                    participantIdentity = request.hostIdentity,
                    participantName = request.hostName,
                    isHost = true,
                    passcode = request.passcode,
                ),
            )
            else -> Result.failure(IllegalStateException(LiveKitConfig.statusSummary()))
        }
    }

    suspend fun fetchToken(request: TokenRequest): Result<TokenResponse> =
        withContext(Dispatchers.IO) {
            when (LiveKitConfig.authMode) {
                LiveKitAuthMode.TOKEN_SERVER -> fetchFromServer(request)
                LiveKitAuthMode.DIRECT_PROTOTYPE -> runCatching {
                    val token = LiveKitTokenSigner.createRoomToken(
                        apiKey = LiveKitConfig.apiKey,
                        apiSecret = LiveKitConfig.apiSecret,
                        roomName = request.roomName,
                        participantIdentity = request.participantIdentity,
                        participantName = request.participantName,
                        isHost = request.isHost,
                    )
                    TokenResponse(
                        token = token,
                        url = LiveKitConfig.liveKitUrl,
                        hostToken = null,
                    )
                }
                else -> Result.failure(IllegalStateException(LiveKitConfig.statusSummary()))
            }
        }

    suspend fun updateRoomPolicy(
        hostToken: String?,
        request: RoomPolicyRequest,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (LiveKitConfig.authMode != LiveKitAuthMode.TOKEN_SERVER) {
            return@withContext Result.success(Unit)
        }
        val url = LiveKitConfig.adminEndpoint("policy")
            ?: return@withContext Result.failure(IllegalStateException("Policy endpoint unavailable."))
        if (hostToken.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Host authorization token unavailable."))
        }
        runCatching {
            val payload = json.encodeToString(request)
            val httpRequest = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(jsonMediaType))
                .header("Authorization", "Bearer $hostToken")
                .header("Accept", "application/json")
                .build()
            client.newCall(httpRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    throw TokenServerException(
                        response.code,
                        parseErrorMessage(response.body?.string().orEmpty()) ?: "Policy update failed (HTTP ${response.code}).",
                    )
                }
            }
        }
    }

    suspend fun fetchWaitingGuests(
        roomName: String,
        hostIdentity: String,
        hostToken: String?,
    ): Result<List<WaitingGuestDto>> = withContext(Dispatchers.IO) {
        if (LiveKitConfig.authMode != LiveKitAuthMode.TOKEN_SERVER || hostToken.isNullOrBlank()) {
            return@withContext Result.success(emptyList())
        }
        val url = LiveKitConfig.adminEndpoint("waiting")
            ?: return@withContext Result.success(emptyList())
        runCatching {
            val payload = json.encodeToString(HostActionRequest(roomName = roomName, hostIdentity = hostIdentity))
            val httpRequest = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(jsonMediaType))
                .header("Authorization", "Bearer $hostToken")
                .header("Accept", "application/json")
                .build()
            client.newCall(httpRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw TokenServerException(response.code, "Could not fetch waiting room (HTTP ${response.code}).")
                }
                json.decodeFromString<WaitingListResponse>(body).guests
            }
        }
    }

    suspend fun sendHostAdminAction(
        action: String,
        hostToken: String?,
        request: HostActionRequest,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (action !in setOf("mute", "remove", "end", "admit", "deny")) {
            return@withContext Result.failure(IllegalArgumentException("Unsupported host action."))
        }
        when (LiveKitConfig.authMode) {
            LiveKitAuthMode.TOKEN_SERVER -> sendHostActionViaServer(action, hostToken, request)
            LiveKitAuthMode.DIRECT_PROTOTYPE -> {
                if (action in setOf("admit", "deny")) {
                    Result.success(Unit)
                } else {
                    sendHostActionViaTwirp(action, request)
                }
            }
            else -> Result.failure(IllegalStateException("LiveKit admin API is unavailable."))
        }
    }

    suspend fun checkHealth(): HealthCheckResult = withContext(Dispatchers.IO) {
        val started = SystemClock.elapsedRealtime()
        when (LiveKitConfig.authMode) {
            LiveKitAuthMode.TOKEN_SERVER -> {
                val url = LiveKitConfig.healthEndpoint
                    ?: return@withContext HealthCheckResult(false, "Token server URL is invalid.")
                runCatching {
                    val req = Request.Builder().url(url).get().header("Accept", "application/json").build()
                    healthClient.newCall(req).execute().use { response ->
                        val elapsed = SystemClock.elapsedRealtime() - started
                        val body = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            return@runCatching HealthCheckResult(false, "Server returned HTTP ${response.code}.", elapsed)
                        }
                        val configured = runCatching {
                            json.parseToJsonElement(body).jsonObject["configured"]?.jsonPrimitive?.booleanOrNull
                        }.getOrNull()
                        if (configured == false) {
                            HealthCheckResult(false, "Server reachable, but LiveKit keys are missing on the server.", elapsed)
                        } else {
                            HealthCheckResult(true, "Token server reachable and configured.", elapsed)
                        }
                    }
                }.getOrElse { err ->
                    HealthCheckResult(false, err.message ?: "Could not reach token server.")
                }
            }
            LiveKitAuthMode.DIRECT_PROTOTYPE -> {
                val base = LiveKitConfig.httpBaseUrl
                    ?: return@withContext HealthCheckResult(false, "LiveKit URL is invalid.")
                runCatching {
                    val req = Request.Builder().url(base).get().build()
                    healthClient.newCall(req).execute().use { response ->
                        val elapsed = SystemClock.elapsedRealtime() - started
                        val ok = response.code in 200..499
                        HealthCheckResult(
                            reachable = ok,
                            message = if (ok) "LiveKit host reachable (prototype mode)." else "LiveKit host returned HTTP ${response.code}.",
                            latencyMs = elapsed,
                        )
                    }
                }.getOrElse { err ->
                    HealthCheckResult(false, err.message ?: "Could not reach LiveKit server.")
                }
            }
            else -> HealthCheckResult(false, LiveKitConfig.statusTitle())
        }
    }

    private fun fetchFromServer(request: TokenRequest): Result<TokenResponse> = runCatching {
        val payload = json.encodeToString(request)
        val httpRequest = Request.Builder()
            .url(LiveKitConfig.tokenEndpoint)
            .post(payload.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()

        client.newCall(httpRequest).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val serverMsg = parseErrorMessage(body)
                throw TokenServerException(response.code, serverMsg ?: defaultHttpMessage(response.code))
            }
            val parsed = json.decodeFromString<TokenResponse>(body)
            if (parsed.token.isBlank()) {
                throw IOException("Token server returned an empty access token.")
            }
            parsed
        }
    }

    private fun parseErrorMessage(body: String): String? =
        runCatching { json.decodeFromString<ErrorEnvelope>(body).error?.takeIf { it.isNotBlank() } }.getOrNull()

    private fun defaultHttpMessage(code: Int): String = when (code) {
        401 -> "Incorrect or missing meeting passcode."
        403 -> "Access denied. Check the meeting passcode or host permissions."
        404 -> "Token endpoint was not found (HTTP 404)."
        409 -> "This meeting room is already hosted by another user."
        423 -> "This meeting is locked by the host."
        429 -> "Too many requests. Please wait a moment."
        else -> "Could not reach token server (HTTP $code)."
    }

    private fun sendHostActionViaServer(
        action: String,
        hostToken: String?,
        request: HostActionRequest,
    ): Result<Unit> {
        val url = LiveKitConfig.adminEndpoint(action)
            ?: return Result.failure(IllegalStateException("Admin endpoint unavailable."))
        if (hostToken.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Host authorization token unavailable."))
        }
        return runCatching {
            val payload = json.encodeToString(request)
            val httpRequest = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(jsonMediaType))
                .header("Authorization", "Bearer $hostToken")
                .header("Accept", "application/json")
                .build()
            client.newCall(httpRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    throw TokenServerException(
                        response.code,
                        parseErrorMessage(response.body?.string().orEmpty()) ?: "Host action failed (HTTP ${response.code}).",
                    )
                }
            }
        }
    }

    private fun sendHostActionViaTwirp(
        action: String,
        request: HostActionRequest,
    ): Result<Unit> = runCatching {
        val baseUrl = LiveKitConfig.httpBaseUrl
            ?: throw IllegalStateException("LiveKit server URL is invalid.")
        val adminJwt = LiveKitTokenSigner.createAdminToken(
            apiKey = LiveKitConfig.apiKey,
            apiSecret = LiveKitConfig.apiSecret,
            roomName = request.roomName,
            allowDelete = action == "end",
        )

        when (action) {
            "mute" -> {
                val listBody = postTwirp(
                    baseUrl = baseUrl,
                    method = "ListParticipants",
                    adminJwt = adminJwt,
                    payload = TwirpRoomRequest(room = request.roomName),
                )
                val parsed = json.decodeFromString<TwirpListParticipantsResponse>(listBody)
                val targets = if (!request.targetIdentity.isNullOrBlank()) {
                    parsed.participants.filter { it.identity == request.targetIdentity }
                } else {
                    parsed.participants.filter { it.identity != request.hostIdentity }
                }
                for (participant in targets) {
                    for (track in participant.tracks) {
                        val typeStr = track.type?.content?.uppercase()
                        val isAudio = typeStr == null || typeStr == "AUDIO" || typeStr == "0"
                        if (isAudio && !track.muted && track.sid.isNotBlank()) {
                            postTwirp(
                                baseUrl = baseUrl,
                                method = "MutePublishedTrack",
                                adminJwt = adminJwt,
                                payload = TwirpRoomRequest(
                                    room = request.roomName,
                                    identity = participant.identity,
                                    trackSid = track.sid,
                                    muted = true,
                                ),
                            )
                        }
                    }
                }
            }
            "remove" -> {
                val target = request.targetIdentity
                    ?: throw IllegalArgumentException("Target participant is required.")
                postTwirp(
                    baseUrl = baseUrl,
                    method = "RemoveParticipant",
                    adminJwt = adminJwt,
                    payload = TwirpRoomRequest(room = request.roomName, identity = target),
                )
            }
            "end" -> {
                postTwirp(
                    baseUrl = baseUrl,
                    method = "DeleteRoom",
                    adminJwt = adminJwt,
                    payload = TwirpRoomRequest(room = request.roomName),
                )
            }
            else -> throw IllegalArgumentException("Unsupported host action.")
        }
    }

    private fun postTwirp(
        baseUrl: String,
        method: String,
        adminJwt: String,
        payload: TwirpRoomRequest,
    ): String {
        val bodyText = json.encodeToString(payload)
        val httpRequest = Request.Builder()
            .url("$baseUrl/twirp/livekit.RoomService/$method")
            .post(bodyText.toRequestBody(jsonMediaType))
            .header("Authorization", "Bearer $adminJwt")
            .header("Accept", "application/json")
            .build()
        client.newCall(httpRequest).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("LiveKit request failed (HTTP ${response.code}).")
            }
            return responseBody
        }
    }
}
