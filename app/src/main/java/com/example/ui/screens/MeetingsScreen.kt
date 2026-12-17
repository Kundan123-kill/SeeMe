package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AttendanceRecordEntity
import com.example.data.MeetingEntity
import com.example.data.MeetingStatus
import com.example.livekit.LiveKitConfig
import com.example.ui.components.KsCard
import com.example.ui.components.KsEmptyState
import com.example.ui.components.KsPrimaryButton
import com.example.ui.components.KsSegmentedControl
import com.example.ui.components.MeetingDetailSheet
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.StatusAway
import com.example.util.AttendanceCsvExporter
import com.example.util.IcsExporter
import com.example.util.MeetingFormatters
import com.example.util.SystemActions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingsScreen(
    hostName: String,
    upcomingMeetings: List<MeetingEntity>,
    pastMeetings: List<MeetingEntity>,
    onBack: () -> Unit,
    onScheduleNew: () -> Unit,
    onStartMeeting: (MeetingEntity) -> Unit,
    onEditMeeting: (MeetingEntity) -> Unit,
    onToggleStarMeeting: (MeetingEntity, Boolean) -> Unit,
    onDeleteMeeting: (MeetingEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    initialSegment: Int = 1,
    onShareMeetingCode: ((MeetingEntity) -> Unit)? = null,
    observeAttendance: ((String) -> Flow<List<AttendanceRecordEntity>>)? = null,
) {
    val context = LocalContext.current
    var selectedSegment by rememberSaveable { mutableIntStateOf(initialSegment.coerceIn(0, 1)) }
    var pendingDelete by remember { mutableStateOf<MeetingEntity?>(null) }
    var selectedMeetingId by remember { mutableStateOf<String?>(null) }

    val activeList = if (selectedSegment == 0) upcomingMeetings else pastMeetings
    val selectedMeeting = remember(selectedMeetingId, upcomingMeetings, pastMeetings) {
        selectedMeetingId?.let { id ->
            upcomingMeetings.firstOrNull { it.id == id } ?: pastMeetings.firstOrNull { it.id == id }
        }
    }
    val copiedLinkText = stringResource(R.string.copied_link)
    val copiedIdText = stringResource(R.string.copied_id)
    val copiedInviteText = stringResource(R.string.copied_invite)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("meetings_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.more_meeting_history),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = onScheduleNew,
                            modifier = Modifier.testTag("meetings_schedule_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = stringResource(R.string.action_schedule),
                            )
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 920.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    KsSegmentedControl(
                        options = listOf(
                            stringResource(R.string.meetings_upcoming),
                            stringResource(R.string.meetings_past),
                        ),
                        selectedIndex = selectedSegment,
                        onSelect = { selectedSegment = it },
                        modifier = Modifier.testTag("meetings_segment_control"),
                    )
                }

                if (activeList.isEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        if (selectedSegment == 0) {
                            KsEmptyState(
                                icon = Icons.Outlined.Event,
                                title = stringResource(R.string.meetings_empty_upcoming_title),
                                body = stringResource(R.string.meetings_empty_upcoming_body),
                                actionLabel = stringResource(R.string.home_schedule_cta),
                                onAction = onScheduleNew,
                            )
                        } else {
                            KsEmptyState(
                                icon = Icons.Outlined.History,
                                title = stringResource(R.string.meetings_empty_past_title),
                                body = stringResource(R.string.meetings_empty_past_body),
                            )
                        }
                    }
                } else {
                    items(activeList, key = { it.id }) { meeting ->
                        MeetingListCard(
                            meeting = meeting,
                            isUpcoming = selectedSegment == 0,
                            onClick = { selectedMeetingId = meeting.id },
                            onStart = { onStartMeeting(meeting) },
                            onToggleStar = { onToggleStarMeeting(meeting, !meeting.isStarred) },
                            onCopyLink = {
                                SystemActions.copyToClipboard(
                                    context,
                                    "Join link",
                                    MeetingFormatters.joinLink(meeting.id, LiveKitConfig.joinBaseUrl),
                                )
                                onShowMessage(copiedLinkText)
                            },
                            onExportIcs = {
                                val ok = IcsExporter.exportAndShare(context, meeting, hostName.ifBlank { "SEEME" })
                                if (!ok) onShowMessage("Could not export calendar file.")
                            },
                            onEdit = { onEditMeeting(meeting) },
                            onDelete = { pendingDelete = meeting },
                        )
                    }
                }
            }
        }
    }

    selectedMeeting?.let { meeting ->
        val attendance by remember(meeting.id, observeAttendance) {
            observeAttendance?.invoke(meeting.id) ?: flowOf(emptyList())
        }.collectAsStateWithLifecycle(initialValue = emptyList())
        val inviteText = MeetingFormatters.buildInvitationText(
            title = meeting.title,
            meetingId = meeting.id,
            scheduledStartMillis = meeting.scheduledStartMillis.takeIf { meeting.meetingStatus == MeetingStatus.UPCOMING },
            durationMinutes = meeting.durationMinutes,
            passcode = meeting.passcode.takeIf { meeting.passcodeEnabled && it.isNotBlank() },
            description = meeting.description.takeIf { it.isNotBlank() },
            hostName = hostName.ifBlank { "SEEME" },
            webBaseUrl = LiveKitConfig.joinBaseUrl,
        )
        MeetingDetailSheet(
            meeting = meeting,
            onDismiss = { selectedMeetingId = null },
            onStart = { onStartMeeting(meeting) },
            onCopyId = {
                SystemActions.copyToClipboard(context, "Meeting ID", MeetingFormatters.formatMeetingId(meeting.id))
                onShowMessage(copiedIdText)
            },
            onCopyInvitation = {
                SystemActions.copyToClipboard(context, "Meeting invitation", inviteText)
                onShowMessage(copiedInviteText)
            },
            onShareInvitation = { SystemActions.shareText(context, meeting.title, inviteText) },
            onAddToCalendar = {
                val ok = IcsExporter.exportAndShare(context, meeting, hostName.ifBlank { "SEEME" })
                if (!ok) onShowMessage("Could not export calendar file.")
            },
            onEdit = { onEditMeeting(meeting) },
            onToggleStar = { starred -> onToggleStarMeeting(meeting, starred) },
            onDelete = { onDeleteMeeting(meeting) },
            attendance = attendance,
            onExportAttendance = if (attendance.isNotEmpty()) {
                {
                    if (!AttendanceCsvExporter.exportAndShare(context, meeting.title, meeting.id, attendance)) {
                        onShowMessage("Could not export attendance file.")
                    }
                }
            } else {
                null
            },
            onShareCode = onShareMeetingCode?.let { cb -> { cb(meeting) } },
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.meetings_delete_title)) },
            text = { Text(stringResource(R.string.meetings_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMeeting(target)
                        pendingDelete = null
                    },
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = LocalKsColors.current.danger,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MeetingListCard(
    meeting: MeetingEntity,
    isUpcoming: Boolean,
    onClick: () -> Unit,
    onStart: () -> Unit,
    onToggleStar: () -> Unit,
    onCopyLink: () -> Unit,
    onExportIcs: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val ksColors = LocalKsColors.current
    val displayTime = if (isUpcoming) {
        meeting.scheduledStartMillis
    } else {
        meeting.endedAtMillis ?: meeting.scheduledStartMillis
    }

    KsCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meeting_card_${meeting.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meeting.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${MeetingFormatters.formatDateTime(displayTime)} · ${MeetingFormatters.formatDuration(meeting.durationMinutes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "ID: ${MeetingFormatters.formatMeetingId(meeting.id)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onToggleStar,
                    modifier = Modifier.testTag("meeting_star_${meeting.id}"),
                ) {
                    Icon(
                        imageVector = if (meeting.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (meeting.isStarred) "Unstar meeting" else "Star meeting",
                        tint = if (meeting.isStarred) StatusAway else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (meeting.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = meeting.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (meeting.waitingRoomEnabled || meeting.passcodeEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (meeting.waitingRoomEnabled) {
                        MeetingMetaChip(
                            icon = Icons.Outlined.MeetingRoom,
                            label = "Waiting room",
                        )
                    }
                    if (meeting.passcodeEnabled) {
                        MeetingMetaChip(
                            icon = Icons.Outlined.Lock,
                            label = if (meeting.passcode.isNotBlank() && meeting.isHost) {
                                "Passcode ${meeting.passcode}"
                            } else {
                                "Passcode"
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                KsPrimaryButton(
                    text = if (isUpcoming) stringResource(R.string.start) else stringResource(R.string.rejoin),
                    onClick = onStart,
                    modifier = Modifier.testTag("meeting_start_${meeting.id}"),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCopyLink) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.copy_link),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (isUpcoming) {
                        IconButton(onClick = onExportIcs) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = stringResource(R.string.schedule_add_calendar),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.edit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = ksColors.danger,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeetingMetaChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LocalKsColors.current.surfaceSubtle)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
