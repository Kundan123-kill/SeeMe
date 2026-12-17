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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.components.KsSecondaryButton
import com.example.ui.components.MeetingDetailSheet
import com.example.ui.components.SeemeTopBar
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.StatusAway
import com.example.util.AttendanceCsvExporter
import com.example.util.IcsExporter
import com.example.util.MeetingFormatters
import com.example.util.SystemActions
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@Composable
fun CalendarScreen(
    hostName: String,
    allMeetings: List<MeetingEntity>,
    onScheduleForDate: (Long) -> Unit,
    onEditMeeting: (String) -> Unit,
    onStartMeeting: (MeetingEntity) -> Unit,
    onToggleStarMeeting: (String, Boolean) -> Unit,
    onDeleteMeeting: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenJoinByCode: (() -> Unit)? = null,
    onShareMeetingCode: ((MeetingEntity) -> Unit)? = null,
    observeAttendance: ((String) -> Flow<List<AttendanceRecordEntity>>)? = null,
) {
    val context = LocalContext.current
    val todayMillis = remember { MeetingFormatters.startOfDayMillis(System.currentTimeMillis()) }
    var selectedDayMillis by rememberSaveable { mutableLongStateOf(todayMillis) }
    var expandedMonth by rememberSaveable { mutableStateOf(false) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var detailMeetingId by rememberSaveable { mutableStateOf<String?>(null) }

    val meetingDayKeys = remember(allMeetings) {
        allMeetings.map { MeetingFormatters.startOfDayMillis(it.scheduledStartMillis) }.toSet()
    }

    val q = searchQuery.trim()
    val agenda = remember(allMeetings, selectedDayMillis, q) {
        if (q.isNotEmpty()) {
            allMeetings.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true) ||
                    it.id.contains(q.filter(Char::isDigit))
            }.sortedBy { it.scheduledStartMillis }
        } else {
            allMeetings.filter {
                MeetingFormatters.isSameDayMillis(it.scheduledStartMillis, selectedDayMillis)
            }.sortedBy { it.scheduledStartMillis }
        }
    }

    val detailMeeting = remember(detailMeetingId, allMeetings) {
        detailMeetingId?.let { id -> allMeetings.firstOrNull { it.id == id } }
    }

    fun shiftSelection(months: Int) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = selectedDayMillis
            add(Calendar.MONTH, months)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        selectedDayMillis = MeetingFormatters.startOfDayMillis(cal.timeInMillis)
    }

    fun shiftWeek(weeks: Int) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = selectedDayMillis
            add(Calendar.WEEK_OF_YEAR, weeks)
        }
        selectedDayMillis = MeetingFormatters.startOfDayMillis(cal.timeInMillis)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SeemeTopBar(
            title = stringResource(R.string.calendar_title),
            searchQuery = searchQuery,
            searchActive = searchActive,
            searchPlaceholder = "Search calendar",
            onSearchActiveChange = { searchActive = it },
            onSearchQueryChange = { searchQuery = it },
            action = {
                if (onOpenJoinByCode != null) {
                    IconButton(
                        onClick = onOpenJoinByCode,
                        modifier = Modifier.testTag("calendar_join_code_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = stringResource(R.string.join_code_action),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                IconButton(
                    onClick = { onScheduleForDate(selectedDayMillis) },
                    modifier = Modifier.testTag("calendar_add_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_schedule),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
        )

        // Calendar strip / month grid card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { if (expandedMonth) shiftSelection(-1) else shiftWeek(-1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous")
                    }
                    Text(
                        text = MeetingFormatters.formatMonthYear(selectedDayMillis),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                    )
                    TextButton(onClick = { selectedDayMillis = todayMillis }) {
                        Text(stringResource(R.string.calendar_today), color = AccentBlue)
                    }
                    IconButton(onClick = { expandedMonth = !expandedMonth }) {
                        Icon(
                            imageVector = if (expandedMonth) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expandedMonth) "Show week strip" else "Show full month",
                        )
                    }
                    IconButton(onClick = { if (expandedMonth) shiftSelection(1) else shiftWeek(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next")
                    }
                }

                // Weekday headers
                val weekdays = listOf("S", "M", "T", "W", "T", "F", "S")
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdays.forEach { day ->
                        Text(
                            text = day,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 4.dp),
                        )
                    }
                }

                val rows = remember(selectedDayMillis, expandedMonth) {
                    buildCalendarRows(selectedDayMillis, expandedMonth)
                }
                val selectedCal = remember(selectedDayMillis) { Calendar.getInstance().apply { timeInMillis = selectedDayMillis } }
                val activeMonth = selectedCal.get(Calendar.MONTH)

                rows.forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        week.forEach { dayMillis ->
                            val dayCal = Calendar.getInstance().apply { timeInMillis = dayMillis }
                            val isSelected = dayMillis == selectedDayMillis
                            val isToday = dayMillis == todayMillis
                            val inMonth = !expandedMonth || dayCal.get(Calendar.MONTH) == activeMonth
                            val hasEvent = dayMillis in meetingDayKeys

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedDayMillis = dayMillis },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) AccentBlue else Color.Transparent)
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(1.dp, AccentBlue, CircleShape)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = dayCal.get(Calendar.DAY_OF_MONTH).toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = when {
                                            isSelected -> Color.White
                                            !inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                            isToday -> AccentBlue
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(if (hasEvent) AccentBlue else Color.Transparent),
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "day_header") {
                    Text(
                        text = if (q.isNotEmpty()) {
                            "Search results (${agenda.size})"
                        } else {
                            MeetingFormatters.formatDateOnly(selectedDayMillis)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                if (agenda.isEmpty()) {
                    item(key = "agenda_empty") {
                        KsEmptyState(
                            icon = Icons.Outlined.CalendarMonth,
                            title = if (q.isNotEmpty()) "No matching meetings" else stringResource(R.string.calendar_empty_day_title),
                            body = if (q.isNotEmpty()) "Try another search query." else stringResource(R.string.calendar_empty_day_body),
                            actionLabel = if (q.isEmpty()) stringResource(R.string.home_schedule_cta) else null,
                            onAction = if (q.isEmpty()) ({ onScheduleForDate(selectedDayMillis) }) else null,
                        )
                    }
                } else {
                    items(agenda, key = { it.id }) { meeting ->
                        AgendaMeetingRow(
                            meeting = meeting,
                            showDate = q.isNotEmpty(),
                            onClick = { detailMeetingId = meeting.id },
                            onStart = { onStartMeeting(meeting) },
                        )
                    }
                }
            }
        }
    }

    if (detailMeeting != null) {
        val attendance by remember(detailMeeting.id, observeAttendance) {
            observeAttendance?.invoke(detailMeeting.id) ?: flowOf(emptyList())
        }.collectAsStateWithLifecycle(initialValue = emptyList())
        val resolvedHost = hostName.ifBlank { "SEEME user" }
        val inviteText = MeetingFormatters.buildInvitationText(
            title = detailMeeting.title,
            meetingId = detailMeeting.id,
            scheduledStartMillis = detailMeeting.scheduledStartMillis,
            durationMinutes = detailMeeting.durationMinutes,
            passcode = detailMeeting.passcode.takeIf { detailMeeting.passcodeEnabled },
            description = detailMeeting.description,
            hostName = resolvedHost,
            webBaseUrl = LiveKitConfig.joinBaseUrl,
        )
        MeetingDetailSheet(
            meeting = detailMeeting,
            onDismiss = { detailMeetingId = null },
            onStart = { onStartMeeting(detailMeeting) },
            onCopyId = {
                SystemActions.copyToClipboard(context, "Meeting ID", MeetingFormatters.formatMeetingId(detailMeeting.id))
                onShowMessage(context.getString(R.string.copied_id))
            },
            onCopyInvitation = {
                SystemActions.copyToClipboard(context, "Invitation", inviteText)
                onShowMessage(context.getString(R.string.copied_invite))
            },
            onShareInvitation = { SystemActions.shareText(context, detailMeeting.title, inviteText) },
            onAddToCalendar = {
                if (!IcsExporter.exportAndShare(context, detailMeeting, resolvedHost)) {
                    onShowMessage("Could not export calendar invite.")
                }
            },
            onEdit = { onEditMeeting(detailMeeting.id) },
            onToggleStar = { onToggleStarMeeting(detailMeeting.id, it) },
            onDelete = { onDeleteMeeting(detailMeeting.id) },
            attendance = attendance,
            onExportAttendance = if (attendance.isNotEmpty()) {
                {
                    if (!AttendanceCsvExporter.exportAndShare(context, detailMeeting.title, detailMeeting.id, attendance)) {
                        onShowMessage("Could not export attendance file.")
                    }
                }
            } else {
                null
            },
            onShareCode = onShareMeetingCode?.let { cb -> { cb(detailMeeting) } },
        )
    }
}

