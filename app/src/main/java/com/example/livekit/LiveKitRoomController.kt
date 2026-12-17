package com.example.livekit

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import com.example.media.AudioDeviceOption
import com.example.util.AppConfig
import com.example.util.HostPacketGuard
import com.twilio.audioswitch.AudioDevice
import io.livekit.android.AudioOptions
import io.livekit.android.ConnectOptions
import io.livekit.android.LiveKit
import io.livekit.android.LiveKitOverrides
import io.livekit.android.RoomOptions
import io.livekit.android.audio.AudioSwitchHandler
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.Room
import io.livekit.android.room.participant.ConnectionQuality
import io.livekit.android.room.participant.Participant
import io.livekit.android.room.participant.VideoTrackPublishDefaults
import io.livekit.android.room.track.CameraPosition
import io.livekit.android.room.track.DataPublishReliability
import io.livekit.android.room.track.LocalAudioTrackOptions
import io.livekit.android.room.track.LocalVideoTrack
import io.livekit.android.room.track.LocalVideoTrackOptions
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoPreset169
import io.livekit.android.room.track.VideoTrack
import io.livekit.android.room.track.screencapture.ScreenCaptureParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

interface LiveKitCallbacks {
    fun onParticipantsChanged(participants: List<ParticipantUi>, activeSpeakerId: String?)
    fun onConnectionChanged(state: ConnectionState)
    fun onQualityChanged(quality: SignalQuality)
    fun onDataReceived(topic: String?, senderIdentity: String?, senderName: String?, payload: String)
    fun onDisconnected(reason: String?)
    fun onScreenShareStopped()
    fun onLocalPermissionsChanged(canPublish: Boolean, canSubscribe: Boolean) {}
}

class LiveKitRoomController(private val appContext: Context) {
    private var room: Room? = null
    private var eventsJob: Job? = null
    private var audioHandler: AudioSwitchHandler? = null
    private var audioDeviceMap: Map<Int, AudioDevice> = emptyMap()
    private var localAvatarPath: String? = null
    private var localIsHost: Boolean = false
    private val raisedHands = mutableMapOf<String, Long>()

    private val _audioDevices = MutableStateFlow<List<AudioDeviceOption>>(emptyList())
    val audioDevices: StateFlow<List<AudioDeviceOption>> = _audioDevices.asStateFlow()

    private val _selectedAudioDeviceId = MutableStateFlow<Int?>(null)
    val selectedAudioDeviceId: StateFlow<Int?> = _selectedAudioDeviceId.asStateFlow()

    fun currentRoom(): Room? = room

    fun initRenderer(renderer: TextureViewRenderer) {
        room?.initVideoRenderer(renderer)
    }

    fun setHandRaised(identity: String, raised: Boolean, timestampMillis: Long = System.currentTimeMillis()) {
        if (raised) {
            raisedHands.putIfAbsent(identity, timestampMillis)
        } else {
            raisedHands.remove(identity)
        }
    }

    fun clearAllRaisedHands() {
        raisedHands.clear()
    }

    fun isVerifiedHost(identity: String?): Boolean {
        val target = identity?.trim().orEmpty()
        if (target.isEmpty()) return false
        val instance = room ?: return false
        val remote = instance.remoteParticipants.values.firstOrNull { it.identity?.value == target }
        if (remote != null) {
            return HostPacketGuard.parseIsHostMetadata(remote.metadata)
        }
        return false
    }

    fun localIdentity(): String? = room?.localParticipant?.identity?.value

    fun selectAudioDevice(option: AudioDeviceOption): Boolean {
        val handler = audioHandler ?: return false
        val target = audioDeviceMap[option.id] ?: return false
        return runCatching {
            handler.selectDevice(target)
            _selectedAudioDeviceId.value = option.id
            true
        }.getOrDefault(false)
    }

    fun selectAudioDeviceByType(audioDeviceInfoType: Int): Boolean {
        val handler = audioHandler ?: return false
        val match = audioDeviceMap.values.firstOrNull { device ->
            mapTwilioType(device) == audioDeviceInfoType
        } ?: return false
        return runCatching {
            handler.selectDevice(match)
            true
        }.getOrDefault(false)
    }

