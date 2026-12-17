package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FrontHand
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PresentToAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ChatMessageEntity
import com.example.livekit.ConnectionState
import com.example.livekit.LiveKitAuthMode
import com.example.livekit.LiveKitConfig
import com.example.livekit.MeetingLayoutMode
import com.example.livekit.ParticipantUi
import com.example.livekit.WaitingGuest
import com.example.media.AudioDeviceOption
import com.example.ui.components.KsPrimaryButton
import com.example.ui.components.KsSecondaryButton
import com.example.ui.components.KsSegmentedControl
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.StageBorder
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.AppConfig
import com.example.util.HostPacketGuard
import com.example.util.MeetingFormatters
import com.example.viewmodel.MeetingUiState

@Composable
fun ChatMessageBubble(
    message: ChatMessageEntity,
    modifier: Modifier = Modifier,
) {
    val align = if (message.isLocal) Alignment.End else Alignment.Start
    val bubbleBg = if (message.isLocal) {
        MaterialTheme.colorScheme.primary
    } else {
        LocalKsColors.current.surfaceSubtle
    }
    val bubbleText = if (message.isLocal) Color.White else MaterialTheme.colorScheme.onSurface
    val borderColor = if (message.isLocal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = align,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (message.isLocal) "You" else message.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = MeetingFormatters.formatTimeOnly(message.timestampMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bubbleBg)
                .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = bubbleText,
            )
        }
    }
}

@Composable
fun ReactionsPickerBar(
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = BrandNavy,
        border = BorderStroke(1.dp, StageBorder),
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppConfig.REACTION_EMOJIS.forEach { emoji ->
                IconButton(
                    onClick = { onPick(emoji) },
                    modifier = Modifier.testTag("reaction_$emoji"),
                ) {
                    Text(text = emoji, fontSize = 22.sp)
                }
            }
        }
    }
}

