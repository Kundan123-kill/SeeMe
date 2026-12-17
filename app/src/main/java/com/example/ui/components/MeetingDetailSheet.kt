package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AttendanceRecordEntity
import com.example.data.MeetingEntity
import com.example.data.MeetingStatus
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.StatusAway
import com.example.util.HostPacketGuard
import com.example.util.MeetingFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingDetailSheet(
    meeting: MeetingEntity,
    onDismiss: () -> Unit,
    onStart: () -> Unit,
    onCopyId: () -> Unit,
    onCopyInvitation: () -> Unit,
    onShareInvitation: () -> Unit,
    onAddToCalendar: () -> Unit,
    onEdit: () -> Unit,
    onToggleStar: (Boolean) -> Unit,
    onDelete: () -> Unit,
    attendance: List<AttendanceRecordEntity> = emptyList(),
    onExportAttendance: (() -> Unit)? = null,
    onShareCode: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meeting.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (meeting.meetingStatus == MeetingStatus.UPCOMING) {
                            stringResource(R.string.meetings_upcoming)
                        } else {
                            stringResource(R.string.meetings_past)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = { onToggleStar(!meeting.isStarred) },
                    modifier = Modifier.testTag("meeting_detail_star"),
                ) {
                    Icon(
                        imageVector = if (meeting.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                        contentDescription = if (meeting.isStarred) "Unstar meeting" else "Star meeting",
                        tint = if (meeting.isStarred) StatusAway else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = LocalKsColors.current.surfaceSubtle,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DetailMetaRow(
                        icon = Icons.Outlined.Schedule,
                        label = "${MeetingFormatters.formatDateTime(meeting.scheduledStartMillis)} · ${MeetingFormatters.formatDuration(meeting.durationMinutes)}",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DetailMetaRow(
                            icon = Icons.Outlined.Tag,
                            label = "ID ${MeetingFormatters.formatMeetingId(meeting.id)}",
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onCopyId) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.copy_id),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (meeting.passcodeEnabled && meeting.passcode.isNotBlank()) {
                        DetailMetaRow(
                            icon = Icons.Outlined.Lock,
                            label = "${stringResource(R.string.schedule_passcode_label)}: ${meeting.passcode}",
                        )
                    }
                    if (meeting.waitingRoomEnabled) {
                        DetailMetaRow(
                            icon = Icons.Outlined.Shield,
                            label = stringResource(R.string.schedule_waiting_room),
                        )
                    }
                }
            }

            if (meeting.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = meeting.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (attendance.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LocalKsColors.current.surfaceSubtle,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${stringResource(R.string.meeting_attendance)} (${attendance.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (onExportAttendance != null) {
                                TextButton(
                                    onClick = onExportAttendance,
                                    modifier = Modifier.testTag("meeting_detail_export_attendance"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FileDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.meeting_attendance_export))
                                }
                            }
                        }
                        val nowMillis = remember(attendance) { System.currentTimeMillis() }
                        attendance.forEachIndexed { idx, record ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            val durationSec = record.leftAtMillis?.let { record.durationSeconds }
                                ?: HostPacketGuard.computeAttendanceDurationSeconds(record.joinedAtMillis, nowMillis)
                            val rangeText = "${MeetingFormatters.formatTimeOnly(record.joinedAtMillis)} – " +
                                (record.leftAtMillis?.let(MeetingFormatters::formatTimeOnly) ?: "In call")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                        text = rangeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            }

            Spacer(modifier = Modifier.height(20.dp))
            KsPrimaryButton(
                text = if (meeting.meetingStatus == MeetingStatus.UPCOMING) {
                    stringResource(R.string.start)
                } else {
                    stringResource(R.string.rejoin)
                },
                icon = Icons.Rounded.Videocam,
                fullWidthRadius = true,
                onClick = {
                    onDismiss()
                    onStart()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("meeting_detail_start"),
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KsSecondaryButton(
                    text = stringResource(R.string.schedule_copy_invite),
                    icon = Icons.Outlined.ContentCopy,
                    onClick = onCopyInvitation,
                    modifier = Modifier.weight(1f),
                )
                KsSecondaryButton(
                    text = stringResource(R.string.share),
                    icon = Icons.Outlined.Share,
                    onClick = onShareInvitation,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(4.dp))

            SheetActionLine(
                icon = Icons.Outlined.CalendarToday,
                label = stringResource(R.string.schedule_add_calendar),
                onClick = onAddToCalendar,
            )
            if (onShareCode != null && meeting.isHost) {
                SheetActionLine(
                    icon = Icons.Outlined.Key,
                    label = stringResource(R.string.share_code_action),
                    onClick = {
                        onDismiss()
                        onShareCode()
                    },
                )
            }
            if (meeting.meetingStatus == MeetingStatus.UPCOMING) {
                SheetActionLine(
                    icon = Icons.Outlined.Edit,
                    label = stringResource(R.string.edit),
                    onClick = {
                        onDismiss()
                        onEdit()
                    },
                )
            }
            SheetActionLine(
                icon = Icons.Outlined.DeleteOutline,
                label = stringResource(R.string.delete),
                tint = LocalKsColors.current.danger,
                onClick = { confirmDelete = true },
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.meetings_delete_title)) },
            text = { Text(stringResource(R.string.meetings_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDismiss()
                        onDelete()
                    },
                ) {
                    Text(stringResource(R.string.delete), color = LocalKsColors.current.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun DetailMetaRow(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SheetActionLine(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
        }
    }
}