    suspend fun connect(
        scope: CoroutineScope,
        url: String,
        token: String,
        hdVideo: Boolean,
        useFrontCamera: Boolean,
        noiseSuppression: Boolean,
        echoCancellation: Boolean,
        enableCamera: Boolean,
        enableMic: Boolean,
        publishOnConnect: Boolean = true,
        avatarPath: String?,
        isHost: Boolean,
        callbacks: LiveKitCallbacks,
    ) {
        disconnect()
        localAvatarPath = avatarPath
        localIsHost = isHost
        raisedHands.clear()

        val switchHandler = AudioSwitchHandler(appContext).apply {
            preferredDeviceList = listOf(
                AudioDevice.BluetoothHeadset::class.java,
                AudioDevice.WiredHeadset::class.java,
                AudioDevice.Speakerphone::class.java,
                AudioDevice.Earpiece::class.java,
            )
            audioDeviceChangeListener = { devices, selected ->
                val mapping = linkedMapOf<Int, AudioDevice>()
                val options = devices.mapIndexed { idx, device ->
                    val optionId = 1000 + idx
                    mapping[optionId] = device
                    AudioDeviceOption(
                        id = optionId,
                        label = formatTwilioDevice(device),
                        type = mapTwilioType(device),
                    )
                }
                audioDeviceMap = mapping
                _audioDevices.value = options
                val selectedEntry = selected?.let { sel ->
                    mapping.entries.firstOrNull { it.value.name == sel.name && it.value::class == sel::class }
                }
                _selectedAudioDeviceId.value = selectedEntry?.key ?: options.firstOrNull()?.id
            }
        }
        audioHandler = switchHandler

        val preset = if (hdVideo) VideoPreset169.H720 else VideoPreset169.H540
        val options = RoomOptions(
            adaptiveStream = true,
            dynacast = true,
            audioTrackCaptureDefaults = LocalAudioTrackOptions(
                noiseSuppression = noiseSuppression,
                echoCancellation = echoCancellation,
                autoGainControl = true,
            ),
            videoTrackCaptureDefaults = LocalVideoTrackOptions(
                position = if (useFrontCamera) CameraPosition.FRONT else CameraPosition.BACK,
                captureParams = preset.capture,
            ),
            videoTrackPublishDefaults = VideoTrackPublishDefaults(
                videoEncoding = preset.encoding,
                simulcast = true,
            ),
        )

        val instance = LiveKit.create(
            appContext = appContext,
            options = options,
            overrides = LiveKitOverrides(
                audioOptions = AudioOptions(audioHandler = switchHandler),
            ),
        )
        room = instance

        eventsJob = scope.launch {
            instance.events.collect { event ->
                when (event) {
                    is RoomEvent.Connected -> {
                        val canSub = instance.localParticipant.permissions?.canSubscribe != false
                        if (canSub) {
                            callbacks.onConnectionChanged(ConnectionState.CONNECTED)
                        }
                        emitSnapshot(callbacks)
                    }
                    is RoomEvent.Reconnecting -> {
                        callbacks.onConnectionChanged(ConnectionState.RECONNECTING)
                    }
                    is RoomEvent.Reconnected -> {
                        val canSub = instance.localParticipant.permissions?.canSubscribe != false
                        if (canSub) {
                            callbacks.onConnectionChanged(ConnectionState.CONNECTED)
                        }
                        emitSnapshot(callbacks)
                    }
                    is RoomEvent.Disconnected -> {
                        callbacks.onDisconnected(event.reason?.name)
                    }
                    is RoomEvent.ParticipantPermissionsChanged -> {
                        if (event.participant.identity == instance.localParticipant.identity) {
                            val perms = event.newPermissions
                            callbacks.onLocalPermissionsChanged(
                                canPublish = perms?.canPublish == true,
                                canSubscribe = perms?.canSubscribe == true,
                            )
                        }
                        emitSnapshot(callbacks)
                    }
                    is RoomEvent.ParticipantDisconnected -> {
                        event.participant.identity?.value?.let { raisedHands.remove(it) }
                        emitSnapshot(callbacks)
                    }
                    is RoomEvent.ParticipantConnected,
                    is RoomEvent.TrackPublished,
                    is RoomEvent.TrackUnpublished,
                    is RoomEvent.TrackSubscribed,
                    is RoomEvent.TrackUnsubscribed,
                    is RoomEvent.TrackMuted,
                    is RoomEvent.TrackUnmuted,
                    is RoomEvent.ActiveSpeakersChanged,
                    -> {
                        emitSnapshot(callbacks)
                    }
                    is RoomEvent.ConnectionQualityChanged -> {
                        if (event.participant.identity == instance.localParticipant.identity) {
                            callbacks.onQualityChanged(mapQuality(event.quality))
                        }
                    }
                    is RoomEvent.DataReceived -> {
                        val payload = event.data.toString(Charsets.UTF_8)
                        callbacks.onDataReceived(
                            topic = event.topic,
                            senderIdentity = event.participant?.identity?.value,
                            senderName = event.participant?.name,
                            payload = payload,
                        )
                    }
                    else -> Unit
                }
            }
        }

        instance.connect(
            url = url,
            token = token,
            options = ConnectOptions(autoSubscribe = true),
        )
        if (publishOnConnect) {
            runCatching { instance.localParticipant.setMicrophoneEnabled(enableMic) }
            runCatching { instance.localParticipant.setCameraEnabled(enableCamera) }
        }
        emitSnapshot(callbacks)
    }

    /**
     * Returns true if the SDK command succeeded (NOT the new enabled state).
     */
    suspend fun setMicEnabled(enabled: Boolean): Boolean = runCatching {
        room?.localParticipant?.setMicrophoneEnabled(enabled) ?: false
    }.getOrDefault(false)

    /**
     * Returns true if the SDK command succeeded (NOT the new enabled state).
     */
    suspend fun setCameraEnabled(enabled: Boolean): Boolean = runCatching {
        room?.localParticipant?.setCameraEnabled(enabled) ?: false
    }.getOrDefault(false)