@Composable
fun ParticipantsPanelContent(
    state: MeetingUiState,
    onClose: () -> Unit,
    onMuteAll: () -> Unit,
    onMuteParticipant: (String) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onAdmitGuest: (WaitingGuest) -> Unit,
    onDenyGuest: (WaitingGuest) -> Unit,
    modifier: Modifier = Modifier,
    onToggleLock: (() -> Unit)? = null,
    onToggleWaitingRoom: (() -> Unit)? = null,
    onLowerHand: ((String) -> Unit)? = null,
    onLowerAllHands: (() -> Unit)? = null,
    onAdmitAllGuests: (() -> Unit)? = null,
    onUpdatePolicy: ((Boolean, Boolean, Boolean) -> Unit)? = null,
    onExportAttendance: (() -> Unit)? = null,
) {
    val ksColors = LocalKsColors.current
    var hostTab by remember(state.isHost) { mutableIntStateOf(0) }
    val raisedHands = remember(state.participants) {
        state.participants
            .filter { it.isHandRaised }
            .sortedBy { it.raisedHandAtMillis ?: Long.MAX_VALUE }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        PanelHeader(
            title = "${stringResource(R.string.meeting_participants)} (${state.participants.size})",
            onClose = onClose,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (state.isHost) {
            KsSegmentedControl(
                options = listOf(
                    "People",
                    "${stringResource(R.string.meeting_attendance)} (${state.attendanceRecords.size})",
                ),
                selectedIndex = hostTab,
                onSelect = { hostTab = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("participants_host_segment"),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (state.isHost && hostTab == 1) {
            if (state.attendanceRecords.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.meeting_attendance_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                val nowMillis = remember(state.attendanceRecords, state.elapsedSeconds) {
                    System.currentTimeMillis()
                }
                val sorted = remember(state.attendanceRecords) {
                    state.attendanceRecords.sortedBy { it.joinedAtMillis }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(sorted, key = { it.id }) { record ->
                        val durationSec = record.leftAtMillis?.let { record.durationSeconds }
                            ?: HostPacketGuard.computeAttendanceDurationSeconds(record.joinedAtMillis, nowMillis)
                        val range = "${MeetingFormatters.formatTimeOnly(record.joinedAtMillis)} – " +
                            (record.leftAtMillis?.let(MeetingFormatters::formatTimeOnly) ?: "In call")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ksColors.surfaceSubtle)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = record.participantName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = range,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (record.leftAtMillis == null) ksColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = MeetingFormatters.formatElapsed(durationSec.toLong()),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                KsSecondaryButton(
                    text = stringResource(R.string.meeting_attendance_export),
                    icon = Icons.Outlined.FileDownload,
                    enabled = state.attendanceRecords.isNotEmpty() && onExportAttendance != null,
                    onClick = { onExportAttendance?.invoke() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("participants_export_attendance_button"),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                if (state.isHost) {
                    item(key = "host_controls") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            onToggleWaitingRoom?.let { toggle ->
                                MoreToggleRow(
                                    icon = Icons.Outlined.MeetingRoom,
                                    title = stringResource(R.string.meeting_waiting_room),
                                    checked = state.waitingRoomEnabled,
                                    onCheckedChange = { toggle() },
                                )
                            }
                            onToggleLock?.let { toggle ->
                                MoreToggleRow(
                                    icon = Icons.Outlined.Lock,
                                    title = stringResource(R.string.meeting_lock_toggle),
                                    checked = state.isMeetingLocked,
                                    onCheckedChange = { toggle() },
                                )
                            }
                            onUpdatePolicy?.let { update ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = stringResource(R.string.meeting_classroom_permissions),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                                )
                                MoreToggleRow(
                                    icon = Icons.Outlined.Mic,
                                    title = stringResource(R.string.meeting_allow_unmute),
                                    checked = state.allowUnmute,
                                    onCheckedChange = { update(it, state.allowScreenShare, state.allowChat) },
                                )
                                MoreToggleRow(
                                    icon = Icons.Outlined.PresentToAll,
                                    title = stringResource(R.string.meeting_allow_screen_share),
                                    checked = state.allowScreenShare,
                                    onCheckedChange = { update(state.allowUnmute, it, state.allowChat) },
                                )
                                MoreToggleRow(
                                    icon = Icons.Outlined.ChatBubbleOutline,
                                    title = stringResource(R.string.meeting_allow_chat),
                                    checked = state.allowChat,
                                    onCheckedChange = { update(state.allowUnmute, state.allowScreenShare, it) },
                                )
                            }
                            if (onToggleWaitingRoom != null || onToggleLock != null || onUpdatePolicy != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            if (state.participants.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    KsSecondaryButton(
                                        text = stringResource(R.string.meeting_mute_all),
                                        icon = Icons.Outlined.VolumeOff,
                                        onClick = onMuteAll,
                                        modifier = Modifier.testTag("participants_mute_all_button"),
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }

                if (state.isHost && state.waitingGuests.isNotEmpty()) {
                    item(key = "waiting_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${stringResource(R.string.meeting_waiting_room)} (${state.waitingGuests.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = ksColors.warning,
                                modifier = Modifier.weight(1f),
                            )
                            if (onAdmitAllGuests != null && state.waitingGuests.size > 1) {
                                TextButton(
                                    onClick = onAdmitAllGuests,
                                    modifier = Modifier.testTag("participants_admit_all_button"),
                                ) {
                                    Text(stringResource(R.string.meeting_admit_all), color = AccentBlue)
                                }
                            }
                        }
                    }
                    items(state.waitingGuests, key = { "wait_${it.identity}" }) { guest ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ksColors.warningContainer)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = guest.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onDenyGuest(guest) }) {
                                Text(stringResource(R.string.meeting_deny), color = ksColors.danger)
                            }
                            TextButton(onClick = { onAdmitGuest(guest) }) {
                                Text(stringResource(R.string.meeting_admit), color = AccentBlue)
                            }
                        }
                    }
                    item(key = "waiting_divider") {
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                if (raisedHands.isNotEmpty()) {
                    item(key = "raised_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${stringResource(R.string.meeting_raised_hands)} (${raisedHands.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = ksColors.warning,
                                modifier = Modifier.weight(1f),
                            )
                            if (state.isHost && onLowerAllHands != null) {
                                TextButton(
                                    onClick = onLowerAllHands,
                                    modifier = Modifier.testTag("participants_lower_all_hands_button"),
                                ) {
                                    Text(stringResource(R.string.meeting_lower_all_hands), color = AccentBlue)
                                }
                            }
                        }
                    }
                    itemsIndexed(raisedHands, key = { _, p -> "hand_${p.identity}" }) { index, person ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ksColors.surfaceSubtle)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FrontHand,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${index + 1}. ${if (person.isLocal) "${person.name} (You)" else person.name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (state.isHost && onLowerHand != null) {
                                TextButton(onClick = { onLowerHand(person.identity) }) {
                                    Text(stringResource(R.string.meeting_lower_hand), color = AccentBlue)
                                }
                            }
                        }
                    }
                    item(key = "raised_divider") {
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                item(key = "people_spacer") {
                    Spacer(modifier = Modifier.height(8.dp))
                }

                items(state.participants, key = { it.identity }) { participant ->
                    ParticipantRow(
                        participant = participant,
                        canModerate = state.isHost && !participant.isLocal,
                        onMute = { onMuteParticipant(participant.identity) },
                        onRemove = { onRemoveParticipant(participant.identity) },
                        onLowerHand = if (state.isHost && onLowerHand != null) {
                            { onLowerHand(participant.identity) }
                        } else {
                            null
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ParticipantRow(
    participant: ParticipantUi,
    canModerate: Boolean,
    onMute: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onLowerHand: (() -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        UserAvatar(
            name = participant.name,
            avatarPath = participant.avatarPath,
            size = 38.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (participant.isLocal) "${participant.name} (You)" else participant.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (participant.isHost) {
                Text(
                    text = "Host",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (participant.isHandRaised) {
            Icon(
                imageVector = Icons.Rounded.FrontHand,
                contentDescription = "Hand raised",
                tint = WarningAmber,
                modifier = Modifier.size(18.dp),
            )
        }
        Icon(
            imageVector = if (participant.isMicEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
            contentDescription = if (participant.isMicEnabled) "Mic on" else "Muted",
            tint = if (participant.isMicEnabled) MaterialTheme.colorScheme.onSurfaceVariant else DangerRed,
            modifier = Modifier.size(18.dp),
        )
        Icon(
            imageVector = if (participant.isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
            contentDescription = if (participant.isCameraEnabled) "Camera on" else "Camera off",
            tint = if (participant.isCameraEnabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp),
        )
        if (canModerate) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Participant actions",
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    DropdownMenuItem(
                        text = { Text("Mute microphone") },
                        onClick = {
                            menuExpanded = false
                            onMute()
                        },
                    )
                    if (participant.isHandRaised && onLowerHand != null) {
                        DropdownMenuItem(
                            text = { Text("Lower hand") },
                            onClick = {
                                menuExpanded = false
                                onLowerHand()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Remove from meeting", color = DangerRed) },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun InMeetingChatPanelContent(
    state: MeetingUiState,
    onClose: () -> Unit,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val chatAllowed = state.isHost || state.allowChat

    fun submit() {
        if (!chatAllowed) return
        val text = draft.trim()
        if (text.isEmpty()) return
        onSend(text)
        draft = ""
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding(),
    ) {
        PanelHeader(
            title = stringResource(R.string.meeting_chat),
            onClose = onClose,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (state.messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.meeting_chat_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    ChatMessageBubble(message = msg)
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val canSend = chatAllowed && draft.trim().isNotEmpty()
            OutlinedTextField(
                value = draft,
                onValueChange = { if (chatAllowed) draft = it.take(1000) },
                enabled = chatAllowed,
                placeholder = {
                    Text(
                        if (chatAllowed) {
                            stringResource(R.string.meeting_chat_placeholder)
                        } else {
                            stringResource(R.string.meeting_chat_disabled)
                        },
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("meeting_chat_input"),
            )
            Surface(
                onClick = { submit() },
                enabled = canSend,
                shape = CircleShape,
                color = if (canSend) AccentBlue else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("meeting_chat_send_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private data class MoreGridItem(
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
    val hasBadge: Boolean = false,
    val enabled: Boolean = true,
    val activeTint: Color = AccentBlue,
    val testTag: String,
    val onClick: () -> Unit,
)

@Composable
fun MoreOptionsPanelContent(
    state: MeetingUiState,
    onClose: () -> Unit,
    onParticipants: () -> Unit,
    onToggleShare: () -> Unit,
    onReactions: () -> Unit,
    onRaiseHand: () -> Unit,
    onToggleLayout: () -> Unit,
    onToggleCaptions: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenWhiteboard: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleBlur: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleWaitingRoom: () -> Unit,
    onCopyInvite: () -> Unit,
    onShareInvite: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleShareCaptions: ((Boolean) -> Unit)? = null,
) {
    val gridItems = listOf(
        MoreGridItem(
            icon = Icons.Outlined.Group,
            label = "${stringResource(R.string.meeting_participants)} (${state.participants.size})",
            hasBadge = state.isHost && state.waitingGuests.isNotEmpty(),
            testTag = "more_tile_participants",
            onClick = onParticipants,
        ),
        MoreGridItem(
            icon = if (state.isScreenSharing) Icons.Rounded.StopScreenShare else Icons.Outlined.PresentToAll,
            label = if (state.isScreenSharing) stringResource(R.string.meeting_stop_sharing) else stringResource(R.string.meeting_controls_share),
            active = state.isScreenSharing,
            enabled = state.isHost || state.allowScreenShare || state.isScreenSharing,
            testTag = "more_tile_share",
            onClick = {
                onClose()
                onToggleShare()
            },
        ),
        MoreGridItem(
            icon = Icons.Outlined.EmojiEmotions,
            label = stringResource(R.string.meeting_controls_reactions),
            testTag = "more_tile_reactions",
            onClick = onReactions,
        ),
        MoreGridItem(
            icon = if (state.isHandRaised) Icons.Rounded.FrontHand else Icons.Outlined.FrontHand,
            label = if (state.isHandRaised) stringResource(R.string.meeting_controls_lower_hand) else stringResource(R.string.meeting_controls_raise_hand),
            active = state.isHandRaised,
            activeTint = WarningAmber,
            testTag = "more_tile_hand",
            onClick = {
                onRaiseHand()
                onClose()
            },
        ),
        MoreGridItem(
            icon = if (state.layoutMode == MeetingLayoutMode.GRID) Icons.Outlined.ViewCarousel else Icons.Outlined.GridView,
            label = if (state.layoutMode == MeetingLayoutMode.GRID) "Speaker" else "Grid",
            testTag = "more_tile_layout",
            onClick = {
                onToggleLayout()
                onClose()
            },
        ),
        MoreGridItem(
            icon = Icons.Outlined.ClosedCaption,
            label = stringResource(R.string.meeting_captions),
            active = state.isCaptionsEnabled,
            testTag = "more_tile_captions",
            onClick = onToggleCaptions,
        ),
        MoreGridItem(
            icon = Icons.Outlined.EditNote,
            label = "Notes",
            active = state.notesStarted,
            testTag = "more_tile_notes",
            onClick = onOpenNotes,
        ),
        MoreGridItem(
            icon = Icons.Outlined.Draw,
            label = if (state.isWhiteboardShared) "Whiteboard · Live" else "Whiteboard",
            active = state.isWhiteboardShared,
            hasBadge = state.isWhiteboardShared,
            testTag = "more_tile_whiteboard",
            onClick = onOpenWhiteboard,
        ),
        MoreGridItem(
            icon = Icons.Outlined.Settings,
            label = stringResource(R.string.nav_settings),
            testTag = "more_tile_settings",
            onClick = {
                onClose()
                onOpenSettings()
            },
        ),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
    ) {
        PanelHeader(
            title = stringResource(R.string.meeting_more),
            onClose = onClose,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            gridItems.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { item ->
                        MoreActionTile(
                            item = item,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        MoreActionRow(
            icon = Icons.Outlined.Cameraswitch,
            title = stringResource(R.string.meeting_flip_camera),
            onClick = {
                onSwitchCamera()
                onClose()
            },
        )
        MoreToggleRow(
            icon = Icons.Outlined.BlurOn,
            title = stringResource(R.string.prejoin_blur_label),
            checked = state.isBlurEnabled,
            onCheckedChange = { onToggleBlur() },
        )

        if (state.isHost) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
            MoreToggleRow(
                icon = Icons.Outlined.MeetingRoom,
                title = stringResource(R.string.meeting_waiting_room),
                checked = state.waitingRoomEnabled,
                onCheckedChange = { onToggleWaitingRoom() },
            )
            MoreToggleRow(
                icon = Icons.Outlined.Lock,
                title = stringResource(R.string.meeting_lock_toggle),
                checked = state.isMeetingLocked,
                onCheckedChange = { onToggleLock() },
            )
            if (state.connectionState != ConnectionState.LOCAL_ONLY && onToggleShareCaptions != null) {
                MoreToggleRow(
                    icon = Icons.Outlined.ClosedCaption,
                    title = stringResource(R.string.meeting_captions_share),
                    checked = state.shareCaptionsWithClass,
                    onCheckedChange = onToggleShareCaptions,
                )
            }
        }

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        MoreActionRow(
            icon = Icons.Outlined.ContentCopy,
            title = stringResource(R.string.meeting_copy_invite),
            subtitle = "ID ${MeetingFormatters.formatMeetingId(state.meetingId)}",
            onClick = {
                onCopyInvite()
                onClose()
            },
        )
        MoreActionRow(
            icon = Icons.Outlined.Share,
            title = stringResource(R.string.share),
            onClick = {
                onShareInvite()
                onClose()
            },
        )
    }
}

@Composable
private fun MoreActionTile(
    item: MoreGridItem,
    modifier: Modifier = Modifier,
) {
    val ksColors = LocalKsColors.current
    val bg = if (item.active) item.activeTint.copy(alpha = 0.14f) else ksColors.surfaceSubtle
    val border = if (item.active) item.activeTint else MaterialTheme.colorScheme.outlineVariant
    val tint = if (item.active) item.activeTint else MaterialTheme.colorScheme.onSurface

    Surface(
        onClick = item.onClick,
        enabled = item.enabled,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .heightIn(min = 76.dp)
            .alpha(if (item.enabled) 1f else 0.45f)
            .testTag(item.testTag),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.hasBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(DangerRed),
                )
            }
        }
    }
}

@Composable
fun AudioOutputSheetContent(
    speakers: List<AudioDeviceOption>,
    selectedSpeakerId: Int?,
    onSelect: (AudioDeviceOption) -> Unit,
    onClose: () -> Unit,
    bluetoothHint: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(bottom = 16.dp),
    ) {
        PanelHeader(title = "Audio output", onClose = onClose)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (!bluetoothHint.isNullOrBlank()) {
            Text(
                text = bluetoothHint,
                style = MaterialTheme.typography.bodySmall,
                color = LocalKsColors.current.warning,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (speakers.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = null,
                    tint = AccentBlue,
                )
                Text(
                    text = "Default speaker",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = AccentBlue,
                )
            }
        } else {
            speakers.forEach { option ->
                val selected = option.id == selectedSpeakerId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable {
                            onSelect(option)
                            onClose()
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = null,
                        tint = if (selected) AccentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = AccentBlue,
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = stringResource(R.string.meeting_audio_mic_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
fun SecurityInfoDialog(
    state: MeetingUiState,
    onCopyId: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isLocal = state.connectionState == ConnectionState.LOCAL_ONLY
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Outlined.VerifiedUser,
                contentDescription = null,
                tint = SuccessGreen,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Meeting security",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isLocal) {
                        "Local-only mode. Audio and video stay strictly on this device."
                    } else {
                        "Connected over LiveKit with TLS signaling and DTLS/SRTP encrypted media transport."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Meeting ID",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = MeetingFormatters.formatMeetingId(state.meetingId),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onCopyId) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.copy_id),
                            tint = AccentBlue,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                SecurityStatusLine(
                    label = "Meeting lock",
                    value = if (state.isMeetingLocked) "Locked" else "Open",
                )
                SecurityStatusLine(
                    label = "Waiting room",
                    value = if (state.waitingRoomEnabled) "Enabled" else "Off",
                )
                SecurityStatusLine(
                    label = "Passcode",
                    value = if (state.passcodeRequired) "Required" else "None",
                )
                SecurityStatusLine(
                    label = "Auth mode",
                    value = if (isLocal) {
                        "Local only"
                    } else {
                        when (LiveKitConfig.authMode) {
                            LiveKitAuthMode.TOKEN_SERVER -> "Token server"
                            LiveKitAuthMode.DIRECT_PROTOTYPE -> "Direct prototype"
                            else -> "Unconfigured"
                        }
                    },
                )
                if (!isLocal) {
                    SecurityStatusLine(
                        label = "Host verification",
                        value = "Server-signed metadata",
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.done))
            }
        },
    )
}

@Composable
private fun SecurityStatusLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun MeetingNotesSheetContent(
    state: MeetingUiState,
    onToggleTranscript: (Boolean) -> Unit,
    onToggleAutoStart: (Boolean) -> Unit,
    onStartNotes: () -> Unit,
    onNoteTextChange: (String) -> Unit,
    onExportText: () -> Unit,
    onClose: () -> Unit,
) {
    val ksColors = LocalKsColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        PanelHeader(
            title = stringResource(R.string.meeting_notes_title),
            onClose = onClose,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (state.notesStarted) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Saved locally",
                        style = MaterialTheme.typography.labelSmall,
                        color = ksColors.success,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ksColors.successContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }

                OutlinedTextField(
                    value = state.noteText,
                    onValueChange = onNoteTextChange,
                    placeholder = { Text("Write meeting notes, decisions, and action items…") },
                    minLines = 6,
                    maxLines = 12,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meeting_notes_input"),
                )
            } else {
                Text(
                    text = "Capture decisions and action items during this call. Notes are saved strictly on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ksColors.surfaceSubtle,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(enabled = state.isSpeechRecognitionAvailable) {
                                onToggleTranscript(!state.useCaptionsTranscript)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.meeting_notes_transcript_toggle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.isSpeechRecognitionAvailable) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            if (!state.isSpeechRecognitionAvailable) {
                                Text(
                                    text = "Speech recognition is not available on this device",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = state.useCaptionsTranscript && state.isSpeechRecognitionAvailable,
                            onCheckedChange = onToggleTranscript,
                            enabled = state.isSpeechRecognitionAvailable,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AccentBlue,
                            ),
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { onToggleAutoStart(!state.autoStartNotes) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.meeting_notes_autostart_toggle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = state.autoStartNotes,
                            onCheckedChange = onToggleAutoStart,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AccentBlue,
                            ),
                        )
                    }
                }
            }

            if (!state.notesStarted) {
                KsPrimaryButton(
                    text = stringResource(R.string.meeting_notes_start_cta),
                    fullWidthRadius = true,
                    onClick = onStartNotes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meeting_notes_start_button"),
                )
            } else {
                KsSecondaryButton(
                    text = stringResource(R.string.meeting_notes_export),
                    icon = Icons.Outlined.Share,
                    enabled = state.noteText.isNotBlank(),
                    onClick = onExportText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meeting_notes_export_button"),
                )
            }
        }
    }
}

@Composable
fun LeaveSheetContent(
    isHost: Boolean,
    onLeave: () -> Unit,
    onEndForAll: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.meeting_leave_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.meeting_leave_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (isHost) {
            KsPrimaryButton(
                text = stringResource(R.string.meeting_end_all),
                fullWidthRadius = true,
                onClick = onEndForAll,
                containerColor = DangerRed,
                contentColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("leave_end_all_button"),
            )
            KsSecondaryButton(
                text = stringResource(R.string.meeting_leave_only),
                onClick = onLeave,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("leave_only_button"),
            )
        } else {
            KsPrimaryButton(
                text = stringResource(R.string.meeting_leave_only),
                fullWidthRadius = true,
                onClick = onLeave,
                containerColor = DangerRed,
                contentColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("leave_only_button"),
            )
        }
        TextButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.cancel))
        }
    }
}

@Composable
private fun PanelHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.close),
            )
        }
    }
}

@Composable
private fun MoreActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MoreToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AccentBlue,
            ),
        )
    }
}