@Composable
private fun AgendaMeetingRow(
    meeting: MeetingEntity,
    showDate: Boolean,
    onClick: () -> Unit,
    onStart: () -> Unit,
) {
    val isUpcoming = meeting.meetingStatus == MeetingStatus.UPCOMING
    KsCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_meeting_${meeting.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isUpcoming) AccentBlue else MaterialTheme.colorScheme.outline),
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = meeting.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (meeting.isStarred) {
                        Icon(Icons.Rounded.Star, contentDescription = "Starred", tint = StatusAway, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    text = if (showDate) {
                        "${MeetingFormatters.formatDateTime(meeting.scheduledStartMillis)} · ${MeetingFormatters.formatDuration(meeting.durationMinutes)}"
                    } else {
                        "${MeetingFormatters.formatTimeOnly(meeting.scheduledStartMillis)} · ${MeetingFormatters.formatDuration(meeting.durationMinutes)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isUpcoming) {
                KsPrimaryButton(text = stringResource(R.string.start), onClick = onStart)
            } else {
                KsSecondaryButton(text = stringResource(R.string.start), onClick = onStart)
            }
        }
    }
}

private fun buildCalendarRows(selectedDayMillis: Long, expandedMonth: Boolean): List<List<Long>> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = MeetingFormatters.startOfDayMillis(selectedDayMillis)
    }
    return if (!expandedMonth) {
        val dow = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        cal.add(Calendar.DAY_OF_MONTH, -dow)
        listOf(
            List(7) {
                val value = cal.timeInMillis
                cal.add(Calendar.DAY_OF_MONTH, 1)
                value
            },
        )
    } else {
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val firstDow = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val totalCells = if (firstDow + daysInMonth <= 35) 35 else 42
        cal.add(Calendar.DAY_OF_MONTH, -firstDow)
        val all = List(totalCells) {
            val value = cal.timeInMillis
            cal.add(Calendar.DAY_OF_MONTH, 1)
            value
        }
        all.chunked(7)
    }
}
