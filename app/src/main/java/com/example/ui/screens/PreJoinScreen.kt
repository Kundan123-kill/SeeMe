package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.UserPreferences
import com.example.livekit.ConnectionState
import com.example.livekit.LiveKitAuthMode
import com.example.livekit.LiveKitConfig
import com.example.media.AudioDeviceOption
import com.example.media.CameraOption
import com.example.media.CameraXPreview
import com.example.navigation.AppRoute
import com.example.ui.components.KsPrimaryButton
import com.example.ui.components.KsSecondaryButton
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.DangerContainerDark
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.StageBackground
import com.example.ui.theme.StageBorder
import com.example.ui.theme.StageControlSurface
import com.example.ui.theme.StageTextPrimary
import com.example.ui.theme.StageTextSecondary
import com.example.ui.theme.StageTileSurface
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainerDark
import com.example.ui.theme.motionDuration
import com.example.util.MeetingFormatters
import com.example.util.SystemActions
import com.example.viewmodel.MeetingUiState
import com.example.viewmodel.MeetingViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreJoinScreen(
    args: AppRoute.PreJoin,
    prefs: UserPreferences,
    meetingViewModel: MeetingViewModel,
    onBack: () -> Unit,
    onEnteredMeeting: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val state by meetingViewModel.uiState.collectAsStateWithLifecycle()
    val micLevel by meetingViewModel.micLevel.collectAsStateWithLifecycle()
    val copiedIdText = stringResource(R.string.copied_id)
    var showDevicesSheet by remember { mutableStateOf(false) }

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
    var cameraDenied by remember { mutableStateOf(false) }
    var micDenied by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        cameraDenied = !granted
        if (granted) {
            meetingViewModel.togglePreJoinCamera(true)
            meetingViewModel.refreshDevices(context)
        } else {
            meetingViewModel.togglePreJoinCamera(false)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        micDenied = !granted
        if (granted) {
            meetingViewModel.togglePreJoinMic(true)
            meetingViewModel.refreshDevices(context)
        } else {
            meetingViewModel.togglePreJoinMic(false)
        }
    }

    LaunchedEffect(args.meetingId) {
        meetingViewModel.preparePreJoin(
            context = context,
            meetingId = args.meetingId,
            isHost = args.isHost,
            initialTitle = args.initialTitle,
            autoShareScreen = args.autoShareScreen,
            initialPasscode = args.initialPasscode,
            initialCameraOff = args.initialCameraOff,
            initialMicOff = args.initialMicOff,
            overrideDisplayName = args.overrideDisplayName,
            prefs = prefs,
        )
    }

    LaunchedEffect(state.meetingId, state.isCameraOn, hasCameraPermission) {
        if (state.meetingId == args.meetingId && state.isCameraOn && !hasCameraPermission && !cameraDenied) {
            cameraLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(state.meetingId, state.isMicOn, hasMicPermission) {
        if (state.meetingId == args.meetingId && state.isMicOn && !hasMicPermission && !micDenied) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(state.isMicOn, hasMicPermission) {
        if (state.isMicOn && hasMicPermission) {
            meetingViewModel.startMicPreview()
        } else {
            meetingViewModel.stopMicPreview()
        }
        onDispose { meetingViewModel.stopMicPreview() }
    }

    fun handleToggleMic() {
        if (!hasMicPermission) {
            micDenied = false
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            meetingViewModel.togglePreJoinMic(!state.isMicOn)
        }
    }

    fun handleToggleCamera() {
        if (!hasCameraPermission) {
            cameraDenied = false
            cameraLauncher.launch(Manifest.permission.CAMERA)
        } else {
            meetingViewModel.togglePreJoinCamera(!state.isCameraOn)
        }
    }

    fun handleToggleBlur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            onShowMessage(context.getString(R.string.prejoin_blur_unavailable))
        } else {
            meetingViewModel.toggleBlur()
        }
    }

    fun handleCopyId() {
        SystemActions.copyToClipboard(
            context,
            "Meeting ID",
            MeetingFormatters.formatMeetingId(args.meetingId),
        )
        onShowMessage(copiedIdText)
    }

    fun handleShareInvite() {
        val invite = MeetingFormatters.buildInvitationText(
            title = state.title,
            meetingId = args.meetingId,
            scheduledStartMillis = null,
            durationMinutes = null,
            passcode = state.passcode.takeIf { it.isNotBlank() },
            description = null,
            hostName = state.displayName.ifBlank { "SEEME" },
            webBaseUrl = LiveKitConfig.joinBaseUrl,
        )
        SystemActions.shareText(context, state.title, invite)
    }

    val effectiveMicLevel = if (state.isMicOn && hasMicPermission) micLevel else 0f

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StageBackground),
    ) {
        val isWide = maxWidth >= 820.dp

        if (isWide) {
            Column(modifier = Modifier.fillMaxSize()) {
                PreJoinTopBar(
                    title = state.title,
                    meetingId = args.meetingId,
                    backgroundColor = BrandNavy,
                    onBack = {
                        meetingViewModel.stopMicPreview()
                        onBack()
                    },
                    onCopyId = ::handleCopyId,
                    onShareInvite = ::handleShareInvite,
                )
                HorizontalDivider(color = StageBorder)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1040.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1.25f),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(StageTileSurface)
                                    .border(1.dp, StageBorder, RoundedCornerShape(16.dp)),
                            ) {
                                PreJoinCameraSurface(
                                    state = state,
                                    hasCameraPermission = hasCameraPermission,
                                    cameraDenied = cameraDenied,
                                    onRetryCamera = {
                                        cameraDenied = false
                                        cameraLauncher.launch(Manifest.permission.CAMERA)
                                    },
                                    onOpenSettings = { SystemActions.openAppSettings(context) },
                                    onCameraError = meetingViewModel::setCameraError,
                                    placeholderPadding = PaddingValues(24.dp),
                                )
                                NameAndMicBadge(
                                    displayName = state.displayName.ifBlank { "You" },
                                    micLevel = effectiveMicLevel,
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(12.dp),
                                )
                                if (state.isBlurEnabled && state.isCameraOn) {
                                    BlurActiveChip(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(12.dp),
                                    )
                                }
                            }
                            PreJoinToggleRow(
                                state = state,
                                hasMicPermission = hasMicPermission,
                                hasCameraPermission = hasCameraPermission,
                                showDevicesButton = false,
                                onToggleMic = ::handleToggleMic,
                                onToggleCamera = ::handleToggleCamera,
                                onToggleBlur = ::handleToggleBlur,
                                onOpenDevices = {},
                            )
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = BrandNavy,
                            border = BorderStroke(1.dp, StageBorder),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                DeviceSelectorsColumn(
                                    state = state,
                                    darkSurface = true,
                                    onSelectCamera = meetingViewModel::selectCamera,
                                    onSelectSpeaker = { meetingViewModel.selectSpeaker(context, it) },
                                )
                                PreJoinActionSection(
                                    state = state,
                                    hasMicPermission = hasMicPermission,
                                    micDenied = micDenied,
                                    onRetryMic = {
                                        micDenied = false
                                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onOpenSettings = { SystemActions.openAppSettings(context) },
                                    onPasscodeChange = meetingViewModel::updatePasscode,
                                    onJoinLiveKit = {
                                        meetingViewModel.joinLiveKit {
                                            onEnteredMeeting(args.meetingId)
                                        }
                                    },
                                    onJoinLocalOnly = {
                                        meetingViewModel.joinLocalOnly {
                                            onEnteredMeeting(args.meetingId)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Mobile: full-screen dark camera preview with floating top bar & bottom overlay sheet
            Box(modifier = Modifier.fillMaxSize()) {
                PreJoinCameraSurface(
                    state = state,
                    hasCameraPermission = hasCameraPermission,
                    cameraDenied = cameraDenied,
                    onRetryCamera = {
                        cameraDenied = false
                        cameraLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onOpenSettings = { SystemActions.openAppSettings(context) },
                    onCameraError = meetingViewModel::setCameraError,
                    placeholderPadding = PaddingValues(
                        start = 24.dp,
                        end = 24.dp,
                        top = 96.dp,
                        bottom = 260.dp,
                    ),
                )

                PreJoinTopBar(
                    title = state.title,
                    meetingId = args.meetingId,
                    backgroundColor = BrandNavy.copy(alpha = 0.72f),
                    onBack = {
                        meetingViewModel.stopMicPreview()
                        onBack()
                    },
                    onCopyId = ::handleCopyId,
                    onShareInvite = ::handleShareInvite,
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .imePadding(),
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    color = BrandNavy.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, StageBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = state.displayName.ifBlank { "You" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StageTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                MicLevelBars(level = effectiveMicLevel)
                            }
                            if (state.isBlurEnabled && state.isCameraOn) {
                                Spacer(modifier = Modifier.width(8.dp))
                                BlurActiveChip()
                            }
                        }

                        PreJoinToggleRow(
                            state = state,
                            hasMicPermission = hasMicPermission,
                            hasCameraPermission = hasCameraPermission,
                            showDevicesButton = true,
                            onToggleMic = ::handleToggleMic,
                            onToggleCamera = ::handleToggleCamera,
                            onToggleBlur = ::handleToggleBlur,
                            onOpenDevices = {
                                meetingViewModel.refreshDevices(context)
                                showDevicesSheet = true
                            },
                        )

                        PreJoinActionSection(
                            state = state,
                            hasMicPermission = hasMicPermission,
                            micDenied = micDenied,
                            onRetryMic = {
                                micDenied = false
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onOpenSettings = { SystemActions.openAppSettings(context) },
                            onPasscodeChange = meetingViewModel::updatePasscode,
                            onJoinLiveKit = {
                                meetingViewModel.joinLiveKit {
                                    onEnteredMeeting(args.meetingId)
                                }
                            },
                            onJoinLocalOnly = {
                                meetingViewModel.joinLocalOnly {
                                    onEnteredMeeting(args.meetingId)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showDevicesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDevicesSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Devices",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                DeviceSelectorsColumn(
                    state = state,
                    darkSurface = false,
                    onSelectCamera = meetingViewModel::selectCamera,
                    onSelectSpeaker = { meetingViewModel.selectSpeaker(context, it) },
                )
            }
        }
    }
}

@Composable
private fun PreJoinTopBar(
    title: String,
    meetingId: String,
    backgroundColor: Color,
    onBack: () -> Unit,
    onCopyId: () -> Unit,
    onShareInvite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("prejoin_back_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = StageTextPrimary,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = StageTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "ID ${MeetingFormatters.formatMeetingId(meetingId)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = StageTextSecondary,
            )
        }
        IconButton(onClick = onCopyId) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = stringResource(R.string.copy_id),
                tint = StageTextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onShareInvite) {
            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = stringResource(R.string.share),
                tint = StageTextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PreJoinCameraSurface(
    state: MeetingUiState,
    hasCameraPermission: Boolean,
    cameraDenied: Boolean,
    onRetryCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    onCameraError: (String?) -> Unit,
    placeholderPadding: PaddingValues,
) {
    when {
        state.isCameraOn && hasCameraPermission && state.cameraError == null -> {
            CameraXPreview(
                useFrontCamera = state.useFrontCamera,
                mirror = state.mirrorVideo,
                blurEnabled = state.isBlurEnabled,
                onError = onCameraError,
                modifier = Modifier.fillMaxSize(),
            )
        }
        cameraDenied -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StageTileSurface)
                    .padding(placeholderPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.VideocamOff,
                    contentDescription = null,
                    tint = StageTextSecondary,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.prejoin_camera_permission_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = StageTextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.prejoin_camera_permission_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = StageTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 280.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onRetryCamera) {
                        Text(stringResource(R.string.retry), color = Color.White)
                    }
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.open_settings), color = StageTextSecondary)
                    }
                }
            }
        }
        state.cameraError != null -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StageTileSurface)
                    .padding(placeholderPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                UserAvatar(
                    name = state.displayName.ifBlank { "You" },
                    avatarPath = state.avatarPath,
                    size = 76.dp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = state.cameraError,
                    style = MaterialTheme.typography.bodySmall,
                    color = StageTextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StageTileSurface)
                    .padding(placeholderPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                UserAvatar(
                    name = state.displayName.ifBlank { "You" },
                    avatarPath = state.avatarPath,
                    size = 88.dp,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.prejoin_camera_off),
                    style = MaterialTheme.typography.bodyMedium,
                    color = StageTextSecondary,
                )
            }
        }
    }
}

