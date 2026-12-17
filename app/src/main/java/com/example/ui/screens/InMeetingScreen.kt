package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.livekit.ConnectionState
import com.example.livekit.LiveKitConfig
import com.example.livekit.MeetingLayoutMode
import com.example.livekit.MeetingPanel
import com.example.livekit.SignalQuality
import com.example.ui.components.KsSecondaryButton
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.StageBackground
import com.example.ui.theme.StageBorder
import com.example.ui.theme.StageControlSurface
import com.example.ui.theme.StageTextPrimary
import com.example.ui.theme.StageTextSecondary
import com.example.ui.theme.StageTileSurface
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.motionDuration
import com.example.util.AttendanceCsvExporter
import com.example.util.MeetingFormatters
import com.example.util.SystemActions
import com.example.viewmodel.MeetingUiState
import com.example.viewmodel.MeetingViewModel
import com.example.viewmodel.WorkspaceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InMeetingScreen(
    meetingViewModel: MeetingViewModel,
    workspaceViewModel: WorkspaceViewModel,
    isInPipMode: Boolean,
    onActiveStateChanged: (Boolean) -> Unit,
    onMinimize: () -> Boolean,
    onOpenSettings: () -> Unit,
    onExitedMeeting: () -> Unit,
    onShowMessage: (String) -> Unit,
    pendingLeaveCall: Boolean = false,
    onConsumeLeaveCall: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val state by meetingViewModel.uiState.collectAsStateWithLifecycle()
    val reduceMotion = LocalReduceMotion.current
    var showSecurityDialog by remember { mutableStateOf(false) }
    var bluetoothHint by remember { mutableStateOf<String?>(null) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var pendingEnableTranscript by remember { mutableStateOf(false) }
    var pendingEnableCaptions by remember { mutableStateOf(false) }
    var pendingShareCaptions by remember { mutableStateOf(false) }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        bluetoothHint = if (granted) {
            null
        } else {
            "Allow Nearby devices permission to list Bluetooth headsets."
        }
        meetingViewModel.refreshDevices(context)
        meetingViewModel.setPanel(MeetingPanel.AUDIO_OUTPUT)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            meetingViewModel.toggleCamera()
        } else {
            onShowMessage("Camera permission was denied.")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            when {
                pendingShareCaptions -> {
                    pendingShareCaptions = false
                    meetingViewModel.toggleShareCaptionsWithClass(true, hasMicPermission = true)
                }
                pendingEnableCaptions -> {
                    pendingEnableCaptions = false
                    meetingViewModel.toggleCaptions(hasMicPermission = true)
                }
                pendingEnableTranscript -> {
                    pendingEnableTranscript = false
                    meetingViewModel.setUseCaptionsTranscript(true)
                }
                else -> meetingViewModel.toggleMic()
            }
        } else {
            pendingShareCaptions = false
            pendingEnableCaptions = false
            pendingEnableTranscript = false
            onShowMessage("Microphone permission was denied.")
        }
    }

    val screenShareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            meetingViewModel.startScreenShare(context, result.data!!)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenShareLauncher.launch(manager.createScreenCaptureIntent())
    }

    fun requestScreenShare() {
        if (!state.isHost && !state.allowScreenShare) {
            onShowMessage("The host has disabled screen sharing.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            screenShareLauncher.launch(manager.createScreenCaptureIntent())
        }
    }

    fun exportAttendance() {
        val ok = AttendanceCsvExporter.exportAndShare(
            context = context,
            meetingTitle = state.title,
            meetingId = state.meetingId,
            records = state.attendanceRecords,
        )
        if (!ok) onShowMessage("Could not export attendance CSV.")
    }

    fun copyMeetingId() {
        SystemActions.copyToClipboard(
            context,
            "Meeting ID",
            MeetingFormatters.formatMeetingId(state.meetingId),
        )
        onShowMessage(context.getString(R.string.copied_id))
    }

    fun copyInvite() {
        val text = MeetingFormatters.buildInvitationText(
            title = state.title,
            meetingId = state.meetingId,
            scheduledStartMillis = null,
            durationMinutes = null,
            passcode = state.passcode.takeIf { it.isNotBlank() },
            description = null,
            hostName = state.displayName.ifBlank { "SEEME" },
            webBaseUrl = LiveKitConfig.joinBaseUrl,
        )
        SystemActions.copyToClipboard(context, "Meeting invitation", text)
        onShowMessage(context.getString(R.string.copied_invite))
    }

    fun shareInvite() {
        val text = MeetingFormatters.buildInvitationText(
            title = state.title,
            meetingId = state.meetingId,
            scheduledStartMillis = null,
            durationMinutes = null,
            passcode = state.passcode.takeIf { it.isNotBlank() },
            description = null,
            hostName = state.displayName.ifBlank { "SEEME" },
            webBaseUrl = LiveKitConfig.joinBaseUrl,
        )
        SystemActions.shareText(context, state.title, text)
    }

    DisposableEffect(activity) {
        onActiveStateChanged(true)
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            onActiveStateChanged(false)
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(state.autoShareScreen, state.connectionState) {
        if (state.autoShareScreen &&
            (state.connectionState == ConnectionState.CONNECTED || state.connectionState == ConnectionState.LOCAL_ONLY)
        ) {
            meetingViewModel.consumeAutoShareFlag()
            requestScreenShare()
        }
    }

    LaunchedEffect(pendingLeaveCall) {
        if (pendingLeaveCall) {
            onConsumeLeaveCall()
            meetingViewModel.leaveMeeting(context, endForEveryone = false, onDone = onExitedMeeting)
        }
    }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let { msg ->
            onShowMessage(msg)
            meetingViewModel.consumeToast()
        }
    }

    BackHandler {
        when {
            showSecurityDialog -> showSecurityDialog = false
            state.activePanel != MeetingPanel.NONE || state.showReactionsPicker -> meetingViewModel.closePanels()
            else -> meetingViewModel.setShowLeaveSheet(true)
        }
    }

    if (state.connectionState == ConnectionState.WAITING_FOR_HOST) {
        WaitingRoomOverlay(
            title = state.title,
            onCancel = { meetingViewModel.cancelWaiting(context, onExitedMeeting) },
        )
        return
    }

    if (isInPipMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StageBackground),
        ) {
            val focused = state.participants.firstOrNull { it.identity == state.activeSpeakerId }
                ?: state.participants.firstOrNull { !it.isLocal }
                ?: state.participants.firstOrNull()
            if (focused != null) {
                ParticipantVideoTile(
                    participant = focused,
                    state = state,
                    hasCameraPermission = hasCameraPermission,
                    initRenderer = meetingViewModel::initRenderer,
                    onCameraError = meetingViewModel::setCameraError,
                    compact = true,
                    cornerRadius = 0.dp,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StageBackground)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val textInputPanelOpen = state.activePanel == MeetingPanel.CHAT ||
                    state.activePanel == MeetingPanel.NOTES ||
                    state.activePanel == MeetingPanel.WHITEBOARD
                if (textInputPanelOpen) {
                    if (event.key == Key.Escape) {
                        meetingViewModel.closePanels()
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                when (event.key) {
                    Key.M -> {
                        meetingViewModel.toggleMic()
                        true
                    }
                    Key.V -> {
                        meetingViewModel.toggleCamera()
                        true
                    }
                    Key.S -> {
                        if (state.isScreenSharing) meetingViewModel.stopScreenShare(context)
                        else requestScreenShare()
                        true
                    }
                    Key.H -> {
                        meetingViewModel.toggleHandRaised()
                        true
                    }
                    Key.C -> {
                        meetingViewModel.setPanel(MeetingPanel.CHAT)
                        true
                    }
                    Key.P -> {
                        meetingViewModel.setPanel(MeetingPanel.PARTICIPANTS)
                        true
                    }
                    Key.Escape -> {
                        meetingViewModel.closePanels()
                        true
                    }
                    else -> false
                }
            },
    ) {
        val isWide = maxWidth >= 900.dp

        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                MeetingTopBar(
                    state = state,
                    onMinimize = {
                        if (!onMinimize()) {
                            onShowMessage("Picture-in-picture is unavailable on this device.")
                        }
                    },
                    onOpenSecurity = { showSecurityDialog = true },
                    onToggleLayout = meetingViewModel::toggleLayoutMode,
                    onOpenAudioOutput = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                        ) {
                            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        } else {
                            bluetoothHint = null
                            meetingViewModel.refreshDevices(context)
                            meetingViewModel.setPanel(MeetingPanel.AUDIO_OUTPUT)
                        }
                    },
                )

                AnimatedVisibility(
                    visible = state.connectionState == ConnectionState.RECONNECTING,
                    enter = fadeIn(tween(motionDuration(160, reduceMotion))),
                    exit = fadeOut(tween(motionDuration(160, reduceMotion))),
                ) {
                    StageBanner(
                        text = stringResource(R.string.meeting_reconnecting),
                        backgroundColor = WarningAmber,
                    )
                }

                AnimatedVisibility(
                    visible = state.isScreenSharing,
                    enter = fadeIn(tween(motionDuration(160, reduceMotion))),
                    exit = fadeOut(tween(motionDuration(160, reduceMotion))),
                ) {
                    StageBanner(
                        text = stringResource(R.string.meeting_sharing_banner),
                        backgroundColor = AccentBlue,
                        actionLabel = stringResource(R.string.meeting_stop_sharing),
                        onAction = { meetingViewModel.stopScreenShare(context) },
                    )
                }

                AnimatedVisibility(
                    visible = state.sharedWhiteboardBannerVisible &&
                        state.isWhiteboardShared &&
                        state.activePanel != MeetingPanel.WHITEBOARD,
                    enter = fadeIn(tween(motionDuration(160, reduceMotion))),
                    exit = fadeOut(tween(motionDuration(160, reduceMotion))),
                ) {
                    StageBanner(
                        text = stringResource(R.string.meeting_wb_live_banner),
                        backgroundColor = AccentBlue,
                        actionLabel = stringResource(R.string.meeting_wb_open),
                        onAction = meetingViewModel::openSharedWhiteboard,
                    )
                }

                if (state.isHost && state.waitingGuests.isNotEmpty()) {
                    val count = state.waitingGuests.size
                    StageBanner(
                        text = if (count == 1) "1 person waiting to join" else "$count people waiting to join",
                        backgroundColor = StageControlSurface,
                        actionLabel = "Review",
                        onAction = { meetingViewModel.setPanel(MeetingPanel.PARTICIPANTS) },
                    )
                }

                // Edge-to-edge video stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    MeetingVideoStage(
                        state = state,
                        hasCameraPermission = hasCameraPermission,
                        initRenderer = meetingViewModel::initRenderer,
                        onCameraError = meetingViewModel::setCameraError,
                        modifier = Modifier.fillMaxSize(),
                    )

                    FloatingReactionsOverlay(
                        reactions = state.reactions,
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (state.isCaptionsEnabled) {
                        val captionDisplay = when {
                            state.remoteCaptionText.isNotBlank() ->
                                if (state.remoteCaptionSpeaker.isNotBlank()) {
                                    "${state.remoteCaptionSpeaker}: ${state.remoteCaptionText}"
                                } else {
                                    state.remoteCaptionText
                                }
                            state.captionText.isNotBlank() -> state.captionText
                            !state.isMicOn -> "Microphone muted · waiting for captions…"
                            else -> "Listening for speech…"
                        }
                        val isPlaceholder = state.remoteCaptionText.isBlank() && state.captionText.isBlank()
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .widthIn(max = 560.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BrandNavy.copy(alpha = 0.92f))
                                .border(1.dp, StageBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = captionDisplay,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isPlaceholder) StageTextSecondary else StageTextPrimary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.showReactionsPicker,
                        enter = slideInVertically(tween(motionDuration(160, reduceMotion))) { it / 2 } + fadeIn(),
                        exit = slideOutVertically(tween(motionDuration(140, reduceMotion))) { it / 2 } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                    ) {
                        ReactionsPickerBar(onPick = meetingViewModel::sendReaction)
                    }
                }

                MeetingBottomControls(
                    state = state,
                    onToggleMic = {
                        if (!state.isMicOn && (state.isHost || state.allowUnmute) && !hasMicPermission) {
                            pendingEnableTranscript = false
                            pendingEnableCaptions = false
                            pendingShareCaptions = false
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            meetingViewModel.toggleMic()
                        }
                    },
                    onToggleCamera = {
                        if (!state.isCameraOn && !hasCameraPermission) {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        } else {
                            meetingViewModel.toggleCamera()
                        }
                    },
                    onChat = { meetingViewModel.setPanel(MeetingPanel.CHAT) },
                    onMore = { meetingViewModel.setPanel(MeetingPanel.MORE) },
                    onLeave = { meetingViewModel.setShowLeaveSheet(true) },
                )
            }

            if (isWide && (state.activePanel == MeetingPanel.PARTICIPANTS || state.activePanel == MeetingPanel.CHAT)) {
                VerticalDivider(color = StageBorder)
                Box(
                    modifier = Modifier
                        .width(340.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    when (state.activePanel) {
                        MeetingPanel.PARTICIPANTS -> ParticipantsPanelContent(
                            state = state,
                            onClose = meetingViewModel::closePanels,
                            onMuteAll = meetingViewModel::hostMuteAll,
                            onMuteParticipant = meetingViewModel::hostMuteParticipant,
                            onRemoveParticipant = meetingViewModel::hostRemoveParticipant,
                            onAdmitGuest = meetingViewModel::hostAdmitGuest,
                            onDenyGuest = meetingViewModel::hostDenyGuest,
                            onToggleLock = meetingViewModel::hostToggleLock,
                            onToggleWaitingRoom = meetingViewModel::hostToggleWaitingRoom,
                            onLowerHand = meetingViewModel::hostLowerHand,
                            onLowerAllHands = meetingViewModel::hostLowerAllHands,
                            onAdmitAllGuests = meetingViewModel::hostAdmitAllGuests,
                            onUpdatePolicy = meetingViewModel::hostUpdatePolicy,
                            onExportAttendance = ::exportAttendance,
                        )
                        MeetingPanel.CHAT -> InMeetingChatPanelContent(
                            state = state,
                            onClose = meetingViewModel::closePanels,
                            onSend = meetingViewModel::sendChatMessage,
                        )
                        else -> Unit
                    }
                }
            }
        }

        if (!isWide && (state.activePanel == MeetingPanel.PARTICIPANTS || state.activePanel == MeetingPanel.CHAT)) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = meetingViewModel::closePanels,
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.76f)
                        .navigationBarsPadding(),
                ) {
                    when (state.activePanel) {
                        MeetingPanel.PARTICIPANTS -> ParticipantsPanelContent(
                            state = state,
                            onClose = meetingViewModel::closePanels,
                            onMuteAll = meetingViewModel::hostMuteAll,
                            onMuteParticipant = meetingViewModel::hostMuteParticipant,
                            onRemoveParticipant = meetingViewModel::hostRemoveParticipant,
                            onAdmitGuest = meetingViewModel::hostAdmitGuest,
                            onDenyGuest = meetingViewModel::hostDenyGuest,
                            onToggleLock = meetingViewModel::hostToggleLock,
                            onToggleWaitingRoom = meetingViewModel::hostToggleWaitingRoom,
                            onLowerHand = meetingViewModel::hostLowerHand,
                            onLowerAllHands = meetingViewModel::hostLowerAllHands,
                            onAdmitAllGuests = meetingViewModel::hostAdmitAllGuests,
                            onUpdatePolicy = meetingViewModel::hostUpdatePolicy,
                            onExportAttendance = ::exportAttendance,
                        )
                        MeetingPanel.CHAT -> InMeetingChatPanelContent(
                            state = state,
                            onClose = meetingViewModel::closePanels,
                            onSend = meetingViewModel::sendChatMessage,
                        )
                        else -> Unit
                    }
                }
            }
        }

        if (state.activePanel == MeetingPanel.MORE) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = meetingViewModel::closePanels,
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            ) {
                Box(modifier = Modifier.navigationBarsPadding()) {
                    MoreOptionsPanelContent(
                        state = state,
                        onClose = meetingViewModel::closePanels,
                        onParticipants = { meetingViewModel.setPanel(MeetingPanel.PARTICIPANTS) },
                        onToggleShare = {
                            if (state.isScreenSharing) meetingViewModel.stopScreenShare(context)
                            else requestScreenShare()
                        },
                        onReactions = meetingViewModel::toggleReactionsPicker,
                        onRaiseHand = meetingViewModel::toggleHandRaised,
                        onToggleLayout = meetingViewModel::toggleLayoutMode,
                        onToggleCaptions = {
                            val needsLocalMic = !state.isCaptionsEnabled &&
                                !hasMicPermission &&
                                (state.isHost || state.connectionState == ConnectionState.LOCAL_ONLY)
                            if (needsLocalMic) {
                                pendingEnableCaptions = true
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                meetingViewModel.toggleCaptions(hasMicPermission = hasMicPermission)
                            }
                        },
                        onToggleShareCaptions = { enabled ->
                            if (enabled && !hasMicPermission) {
                                pendingShareCaptions = true
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                meetingViewModel.toggleShareCaptionsWithClass(enabled, hasMicPermission = hasMicPermission)
                            }
                        },
                        onOpenNotes = { meetingViewModel.setPanel(MeetingPanel.NOTES) },
                        onOpenWhiteboard = meetingViewModel::openOrCreateMeetingWhiteboard,
                        onOpenSettings = onOpenSettings,
                        onSwitchCamera = meetingViewModel::switchCamera,
                        onToggleBlur = {
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                onShowMessage(context.getString(R.string.prejoin_blur_unavailable))
                            } else {
                                meetingViewModel.toggleBlur()
                            }
                        },
                        onToggleLock = meetingViewModel::hostToggleLock,
                        onToggleWaitingRoom = meetingViewModel::hostToggleWaitingRoom,
                        onCopyInvite = ::copyInvite,
                        onShareInvite = ::shareInvite,
                    )
                }
            }
        }

        if (state.activePanel == MeetingPanel.NOTES) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = meetingViewModel::closePanels,
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            ) {
                Box(modifier = Modifier.navigationBarsPadding()) {
                    MeetingNotesSheetContent(
                        state = state,
                        onToggleTranscript = { enabled ->
                            if (enabled && !hasMicPermission) {
                                pendingEnableTranscript = true
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                meetingViewModel.setUseCaptionsTranscript(enabled)
                            }
                        },
                        onToggleAutoStart = meetingViewModel::setAutoStartNotes,
                        onStartNotes = meetingViewModel::startTakingNotes,
                        onNoteTextChange = meetingViewModel::updateNoteText,
                        onExportText = {
                            workspaceViewModel.exportTextFile(
                                context = context,
                                title = "${state.title} notes",
                                content = state.noteText,
                            ) { ok ->
                                if (!ok) onShowMessage("Could not export notes.")
                            }
                        },
                        onClose = meetingViewModel::closePanels,
                    )
                }
            }
        }

        if (state.activePanel == MeetingPanel.AUDIO_OUTPUT) {
            ModalBottomSheet(
                onDismissRequest = meetingViewModel::closePanels,
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            ) {
                Box(modifier = Modifier.navigationBarsPadding()) {
                    AudioOutputSheetContent(
                        speakers = state.speakers,
                        selectedSpeakerId = state.selectedSpeakerId,
                        onSelect = { meetingViewModel.selectSpeaker(context, it) },
                        onClose = meetingViewModel::closePanels,
                        bluetoothHint = bluetoothHint,
                    )
                }
            }
        }

        if (state.activePanel == MeetingPanel.WHITEBOARD) {
            val boardId = state.activeWhiteboardId
            if (!boardId.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(10f),
                ) {
                    WhiteboardEditorContent(
                        whiteboardId = boardId,
                        workspaceViewModel = workspaceViewModel,
                        isModal = true,
                        onClose = meetingViewModel::closePanels,
                        onShowMessage = onShowMessage,
                        isLiveMeeting = true,
                        isHost = state.isHost,
                        isLiveShared = state.isWhiteboardShared,
                        editableByAll = state.whiteboardEditableByAll,
                        remoteDocument = state.remoteWhiteboardDoc,
                        remoteVersion = state.remoteWhiteboardVersion,
                        onToggleShare = meetingViewModel::toggleShareWhiteboard,
                        onToggleEditableByAll = meetingViewModel::toggleWhiteboardEditableByAll,
                        onLocalDocumentCommitted = meetingViewModel::broadcastWhiteboardDocument,
                    )
                }
            }
        }

        if (showSecurityDialog) {
            SecurityInfoDialog(
                state = state,
                onCopyId = ::copyMeetingId,
                onDismiss = { showSecurityDialog = false },
            )
        }

        if (state.showLeaveSheet) {
            ModalBottomSheet(
                onDismissRequest = { meetingViewModel.setShowLeaveSheet(false) },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            ) {
                Box(modifier = Modifier.navigationBarsPadding()) {
                    LeaveSheetContent(
                        isHost = state.isHost,
                        onLeave = {
                            meetingViewModel.setShowLeaveSheet(false)
                            meetingViewModel.leaveMeeting(context, endForEveryone = false, onDone = onExitedMeeting)
                        },
                        onEndForAll = {
                            meetingViewModel.setShowLeaveSheet(false)
                            meetingViewModel.leaveMeeting(context, endForEveryone = true, onDone = onExitedMeeting)
                        },
                        onCancel = { meetingViewModel.setShowLeaveSheet(false) },
                    )
                }
            }
        }

        state.meetingEndedReason?.let { reason ->
            AlertDialog(
                onDismissRequest = {
                    meetingViewModel.consumeEndedReason()
                    meetingViewModel.leaveMeeting(context, endForEveryone = false, onDone = onExitedMeeting)
                },
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text("Meeting ended") },
                text = { Text(reason) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            meetingViewModel.consumeEndedReason()
                            meetingViewModel.leaveMeeting(context, endForEveryone = false, onDone = onExitedMeeting)
                        },
                    ) {
                        Text("Return home")
                    }
                },
            )
        }
    }
}

