package com.example.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cloud.CloudSyncRepository
import com.example.data.AttendanceRecordEntity
import com.example.data.ChatMessageEntity
import com.example.data.MeetingEntity
import com.example.data.MeetingNoteEntity
import com.example.data.MeetingRepository
import com.example.data.MeetingStatus
import com.example.data.UserPreferences
import com.example.data.UserPreferencesRepository
import com.example.data.WorkspaceRepository
import com.example.livekit.CaptionPacket
import com.example.livekit.ChatPacket
import com.example.livekit.ConnectionState
import com.example.livekit.CreateRoomRequest
import com.example.livekit.FloatingReaction
import com.example.livekit.HandPacket
import com.example.livekit.HostActionRequest
import com.example.livekit.LiveKitAuthMode
import com.example.livekit.LiveKitCallbacks
import com.example.livekit.LiveKitConfig
import com.example.livekit.LiveKitRoomController
import com.example.livekit.LiveKitTokenClient
import com.example.livekit.MeetingLayoutMode
import com.example.livekit.MeetingPanel
import com.example.livekit.ParticipantUi
import com.example.livekit.ReactionPacket
import com.example.livekit.RoomControlPacket
import com.example.livekit.RoomPolicyRequest
import com.example.livekit.SignalQuality
import com.example.livekit.SignalTopics
import com.example.livekit.TokenRequest
import com.example.livekit.WaitingGuest
import com.example.livekit.WaitingPacket
import com.example.livekit.WhiteboardSyncPacket
import com.example.media.AudioDeviceOption
import com.example.media.CallForegroundService
import com.example.media.CameraOption
import com.example.media.DeviceEnumerator
import com.example.media.LiveCaptionsController
import com.example.media.MicLevelMonitor
import com.example.media.ScreenShareForegroundService
import com.example.util.HostPacketGuard
import com.example.util.WhiteboardCodec
import com.example.util.WhiteboardDocument
import io.livekit.android.renderer.TextureViewRenderer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.random.Random

data class MeetingUiState(
    val meetingId: String = "",
    val title: String = "SEEME",
    val displayName: String = "",
    val avatarPath: String? = null,
    val localIdentity: String = "",
    val isHost: Boolean = false,
    val passcode: String = "",
    val passcodeRequired: Boolean = false,
    val waitingRoomEnabled: Boolean = false,
    val isMeetingLocked: Boolean = false,
    val allowUnmute: Boolean = true,
    val allowScreenShare: Boolean = true,
    val allowChat: Boolean = true,
    val autoShareScreen: Boolean = false,
    val isCameraOn: Boolean = true,
    val isMicOn: Boolean = true,
    val isScreenSharing: Boolean = false,
    val isHandRaised: Boolean = false,
    val isBlurEnabled: Boolean = false,
    val useFrontCamera: Boolean = true,
    val mirrorVideo: Boolean = true,
    val hdVideo: Boolean = true,
    val noiseSuppression: Boolean = true,
    val echoCancellation: Boolean = true,
    val isCaptionsEnabled: Boolean = false,
    val captionText: String = "",
    val shareCaptionsWithClass: Boolean = false,
    val remoteCaptionSpeaker: String = "",
    val remoteCaptionText: String = "",
    val cameras: List<CameraOption> = emptyList(),
    val microphones: List<AudioDeviceOption> = emptyList(),
    val speakers: List<AudioDeviceOption> = emptyList(),
    val selectedCameraId: String? = null,
    val selectedMicId: Int? = null,
    val selectedSpeakerId: Int? = null,
    val cameraError: String? = null,
    val connectionState: ConnectionState = ConnectionState.IDLE,
    val signalQuality: SignalQuality = SignalQuality.UNKNOWN,
    val joinError: String? = null,
    val isLiveKitConfigured: Boolean = LiveKitConfig.isConfigured,
    val participants: List<ParticipantUi> = emptyList(),
    val activeSpeakerId: String? = null,
    val waitingGuests: List<WaitingGuest> = emptyList(),
    val layoutMode: MeetingLayoutMode = MeetingLayoutMode.GRID,
    val activePanel: MeetingPanel = MeetingPanel.NONE,
    val showReactionsPicker: Boolean = false,
    val showLeaveSheet: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val messages: List<ChatMessageEntity> = emptyList(),
    val unreadChatCount: Int = 0,
    val reactions: List<FloatingReaction> = emptyList(),
    val toastMessage: String? = null,
    val meetingEndedReason: String? = null,
    val notesStarted: Boolean = false,
    val noteId: String? = null,
    val noteText: String = "",
    val useCaptionsTranscript: Boolean = false,
    val autoStartNotes: Boolean = false,
    val isSpeechRecognitionAvailable: Boolean = false,
    val activeWhiteboardId: String? = null,
    val isWhiteboardShared: Boolean = false,
    val whiteboardEditableByAll: Boolean = false,
    val sharedWhiteboardBannerVisible: Boolean = false,
    val remoteWhiteboardDoc: WhiteboardDocument? = null,
    val remoteWhiteboardVersion: Long = 0L,
    val attendanceRecords: List<AttendanceRecordEntity> = emptyList(),
)