@Composable
private fun NameAndMicBadge(
    displayName: String,
    micLevel: Float,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(BrandNavy.copy(alpha = 0.85f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = displayName,
            style = MaterialTheme.typography.labelMedium,
            color = StageTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MicLevelBars(level = micLevel)
    }
}

@Composable
private fun BlurActiveChip(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.prejoin_blur_chip),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(AccentBlue)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun PreJoinToggleRow(
    state: MeetingUiState,
    hasMicPermission: Boolean,
    hasCameraPermission: Boolean,
    showDevicesButton: Boolean,
    onToggleMic: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleBlur: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val micActive = state.isMicOn && hasMicPermission
        PreJoinRoundToggle(
            containerColor = if (micActive) StageControlSurface else DangerRed,
            borderColor = if (micActive) StageBorder else DangerRed,
            icon = if (micActive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
            contentDescription = if (state.isMicOn) {
                stringResource(R.string.meeting_controls_mute)
            } else {
                stringResource(R.string.meeting_controls_unmute)
            },
            onClick = onToggleMic,
            testTag = "prejoin_mic_toggle",
        )
        val camActive = state.isCameraOn && hasCameraPermission
        PreJoinRoundToggle(
            containerColor = if (camActive) StageControlSurface else DangerRed,
            borderColor = if (camActive) StageBorder else DangerRed,
            icon = if (camActive) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
            contentDescription = if (state.isCameraOn) {
                stringResource(R.string.meeting_controls_video_off)
            } else {
                stringResource(R.string.meeting_controls_video_on)
            },
            onClick = onToggleCamera,
            testTag = "prejoin_camera_toggle",
        )
        PreJoinRoundToggle(
            containerColor = if (state.isBlurEnabled) AccentBlue else StageControlSurface,
            borderColor = if (state.isBlurEnabled) AccentBlue else StageBorder,
            icon = Icons.Outlined.BlurOn,
            contentDescription = stringResource(R.string.prejoin_blur_label),
            onClick = onToggleBlur,
            testTag = "prejoin_blur_toggle",
        )
        if (showDevicesButton) {
            PreJoinRoundToggle(
                containerColor = StageControlSurface,
                borderColor = StageBorder,
                icon = Icons.Outlined.Tune,
                contentDescription = "Audio and video devices",
                onClick = onOpenDevices,
                testTag = "prejoin_devices_button",
            )
        }
    }
}

@Composable
private fun PreJoinRoundToggle(
    containerColor: Color,
    borderColor: Color,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .size(52.dp)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MicLevelBars(level: Float) {
    val reduceMotion = LocalReduceMotion.current
    val smoothed by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = tween(motionDuration(90, reduceMotion)),
        label = "mic_level",
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(14.dp),
    ) {
        val weights = listOf(0.55f, 1.0f, 0.7f, 0.9f)
        weights.forEach { weight ->
            val h = (3f + smoothed * 11f * weight).dp
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(h)
                    .clip(CircleShape)
                    .background(if (smoothed > 0.04f) AccentBlue else StageTextSecondary.copy(alpha = 0.5f)),
            )
        }
    }
}

