package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MeetingEntity
import com.example.livekit.LiveKitConfig
import com.example.ui.components.KsCard
import com.example.ui.components.KsPrimaryButton
import com.example.ui.components.KsSecondaryButton
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.LocalKsColors
import com.example.util.AppConfig
import com.example.util.IcsExporter
import com.example.util.MeetingFormatters
import com.example.util.SystemActions
import com.example.viewmodel.AppViewModel
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleMeetingScreen(
    editMeetingId: String?,
    hostName: String,
    appViewModel: AppViewModel,
    onBack: () -> Unit,
    onStartMeeting: (MeetingEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    initialDateMillis: Long? = null,
) {
    val context = LocalContext.current
    val defaultStart = remember(initialDateMillis) {
        Calendar.getInstance().apply {
            if (initialDateMillis != null) {
                val picked = Calendar.getInstance().apply { timeInMillis = initialDateMillis }
                set(Calendar.YEAR, picked.get(Calendar.YEAR))
                set(Calendar.MONTH, picked.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, picked.get(Calendar.DAY_OF_MONTH))
                set(Calendar.HOUR_OF_DAY, 10)
            } else {
                add(Calendar.HOUR_OF_DAY, 1)
            }
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var startMillis by remember { mutableLongStateOf(defaultStart) }
    var durationMinutes by remember { mutableIntStateOf(30) }
    var waitingRoomEnabled by remember { mutableStateOf(false) }
    var passcodeEnabled by remember { mutableStateOf(false) }
    var passcode by remember { mutableStateOf(MeetingFormatters.generatePasscode()) }
    var titleError by remember { mutableStateOf(false) }
    var savedMeeting by remember { mutableStateOf<MeetingEntity?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(editMeetingId) {
        if (editMeetingId != null) {
            val existing = appViewModel.getMeeting(editMeetingId)
            if (existing != null) {
                title = existing.title
                description = existing.description
                startMillis = existing.scheduledStartMillis
                durationMinutes = existing.durationMinutes
                waitingRoomEnabled = existing.waitingRoomEnabled
                passcodeEnabled = existing.passcodeEnabled
                passcode = existing.passcode.ifBlank { MeetingFormatters.generatePasscode() }
            }
        }
    }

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
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                    title = {
                        Text(
                            text = when {
                                savedMeeting != null -> stringResource(R.string.schedule_saved_title)
                                editMeetingId != null -> stringResource(R.string.schedule_title_edit)
                                else -> stringResource(R.string.schedule_title_new)
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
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
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val confirmation = savedMeeting
            if (confirmation != null) {
                ScheduleConfirmationContent(
                    meeting = confirmation,
                    hostName = hostName.ifBlank { "SEEME" },
                    onCopyInvite = {
                        val text = MeetingFormatters.buildInvitationText(
                            title = confirmation.title,
                            meetingId = confirmation.id,
                            scheduledStartMillis = confirmation.scheduledStartMillis,
                            durationMinutes = confirmation.durationMinutes,
                            passcode = confirmation.passcode.takeIf { confirmation.passcodeEnabled && it.isNotBlank() },
                            description = confirmation.description,
                            hostName = hostName.ifBlank { "SEEME" },
                            webBaseUrl = LiveKitConfig.joinBaseUrl,
                        )
                        SystemActions.copyToClipboard(context, "Invitation", text)
                        onShowMessage(context.getString(R.string.copied_invite))
                    },
                    onShareInvite = {
                        val text = MeetingFormatters.buildInvitationText(
                            title = confirmation.title,
                            meetingId = confirmation.id,
                            scheduledStartMillis = confirmation.scheduledStartMillis,
                            durationMinutes = confirmation.durationMinutes,
                            passcode = confirmation.passcode.takeIf { confirmation.passcodeEnabled && it.isNotBlank() },
                            description = confirmation.description,
                            hostName = hostName.ifBlank { "SEEME" },
                            webBaseUrl = LiveKitConfig.joinBaseUrl,
                        )
                        SystemActions.shareText(context, confirmation.title, text)
                    },
                    onExportIcs = {
                        val ok = IcsExporter.exportAndShare(context, confirmation, hostName.ifBlank { "SEEME" })
                        if (!ok) onShowMessage("Could not export calendar file.")
                    },
                    onStartNow = { onStartMeeting(confirmation) },
                    onDone = onBack,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it.take(100)
                            if (titleError) titleError = false
                        },
                        label = { Text(stringResource(R.string.schedule_field_title)) },
                        placeholder = { Text(stringResource(R.string.schedule_field_title_placeholder)) },
                        isError = titleError,
                        supportingText = if (titleError) {
                            { Text(stringResource(R.string.schedule_field_title_error)) }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_title_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PickerFieldCard(
                            label = stringResource(R.string.schedule_field_date),
                            value = MeetingFormatters.formatDateOnly(startMillis),
                            icon = Icons.Outlined.CalendarToday,
                            onClick = { showDatePicker = true },
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("schedule_date_button"),
                        )
                        PickerFieldCard(
                            label = stringResource(R.string.schedule_field_time),
                            value = MeetingFormatters.formatTimeOnly(startMillis),
                            icon = Icons.Outlined.AccessTime,
                            onClick = { showTimePicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("schedule_time_button"),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.schedule_field_duration),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppConfig.DURATION_OPTIONS.forEach { mins ->
                                val selected = durationMinutes == mins
                                Surface(
                                    onClick = { durationMinutes = mins },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) AccentBlue else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) AccentBlue else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    ) {
                                        Text(
                                            text = MeetingFormatters.formatDuration(mins),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(500) },
                        label = { Text(stringResource(R.string.schedule_field_description)) },
                        placeholder = { Text(stringResource(R.string.schedule_field_description_placeholder)) },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    KsCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            ScheduleToggleRow(
                                title = stringResource(R.string.schedule_waiting_room),
                                subtitle = stringResource(R.string.schedule_waiting_room_hint),
                                checked = waitingRoomEnabled,
                                onCheckedChange = { waitingRoomEnabled = it },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ScheduleToggleRow(
                                title = stringResource(R.string.schedule_passcode),
                                subtitle = stringResource(R.string.schedule_passcode_hint),
                                checked = passcodeEnabled,
                                onCheckedChange = { passcodeEnabled = it },
                            )
                            if (passcodeEnabled) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 8.dp, bottom = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = passcode,
                                        onValueChange = { passcode = it.filter { ch -> ch.isLetterOrDigit() }.take(12) },
                                        label = { Text(stringResource(R.string.schedule_passcode_label)) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(onClick = { passcode = MeetingFormatters.generatePasscode() }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = "Generate new passcode",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    KsPrimaryButton(
                        text = stringResource(R.string.schedule_save_cta),
                        onClick = {
                            if (title.trim().isEmpty()) {
                                titleError = true
                                return@KsPrimaryButton
                            }
                            val effectivePasscode = if (passcodeEnabled) {
                                passcode.trim().ifEmpty { MeetingFormatters.generatePasscode() }
                            } else ""
                            appViewModel.saveScheduledMeeting(
                                existingId = editMeetingId,
                                title = title.trim(),
                                description = description.trim(),
                                scheduledStartMillis = startMillis,
                                durationMinutes = durationMinutes,
                                waitingRoomEnabled = waitingRoomEnabled,
                                passcodeEnabled = passcodeEnabled,
                                passcode = effectivePasscode,
                            ) { entity ->
                                savedMeeting = entity
                            }
                        },
                        fullWidthRadius = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("schedule_save_button"),
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val localCal = remember(startMillis) { Calendar.getInstance().apply { timeInMillis = startMillis } }
        val initialUtc = remember(startMillis) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(localCal.get(Calendar.YEAR), localCal.get(Calendar.MONTH), localCal.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = initialUtc)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { selectedUtc ->
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedUtc
                            }
                            val updated = Calendar.getInstance().apply {
                                timeInMillis = startMillis
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            }
                            startMillis = updated.timeInMillis
                        }
                        showDatePicker = false
                    },
                ) { Text(stringResource(R.string.done)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            },
        ) {
            DatePicker(state = state)
        }
    }

    if (showTimePicker) {
        val cal = remember(startMillis) { Calendar.getInstance().apply { timeInMillis = startMillis } }
        val state = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.schedule_field_time)) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = Calendar.getInstance().apply {
                            timeInMillis = startMillis
                            set(Calendar.HOUR_OF_DAY, state.hour)
                            set(Calendar.MINUTE, state.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        startMillis = updated.timeInMillis
                        showTimePicker = false
                    },
                ) { Text(stringResource(R.string.done)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun PickerFieldCard(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KsCard(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ScheduleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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

@Composable
private fun ScheduleConfirmationContent(
    meeting: MeetingEntity,
    hostName: String,
    onCopyInvite: () -> Unit,
    onShareInvite: () -> Unit,
    onExportIcs: () -> Unit,
    onStartNow: () -> Unit,
    onDone: () -> Unit,
) {
    val ksColors = LocalKsColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(ksColors.successContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = ksColors.success,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = stringResource(R.string.schedule_saved_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )

        KsCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = meeting.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${MeetingFormatters.formatDateTime(meeting.scheduledStartMillis)} · ${MeetingFormatters.formatDuration(meeting.durationMinutes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoPair("Host", hostName)
                InfoPair("Meeting ID", MeetingFormatters.formatMeetingId(meeting.id))
                if (meeting.passcodeEnabled && meeting.passcode.isNotBlank()) {
                    InfoPair("Passcode", meeting.passcode)
                }
                InfoPair("Join link", MeetingFormatters.joinLink(meeting.id, LiveKitConfig.joinBaseUrl))
                if (meeting.waitingRoomEnabled) {
                    InfoPair("Waiting room", "Enabled")
                }
            }
        }

        KsPrimaryButton(
            text = stringResource(R.string.schedule_copy_invite),
            icon = Icons.Outlined.ContentCopy,
            onClick = onCopyInvite,
            fullWidthRadius = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("schedule_copy_invite_button"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KsSecondaryButton(
                text = stringResource(R.string.share),
                icon = Icons.Outlined.Share,
                onClick = onShareInvite,
                modifier = Modifier.weight(1f),
            )
            KsSecondaryButton(
                text = stringResource(R.string.schedule_add_calendar),
                icon = Icons.Outlined.CalendarMonth,
                onClick = onExportIcs,
                modifier = Modifier
                    .weight(1f)
                    .testTag("schedule_export_ics_button"),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KsSecondaryButton(
                text = stringResource(R.string.schedule_start_now),
                onClick = onStartNow,
                modifier = Modifier.weight(1f),
            )
            KsSecondaryButton(
                text = stringResource(R.string.done),
                onClick = onDone,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun InfoPair(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