class MeetingViewModel(
    context: Context,
    private val currentUserId: String,
    private val meetingRepository: MeetingRepository,
    private val workspaceRepository: WorkspaceRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val cloudSync: CloudSyncRepository,
    private val tokenClient: LiveKitTokenClient,
    private val roomController: LiveKitRoomController,
    val micLevelMonitor: MicLevelMonitor,
    private val captionsController: LiveCaptionsController,
) : ViewModel(), LiveKitCallbacks {

    private val appContext = context.applicationContext

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val _uiState = MutableStateFlow(MeetingUiState())
    val uiState: StateFlow<MeetingUiState> = _uiState.asStateFlow()

    val micLevel: StateFlow<Float> = micLevelMonitor.level

    private var timerJob: Job? = null
    private var chatJob: Job? = null
    private var attendanceJob: Job? = null
    private var waitingPollJob: Job? = null
    private var noteSaveJob: Job? = null
    private var remoteCaptionClearJob: Job? = null
    private var captionsJob: Job? = null
    private var hostToken: String? = null
    private var sessionStartedAtMillis: Long? = null
    private var noteCreatedAtMillis: Long = 0L
    private var isAdmittedByHost: Boolean = true
    private var localHandRaisedAt: Long? = null
    private var lastWhiteboardBroadcastMillis: Long = 0L
    private var latestSharedWhiteboardDoc: WhiteboardDocument? = null
    private var whiteboardVersionCounter: Long = 0L
    private val activeAttendanceByIdentity = mutableMapOf<String, AttendanceRecordEntity>()

    init {
        captionsJob = viewModelScope.launch {
            captionsController.captionText.collect { text ->
                _uiState.update { it.copy(captionText = text) }
            }
        }
        viewModelScope.launch {
            captionsController.statusMessage.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    _uiState.update { s ->
                        val keepEnabledForShared = !s.isHost && s.connectionState != ConnectionState.LOCAL_ONLY
                        s.copy(
                            toastMessage = msg,
                            isCaptionsEnabled = if (keepEnabledForShared) s.isCaptionsEnabled else false,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            captionsController.finalCaptionFlow.collect { line ->
                val state = _uiState.value
                if (line.isBlank()) return@collect
                if (state.notesStarted && state.useCaptionsTranscript) {
                    val updated = if (state.noteText.isBlank()) line else "${state.noteText}\n$line"
                    updateNoteText(updated)
                }
                if (state.isHost && state.shareCaptionsWithClass &&
                    state.connectionState == ConnectionState.CONNECTED
                ) {
                    val packet = CaptionPacket(
                        speakerName = state.displayName.ifBlank { "Host" },
                        text = line,
                    )
                    roomController.publishData(
                        topic = SignalTopics.CAPTIONS,
                        payload = json.encodeToString(packet),
                        reliable = true,
                    )
                }
            }
        }
        viewModelScope.launch {
            roomController.audioDevices.collect { liveDevices ->
                if (liveDevices.isNotEmpty() && _uiState.value.connectionState != ConnectionState.IDLE) {
                    _uiState.update { s ->
                        s.copy(
                            speakers = liveDevices,
                            selectedSpeakerId = roomController.selectedAudioDeviceId.value ?: liveDevices.first().id,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            roomController.selectedAudioDeviceId.collect { selectedId ->
                if (selectedId != null && _uiState.value.connectionState != ConnectionState.IDLE) {
                    _uiState.update { it.copy(selectedSpeakerId = selectedId) }
                }
            }
        }
    }

    fun preparePreJoin(
        context: Context,
        meetingId: String,
        isHost: Boolean,
        initialTitle: String,
        autoShareScreen: Boolean,
        initialPasscode: String,
        initialCameraOff: Boolean,
        initialMicOff: Boolean,
        overrideDisplayName: String,
        prefs: UserPreferences,
    ) {
        val current = _uiState.value
        if (current.meetingId == meetingId &&
            (current.connectionState == ConnectionState.CONNECTED || current.connectionState == ConnectionState.LOCAL_ONLY)
        ) {
            return
        }
        viewModelScope.launch {
            val identity = preferencesRepository.ensureParticipantId()
            val savedMeeting = meetingRepository.getMeeting(meetingId)
            val resolvedName = overrideDisplayName.trim().ifEmpty { prefs.displayName.ifBlank { "Guest" } }
            val resolvedTitle = when {
                initialTitle.isNotBlank() -> initialTitle.trim()
                savedMeeting != null && savedMeeting.title.isNotBlank() -> savedMeeting.title
                isHost -> "$resolvedName's meeting"
                else -> "SEEME meeting"
            }
            val cameras = DeviceEnumerator.listCameras(context)
            val speakers = DeviceEnumerator.listSpeakers(context)
            val cameraOn = if (initialCameraOff) false else prefs.defaultCameraOn
            val micOn = if (initialMicOff) false else prefs.defaultMicOn
            val host = isHost || (savedMeeting?.isHost == true)
            val waitingEnabled = savedMeeting?.waitingRoomEnabled == true
            val passcodeRequired = savedMeeting?.passcodeEnabled == true || initialPasscode.isNotBlank()

            _uiState.value = MeetingUiState(
                meetingId = meetingId,
                title = resolvedTitle,
                displayName = resolvedName,
                avatarPath = prefs.avatarPath,
                localIdentity = identity,
                isHost = host,
                passcode = initialPasscode.ifBlank { if (host) savedMeeting?.passcode.orEmpty() else "" },
                passcodeRequired = passcodeRequired,
                waitingRoomEnabled = waitingEnabled,
                autoShareScreen = autoShareScreen,
                isCameraOn = cameraOn,
                isMicOn = micOn,
                useFrontCamera = cameras.firstOrNull()?.isFront ?: true,
                mirrorVideo = prefs.mirrorVideo,
                hdVideo = prefs.hdVideo,
                noiseSuppression = prefs.noiseSuppression,
                echoCancellation = prefs.echoCancellation,
                cameras = cameras,
                microphones = emptyList(),
                speakers = speakers,
                selectedCameraId = cameras.firstOrNull()?.id,
                selectedMicId = null,
                selectedSpeakerId = speakers.firstOrNull()?.id,
                isLiveKitConfigured = LiveKitConfig.isConfigured,
                connectionState = ConnectionState.IDLE,
                autoStartNotes = prefs.autoStartMeetingNotes,
                isSpeechRecognitionAvailable = captionsController.isAvailable(),
            )
            observeMeetingChat(meetingId)
            observeAttendance(meetingId)
        }
    }

    fun refreshDevices(context: Context) {
        val cameras = DeviceEnumerator.listCameras(context)
        val liveSpeakers = roomController.audioDevices.value
        val speakers = if (liveSpeakers.isNotEmpty() && _uiState.value.connectionState != ConnectionState.IDLE) {
            liveSpeakers
        } else {
            DeviceEnumerator.listSpeakers(context)
        }
        val liveSelected = roomController.selectedAudioDeviceId.value
        _uiState.update { state ->
            state.copy(
                cameras = cameras,
                speakers = speakers,
                selectedCameraId = state.selectedCameraId?.takeIf { id -> cameras.any { it.id == id } } ?: cameras.firstOrNull()?.id,
                selectedSpeakerId = liveSelected?.takeIf { id -> speakers.any { it.id == id } }
                    ?: state.selectedSpeakerId?.takeIf { id -> speakers.any { it.id == id } }
                    ?: speakers.firstOrNull()?.id,
            )
        }
    }

    fun selectCamera(option: CameraOption) {
        _uiState.update { it.copy(selectedCameraId = option.id, useFrontCamera = option.isFront) }
    }

    fun selectSpeaker(context: Context, option: AudioDeviceOption) {
        val routedByLiveKit = roomController.selectAudioDevice(option)
        if (!routedByLiveKit) {
            DeviceEnumerator.selectSpeaker(context, option)
        }
        _uiState.update { it.copy(selectedSpeakerId = option.id) }
    }

    fun setCameraError(message: String?) {
        _uiState.update { it.copy(cameraError = message) }
    }

    fun updatePasscode(value: String) {
        _uiState.update { it.copy(passcode = value.take(16), joinError = null) }
    }

    fun togglePreJoinCamera(enabled: Boolean) {
        _uiState.update { it.copy(isCameraOn = enabled, cameraError = null) }
    }

    fun togglePreJoinMic(enabled: Boolean) {
        _uiState.update { it.copy(isMicOn = enabled) }
    }

    fun toggleBlur() {
        _uiState.update { it.copy(isBlurEnabled = !it.isBlurEnabled) }
    }

    fun startMicPreview() {
        micLevelMonitor.start(viewModelScope)
    }

    fun stopMicPreview() {
        micLevelMonitor.stop()
    }

    fun joinLiveKit(onEnteredRoom: () -> Unit) {
        val state = _uiState.value
        if (state.connectionState == ConnectionState.CONNECTING) return
        if (!LiveKitConfig.isConfigured) {
            _uiState.update { it.copy(joinError = LiveKitConfig.statusSummary()) }
            return
        }
        micLevelMonitor.stop()
        _uiState.update { it.copy(connectionState = ConnectionState.CONNECTING, joinError = null) }

        viewModelScope.launch {
            val saved = meetingRepository.getMeeting(state.meetingId)
            if (saved != null && saved.passcodeEnabled && !state.isHost &&
                saved.passcode.isNotBlank() && saved.passcode != state.passcode.trim()
            ) {
                _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.IDLE,
                        joinError = "Incorrect passcode for this meeting.",
                    )
                }
                return@launch
            }

            val tokenResult = if (state.isHost && LiveKitConfig.authMode == LiveKitAuthMode.TOKEN_SERVER) {
                tokenClient.createRoom(
                    request = CreateRoomRequest(
                        roomName = state.meetingId,
                        hostIdentity = state.localIdentity,
                        hostName = state.displayName,
                        passcodeEnabled = state.passcode.trim().isNotEmpty(),
                        passcode = state.passcode.trim().ifEmpty { null },
                        waitingRoomEnabled = state.waitingRoomEnabled,
                        locked = state.isMeetingLocked,
                        allowUnmute = state.allowUnmute,
                        allowScreenShare = state.allowScreenShare,
                        allowChat = state.allowChat,
                    ),
                    existingHostToken = hostToken,
                )
            } else {
                tokenClient.fetchToken(
                    TokenRequest(
                        roomName = state.meetingId,
                        participantIdentity = state.localIdentity,
                        participantName = state.displayName,
                        isHost = state.isHost,
                        passcode = state.passcode.trim().ifEmpty { null },
                    ),
                )
            }

            val response = tokenResult.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.IDLE,
                        joinError = err.message ?: "Unable to connect to the token server.",
                    )
                }
                return@launch
            }

            hostToken = response.hostToken
            val serverUrl = response.url?.takeIf { it.isNotBlank() } ?: LiveKitConfig.liveKitUrl
            val shouldPublish = !response.waiting

            val connectResult = runCatching {
                roomController.connect(
                    scope = viewModelScope,
                    url = serverUrl,
                    token = response.token,
                    hdVideo = state.hdVideo,
                    useFrontCamera = state.useFrontCamera,
                    noiseSuppression = state.noiseSuppression,
                    echoCancellation = state.echoCancellation,
                    enableCamera = state.isCameraOn,
                    enableMic = state.isMicOn,
                    publishOnConnect = shouldPublish,
                    avatarPath = state.avatarPath,
                    isHost = state.isHost,
                    callbacks = this@MeetingViewModel,
                )
            }

            connectResult.onFailure { err ->
                roomController.disconnect()
                _uiState.update {
                    it.copy(
                        connectionState = ConnectionState.IDLE,
                        joinError = err.message ?: "Failed to connect to the LiveKit room.",
                    )
                }
            }.onSuccess {
                CallForegroundService.start(appContext, state.title)
                meetingRepository.ensureMeetingExists(
                    id = state.meetingId,
                    title = state.title,
                    isHost = state.isHost,
                    waitingRoomEnabled = state.waitingRoomEnabled,
                    passcodeEnabled = state.passcodeRequired || state.passcode.isNotBlank(),
                    passcode = if (state.isHost) state.passcode else "",
                )
                if (state.isHost && currentUserId.isNotBlank()) {
                    val now = System.currentTimeMillis()
                    cloudSync.upsertMeeting(
                        meeting = MeetingEntity(
                            id = state.meetingId,
                            title = state.title,
                            scheduledStartMillis = saved?.scheduledStartMillis ?: now,
                            durationMinutes = saved?.durationMinutes ?: 30,
                            waitingRoomEnabled = state.waitingRoomEnabled,
                            passcodeEnabled = state.passcodeRequired || state.passcode.isNotBlank(),
                            isHost = true,
                            status = MeetingStatus.UPCOMING.name,
                        ),
                        hostName = state.displayName.ifBlank { "Host" },
                    )
                }
                isAdmittedByHost = !response.waiting
                sessionStartedAtMillis = System.currentTimeMillis()
                activeAttendanceByIdentity.clear()
                _uiState.update {
                    it.copy(
                        connectionState = if (response.waiting) ConnectionState.WAITING_FOR_HOST else ConnectionState.CONNECTED,
                    )
                }
                startTimer()
                if (LiveKitConfig.authMode == LiveKitAuthMode.TOKEN_SERVER && state.isHost) {
                    startWaitingRoomPolling()
                }
                if (_uiState.value.autoStartNotes) {
                    startTakingNotes()
                }
                if (!state.isHost && LiveKitConfig.authMode == LiveKitAuthMode.DIRECT_PROTOTYPE) {
                    sendWaitingPacket(WaitingPacket("knock", state.localIdentity, state.displayName))
                }
                onEnteredRoom()
            }
        }
    }

    fun joinLocalOnly(onEnteredRoom: () -> Unit) {
        val state = _uiState.value
        micLevelMonitor.stop()
        viewModelScope.launch {
            meetingRepository.ensureMeetingExists(
                id = state.meetingId,
                title = state.title,
                isHost = state.isHost,
                waitingRoomEnabled = state.waitingRoomEnabled,
                passcodeEnabled = state.passcodeRequired,
                passcode = state.passcode,
            )
            localHandRaisedAt = null
            activeAttendanceByIdentity.clear()
            sessionStartedAtMillis = System.currentTimeMillis()
            val localParticipant = buildLocalOnlyParticipant(state)
            _uiState.update { s ->
                s.copy(
                    connectionState = ConnectionState.LOCAL_ONLY,
                    signalQuality = SignalQuality.UNKNOWN,
                    joinError = null,
                    participants = listOf(localParticipant),
                    meetingEndedReason = null,
                )
            }
            if (state.isHost) {
                syncAttendance(listOf(localParticipant), state.meetingId)
            }
            startTimer()
            if (_uiState.value.autoStartNotes) {
                startTakingNotes()
            }
            onEnteredRoom()
        }
    }

    fun consumeAutoShareFlag() {
        _uiState.update { it.copy(autoShareScreen = false) }
    }

    fun initRenderer(renderer: TextureViewRenderer) {
        roomController.initRenderer(renderer)
    }

    fun toggleMic() {
        val state = _uiState.value
        val previous = state.isMicOn
        val next = !previous
        if (next && !state.isHost && !state.allowUnmute) {
            _uiState.update { it.copy(toastMessage = "The host has disabled unmuting.") }
            return
        }
        _uiState.update { it.copy(isMicOn = next) }
        if (state.connectionState == ConnectionState.LOCAL_ONLY) {
            updateLocalOnlyParticipant()
            if (state.isCaptionsEnabled) captionsController.setPaused(!next)
        } else {
            viewModelScope.launch {
                val succeeded = roomController.setMicEnabled(next)
                val resolved = HostPacketGuard.resolveToggleState(next, previous, succeeded)
                _uiState.update { it.copy(isMicOn = resolved) }
                if (_uiState.value.isCaptionsEnabled) captionsController.setPaused(!resolved)
                roomController.refreshSnapshot(this@MeetingViewModel)
            }
        }
    }

    fun toggleCamera() {
        val state = _uiState.value
        val previous = state.isCameraOn
        val next = !previous
        _uiState.update { it.copy(isCameraOn = next, cameraError = null) }
        if (state.connectionState == ConnectionState.LOCAL_ONLY) {
            updateLocalOnlyParticipant()
        } else {
            viewModelScope.launch {
                val succeeded = roomController.setCameraEnabled(next)
                val resolved = HostPacketGuard.resolveToggleState(next, previous, succeeded)
                _uiState.update { it.copy(isCameraOn = resolved) }
                roomController.refreshSnapshot(this@MeetingViewModel)
            }
        }
    }

    fun switchCamera() {
        _uiState.update { it.copy(useFrontCamera = !it.useFrontCamera) }
        if (_uiState.value.connectionState != ConnectionState.LOCAL_ONLY) {
            roomController.switchCamera()
        }
    }

    fun startScreenShare(context: Context, permissionData: Intent) {
        val state = _uiState.value
        if (!state.isHost && !state.allowScreenShare) {
            _uiState.update { it.copy(toastMessage = "The host has disabled screen sharing.") }
            return
        }
        viewModelScope.launch {
            ScreenShareForegroundService.start(context)
            val ready = ScreenShareForegroundService.awaitRunning(3_000L)
            if (!ready) {
                ScreenShareForegroundService.stop(context)
                _uiState.update {
                    it.copy(isScreenSharing = false, toastMessage = "Could not start screen-share service.")
                }
                return@launch
            }
            if (_uiState.value.connectionState == ConnectionState.LOCAL_ONLY) {
                _uiState.update { it.copy(isScreenSharing = true) }
                updateLocalOnlyParticipant()
                return@launch
            }
            val ok = roomController.setScreenShareEnabled(
                enabled = true,
                permissionData = permissionData,
                onStop = {
                    viewModelScope.launch {
                        ScreenShareForegroundService.stop(appContext)
                        onScreenShareStopped()
                    }
                },
            )
            if (!ok) {
                ScreenShareForegroundService.stop(context)
                _uiState.update { it.copy(isScreenSharing = false, toastMessage = "Could not start screen sharing.") }
            } else {
                _uiState.update { it.copy(isScreenSharing = true) }
                roomController.refreshSnapshot(this@MeetingViewModel)
            }
        }
    }

    fun stopScreenShare(context: Context) {
        ScreenShareForegroundService.stop(context)
        if (_uiState.value.connectionState == ConnectionState.LOCAL_ONLY) {
            _uiState.update { it.copy(isScreenSharing = false) }
            updateLocalOnlyParticipant()
            return
        }
        viewModelScope.launch {
            roomController.setScreenShareEnabled(false)
            _uiState.update { it.copy(isScreenSharing = false) }
            roomController.refreshSnapshot(this@MeetingViewModel)
        }
    }

    fun toggleHandRaised() {
        val state = _uiState.value
        val next = !state.isHandRaised
        val now = if (next) System.currentTimeMillis() else null
        localHandRaisedAt = now
        _uiState.update { it.copy(isHandRaised = next) }
        roomController.setHandRaised(state.localIdentity, next, now ?: System.currentTimeMillis())
        if (state.connectionState == ConnectionState.LOCAL_ONLY) {
            updateLocalOnlyParticipant()
        } else {
            roomController.refreshSnapshot(this)
            viewModelScope.launch {
                val payload = json.encodeToString(HandPacket(raised = next))
                roomController.publishData(SignalTopics.HAND, payload)
            }
        }
    }

    fun sendReaction(emoji: String) {
        val state = _uiState.value
        val packet = ReactionPacket(
            id = UUID.randomUUID().toString(),
            emoji = emoji,
            senderName = state.displayName,
        )
        _uiState.update { it.copy(showReactionsPicker = false) }
        addFloatingReaction(packet)
        if (state.connectionState != ConnectionState.LOCAL_ONLY) {
            viewModelScope.launch {
                roomController.publishData(SignalTopics.REACTION, json.encodeToString(packet), reliable = false)
            }
        }
    }

    fun sendChatMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val state = _uiState.value
        if (!state.isHost && !state.allowChat) {
            _uiState.update { it.copy(toastMessage = "Chat is disabled by the host.") }
            return
        }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val entity = ChatMessageEntity(
            id = id,
            meetingId = state.meetingId,
            senderIdentity = state.localIdentity,
            senderName = state.displayName,
            text = text,
            timestampMillis = now,
            isLocal = true,
        )
        viewModelScope.launch {
            meetingRepository.addChatMessage(entity)
            if (state.connectionState != ConnectionState.LOCAL_ONLY) {
                val packet = ChatPacket(id, state.localIdentity, state.displayName, text, now)
                roomController.publishData(SignalTopics.CHAT, json.encodeToString(packet), reliable = true)
            }
        }
    }

    fun toggleCaptions(hasMicPermission: Boolean = true) {
        val state = _uiState.value
        val next = !state.isCaptionsEnabled
        if (next) {
            val canRunLocal = hasMicPermission && captionsController.isAvailable()
            if (!canRunLocal && (state.isHost || state.connectionState == ConnectionState.LOCAL_ONLY)) {
                _uiState.update { it.copy(toastMessage = "Live captions require speech recognition and microphone access.") }
                return
            }
            _uiState.update { it.copy(isCaptionsEnabled = true, captionText = "") }
            if (canRunLocal) {
                captionsController.start()
                captionsController.setPaused(!state.isMicOn)
            }
        } else {
            captionsController.stop()
            _uiState.update {
                it.copy(
                    isCaptionsEnabled = false,
                    captionText = "",
                    remoteCaptionText = "",
                    remoteCaptionSpeaker = "",
                )
            }
        }
    }

    fun toggleShareCaptionsWithClass(enabled: Boolean, hasMicPermission: Boolean = true) {
        val state = _uiState.value
        if (!state.isHost) return
        if (enabled && !state.isCaptionsEnabled) {
            if (!hasMicPermission || !captionsController.isAvailable()) {
                _uiState.update { it.copy(toastMessage = "Enable microphone access to share live captions.") }
                return
            }
            toggleCaptions(hasMicPermission = true)
        }
        _uiState.update {
            it.copy(
                shareCaptionsWithClass = enabled,
                toastMessage = if (enabled) "Sharing live captions with participants" else "Stopped sharing live captions",
            )
        }
    }

    fun toggleLayoutMode() {
        _uiState.update {
            it.copy(
                layoutMode = if (it.layoutMode == MeetingLayoutMode.GRID) {
                    MeetingLayoutMode.SPEAKER
                } else {
                    MeetingLayoutMode.GRID
                },
            )
        }
    }

    fun setLayoutMode(mode: MeetingLayoutMode) {
        _uiState.update { it.copy(layoutMode = mode) }
    }

    fun setUseCaptionsTranscript(enabled: Boolean) {
        val state = _uiState.value
        if (enabled && !captionsController.isAvailable()) {
            _uiState.update { it.copy(useCaptionsTranscript = false) }
            return
        }
        _uiState.update { it.copy(useCaptionsTranscript = enabled) }
        if (enabled && state.notesStarted && !state.isCaptionsEnabled) {
            toggleCaptions(hasMicPermission = true)
        }
    }

    fun setAutoStartNotes(enabled: Boolean) {
        _uiState.update { it.copy(autoStartNotes = enabled) }
        viewModelScope.launch { preferencesRepository.setAutoStartMeetingNotes(enabled) }
    }

    fun startTakingNotes() {
        val state = _uiState.value
        if (state.notesStarted && state.noteId != null) return
        viewModelScope.launch {
            val existing = workspaceRepository.getLatestNoteForMeeting(state.meetingId)
            val id = existing?.id ?: UUID.randomUUID().toString()
            val text = existing?.content ?: state.noteText
            val now = System.currentTimeMillis()
            noteCreatedAtMillis = existing?.createdAtMillis ?: now
            workspaceRepository.saveMeetingNote(
                MeetingNoteEntity(
                    id = id,
                    meetingId = state.meetingId,
                    meetingTitle = state.title,
                    content = text,
                    usedCaptionsTranscript = state.useCaptionsTranscript,
                    createdAtMillis = noteCreatedAtMillis,
                    updatedAtMillis = now,
                ),
            )
            _uiState.update {
                it.copy(
                    notesStarted = true,
                    noteId = id,
                    noteText = text,
                )
            }
            if (_uiState.value.useCaptionsTranscript && !_uiState.value.isCaptionsEnabled && captionsController.isAvailable()) {
                toggleCaptions(hasMicPermission = true)
            }
        }
    }

    fun updateNoteText(newText: String) {
        _uiState.update { it.copy(noteText = newText) }
        val state = _uiState.value
        if (!state.notesStarted) return
        val id = state.noteId ?: UUID.randomUUID().toString().also { generated ->
            _uiState.update { it.copy(noteId = generated) }
        }
        if (noteCreatedAtMillis <= 0L) noteCreatedAtMillis = System.currentTimeMillis()
        val created = noteCreatedAtMillis
        noteSaveJob?.cancel()
        noteSaveJob = viewModelScope.launch {
            delay(400L)
            persistNoteNow(id, state.meetingId, state.title, newText, state.useCaptionsTranscript, created)
        }
    }

    private suspend fun persistNoteNow(
        id: String,
        meetingId: String,
        title: String,
        content: String,
        usedTranscript: Boolean,
        createdAt: Long,
    ) {
        if (meetingId.isBlank()) return
        workspaceRepository.saveMeetingNote(
            MeetingNoteEntity(
                id = id,
                meetingId = meetingId,
                meetingTitle = title,
                content = content,
                usedCaptionsTranscript = usedTranscript,
                createdAtMillis = if (createdAt > 0L) createdAt else System.currentTimeMillis(),
            ),
        )
    }

    fun flushPendingNote() {
        val pending = noteSaveJob ?: return
        if (!pending.isActive) return
        pending.cancel()
        noteSaveJob = null
        val state = _uiState.value
        val id = state.noteId ?: return
        if (!state.notesStarted) return
        val created = noteCreatedAtMillis
        viewModelScope.launch {
            persistNoteNow(id, state.meetingId, state.title, state.noteText, state.useCaptionsTranscript, created)
        }
    }

    fun openOrCreateMeetingWhiteboard() {
        val state = _uiState.value
        val existingId = state.activeWhiteboardId
        if (!existingId.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    activePanel = MeetingPanel.WHITEBOARD,
                    sharedWhiteboardBannerVisible = false,
                )
            }
            if (!state.isHost && state.isWhiteboardShared) {
                requestWhiteboardSync()
            }
            return
        }
        viewModelScope.launch {
            val ownerName = state.displayName.ifBlank { "You" }
            val title = "${state.title} board"
            val createdId = if (currentUserId.isNotBlank() && state.isHost) {
                cloudSync.createWhiteboard(ownerName, title).getOrElse {
                    workspaceRepository.createWhiteboard(ownerName, title)
                }
            } else {
                workspaceRepository.createWhiteboard(ownerName, title)
            }
            _uiState.update {
                it.copy(
                    activeWhiteboardId = createdId,
                    activePanel = MeetingPanel.WHITEBOARD,
                    sharedWhiteboardBannerVisible = false,
                )
            }
            if (!state.isHost && state.isWhiteboardShared) {
                requestWhiteboardSync()
            }
        }
    }

    fun openSharedWhiteboard() {
        openOrCreateMeetingWhiteboard()
    }

    fun toggleShareWhiteboard(enabled: Boolean, currentDoc: WhiteboardDocument) {
        val state = _uiState.value
        if (!state.isHost) return
        if (enabled) {
            val pruned = HostPacketGuard.pruneWhiteboardForSync(currentDoc)
            latestSharedWhiteboardDoc = pruned
            whiteboardVersionCounter++
            _uiState.update {
                it.copy(
                    isWhiteboardShared = true,
                    toastMessage = "Whiteboard shared with participants",
                )
            }
            if (state.connectionState != ConnectionState.LOCAL_ONLY) {
                viewModelScope.launch {
                    val packet = WhiteboardSyncPacket(
                        action = "open",
                        version = whiteboardVersionCounter,
                        editableByAll = _uiState.value.whiteboardEditableByAll,
                        documentJson = WhiteboardCodec.encode(pruned),
                    )
                    roomController.publishData(SignalTopics.WHITEBOARD, json.encodeToString(packet), reliable = true)
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    isWhiteboardShared = false,
                    toastMessage = "Stopped sharing whiteboard",
                )
            }
            if (state.connectionState != ConnectionState.LOCAL_ONLY) {
                viewModelScope.launch {
                    val packet = WhiteboardSyncPacket(action = "close")
                    roomController.publishData(SignalTopics.WHITEBOARD, json.encodeToString(packet), reliable = true)
                }
            }
        }
    }

    fun toggleWhiteboardEditableByAll(enabled: Boolean) {
        val state = _uiState.value
        if (!state.isHost) return
        _uiState.update { it.copy(whiteboardEditableByAll = enabled) }
        if (state.isWhiteboardShared && state.connectionState != ConnectionState.LOCAL_ONLY) {
            viewModelScope.launch {
                val packet = WhiteboardSyncPacket(
                    action = "permission",
                    editableByAll = enabled,
                )
                roomController.publishData(SignalTopics.WHITEBOARD, json.encodeToString(packet), reliable = true)
            }
        }
    }

    fun broadcastWhiteboardDocument(doc: WhiteboardDocument) {
        val state = _uiState.value
        if (!state.isWhiteboardShared) return
        if (!state.isHost && !state.whiteboardEditableByAll) return
        val now = System.currentTimeMillis()
        if (now - lastWhiteboardBroadcastMillis < 250L) {
            latestSharedWhiteboardDoc = HostPacketGuard.pruneWhiteboardForSync(doc)
            return
        }
        lastWhiteboardBroadcastMillis = now
        val pruned = HostPacketGuard.pruneWhiteboardForSync(doc)
        latestSharedWhiteboardDoc = pruned
        whiteboardVersionCounter++
        if (state.connectionState != ConnectionState.LOCAL_ONLY) {
            viewModelScope.launch {
                val packet = WhiteboardSyncPacket(
                    action = "snapshot",
                    version = whiteboardVersionCounter,
                    editableByAll = state.whiteboardEditableByAll,
                    documentJson = WhiteboardCodec.encode(pruned),
                )
                roomController.publishData(SignalTopics.WHITEBOARD, json.encodeToString(packet), reliable = true)
            }
        }
    }

    fun requestWhiteboardSync() {
        val state = _uiState.value
        if (state.connectionState == ConnectionState.LOCAL_ONLY) return
        viewModelScope.launch {
            val packet = WhiteboardSyncPacket(action = "sync_request")
            roomController.publishData(SignalTopics.WHITEBOARD, json.encodeToString(packet), reliable = true)
        }
    }

    fun setPanel(panel: MeetingPanel) {
        if (_uiState.value.activePanel == MeetingPanel.NOTES) {
            flushPendingNote()
        }
        _uiState.update {
            it.copy(
                activePanel = if (it.activePanel == panel) MeetingPanel.NONE else panel,
                showReactionsPicker = false,
                unreadChatCount = if (panel == MeetingPanel.CHAT) 0 else it.unreadChatCount,
            )
        }
    }

    fun closePanels() {
        if (_uiState.value.activePanel == MeetingPanel.NOTES) {
            flushPendingNote()
        }
        _uiState.update {
            it.copy(
                activePanel = MeetingPanel.NONE,
                showReactionsPicker = false,
                showLeaveSheet = false,
            )
        }
    }

    fun toggleReactionsPicker() {
        _uiState.update {
            it.copy(
                showReactionsPicker = !it.showReactionsPicker,
                activePanel = MeetingPanel.NONE,
            )
        }
    }

    fun setShowLeaveSheet(show: Boolean) {
        _uiState.update { it.copy(showLeaveSheet = show, showReactionsPicker = false) }
    }

    // Host controls
    fun hostMuteAll() {
        val state = _uiState.value
        if (!state.isHost) return
        viewModelScope.launch {
            sendRoomControl(RoomControlPacket(action = "mute_all"))
            tokenClient.sendHostAdminAction(
                action = "mute",
                hostToken = hostToken,
                request = HostActionRequest(state.meetingId, state.localIdentity, targetIdentity = null),
            )
            _uiState.update { it.copy(toastMessage = "Muted all participants") }
        }
    }

    fun hostMuteParticipant(targetIdentity: String) {
        val state = _uiState.value
        if (!state.isHost) return
        viewModelScope.launch {
            sendRoomControl(RoomControlPacket(action = "mute_one", targetIdentity = targetIdentity))
            tokenClient.sendHostAdminAction(
                action = "mute",
                hostToken = hostToken,
                request = HostActionRequest(state.meetingId, state.localIdentity, targetIdentity = targetIdentity),
            )
        }
    }

    fun hostRemoveParticipant(targetIdentity: String) {
        val state = _uiState.value
        if (!state.isHost) return
        viewModelScope.launch {
            sendRoomControl(RoomControlPacket(action = "remove_one", targetIdentity = targetIdentity))
            tokenClient.sendHostAdminAction(
                action = "remove",
                hostToken = hostToken,
                request = HostActionRequest(state.meetingId, state.localIdentity, targetIdentity = targetIdentity),
            )
        }
    }

    fun hostLowerHand(targetIdentity: String) {
        val state = _uiState.value
        if (!state.isHost) return
        roomController.setHandRaised(targetIdentity, false)
        if (targetIdentity == state.localIdentity) {
            localHandRaisedAt = null
            _uiState.update { it.copy(isHandRaised = false) }
        }
        if (state.connectionState == ConnectionState.LOCAL_ONLY) {
            updateLocalOnlyParticipant()
        } else {
            roomController.refreshSnapshot(this)
            viewModelScope.launch {
                sendRoomControl(RoomControlPacket(action = "lower_hand", targetIdentity = targetIdentity))
            }
        }
    }

    fun hostLowerAllHands() {
        val state = _uiState.value
        if (!state.isHost) return
        roomController.clearAllRaisedHands()
        localHandRaisedAt = null
        _uiState.update { it.copy(isHandRaised = false, toastMessage = "Lowered all raised hands") }
        if (state.connectionState == ConnectionState.LOCAL_ONLY) {
            updateLocalOnlyParticipant()
        } else {
            roomController.refreshSnapshot(this)
            viewModelScope.launch {
                sendRoomControl(RoomControlPacket(action = "lower_all_hands"))
            }
        }
    }

    fun hostUpdatePolicy(
        allowUnmute: Boolean = _uiState.value.allowUnmute,
        allowScreenShare: Boolean = _uiState.value.allowScreenShare,
        allowChat: Boolean = _uiState.value.allowChat,
    ) {
        val state = _uiState.value
        if (!state.isHost) return
        _uiState.update {
            it.copy(
                allowUnmute = allowUnmute,
                allowScreenShare = allowScreenShare,
                allowChat = allowChat,
            )
        }
        viewModelScope.launch {
            sendRoomControl(
                RoomControlPacket(
                    action = "policy",
                    allowUnmute = allowUnmute,
                    allowScreenShare = allowScreenShare,
                    allowChat = allowChat,
                ),
            )
            tokenClient.updateRoomPolicy(
                hostToken = hostToken,
                request = RoomPolicyRequest(
                    roomName = state.meetingId,
                    hostIdentity = state.localIdentity,
                    allowUnmute = allowUnmute,
                    allowScreenShare = allowScreenShare,
                    allowChat = allowChat,
                ),
            )
            if (!allowUnmute) {
                tokenClient.sendHostAdminAction(
                    action = "mute",
                    hostToken = hostToken,
                    request = HostActionRequest(state.meetingId, state.localIdentity, targetIdentity = null),
                )
            }
        }
    }

    fun hostToggleLock() {
        val state = _uiState.value
        if (!state.isHost) return
        val next = !state.isMeetingLocked
        _uiState.update {
            it.copy(
                isMeetingLocked = next,
                toastMessage = if (next) "Meeting locked" else "Meeting unlocked",
            )
        }
        viewModelScope.launch {
            sendRoomControl(RoomControlPacket(action = "lock_state", enabled = next))
            tokenClient.updateRoomPolicy(
                hostToken = hostToken,
                request = RoomPolicyRequest(
                    roomName = state.meetingId,
                    hostIdentity = state.localIdentity,
                    locked = next,
                ),
            )
        }
    }

    fun hostToggleWaitingRoom() {
        val state = _uiState.value
        if (!state.isHost) return
        val next = !state.waitingRoomEnabled
        _uiState.update {
            it.copy(
                waitingRoomEnabled = next,
                toastMessage = if (next) "Waiting room enabled" else "Waiting room disabled",
            )
        }
        viewModelScope.launch {
            sendRoomControl(RoomControlPacket(action = "waiting_state", enabled = next))
            tokenClient.updateRoomPolicy(
                hostToken = hostToken,
                request = RoomPolicyRequest(
                    roomName = state.meetingId,
                    hostIdentity = state.localIdentity,
                    waitingRoomEnabled = next,
                ),
            )
        }
    }

    fun hostAdmitGuest(guest: WaitingGuest) {
        val state = _uiState.value
        if (!state.isHost) return
        _uiState.update { s -> s.copy(waitingGuests = s.waitingGuests.filterNot { it.identity == guest.identity }) }
        viewModelScope.launch {
            tokenClient.sendHostAdminAction(
                action = "admit",
                hostToken = hostToken,
                request = HostActionRequest(state.meetingId, state.localIdentity, targetIdentity = guest.identity),
            )
            sendWaitingPacket(WaitingPacket("admit", guest.identity, guest.name))
        }
    }

    fun hostAdmitAllGuests() {
        val state = _uiState.value
        if (!state.isHost || state.waitingGuests.isEmpty()) return
        val guests = state.waitingGuests
        _uiState.update { it.copy(waitingGuests = emptyList(), toastMessage = "Admitted all waiting participants") }
        viewModelScope.launch {
            tokenClient.sendHostAdminAction(
                action = "admit",
                hostToken = hostToken,
                request = HostActionRequest(state.meetingId, state.localIdentity, targetIdentity = null),
            )
            guests.forEach { guest ->
                sendWaitingPacket(WaitingPacket("admit", guest.identity, guest.name))
            }
        }
    }

    fun hostDenyGuest(guest: WaitingGuest) {
        val state = _uiState.value
        if (!state.isHost) return
        _uiState.update { s -> s.copy(waitingGuests = s.waitingGuests.filterNot { it.identity == guest.identity }) }
        viewModelScope.launch {
            tokenClient.sendHostAdminAction(
                action = "deny",
                hostToken = hostToken,
                request = HostActionRequest(state.meetingId, state.localIdentity, targetIdentity = guest.identity),
            )
            sendWaitingPacket(WaitingPacket("deny", guest.identity, guest.name))
            hostRemoveParticipant(guest.identity)
        }
    }

    fun leaveMeeting(context: Context, endForEveryone: Boolean, onDone: () -> Unit) {
        val state = _uiState.value
        val started = sessionStartedAtMillis ?: System.currentTimeMillis()
        flushPendingNote()
        viewModelScope.launch {
            if (endForEveryone && state.isHost && state.connectionState != ConnectionState.LOCAL_ONLY) {
                sendRoomControl(RoomControlPacket(action = "end_all"))
                tokenClient.sendHostAdminAction(
                    action = "end",
                    hostToken = hostToken,
                    request = HostActionRequest(state.meetingId, state.localIdentity),
                )
                delay(120L)
            }
            val now = System.currentTimeMillis()
            finalizeAllAttendance(now)
            if (state.meetingId.isNotBlank() &&
                (state.connectionState == ConnectionState.CONNECTED ||
                    state.connectionState == ConnectionState.RECONNECTING ||
                    state.connectionState == ConnectionState.LOCAL_ONLY)
            ) {
                meetingRepository.markMeetingEnded(state.meetingId, started, now)
                if (state.isHost && currentUserId.isNotBlank()) {
                    val elapsedMinutes = ((now - started) / 60_000L).toInt().coerceAtLeast(1)
                    cloudSync.markMeetingEnded(state.meetingId, now, elapsedMinutes)
                }
            }
            cleanupSession(context)
            onDone()
        }
    }

    suspend fun forceLeaveForSignOut() {
        flushPendingNote()
        finalizeAllAttendance(System.currentTimeMillis())
        cleanupSession(appContext)
    }

    fun cancelWaiting(context: Context, onDone: () -> Unit) {
        cleanupSession(context)
        onDone()
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun consumeEndedReason() {
        _uiState.update { it.copy(meetingEndedReason = null) }
    }

    // LiveKit callbacks
    override fun onParticipantsChanged(participants: List<ParticipantUi>, activeSpeakerId: String?) {
        val state = _uiState.value
        val waitingIds = state.waitingGuests.map { it.identity }.toSet()
        val visible = participants.filter { it.identity !in waitingIds || it.isLocal }
        val local = visible.firstOrNull { it.isLocal }
        _uiState.update { s ->
            s.copy(
                participants = visible,
                activeSpeakerId = activeSpeakerId ?: s.activeSpeakerId,
                isMicOn = local?.isMicEnabled ?: s.isMicOn,
                isCameraOn = local?.isCameraEnabled ?: s.isCameraOn,
                isScreenSharing = local?.isScreenSharing ?: s.isScreenSharing,
            )
        }
        if (state.isHost && state.meetingId.isNotBlank() && isAdmittedByHost) {
            viewModelScope.launch { syncAttendance(visible, state.meetingId) }
        }
    }

    override fun onConnectionChanged(state: ConnectionState) {
        _uiState.update { current ->
            val resolved = if (!isAdmittedByHost && state == ConnectionState.CONNECTED) {
                ConnectionState.WAITING_FOR_HOST
            } else {
                state
            }
            current.copy(connectionState = resolved)
        }
    }

    override fun onLocalPermissionsChanged(canPublish: Boolean, canSubscribe: Boolean) {
        val state = _uiState.value
        if (!isAdmittedByHost && canSubscribe) {
            isAdmittedByHost = true
            _uiState.update {
                it.copy(
                    connectionState = ConnectionState.CONNECTED,
                    toastMessage = "You were admitted to the meeting.",
                )
            }
            if (canPublish) {
                viewModelScope.launch {
                    val wantMic = _uiState.value.isMicOn && (_uiState.value.isHost || _uiState.value.allowUnmute)
                    val wantCam = _uiState.value.isCameraOn
                    if (wantMic) roomController.setMicEnabled(true)
                    if (wantCam) roomController.setCameraEnabled(true)
                    roomController.refreshSnapshot(this@MeetingViewModel)
                }
            }
        } else if (isAdmittedByHost && !state.isHost && !canPublish && state.isMicOn) {
            viewModelScope.launch {
                roomController.setMicEnabled(false)
                _uiState.update { it.copy(isMicOn = false) }
            }
        }
    }

    override fun onQualityChanged(quality: SignalQuality) {
        _uiState.update { it.copy(signalQuality = quality) }
    }

    override fun onDataReceived(topic: String?, senderIdentity: String?, senderName: String?, payload: String) {
        val state = _uiState.value
        if (!senderIdentity.isNullOrBlank() && senderIdentity == state.localIdentity) return
        when (topic) {
            SignalTopics.CHAT -> {
                val packet = runCatching { json.decodeFromString<ChatPacket>(payload) }.getOrNull() ?: return
                if (packet.senderIdentity == state.localIdentity) return
                viewModelScope.launch {
                    meetingRepository.addChatMessage(
                        ChatMessageEntity(
                            id = packet.id,
                            meetingId = state.meetingId,
                            senderIdentity = packet.senderIdentity,
                            senderName = packet.senderName,
                            text = packet.text,
                            timestampMillis = packet.timestampMillis,
                            isLocal = false,
                        ),
                    )
                    if (_uiState.value.activePanel != MeetingPanel.CHAT) {
                        _uiState.update { it.copy(unreadChatCount = it.unreadChatCount + 1) }
                    }
                }
            }
            SignalTopics.REACTION -> {
                val packet = runCatching { json.decodeFromString<ReactionPacket>(payload) }.getOrNull() ?: return
                addFloatingReaction(packet)
            }
            SignalTopics.HAND -> {
                val packet = runCatching { json.decodeFromString<HandPacket>(payload) }.getOrNull() ?: return
                val id = senderIdentity ?: return
                roomController.setHandRaised(id, packet.raised)
                roomController.refreshSnapshot(this)
            }
            SignalTopics.ROOM_CONTROL -> {
                if (!roomController.isVerifiedHost(senderIdentity)) return
                val packet = runCatching { json.decodeFromString<RoomControlPacket>(payload) }.getOrNull() ?: return
                handleRoomControl(packet)
            }
            SignalTopics.WAITING -> {
                val packet = runCatching { json.decodeFromString<WaitingPacket>(payload) }.getOrNull() ?: return
                handleWaitingPacket(senderIdentity, packet)
            }
            SignalTopics.WHITEBOARD -> {
                val packet = runCatching { json.decodeFromString<WhiteboardSyncPacket>(payload) }.getOrNull() ?: return
                handleWhiteboardPacket(senderIdentity, packet)
            }
            SignalTopics.CAPTIONS -> {
                val packet = runCatching { json.decodeFromString<CaptionPacket>(payload) }.getOrNull() ?: return
                if (!_uiState.value.isCaptionsEnabled) return
                _uiState.update {
                    it.copy(
                        remoteCaptionSpeaker = packet.speakerName,
                        remoteCaptionText = packet.text,
                    )
                }
                remoteCaptionClearJob?.cancel()
                remoteCaptionClearJob = viewModelScope.launch {
                    delay(6_000L)
                    _uiState.update { it.copy(remoteCaptionSpeaker = "", remoteCaptionText = "") }
                }
            }
        }
    }

    override fun onDisconnected(reason: String?) {
        val current = _uiState.value
        if (current.connectionState == ConnectionState.IDLE || current.connectionState == ConnectionState.DISCONNECTED) {
            return
        }
        val endedText = when (reason) {
            "ROOM_DELETED" -> "The host ended this meeting for everyone."
            "PARTICIPANT_REMOVED" -> "You were removed from the meeting by the host."
            else -> "Disconnected from the meeting."
        }
        timerJob?.cancel()
        waitingPollJob?.cancel()
        captionsController.stop()
        CallForegroundService.stop(appContext)
        ScreenShareForegroundService.stop(appContext)
        flushPendingNote()
        viewModelScope.launch { finalizeAllAttendance(System.currentTimeMillis()) }
        _uiState.update {
            it.copy(
                connectionState = ConnectionState.DISCONNECTED,
                isScreenSharing = false,
                meetingEndedReason = it.meetingEndedReason ?: endedText,
            )
        }
    }

    override fun onScreenShareStopped() {
        _uiState.update { it.copy(isScreenSharing = false) }
        roomController.refreshSnapshot(this)
    }

    private fun handleRoomControl(packet: RoomControlPacket) {
        val state = _uiState.value
        when (packet.action) {
            "mute_all" -> if (!state.isHost) {
                viewModelScope.launch {
                    roomController.setMicEnabled(false)
                    if (_uiState.value.isCaptionsEnabled) captionsController.setPaused(true)
                    _uiState.update { it.copy(isMicOn = false, toastMessage = "Host muted all participants") }
                }
            }
            "mute_one" -> if (packet.targetIdentity == state.localIdentity) {
                viewModelScope.launch {
                    roomController.setMicEnabled(false)
                    if (_uiState.value.isCaptionsEnabled) captionsController.setPaused(true)
                    _uiState.update { it.copy(isMicOn = false, toastMessage = "Host muted your microphone") }
                }
            }
            "remove_one" -> if (packet.targetIdentity == state.localIdentity) {
                roomController.disconnect()
                CallForegroundService.stop(appContext)
                _uiState.update { it.copy(meetingEndedReason = "You were removed from the meeting by the host.") }
            }
            "end_all" -> if (!state.isHost) {
                roomController.disconnect()
                CallForegroundService.stop(appContext)
                _uiState.update { it.copy(meetingEndedReason = "The host ended this meeting for everyone.") }
            }
            "lock_state" -> _uiState.update { it.copy(isMeetingLocked = packet.enabled == true) }
            "waiting_state" -> _uiState.update { it.copy(waitingRoomEnabled = packet.enabled == true) }
            "lower_hand" -> {
                val target = packet.targetIdentity ?: return
                roomController.setHandRaised(target, false)
                if (target == state.localIdentity) {
                    localHandRaisedAt = null
                    _uiState.update { it.copy(isHandRaised = false, toastMessage = "Host lowered your hand") }
                }
                roomController.refreshSnapshot(this)
            }
            "lower_all_hands" -> {
                roomController.clearAllRaisedHands()
                localHandRaisedAt = null
                _uiState.update { it.copy(isHandRaised = false) }
                roomController.refreshSnapshot(this)
            }
            "policy" -> {
                val nextUnmute = packet.allowUnmute ?: state.allowUnmute
                val nextShare = packet.allowScreenShare ?: state.allowScreenShare
                val nextChat = packet.allowChat ?: state.allowChat
                _uiState.update {
                    it.copy(
                        allowUnmute = nextUnmute,
                        allowScreenShare = nextShare,
                        allowChat = nextChat,
                    )
                }
                if (!state.isHost && !nextUnmute && state.isMicOn) {
                    viewModelScope.launch {
                        roomController.setMicEnabled(false)
                        if (_uiState.value.isCaptionsEnabled) captionsController.setPaused(true)
                        _uiState.update { it.copy(isMicOn = false, toastMessage = "The host disabled unmuting.") }
                    }
                }
                if (!state.isHost && !nextShare && state.isScreenSharing) {
                    stopScreenShare(appContext)
                }
            }
        }
    }

    private fun handleWaitingPacket(senderIdentity: String?, packet: WaitingPacket) {
        val state = _uiState.value
        when (packet.action) {
            "knock" -> if (state.isHost &&
                LiveKitConfig.authMode == LiveKitAuthMode.DIRECT_PROTOTYPE &&
                senderIdentity != null &&
                senderIdentity != state.localIdentity
            ) {
                val guestId = senderIdentity
                if (state.isMeetingLocked) {
                    hostRemoveParticipant(guestId)
                } else if (state.waitingRoomEnabled) {
                    _uiState.update { s ->
                        if (s.waitingGuests.any { it.identity == guestId }) s
                        else s.copy(
                            waitingGuests = s.waitingGuests + WaitingGuest(
                                guestId,
                                packet.participantName.ifBlank { "Guest" },
                            ),
                        )
                    }
                    roomController.refreshSnapshot(this)
                    viewModelScope.launch {
                        sendWaitingPacket(WaitingPacket("hold", guestId, packet.participantName))
                    }
                }
            }
            "hold" -> if (roomController.isVerifiedHost(senderIdentity) &&
                packet.participantIdentity == state.localIdentity && !state.isHost
            ) {
                isAdmittedByHost = false
                viewModelScope.launch {
                    roomController.setCameraEnabled(false)
                    roomController.setMicEnabled(false)
                }
                _uiState.update { it.copy(connectionState = ConnectionState.WAITING_FOR_HOST) }
            }
            "admit" -> if (roomController.isVerifiedHost(senderIdentity) &&
                packet.participantIdentity == state.localIdentity && !state.isHost
            ) {
                isAdmittedByHost = true
                _uiState.update { it.copy(connectionState = ConnectionState.CONNECTED) }
            }
            "deny" -> if (roomController.isVerifiedHost(senderIdentity) &&
                packet.participantIdentity == state.localIdentity && !state.isHost
            ) {
                roomController.disconnect()
                CallForegroundService.stop(appContext)
                _uiState.update { it.copy(meetingEndedReason = "The host declined your request to join.") }
            }
        }
    }

    private fun handleWhiteboardPacket(senderIdentity: String?, packet: WhiteboardSyncPacket) {
        val state = _uiState.value
        val fromHost = roomController.isVerifiedHost(senderIdentity)
        when (packet.action) {
            "open" -> {
                if (!fromHost) return
                val doc = packet.documentJson?.let(WhiteboardCodec::decode) ?: WhiteboardDocument()
                latestSharedWhiteboardDoc = doc
                whiteboardVersionCounter = maxOf(whiteboardVersionCounter + 1, packet.version)
                _uiState.update {
                    it.copy(
                        isWhiteboardShared = true,
                        whiteboardEditableByAll = packet.editableByAll,
                        sharedWhiteboardBannerVisible = it.activePanel != MeetingPanel.WHITEBOARD,
                        remoteWhiteboardDoc = doc,
                        remoteWhiteboardVersion = whiteboardVersionCounter,
                    )
                }
            }
            "close" -> {
                if (!fromHost) return
                _uiState.update {
                    it.copy(
                        isWhiteboardShared = false,
                        sharedWhiteboardBannerVisible = false,
                        toastMessage = "Host closed the shared whiteboard",
                    )
                }
            }
            "permission" -> {
                if (!fromHost) return
                _uiState.update {
                    it.copy(
                        whiteboardEditableByAll = packet.editableByAll,
                        toastMessage = if (packet.editableByAll) {
                            "Everyone can now draw on the whiteboard"
                        } else {
                            "Whiteboard is now view-only"
                        },
                    )
                }
            }
            "snapshot" -> {
                if (!fromHost && !state.whiteboardEditableByAll) return
                val raw = packet.documentJson ?: return
                val doc = WhiteboardCodec.decode(raw)
                latestSharedWhiteboardDoc = doc
                whiteboardVersionCounter = maxOf(whiteboardVersionCounter + 1, packet.version)
                _uiState.update {
                    it.copy(
                        remoteWhiteboardDoc = doc,
                        remoteWhiteboardVersion = whiteboardVersionCounter,
                    )
                }
            }
            "sync_request" -> {
                if (!state.isHost || !state.isWhiteboardShared) return
                val doc = latestSharedWhiteboardDoc ?: return
                viewModelScope.launch {
                    val reply = WhiteboardSyncPacket(
                        action = "open",
                        version = whiteboardVersionCounter,
                        editableByAll = _uiState.value.whiteboardEditableByAll,
                        documentJson = WhiteboardCodec.encode(HostPacketGuard.pruneWhiteboardForSync(doc)),
                    )
                    roomController.publishData(SignalTopics.WHITEBOARD, json.encodeToString(reply), reliable = true)
                }
            }
        }
    }

    private fun startWaitingRoomPolling() {
        waitingPollJob?.cancel()
        waitingPollJob = viewModelScope.launch {
            while (isActive) {
                delay(3_000L)
                val state = _uiState.value
                if (!state.isHost || state.connectionState != ConnectionState.CONNECTED) continue
                if (!state.waitingRoomEnabled && state.waitingGuests.isEmpty()) continue
                tokenClient.fetchWaitingGuests(state.meetingId, state.localIdentity, hostToken)
                    .onSuccess { list ->
                        val mapped = list.map {
                            WaitingGuest(
                                identity = it.identity,
                                name = it.name.ifBlank { "Guest" },
                                requestedAtMillis = if (it.requestedAt > 0L) it.requestedAt else System.currentTimeMillis(),
                            )
                        }
                        _uiState.update { it.copy(waitingGuests = mapped) }
                    }
            }
        }
    }

    private suspend fun syncAttendance(visible: List<ParticipantUi>, meetingId: String) {
        val now = System.currentTimeMillis()
        val presentIds = visible.map { it.identity }.toSet()
        for (p in visible) {
            if (p.identity !in activeAttendanceByIdentity) {
                val safeId = p.identity.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(40)
                val record = AttendanceRecordEntity(
                    id = "${meetingId}_${safeId}_$now",
                    meetingId = meetingId,
                    participantIdentity = p.identity,
                    participantName = p.name.ifBlank { "Participant" },
                    joinedAtMillis = now,
                    leftAtMillis = null,
                    durationSeconds = 0,
                )
                activeAttendanceByIdentity[p.identity] = record
                meetingRepository.upsertAttendance(record)
                if (currentUserId.isNotBlank() && _uiState.value.connectionState != ConnectionState.LOCAL_ONLY) {
                    cloudSync.upsertAttendance(record)
                }
            }
        }
        val departed = activeAttendanceByIdentity.keys.filter { it !in presentIds }
        for (id in departed) {
            val open = activeAttendanceByIdentity.remove(id) ?: continue
            val closed = open.copy(
                leftAtMillis = now,
                durationSeconds = HostPacketGuard.computeAttendanceDurationSeconds(open.joinedAtMillis, now),
            )
            meetingRepository.upsertAttendance(closed)
            if (currentUserId.isNotBlank() && _uiState.value.connectionState != ConnectionState.LOCAL_ONLY) {
                cloudSync.upsertAttendance(closed)
            }
        }
    }

    private suspend fun finalizeAllAttendance(now: Long) {
        if (activeAttendanceByIdentity.isEmpty()) return
        val wasLive = _uiState.value.connectionState != ConnectionState.LOCAL_ONLY
        val entries = activeAttendanceByIdentity.values.toList()
        activeAttendanceByIdentity.clear()
        for (open in entries) {
            val closed = open.copy(
                leftAtMillis = now,
                durationSeconds = HostPacketGuard.computeAttendanceDurationSeconds(open.joinedAtMillis, now),
            )
            meetingRepository.upsertAttendance(closed)
            if (currentUserId.isNotBlank() && wasLive) {
                cloudSync.upsertAttendance(closed)
            }
        }
    }

    private suspend fun sendRoomControl(packet: RoomControlPacket) {
        if (_uiState.value.connectionState != ConnectionState.LOCAL_ONLY) {
            roomController.publishData(SignalTopics.ROOM_CONTROL, json.encodeToString(packet), reliable = true)
        }
    }

    private suspend fun sendWaitingPacket(packet: WaitingPacket) {
        if (_uiState.value.connectionState != ConnectionState.LOCAL_ONLY) {
            roomController.publishData(SignalTopics.WAITING, json.encodeToString(packet), reliable = true)
        }
    }

    private fun observeMeetingChat(meetingId: String) {
        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            meetingRepository.observeChatMessages(meetingId).collect { list ->
                _uiState.update { it.copy(messages = list) }
            }
        }
    }

    private fun observeAttendance(meetingId: String) {
        attendanceJob?.cancel()
        attendanceJob = viewModelScope.launch {
            meetingRepository.observeAttendance(meetingId).collect { list ->
                _uiState.update { it.copy(attendanceRecords = list) }
            }
        }
    }

    private fun addFloatingReaction(packet: ReactionPacket) {
        val item = FloatingReaction(
            id = packet.id,
            emoji = packet.emoji,
            senderName = packet.senderName,
            horizontalFraction = 0.16f + Random.nextFloat() * 0.68f,
        )
        _uiState.update { it.copy(reactions = (it.reactions + item).takeLast(12)) }
        viewModelScope.launch {
            delay(2_200L)
            _uiState.update { s -> s.copy(reactions = s.reactions.filterNot { it.id == item.id }) }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val start = sessionStartedAtMillis ?: System.currentTimeMillis()
                _uiState.update { it.copy(elapsedSeconds = ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(0L)) }
                delay(1_000L)
            }
        }
    }

    private fun buildLocalOnlyParticipant(s: MeetingUiState): ParticipantUi =
        ParticipantUi(
            identity = s.localIdentity.ifBlank { "local" },
            name = s.displayName.ifBlank { "You" },
            isLocal = true,
            isHost = s.isHost,
            isMicEnabled = s.isMicOn,
            isCameraEnabled = s.isCameraOn,
            isScreenSharing = s.isScreenSharing,
            isSpeaking = false,
            isHandRaised = s.isHandRaised,
            raisedHandAtMillis = localHandRaisedAt,
            avatarPath = s.avatarPath,
        )

    private fun updateLocalOnlyParticipant() {
        _uiState.update { s -> s.copy(participants = listOf(buildLocalOnlyParticipant(s))) }
    }

    private fun cleanupSession(context: Context) {
        timerJob?.cancel()
        timerJob = null
        chatJob?.cancel()
        chatJob = null
        attendanceJob?.cancel()
        attendanceJob = null
        waitingPollJob?.cancel()
        waitingPollJob = null
        noteSaveJob?.cancel()
        noteSaveJob = null
        remoteCaptionClearJob?.cancel()
        remoteCaptionClearJob = null
        micLevelMonitor.stop()
        captionsController.stop()
        CallForegroundService.stop(context)
        ScreenShareForegroundService.stop(context)
        roomController.disconnect()
        hostToken = null
        sessionStartedAtMillis = null
        noteCreatedAtMillis = 0L
        localHandRaisedAt = null
        latestSharedWhiteboardDoc = null
        whiteboardVersionCounter = 0L
        lastWhiteboardBroadcastMillis = 0L
        activeAttendanceByIdentity.clear()
        isAdmittedByHost = true
        _uiState.value = MeetingUiState(isLiveKitConfigured = LiveKitConfig.isConfigured)
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        chatJob?.cancel()
        attendanceJob?.cancel()
        waitingPollJob?.cancel()
        noteSaveJob?.cancel()
        remoteCaptionClearJob?.cancel()
        captionsJob?.cancel()
        micLevelMonitor.stop()
        captionsController.stop()
        CallForegroundService.stop(appContext)
        ScreenShareForegroundService.stop(appContext)
        roomController.disconnect()
    }

    companion object {
        fun factory(
            context: Context,
            currentUserId: String,
            meetingRepository: MeetingRepository,
            workspaceRepository: WorkspaceRepository,
            preferencesRepository: UserPreferencesRepository,
            cloudSync: CloudSyncRepository,
            tokenClient: LiveKitTokenClient,
            roomController: LiveKitRoomController,
            micLevelMonitor: MicLevelMonitor,
            captionsController: LiveCaptionsController,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MeetingViewModel(
                    context = context,
                    currentUserId = currentUserId,
                    meetingRepository = meetingRepository,
                    workspaceRepository = workspaceRepository,
                    preferencesRepository = preferencesRepository,
                    cloudSync = cloudSync,
                    tokenClient = tokenClient,
                    roomController = roomController,
                    micLevelMonitor = micLevelMonitor,
                    captionsController = captionsController,
                ) as T
        }
    }
}