@Composable
private fun PreJoinActionSection(
    state: MeetingUiState,
    hasMicPermission: Boolean,
    micDenied: Boolean,
    onRetryMic: () -> Unit,
    onOpenSettings: () -> Unit,
    onPasscodeChange: (String) -> Unit,
    onJoinLiveKit: () -> Unit,
    onJoinLocalOnly: () -> Unit,
) {
    if (micDenied && !hasMicPermission) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = WarningContainerDark,
            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = stringResource(R.string.prejoin_mic_permission_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = StageTextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onRetryMic) {
                        Text(stringResource(R.string.retry), color = Color.White)
                    }
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.open_settings), color = StageTextSecondary)
                    }
                }
            }
        }
    }

    if (!state.isHost) {
        OutlinedTextField(
            value = state.passcode,
            onValueChange = onPasscodeChange,
            label = {
                Text(
                    stringResource(
                        if (state.passcodeRequired) R.string.schedule_passcode_label else R.string.join_passcode_label,
                    ),
                )
            },
            isError = state.joinError?.contains("passcode", ignoreCase = true) == true,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = StageTextPrimary,
                unfocusedTextColor = StageTextPrimary,
                focusedBorderColor = AccentBlue,
                unfocusedBorderColor = StageBorder,
                errorBorderColor = DangerRed,
                focusedLabelColor = StageTextSecondary,
                unfocusedLabelColor = StageTextSecondary,
                errorLabelColor = DangerRed,
                cursorColor = AccentBlue,
                focusedContainerColor = StageTileSurface,
                unfocusedContainerColor = StageTileSurface,
                errorContainerColor = StageTileSurface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("prejoin_passcode_input"),
        )
    }

    val authMode = LiveKitConfig.authMode
    if (!authMode.isReady) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = WarningContainerDark,
            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = LiveKitConfig.statusTitle(),
                    style = MaterialTheme.typography.labelLarge,
                    color = StageTextPrimary,
                )
                Text(
                    text = "${LiveKitConfig.statusSummary()} You can still open a local-only room to test controls on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StageTextSecondary,
                )
            }
        }
    } else if (authMode == LiveKitAuthMode.DIRECT_PROTOTYPE) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StageTileSurface,
            border = BorderStroke(1.dp, StageBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Direct prototype mode · ${LiveKitConfig.displayHost}",
                style = MaterialTheme.typography.labelSmall,
                color = StageTextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }

    state.joinError?.let { error ->
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = DangerContainerDark,
            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = StageTextPrimary,
                modifier = Modifier.padding(12.dp),
            )
        }
    }

    val isConnecting = state.connectionState == ConnectionState.CONNECTING
    if (state.isLiveKitConfigured) {
        KsPrimaryButton(
            text = if (isConnecting) "Connecting…" else stringResource(R.string.prejoin_join_meeting),
            loading = isConnecting,
            fullWidthRadius = true,
            containerColor = AccentBlue,
            contentColor = Color.White,
            onClick = onJoinLiveKit,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("prejoin_join_button"),
        )
    } else {
        KsPrimaryButton(
            text = stringResource(R.string.prejoin_open_local),
            fullWidthRadius = true,
            containerColor = AccentBlue,
            contentColor = Color.White,
            onClick = onJoinLocalOnly,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("prejoin_join_local_button"),
        )
        KsSecondaryButton(
            text = stringResource(R.string.prejoin_join_meeting),
            onClick = onJoinLiveKit,
            enabled = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DeviceSelectorsColumn(
    state: MeetingUiState,
    darkSurface: Boolean,
    onSelectCamera: (CameraOption) -> Unit,
    onSelectSpeaker: (AudioDeviceOption) -> Unit,
) {
    val dividerColor = if (darkSurface) StageBorder else MaterialTheme.colorScheme.outlineVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (darkSurface) {
            Text(
                text = "Devices",
                style = MaterialTheme.typography.titleMedium,
                color = StageTextPrimary,
            )
        }
        DeviceSelectorRow(
            label = stringResource(R.string.prejoin_camera_label),
            icon = Icons.Outlined.Videocam,
            selectedLabel = state.cameras.firstOrNull { it.id == state.selectedCameraId }?.label
                ?: "No camera found",
            options = state.cameras.map { it.label },
            darkSurface = darkSurface,
            onSelectIndex = { idx -> state.cameras.getOrNull(idx)?.let(onSelectCamera) },
        )
        HorizontalDivider(color = dividerColor)
        DeviceSelectorRow(
            label = stringResource(R.string.prejoin_speaker_label),
            icon = Icons.AutoMirrored.Outlined.VolumeUp,
            selectedLabel = state.speakers.firstOrNull { it.id == state.selectedSpeakerId }?.label
                ?: "Speaker",
            options = state.speakers.map { it.label },
            darkSurface = darkSurface,
            onSelectIndex = { idx -> state.speakers.getOrNull(idx)?.let(onSelectSpeaker) },
        )
        Text(
            text = stringResource(R.string.prejoin_mic_follows_output),
            style = MaterialTheme.typography.bodySmall,
            color = if (darkSurface) StageTextSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun DeviceSelectorRow(
    label: String,
    icon: ImageVector,
    selectedLabel: String,
    options: List<String>,
    darkSurface: Boolean,
    onSelectIndex: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val primaryColor = if (darkSurface) StageTextPrimary else MaterialTheme.colorScheme.onSurface
    val secondaryColor = if (darkSurface) StageTextSecondary else MaterialTheme.colorScheme.onSurfaceVariant

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = options.isNotEmpty()) { expanded = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = secondaryColor,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryColor,
                )
                Text(
                    text = selectedLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = primaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (options.size > 1) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Choose $label",
                    tint = secondaryColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = if (darkSurface) StageTileSurface else MaterialTheme.colorScheme.surface,
        ) {
            options.forEachIndexed { index, optionLabel ->
                DropdownMenuItem(
                    text = { Text(optionLabel, color = primaryColor) },
                    onClick = {
                        expanded = false
                        onSelectIndex(index)
                    },
                )
            }
        }
    }
}