    fun switchCamera() {
        val track = room?.localParticipant
            ?.getTrackPublication(Track.Source.CAMERA)
            ?.track as? LocalVideoTrack
        track?.switchCamera()
    }

    suspend fun setScreenShareEnabled(
        enabled: Boolean,
        permissionData: Intent? = null,
        onStop: () -> Unit = {},
    ): Boolean = runCatching {
        val local = room?.localParticipant ?: return false
        if (enabled && permissionData != null) {
            local.setScreenShareEnabled(
                enabled = true,
                screenCaptureParams = ScreenCaptureParams(
                    mediaProjectionPermissionResultData = permissionData,
                    onStop = onStop,
                ),
            )
        } else {
            local.setScreenShareEnabled(false)
        }
    }.getOrDefault(false)

    suspend fun publishData(
        topic: String,
        payload: String,
        reliable: Boolean = true,
    ) {
        val local = room?.localParticipant ?: return
        runCatching {
            local.publishData(
                data = payload.toByteArray(Charsets.UTF_8),
                reliability = if (reliable) DataPublishReliability.RELIABLE else DataPublishReliability.LOSSY,
                topic = topic,
            )
        }
    }

    fun refreshSnapshot(callbacks: LiveKitCallbacks) {
        emitSnapshot(callbacks)
    }

    fun disconnect() {
        eventsJob?.cancel()
        eventsJob = null
        runCatching { room?.disconnect() }
        runCatching { room?.release() }
        room = null
        audioHandler?.audioDeviceChangeListener = null
        audioHandler = null
        audioDeviceMap = emptyMap()
        _audioDevices.value = emptyList()
        _selectedAudioDeviceId.value = null
        raisedHands.clear()
    }

    private fun emitSnapshot(callbacks: LiveKitCallbacks) {
        val instance = room ?: return
        val local = instance.localParticipant
        val all = buildList {
            add(mapParticipant(local, isLocal = true))
            instance.remoteParticipants.values
                .sortedBy { it.name ?: it.identity?.value.orEmpty() }
                .forEach { add(mapParticipant(it, isLocal = false)) }
        }.take(AppConfig.MAX_PARTICIPANTS_GRID)
        val activeSpeakerId = instance.activeSpeakers.firstOrNull()?.identity?.value
        callbacks.onParticipantsChanged(all, activeSpeakerId)
    }

    private fun mapParticipant(participant: Participant, isLocal: Boolean): ParticipantUi {
        val id = participant.identity?.value ?: if (isLocal) "local" else participant.hashCode().toString()
        val cameraPub = participant.getTrackPublication(Track.Source.CAMERA)
        val screenPub = participant.getTrackPublication(Track.Source.SCREEN_SHARE)
        val isHost = if (isLocal) {
            localIsHost
        } else {
            HostPacketGuard.parseIsHostMetadata(participant.metadata)
        }
        val handAt = raisedHands[id]
        return ParticipantUi(
            identity = id,
            name = participant.name?.takeIf { it.isNotBlank() } ?: if (isLocal) "You" else "Guest",
            isLocal = isLocal,
            isHost = isHost,
            isMicEnabled = participant.isMicrophoneEnabled,
            isCameraEnabled = participant.isCameraEnabled,
            isScreenSharing = participant.isScreenShareEnabled,
            isSpeaking = participant.isSpeaking,
            isHandRaised = handAt != null,
            raisedHandAtMillis = handAt,
            avatarPath = if (isLocal) localAvatarPath else null,
            videoTrack = if (participant.isCameraEnabled) cameraPub?.track as? VideoTrack else null,
            screenShareTrack = if (participant.isScreenShareEnabled) screenPub?.track as? VideoTrack else null,
        )
    }

    private fun mapTwilioType(device: AudioDevice): Int = when (device) {
        is AudioDevice.BluetoothHeadset -> AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        is AudioDevice.WiredHeadset -> AudioDeviceInfo.TYPE_WIRED_HEADSET
        is AudioDevice.Speakerphone -> AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        is AudioDevice.Earpiece -> AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
        else -> AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
    }

    private fun formatTwilioDevice(device: AudioDevice): String = when (device) {
        is AudioDevice.BluetoothHeadset -> {
            val n = device.name.trim()
            if (n.isNotEmpty() && !n.equals("Bluetooth", ignoreCase = true)) "Bluetooth · $n" else "Bluetooth audio"
        }
        is AudioDevice.WiredHeadset -> "Wired headset"
        is AudioDevice.Speakerphone -> "Speaker"
        is AudioDevice.Earpiece -> "Earpiece"
        else -> device.name.ifBlank { "Audio output" }
    }

    private fun mapQuality(quality: ConnectionQuality): SignalQuality =
        when (quality) {
            ConnectionQuality.EXCELLENT, ConnectionQuality.GOOD -> SignalQuality.GOOD
            ConnectionQuality.POOR -> SignalQuality.FAIR
            ConnectionQuality.LOST -> SignalQuality.POOR
            else -> SignalQuality.UNKNOWN
        }
}