@Composable
private fun MeetingTopBar(
    state: MeetingUiState,
    onMinimize: () -> Unit,
    onOpenSecurity: () -> Unit,
    onToggleLayout: () -> Unit,
    onOpenAudioOutput: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BrandNavy)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onMinimize,
                modifier = Modifier.testTag("meeting_minimize_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize meeting",
                    tint = StageTextPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            IconButton(
                onClick = onOpenSecurity,
                modifier = Modifier.testTag("meeting_security_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = "Meeting security info",
                    tint = SuccessGreen,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = StageTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = MeetingFormatters.formatElapsed(state.elapsedSeconds),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = StageTextSecondary,
                    )
                    if (state.connectionState == ConnectionState.LOCAL_ONLY) {
                        Text(
                            text = stringResource(R.string.meeting_local_only),
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(StageTileSurface)
                                .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    } else {
                        ConnectionQualityBars(quality = state.signalQuality)
                    }
                    if (state.isMeetingLocked) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = stringResource(R.string.meeting_locked),
                            tint = WarningAmber,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleLayout,
                modifier = Modifier.testTag("meeting_layout_toggle"),
            ) {
                Icon(
                    imageVector = if (state.layoutMode == MeetingLayoutMode.GRID) {
                        Icons.Outlined.ViewCarousel
                    } else {
                        Icons.Outlined.GridView
                    },
                    contentDescription = if (state.layoutMode == MeetingLayoutMode.GRID) {
                        stringResource(R.string.meeting_layout_speaker)
                    } else {
                        stringResource(R.string.meeting_layout_grid)
                    },
                    tint = StageTextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = onOpenAudioOutput,
                modifier = Modifier.testTag("meeting_audio_output_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = "Audio output",
                    tint = StageTextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        HorizontalDivider(color = StageBorder)
    }
}

@Composable
private fun ConnectionQualityBars(quality: SignalQuality) {
    val activeCount = when (quality) {
        SignalQuality.GOOD -> 3
        SignalQuality.FAIR -> 2
        SignalQuality.POOR -> 1
        SignalQuality.UNKNOWN -> 3
    }
    val tint = when (quality) {
        SignalQuality.GOOD -> SuccessGreen
        SignalQuality.FAIR -> WarningAmber
        SignalQuality.POOR -> DangerRed
        SignalQuality.UNKNOWN -> StageTextSecondary
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(10.dp),
    ) {
        listOf(4.dp, 7.dp, 10.dp).forEachIndexed { idx, h ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(h)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (idx < activeCount) tint else StageBorder),
            )
        }
    }
}

@Composable
private fun StageBanner(
    text: String,
    backgroundColor: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.2f))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun MeetingBottomControls(
    state: MeetingUiState,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onChat: () -> Unit,
    onMore: () -> Unit,
    onLeave: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BrandNavy)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalDivider(color = StageBorder)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomControlItem(
                icon = if (state.isMicOn) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                label = if (state.isMicOn) {
                    stringResource(R.string.meeting_controls_mute)
                } else {
                    stringResource(R.string.meeting_controls_unmute)
                },
                iconTint = Color.White,
                labelTint = if (state.isMicOn) StageTextSecondary else DangerRed,
                iconContainerColor = if (state.isMicOn) Color.Transparent else DangerRed,
                onClick = onToggleMic,
                testTag = "meeting_mic_button",
                modifier = Modifier.weight(1f),
            )
            BottomControlItem(
                icon = if (state.isCameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                label = if (state.isCameraOn) {
                    stringResource(R.string.meeting_controls_video_off)
                } else {
                    stringResource(R.string.meeting_controls_video_on)
                },
                iconTint = Color.White,
                labelTint = if (state.isCameraOn) StageTextSecondary else DangerRed,
                iconContainerColor = if (state.isCameraOn) Color.Transparent else DangerRed,
                onClick = onToggleCamera,
                testTag = "meeting_camera_button",
                modifier = Modifier.weight(1f),
            )
            BottomControlItem(
                icon = Icons.Outlined.ChatBubbleOutline,
                label = stringResource(R.string.meeting_chat),
                iconTint = if (state.activePanel == MeetingPanel.CHAT) AccentBlue else StageTextPrimary,
                labelTint = if (state.activePanel == MeetingPanel.CHAT) AccentBlue else StageTextSecondary,
                badgeCount = state.unreadChatCount.takeIf { it > 0 },
                onClick = onChat,
                testTag = "meeting_chat_button",
                modifier = Modifier.weight(1f),
            )
            BottomControlItem(
                icon = Icons.Outlined.MoreHoriz,
                label = stringResource(R.string.meeting_more),
                iconTint = if (state.activePanel == MeetingPanel.MORE) AccentBlue else StageTextPrimary,
                labelTint = if (state.activePanel == MeetingPanel.MORE) AccentBlue else StageTextSecondary,
                showDot = (state.isHost && (state.waitingGuests.isNotEmpty() || state.participants.any { it.isHandRaised })) ||
                    (state.isWhiteboardShared && state.sharedWhiteboardBannerVisible),
                onClick = onMore,
                testTag = "meeting_more_button",
                modifier = Modifier.weight(1f),
            )
            BottomControlItem(
                icon = Icons.Rounded.CallEnd,
                label = stringResource(R.string.meeting_controls_leave),
                iconTint = DangerRed,
                labelTint = DangerRed,
                onClick = onLeave,
                testTag = "meeting_leave_button",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BottomControlItem(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    labelTint: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    iconContainerColor: Color = Color.Transparent,
    badgeCount: Int? = null,
    showDot: Boolean = false,
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconContainerColor)
                    .padding(horizontal = if (iconContainerColor == Color.Transparent) 2.dp else 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp),
                )
            }
            if (badgeCount != null && badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .offset(x = 8.dp, y = (-4).dp)
                        .clip(CircleShape)
                        .background(DangerRed)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            } else if (showDot) {
                Box(
                    modifier = Modifier
                        .offset(x = 4.dp, y = (-2).dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(DangerRed),
                )
            }
        }
        Text(
            text = label,
            color = labelTint,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WaitingRoomOverlay(
    title: String,
    onCancel: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StageBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(BrandNavy)
                .border(1.dp, StageBorder, RoundedCornerShape(16.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                color = AccentBlue,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = stringResource(R.string.prejoin_waiting_title),
                style = MaterialTheme.typography.titleLarge,
                color = StageTextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "$title · ${stringResource(R.string.prejoin_waiting_body)}",
                style = MaterialTheme.typography.bodyMedium,
                color = StageTextSecondary,
                textAlign = TextAlign.Center,
            )
            KsSecondaryButton(
                text = stringResource(R.string.cancel),
                onClick = onCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
    }
}
