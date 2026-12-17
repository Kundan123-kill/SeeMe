package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cloud.CloudMeeting
import com.example.cloud.CloudSyncRepository
import com.example.cloud.FirestoreErrorHandler
import com.example.cloud.FirestoreMappers
import com.example.cloud.InviteRedeemResult
import com.example.cloud.InviteTargetType
import com.example.data.AttendanceRecordEntity
import com.example.data.ChatMessageEntity
import com.example.data.MeetingChatSummary
import com.example.data.MeetingEntity
import com.example.data.MeetingRepository
import com.example.data.MeetingStatus
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.data.UserPreferencesRepository
import com.example.data.UserPresenceStatus
import com.example.livekit.HealthCheckResult
import com.example.livekit.LiveKitTokenClient
import com.example.media.MeetingReminderScheduler
import com.example.media.SpeakerTester
import com.example.util.AvatarStorage
import com.example.util.MeetingFormatters
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Result(val result: HealthCheckResult) : ConnectionTestState
}

class AppViewModel(
    val currentUserId: String,
    private val meetingRepository: MeetingRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val cloudSync: CloudSyncRepository,
    private val reminderScheduler: MeetingReminderScheduler,
    private val tokenClient: LiveKitTokenClient,
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences(isLoaded = false))

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _cloudMeetings = MutableStateFlow<List<CloudMeeting>?>(null)

    val allMeetings: StateFlow<List<MeetingEntity>> = combine(
        _cloudMeetings,
        meetingRepository.allMeetings,
    ) { cloud, local ->
        val localById = local.associateBy { it.id }
        if (cloud == null) {
            local.sortedByDescending { it.scheduledStartMillis }
        } else {
            cloud.map { cm ->
                FirestoreMappers.toMeetingEntity(
                    cloud = cm,
                    currentUid = currentUserId,
                    localPasscode = if (cm.hostUid == currentUserId) localById[cm.id]?.passcode.orEmpty() else "",
                )
            }.sortedByDescending { it.scheduledStartMillis }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val starredMeetings: StateFlow<List<MeetingEntity>> = allMeetings
        .map { list -> list.filter { it.isStarred } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val upcomingMeetings: StateFlow<List<MeetingEntity>> = allMeetings
        .map { list ->
            list.filter { it.meetingStatus == MeetingStatus.UPCOMING }
                .sortedBy { it.scheduledStartMillis }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pastMeetings: StateFlow<List<MeetingEntity>> = allMeetings
        .map { list ->
            list.filter { it.meetingStatus == MeetingStatus.PAST }
                .sortedByDescending { it.endedAtMillis ?: it.scheduledStartMillis }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val meetingJoinCodes: StateFlow<Map<String, String>> = _cloudMeetings
        .map { list ->
            buildMap {
                list.orEmpty().forEach { m ->
                    val code = m.joinCode
                    if (!code.isNullOrBlank()) put(m.id, code)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val meetingHostUids: StateFlow<Map<String, String>> = _cloudMeetings
        .map { list -> list.orEmpty().associate { it.id to it.hostUid } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val chatSummaries: StateFlow<List<MeetingChatSummary>> = meetingRepository.chatSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isTestingSpeaker = MutableStateFlow(false)
    val isTestingSpeaker: StateFlow<Boolean> = _isTestingSpeaker.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    private val _pendingDeepLinkMeetingId = MutableStateFlow<String?>(null)
    val pendingDeepLinkMeetingId: StateFlow<String?> = _pendingDeepLinkMeetingId.asStateFlow()

    private val _isInActiveMeeting = MutableStateFlow(false)
    val isInActiveMeeting: StateFlow<Boolean> = _isInActiveMeeting.asStateFlow()

    private var profileBootstrapped = false

    init {
        viewModelScope.launch {
            cloudSync.observeMeetings(currentUserId)
                .catch { error ->
                    val fs = FirestoreErrorHandler.unwrapFirestoreException(error)
                    if (fs != null) {
                        _syncError.value = FirestoreErrorHandler.toUserMessage(fs)
                    } else if (error is CancellationException) {
                        throw error
                    } else {
                        _syncError.value = FirestoreErrorHandler.toUserMessage(error)
                    }
                }
                .collect { list ->
                    _cloudMeetings.value = list
                }
        }

        viewModelScope.launch {
            combine(allMeetings, preferences) { meetings, prefs ->
                meetings to (prefs.isLoaded && prefs.notificationsEnabled && prefs.meetingRemindersEnabled)
            }.collect { (meetings, enabled) ->
                if (preferences.value.isLoaded) {
                    reminderScheduler.rescheduleAll(meetings, enabled)
                }
            }
        }

        viewModelScope.launch {
            cloudSync.observeUserProfile(currentUserId)
                .catch { error ->
                    val fs = FirestoreErrorHandler.unwrapFirestoreException(error)
                    if (fs == null && error is CancellationException) throw error
                }
                .collect { remote ->
                    val local = preferencesRepository.preferences.first()
                    if (remote != null && remote.displayName.isNotBlank()) {
                        profileBootstrapped = true
                        if (!local.onboardingComplete) {
                            preferencesRepository.completeOnboarding(remote.displayName, local.avatarPath)
                        } else if (local.displayName != remote.displayName) {
                            preferencesRepository.updateDisplayName(remote.displayName)
                        }
                        runCatching { UserPresenceStatus.valueOf(remote.status) }.getOrNull()?.let { st ->
                            if (local.presenceStatus != st) {
                                preferencesRepository.setPresenceStatus(st)
                            }
                        }
                    } else if (!profileBootstrapped) {
                        profileBootstrapped = true
                        val authUser = Firebase.auth.currentUser
                        val seedName = local.displayName.ifBlank { authUser?.displayName.orEmpty().trim() }
                        if (seedName.isNotBlank()) {
                            if (!local.onboardingComplete) {
                                preferencesRepository.completeOnboarding(seedName, local.avatarPath)
                            }
                            cloudSync.syncUserProfile(
                                displayName = seedName,
                                status = local.presenceStatus.name,
                                avatarUrl = authUser?.photoUrl?.toString(),
                            )
                        }
                    }
                }
        }
    }

    fun consumeSyncError() {
        _syncError.value = null
    }

    fun setInActiveMeeting(active: Boolean) {
        _isInActiveMeeting.value = active
    }

    fun queueDeepLink(meetingId: String?) {
        val parsed = meetingId?.let { MeetingFormatters.extractMeetingId(it) }
        if (parsed != null) {
            _pendingDeepLinkMeetingId.value = parsed
        }
    }

    fun consumeDeepLink(): String? {
        val current = _pendingDeepLinkMeetingId.value
        _pendingDeepLinkMeetingId.value = null
        return current
    }

    fun observeMeeting(id: String): Flow<MeetingEntity?> = combine(
        allMeetings,
        meetingRepository.observeMeeting(id),
    ) { merged, local ->
        merged.firstOrNull { it.id == id } ?: local
    }

    fun observeChatMessages(meetingId: String): Flow<List<ChatMessageEntity>> =
        meetingRepository.observeChatMessages(meetingId)

    fun observeAttendance(meetingId: String): Flow<List<AttendanceRecordEntity>> {
        val hostUid = meetingHostUids.value[meetingId]
        val remoteFlow: Flow<List<AttendanceRecordEntity>> = if (hostUid == currentUserId || hostUid == null) {
            cloudSync.observeAttendance(meetingId, currentUserId)
                .catch { error ->
                    val fs = FirestoreErrorHandler.unwrapFirestoreException(error)
                    if (fs == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        } else {
            flowOf(emptyList())
        }
        return combine(meetingRepository.observeAttendance(meetingId), remoteFlow) { local, remote ->
            val byId = linkedMapOf<String, AttendanceRecordEntity>()
            (local + remote).forEach { rec ->
                val existing = byId[rec.id]
                if (existing == null ||
                    (existing.leftAtMillis == null && rec.leftAtMillis != null) ||
                    rec.durationSeconds > existing.durationSeconds
                ) {
                    byId[rec.id] = rec
                }
            }
            byId.values.sortedBy { it.joinedAtMillis }
        }
    }

    suspend fun getMeeting(id: String): MeetingEntity? =
        allMeetings.value.firstOrNull { it.id == id } ?: meetingRepository.getMeeting(id)

    fun completeOnboarding(displayName: String, avatarPath: String?) {
        viewModelScope.launch {
            preferencesRepository.completeOnboarding(displayName, avatarPath)
            val status = preferences.value.presenceStatus.name
            val photoUrl = Firebase.auth.currentUser?.photoUrl?.toString()
            cloudSync.syncUserProfile(displayName, status, photoUrl)
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            preferencesRepository.updateDisplayName(name)
            val status = preferences.value.presenceStatus.name
            val photoUrl = Firebase.auth.currentUser?.photoUrl?.toString()
            cloudSync.syncUserProfile(name, status, photoUrl)
        }
    }

    fun pickAndSaveAvatar(context: Context, uri: Uri, onDone: (String?) -> Unit = {}) {
        viewModelScope.launch {
            val savedPath = AvatarStorage.saveAvatarFromUri(context, uri)
            if (savedPath != null && preferences.value.onboardingComplete) {
                preferencesRepository.updateAvatarPath(savedPath)
            }
            onDone(savedPath)
        }
    }

    fun removeAvatar(currentPath: String?, persistImmediately: Boolean = true) {
        viewModelScope.launch {
            AvatarStorage.deleteAvatar(currentPath)
            if (persistImmediately) {
                preferencesRepository.updateAvatarPath(null)
            }
        }
    }

    fun saveScheduledMeeting(
        existingId: String?,
        title: String,
        description: String,
        scheduledStartMillis: Long,
        durationMinutes: Int,
        waitingRoomEnabled: Boolean,
        passcodeEnabled: Boolean,
        passcode: String,
        onSaved: (MeetingEntity) -> Unit,
    ) {
        viewModelScope.launch {
            val id = existingId ?: MeetingFormatters.generateMeetingId()
            val entity = MeetingEntity(
                id = id,
                title = title.trim(),
                description = description.trim(),
                scheduledStartMillis = scheduledStartMillis,
                durationMinutes = durationMinutes,
                waitingRoomEnabled = waitingRoomEnabled,
                passcodeEnabled = passcodeEnabled,
                passcode = if (passcodeEnabled) passcode.trim() else "",
                isHost = true,
                status = MeetingStatus.UPCOMING.name,
            )
            meetingRepository.upsertMeeting(entity)
            val prefs = preferences.value
            reminderScheduler.scheduleMeetingReminder(
                entity,
                prefs.notificationsEnabled && prefs.meetingRemindersEnabled,
            )
            cloudSync.upsertMeeting(entity, prefs.displayName.ifBlank { "Host" }).onFailure { err ->
                _syncError.value = FirestoreErrorHandler.toUserMessage(err)
            }
            onSaved(entity)
        }
    }

    fun deleteMeeting(id: String) {
        viewModelScope.launch {
            reminderScheduler.cancelMeetingReminder(id)
            meetingRepository.deleteMeeting(id)
            val hostUid = meetingHostUids.value[id]
            if (hostUid == null || hostUid == currentUserId) {
                cloudSync.deleteMeeting(id).onFailure { err ->
                    _syncError.value = FirestoreErrorHandler.toUserMessage(err)
                }
            }
        }
    }

    fun toggleMeetingStarred(id: String, starred: Boolean) {
        viewModelScope.launch {
            meetingRepository.setMeetingStarred(id, starred)
            cloudSync.setMeetingStarred(id, starred)
        }
    }

    fun createMeetingShareCode(meetingId: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val existing = meetingJoinCodes.value[meetingId]
            val res = cloudSync.createShareCode(InviteTargetType.MEETING, meetingId, existing)
            onResult(res)
        }
    }

    fun revokeMeetingShareCode(meetingId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val code = meetingJoinCodes.value[meetingId]
            if (code.isNullOrBlank()) {
                onResult(Result.success(Unit))
                return@launch
            }
            val res = cloudSync.revokeShareCode(InviteTargetType.MEETING, meetingId, code)
            onResult(res)
        }
    }

    fun redeemShareCode(rawCode: String, onResult: (Result<InviteRedeemResult>) -> Unit) {
        viewModelScope.launch {
            val name = preferences.value.displayName.ifBlank {
                Firebase.auth.currentUser?.displayName.orEmpty().ifBlank { "Member" }
            }
            val res = cloudSync.redeemInviteCode(rawCode, name)
            onResult(res)
        }
    }

    fun deleteChatHistory(meetingId: String) {
        viewModelScope.launch { meetingRepository.deleteChatHistory(meetingId) }
    }

    fun setPresenceStatus(status: UserPresenceStatus) = viewModelScope.launch {
        preferencesRepository.setPresenceStatus(status)
        val name = preferences.value.displayName
        if (name.isNotBlank()) {
            cloudSync.syncUserProfile(name, status.name, Firebase.auth.currentUser?.photoUrl?.toString())
        }
    }

    fun setDefaultCameraOn(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDefaultCameraOn(enabled) }
    fun setMirrorVideo(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setMirrorVideo(enabled) }
    fun setHdVideo(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setHdVideo(enabled) }
    fun setDefaultMicOn(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setDefaultMicOn(enabled) }
    fun setNoiseSuppression(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setNoiseSuppression(enabled) }
    fun setEchoCancellation(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setEchoCancellation(enabled) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    fun setReduceMotion(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setReduceMotion(enabled) }

    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.setNotificationsEnabled(enabled)
        reminderScheduler.rescheduleAll(allMeetings.value, enabled && preferences.value.meetingRemindersEnabled)
    }

    fun setMeetingRemindersEnabled(enabled: Boolean) = viewModelScope.launch {
        preferencesRepository.setMeetingRemindersEnabled(enabled)
        reminderScheduler.rescheduleAll(allMeetings.value, preferences.value.notificationsEnabled && enabled)
    }

    fun setChatNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setChatNotificationsEnabled(enabled) }
    fun setAutoStartMeetingNotes(enabled: Boolean) = viewModelScope.launch { preferencesRepository.setAutoStartMeetingNotes(enabled) }

    fun testSpeaker(onFinished: (Boolean) -> Unit = {}) {
        if (_isTestingSpeaker.value) return
        viewModelScope.launch {
            _isTestingSpeaker.value = true
            val ok = SpeakerTester.playTestChime()
            _isTestingSpeaker.value = false
            onFinished(ok)
        }
    }

    fun testLiveKitConnection() {
        if (_connectionTestState.value is ConnectionTestState.Testing) return
        viewModelScope.launch {
            _connectionTestState.value = ConnectionTestState.Testing
            val result = tokenClient.checkHealth()
            _connectionTestState.value = ConnectionTestState.Result(result)
        }
    }

    companion object {
        fun factory(
            currentUserId: String,
            meetingRepository: MeetingRepository,
            preferencesRepository: UserPreferencesRepository,
            cloudSync: CloudSyncRepository,
            reminderScheduler: MeetingReminderScheduler,
            tokenClient: LiveKitTokenClient,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AppViewModel(
                    currentUserId = currentUserId,
                    meetingRepository = meetingRepository,
                    preferencesRepository = preferencesRepository,
                    cloudSync = cloudSync,
                    reminderScheduler = reminderScheduler,
                    tokenClient = tokenClient,
                ) as T
        }
    }
}
