package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PresentToAll
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AttendanceRecordEntity
import com.example.data.MeetingEntity
import com.example.data.UserPreferences
import com.example.data.UserPresenceStatus
import com.example.livekit.LiveKitConfig
import com.example.ui.components.KsCard
import com.example.ui.components.KsEmptyState
import com.example.ui.components.KsPrimaryButton
import com.example.ui.components.KsSecondaryButton
import com.example.ui.components.MeetingDetailSheet
import com.example.ui.components.PresenceDot
import com.example.ui.components.SeemeTopBar
import com.example.ui.components.UserAvatar
import com.example.ui.components.presenceColorForKey
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.StatusAway
import com.example.ui.theme.seemeTween
import com.example.util.AttendanceCsvExporter
import com.example.util.IcsExporter
import com.example.util.MeetingFormatters
import com.example.util.SystemActions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@Composable
fun HomeScreen(
    prefs: UserPreferences,
    upcomingMeetings: List<MeetingEntity>,
    pastMeetings: List<MeetingEntity>,
    onChangeStatus: (UserPresenceStatus) -> Unit,
    onNewMeeting: () -> Unit,
    onShareScreen: () -> Unit,
    onJoinMeeting: (meetingId: String, displayName: String, passcode: String) -> Unit,
    onScheduleMeeting: () -> Unit,
    onEditMeeting: (String) -> Unit,
    onStartMeeting: (MeetingEntity) -> Unit,
    onToggleStarMeeting: (String, Boolean) -> Unit,
    onDeleteMeeting: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenHistory: () -> Unit,
    onShowMessage: (String) -> Unit,
    observeAttendance: ((String) -> Flow<List<AttendanceRecordEntity>>)? = null,
    onShareMeetingCode: ((MeetingEntity) -> Unit)? = null,
) {
    val context = LocalContext.current
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var showJoinDialog by rememberSaveable { mutableStateOf(false) }
    var selectedMeetingId by rememberSaveable { mutableStateOf<String?>(null) }

    val q = searchQuery.trim()
    val filteredUpcoming = remember(upcomingMeetings, q) {
        if (q.isEmpty()) upcomingMeetings else upcomingMeetings.filter {
            it.title.contains(q, ignoreCase = true) || it.id.contains(q.filter(Char::isDigit))
        }
    }
    val filteredRecent = remember(pastMeetings, q) {
        val base = if (q.isEmpty()) pastMeetings else pastMeetings.filter {
            it.title.contains(q, ignoreCase = true) || it.id.contains(q.filter(Char::isDigit))
        }
        base.take(5)
    }
    val selectedMeeting = remember(selectedMeetingId, upcomingMeetings, pastMeetings) {
        selectedMeetingId?.let { id ->
            upcomingMeetings.firstOrNull { it.id == id } ?: pastMeetings.firstOrNull { it.id == id }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SeemeTopBar(
            title = "",
            searchQuery = searchQuery,
            searchActive = searchActive,
            searchPlaceholder = "Search meetings",
            onSearchActiveChange = { searchActive = it },
            onSearchQueryChange = { searchQuery = it },
            leadingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = 260.dp),
                ) {
                    UserAvatar(
                        name = prefs.displayName.ifBlank { "SE" },
                        avatarPath = prefs.avatarPath,
                        size = 40.dp,
                        presenceColor = presenceColorForKey(prefs.presenceStatus.name),
                    )
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = prefs.displayName.ifBlank { stringResource(R.string.app_name) },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box {
                            Surface(
                                onClick = { statusMenuExpanded = true },
                                shape = RoundedCornerShape(8.dp),
                                color = LocalKsColors.current.surfaceSubtle,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_status_chip"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    PresenceDot(
                                        color = presenceColorForKey(prefs.presenceStatus.name),
                                        size = 8.dp,
                                        ringColor = LocalKsColors.current.surfaceSubtle,
                                    )
                                    Text(
                                        text = statusLabel(prefs.presenceStatus),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = "Change status",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = statusMenuExpanded,
                                onDismissRequest = { statusMenuExpanded = false },
                                containerColor = MaterialTheme.colorScheme.surface,
                            ) {
                                UserPresenceStatus.entries.forEach { status ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                PresenceDot(
                                                    color = presenceColorForKey(status.name),
                                                    size = 10.dp,
                                                )
                                                Text(
                                                    text = statusLabel(status),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                )
                                            }
                                        },
                                        trailingIcon = if (status == prefs.presenceStatus) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            statusMenuExpanded = false
                                            onChangeStatus(status)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            },
            action = {
                IconButton(
                    onClick = onScheduleMeeting,
                    modifier = Modifier.testTag("home_topbar_schedule"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_schedule),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "quick_actions") {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val tileSize = if (maxWidth < 336.dp) 60.dp else 68.dp
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            HomeActionTile(
                                icon = Icons.Rounded.Videocam,
                                label = stringResource(R.string.action_new_meeting),
                                tileSize = tileSize,
                                onClick = onNewMeeting,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_action_new"),
                            )
                            HomeActionTile(
                                icon = Icons.Outlined.AddBox,
                                label = stringResource(R.string.action_join),
                                tileSize = tileSize,
                                onClick = { showJoinDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_action_join"),
                            )
                            HomeActionTile(
                                icon = Icons.Outlined.CalendarMonth,
                                label = stringResource(R.string.action_schedule),
                                tileSize = tileSize,
                                onClick = onScheduleMeeting,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_action_schedule"),
                            )
                            HomeActionTile(
                                icon = Icons.Outlined.PresentToAll,
                                label = stringResource(R.string.action_share_screen),
                                tileSize = tileSize,
                                onClick = onShareScreen,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_action_share"),
                            )
                        }
                    }
                }

                item(key = "upcoming_header") {
                    HomeSectionHeader(
                        title = stringResource(R.string.home_upcoming),
                        actionLabel = if (upcomingMeetings.isNotEmpty()) stringResource(R.string.home_see_all) else null,
                        onAction = onOpenCalendar,
                    )
                }

                if (filteredUpcoming.isEmpty()) {
                    item(key = "upcoming_empty") {
                        KsEmptyState(
                            icon = Icons.Outlined.CalendarMonth,
                            title = if (q.isNotEmpty()) "No matching upcoming meetings" else stringResource(R.string.home_empty_upcoming_title),
                            body = if (q.isNotEmpty()) "Try a different search term or clear your filter." else stringResource(R.string.home_empty_upcoming_body),
                            actionLabel = if (q.isEmpty()) stringResource(R.string.home_schedule_cta) else null,
                            onAction = if (q.isEmpty()) onScheduleMeeting else null,
                        )
                    }
                } else {
                    items(filteredUpcoming, key = { "up_${it.id}" }) { meeting ->
                        HomeMeetingCard(
                            meeting = meeting,
                            isUpcoming = true,
                            onClick = { selectedMeetingId = meeting.id },
                            onPrimaryAction = { onStartMeeting(meeting) },
                        )
                    }
                }

                item(key = "recent_header") {
                    Spacer(modifier = Modifier.height(8.dp))
                    HomeSectionHeader(
                        title = stringResource(R.string.home_recent),
                        actionLabel = if (pastMeetings.isNotEmpty()) stringResource(R.string.home_see_all) else null,
                        onAction = onOpenHistory,
                    )
                }

                if (filteredRecent.isEmpty()) {
                    item(key = "recent_empty") {
                        KsEmptyState(
                            icon = Icons.Outlined.History,
                            title = if (q.isNotEmpty()) "No matching recent meetings" else stringResource(R.string.home_empty_recent_title),
                            body = if (q.isNotEmpty()) "Try a different search term or clear your filter." else stringResource(R.string.home_empty_recent_body),
                            actionLabel = if (q.isEmpty()) stringResource(R.string.home_start_cta) else null,
                            onAction = if (q.isEmpty()) onNewMeeting else null,
                        )
                    }
                } else {
                    items(filteredRecent, key = { "past_${it.id}" }) { meeting ->
                        HomeMeetingCard(
                            meeting = meeting,
                            isUpcoming = false,
                            onClick = { selectedMeetingId = meeting.id },
                            onPrimaryAction = { onStartMeeting(meeting) },
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showJoinDialog) {
        JoinMeetingDialog(
            initialDisplayName = prefs.displayName,
            onDismiss = { showJoinDialog = false },
            onJoin = { id, name, passcode ->
                showJoinDialog = false
                onJoinMeeting(id, name, passcode)
            },
        )
    }

    if (selectedMeeting != null) {
        val attendance by remember(selectedMeeting.id, observeAttendance) {
            observeAttendance?.invoke(selectedMeeting.id) ?: flowOf(emptyList())
        }.collectAsStateWithLifecycle(initialValue = emptyList())
        val hostName = prefs.displayName.ifBlank { "SEEME user" }
        val inviteText = MeetingFormatters.buildInvitationText(
            title = selectedMeeting.title,
            meetingId = selectedMeeting.id,
            scheduledStartMillis = selectedMeeting.scheduledStartMillis,
            durationMinutes = selectedMeeting.durationMinutes,
            passcode = selectedMeeting.passcode.takeIf { selectedMeeting.passcodeEnabled },
            description = selectedMeeting.description,
            hostName = hostName,
            webBaseUrl = LiveKitConfig.joinBaseUrl,
        )
        MeetingDetailSheet(
            meeting = selectedMeeting,
            onDismiss = { selectedMeetingId = null },
            onStart = { onStartMeeting(selectedMeeting) },
            onCopyId = {
                SystemActions.copyToClipboard(context, "Meeting ID", MeetingFormatters.formatMeetingId(selectedMeeting.id))
                onShowMessage(context.getString(R.string.copied_id))
            },
            onCopyInvitation = {
                SystemActions.copyToClipboard(context, "Invitation", inviteText)
                onShowMessage(context.getString(R.string.copied_invite))
            },
            onShareInvitation = {
                SystemActions.shareText(context, selectedMeeting.title, inviteText)
            },
            onAddToCalendar = {
                val ok = IcsExporter.exportAndShare(context, selectedMeeting, hostName)
                if (!ok) onShowMessage("Could not export calendar invite.")
            },
            onEdit = { onEditMeeting(selectedMeeting.id) },
            onToggleStar = { starred -> onToggleStarMeeting(selectedMeeting.id, starred) },
            onDelete = { onDeleteMeeting(selectedMeeting.id) },
            attendance = attendance,
            onExportAttendance = if (attendance.isNotEmpty()) {
                {
                    if (!AttendanceCsvExporter.exportAndShare(context, selectedMeeting.title, selectedMeeting.id, attendance)) {
                        onShowMessage("Could not export attendance file.")
                    }
                }
            } else {
                null
            },
            onShareCode = onShareMeetingCode?.let { cb -> { cb(selectedMeeting) } },
        )
    }
}

@Composable
private fun HomeActionTile(
    icon: ImageVector,
    label: String,
    tileSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = seemeTween(150, reduceMotion),
        label = "home_tile_scale",
    )

    Column(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = RoundedCornerShape(18.dp),
            color = AccentBlue,
            shadowElevation = if (LocalKsColors.current.isDark) 0.dp else 2.dp,
            modifier = Modifier.size(tileSize),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun HomeMeetingCard(
    meeting: MeetingEntity,
    isUpcoming: Boolean,
    onClick: () -> Unit,
    onPrimaryAction: () -> Unit,
) {
    KsCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_meeting_${meeting.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isUpcoming) Icons.Outlined.Videocam else Icons.Outlined.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = meeting.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (meeting.isStarred) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Starred",
                            tint = StatusAway,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${MeetingFormatters.formatDateTime(meeting.scheduledStartMillis)} · ${MeetingFormatters.formatDuration(meeting.durationMinutes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isUpcoming) {
                KsPrimaryButton(
                    text = stringResource(R.string.start),
                    onClick = onPrimaryAction,
                )
            } else {
                KsSecondaryButton(
                    text = stringResource(R.string.start),
                    onClick = onPrimaryAction,
                )
            }
        }
    }
}

@Composable
private fun statusLabel(status: UserPresenceStatus): String = when (status) {
    UserPresenceStatus.AVAILABLE -> stringResource(R.string.status_available)
    UserPresenceStatus.BUSY -> stringResource(R.string.status_busy)
    UserPresenceStatus.AWAY -> stringResource(R.string.status_away)
}

@Composable
fun JoinMeetingDialog(
    initialDisplayName: String,
    onDismiss: () -> Unit,
    onJoin: (meetingId: String, displayName: String, passcode: String) -> Unit,
) {
    var meetingInput by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf(initialDisplayName) }
    var passcode by rememberSaveable { mutableStateOf("") }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }

    val invalidMessage = stringResource(R.string.join_id_invalid)
    fun submit() {
        val id = MeetingFormatters.extractMeetingId(meetingInput)
        if (id == null) {
            errorText = invalidMessage
            return
        }
        onJoin(id, displayName.trim().ifEmpty { initialDisplayName }, passcode.trim())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = stringResource(R.string.join_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = meetingInput,
                    onValueChange = {
                        meetingInput = it.take(120)
                        if (errorText != null) errorText = null
                    },
                    label = { Text(stringResource(R.string.join_id_label)) },
                    placeholder = { Text(stringResource(R.string.join_id_placeholder)) },
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_dialog_id_input"),
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(50) },
                    label = { Text(stringResource(R.string.onboarding_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = passcode,
                    onValueChange = { passcode = it.take(16) },
                    label = { Text(stringResource(R.string.join_passcode_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { submit() },
                modifier = Modifier.testTag("join_dialog_confirm"),
            ) {
                Text(
                    text = stringResource(R.string.join_button),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
