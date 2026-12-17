package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.data.MeetingEntity
import com.example.data.MeetingNoteEntity
import com.example.data.MeetingStatus
import com.example.data.TeamChatMessageEntity
import com.example.data.TeamChatThreadEntity
import com.example.data.UserPreferences
import com.example.data.UserPresenceStatus
import com.example.data.WhiteboardEntity
import com.example.data.WorkspaceDocEntity
import com.example.livekit.LiveKitConfig
import com.example.ui.components.KsCard
import com.example.ui.components.KsEmptyState
import com.example.ui.components.KsPrimaryButton
import com.example.ui.components.KsSecondaryButton
import com.example.ui.components.KsSectionLabel
import com.example.ui.components.MeetingDetailSheet
import com.example.ui.components.PresenceDot
import com.example.ui.components.SeemeLogo
import com.example.ui.components.SeemeTopBar
import com.example.ui.components.UserAvatar
import com.example.ui.components.presenceColorForKey
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.StatusAway
import com.example.util.IcsExporter
import com.example.util.MeetingFormatters
import com.example.util.SystemActions
import com.example.viewmodel.WorkspaceViewModel
import java.io.File

private data class MoreMenuEntry(
    val titleRes: Int,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit,
)

@Composable
fun MoreScreen(
    prefs: UserPreferences,
    onChangeStatus: (UserPresenceStatus) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWhiteboards: () -> Unit,
    onOpenMeetingHistory: () -> Unit,
    onOpenMeetingNotes: () -> Unit,
    onOpenStarred: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    currentUserEmail: String? = null,
    onSignOut: (() -> Unit)? = null,
) {
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }

    val allEntries = listOf(
        MoreMenuEntry(R.string.nav_settings, Icons.Outlined.Settings, "more_row_settings", onOpenSettings),
        MoreMenuEntry(R.string.more_whiteboards, Icons.Outlined.Draw, "more_row_whiteboards", onOpenWhiteboards),
        MoreMenuEntry(R.string.more_meeting_history, Icons.Outlined.History, "more_row_history", onOpenMeetingHistory),
        MoreMenuEntry(R.string.more_meeting_notes, Icons.Outlined.EditNote, "more_row_notes", onOpenMeetingNotes),
        MoreMenuEntry(R.string.more_starred_items, Icons.Outlined.StarBorder, "more_row_starred", onOpenStarred),
        MoreMenuEntry(R.string.privacy_policy, Icons.Outlined.PrivacyTip, "more_row_privacy", onOpenPrivacy),
        MoreMenuEntry(R.string.terms_of_service, Icons.Outlined.Description, "more_row_terms", onOpenTerms),
    )

    val trimmedQuery = searchQuery.trim()
    val filteredEntries = allEntries.filter { entry ->
        trimmedQuery.isEmpty() || stringResource(entry.titleRes).contains(trimmedQuery, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SeemeTopBar(
            title = stringResource(R.string.more_title),
            searchQuery = searchQuery,
            searchActive = searchActive,
            searchPlaceholder = "Search menu",
            onSearchActiveChange = { searchActive = it },
            onSearchQueryChange = { searchQuery = it },
            action = {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("more_settings_action"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.nav_settings),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (trimmedQuery.isEmpty()) {
                    item {
                        KsCard(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("more_profile_card"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                val presenceColor = presenceColorForKey(prefs.presenceStatus.name)
                                UserAvatar(
                                    name = prefs.displayName.ifBlank { "SE" },
                                    avatarPath = prefs.avatarPath,
                                    size = 56.dp,
                                    presenceColor = presenceColor,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = prefs.displayName.ifBlank { "Guest" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!currentUserEmail.isNullOrBlank()) {
                                        Text(
                                            text = currentUserEmail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Box {
                                        Surface(
                                            onClick = { statusMenuExpanded = true },
                                            shape = RoundedCornerShape(8.dp),
                                            color = LocalKsColors.current.surfaceSubtle,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.testTag("more_status_chip"),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .heightIn(min = 32.dp)
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                PresenceDot(
                                                    color = presenceColor,
                                                    size = 8.dp,
                                                    ringColor = LocalKsColors.current.surfaceSubtle,
                                                )
                                                Text(
                                                    text = prefs.presenceStatus.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Icon(
                                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                                    contentDescription = "Change status",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp),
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
                                                    leadingIcon = {
                                                        PresenceDot(
                                                            color = presenceColorForKey(status.name),
                                                            size = 10.dp,
                                                        )
                                                    },
                                                    text = { Text(status.label) },
                                                    onClick = {
                                                        statusMenuExpanded = false
                                                        onChangeStatus(status)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Open profile settings",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (filteredEntries.isNotEmpty()) {
                    item {
                        KsCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                filteredEntries.forEachIndexed { index, entry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 64.dp)
                                            .clickable(onClick = entry.onClick)
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                            .testTag(entry.testTag),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        Icon(
                                            imageVector = entry.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Text(
                                            text = stringResource(entry.titleRes),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (index < filteredEntries.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            modifier = Modifier.padding(start = 56.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        KsEmptyState(
                            icon = Icons.Outlined.Settings,
                            title = "No matching items",
                            body = "Try a different keyword to find workspace tools or settings.",
                        )
                    }
                }

                if (trimmedQuery.isEmpty()) {
                    item {
                        Column {
                            KsSectionLabel(stringResource(R.string.more_about))
                            KsCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    SeemeLogo(size = 44.dp)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Version ${BuildConfig.VERSION_NAME}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = stringResource(R.string.developer_credit),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (onSignOut != null) {
                        item {
                            val danger = LocalKsColors.current.danger
                            KsCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clickable { confirmSignOut = true }
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                        .testTag("more_row_sign_out"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                                        contentDescription = null,
                                        tint = danger,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_sign_out),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = danger,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmSignOut && onSignOut != null) {
        val danger = LocalKsColors.current.danger
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.settings_sign_out_title)) },
            text = { Text(stringResource(R.string.settings_sign_out_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("more_sign_out_confirm"),
                ) {
                    Text(stringResource(R.string.settings_sign_out), color = danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredItemsScreen(
    hostName: String,
    starredMessages: List<TeamChatMessageEntity>,
    starredThreads: List<TeamChatThreadEntity>,
    starredDocs: List<WorkspaceDocEntity>,
    starredWhiteboards: List<WhiteboardEntity>,
    starredMeetings: List<MeetingEntity>,
    onBack: () -> Unit,
    onOpenThread: (String) -> Unit,
    onOpenDoc: (String) -> Unit,
    onOpenWhiteboard: (String) -> Unit,
    onStartMeeting: (MeetingEntity) -> Unit,
    onEditMeeting: (String) -> Unit,
    onToggleStarMeeting: (String, Boolean) -> Unit,
    onDeleteMeeting: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val filters = listOf("All", "Messages", "Docs", "Whiteboards", "Meetings")
    var selectedFilter by rememberSaveable { mutableIntStateOf(0) }
    var detailMeetingId by remember { mutableStateOf<String?>(null) }

    val showMessages = selectedFilter == 0 || selectedFilter == 1
    val showDocs = selectedFilter == 0 || selectedFilter == 2
    val showWhiteboards = selectedFilter == 0 || selectedFilter == 3
    val showMeetings = selectedFilter == 0 || selectedFilter == 4

    val hasAny = (showMessages && (starredThreads.isNotEmpty() || starredMessages.isNotEmpty())) ||
        (showDocs && starredDocs.isNotEmpty()) ||
        (showWhiteboards && starredWhiteboards.isNotEmpty()) ||
        (showMeetings && starredMeetings.isNotEmpty())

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
                    title = { Text(stringResource(R.string.more_starred_items), style = MaterialTheme.typography.titleMedium) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filters.forEachIndexed { index, label ->
                    val selected = selectedFilter == index
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = index },
                        label = { Text(label) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }

            if (!hasAny) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .padding(16.dp),
                ) {
                    KsEmptyState(
                        icon = Icons.Outlined.StarBorder,
                        title = stringResource(R.string.starred_empty_title),
                        body = stringResource(R.string.starred_empty_body),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showMessages && starredThreads.isNotEmpty()) {
                        items(starredThreads, key = { "thread_${it.id}" }) { thread ->
                            KsCard(modifier = Modifier.fillMaxWidth()) {
                                TeamChatRow(
                                    thread = thread,
                                    selected = false,
                                    onClick = { onOpenThread(thread.id) },
                                )
                            }
                        }
                    }
                    if (showMessages && starredMessages.isNotEmpty()) {
                        items(starredMessages, key = { "msg_${it.id}" }) { msg ->
                            KsCard(
                                onClick = { onOpenThread(msg.threadId) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = msg.senderName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = MeetingFormatters.formatCompactTimestamp(msg.timestampMillis),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = msg.text.ifBlank { msg.attachmentName ?: "Attachment" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = StatusAway,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (showDocs && starredDocs.isNotEmpty()) {
                        items(starredDocs, key = { "doc_${it.id}" }) { doc ->
                            KsCard(
                                onClick = { onOpenDoc(doc.id) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = doc.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = doc.previewText.ifBlank { "Modified ${MeetingFormatters.formatShortDate(doc.updatedAtMillis)}" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = StatusAway, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    if (showWhiteboards && starredWhiteboards.isNotEmpty()) {
                        items(starredWhiteboards, key = { "wb_${it.id}" }) { wb ->
                            KsCard(
                                onClick = { onOpenWhiteboard(wb.id) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val thumb = wb.thumbnailPath?.let(::File)?.takeIf { it.exists() }
                                    Box(
                                        modifier = Modifier
                                            .size(width = 64.dp, height = 44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(LocalKsColors.current.surfaceSubtle),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (thumb != null) {
                                            AsyncImage(
                                                model = thumb,
                                                contentDescription = wb.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.Draw,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = wb.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Modified ${MeetingFormatters.formatShortDate(wb.updatedAtMillis)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = StatusAway, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    if (showMeetings && starredMeetings.isNotEmpty()) {
                        items(starredMeetings, key = { "mtg_${it.id}" }) { meeting ->
                            KsCard(
                                onClick = { detailMeetingId = meeting.id },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Event,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = meeting.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${MeetingFormatters.formatDateTime(meeting.scheduledStartMillis)} · ${MeetingFormatters.formatDuration(meeting.durationMinutes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = StatusAway, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selectedMeeting = remember(detailMeetingId, starredMeetings) {
        detailMeetingId?.let { id -> starredMeetings.firstOrNull { it.id == id } }
    }
    selectedMeeting?.let { meeting ->
        val invite = MeetingFormatters.buildInvitationText(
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
            onDismiss = { detailMeetingId = null },
            onStart = { onStartMeeting(meeting) },
            onCopyId = {
                SystemActions.copyToClipboard(context, "Meeting ID", MeetingFormatters.formatMeetingId(meeting.id))
                onShowMessage(context.getString(R.string.copied_id))
            },
            onCopyInvitation = {
                SystemActions.copyToClipboard(context, "Meeting invitation", invite)
                onShowMessage(context.getString(R.string.copied_invite))
            },
            onShareInvitation = { SystemActions.shareText(context, meeting.title, invite) },
            onAddToCalendar = {
                if (!IcsExporter.exportAndShare(context, meeting, hostName.ifBlank { "SEEME" })) {
                    onShowMessage("Could not export calendar file.")
                }
            },
            onEdit = { onEditMeeting(meeting.id) },
            onToggleStar = { onToggleStarMeeting(meeting.id, it) },
            onDelete = { onDeleteMeeting(meeting.id) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingNotesListScreen(
    notes: List<MeetingNoteEntity>,
    workspaceViewModel: WorkspaceViewModel,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var editingNote by remember { mutableStateOf<MeetingNoteEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<MeetingNoteEntity?>(null) }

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
                    title = { Text(stringResource(R.string.more_meeting_notes), style = MaterialTheme.typography.titleMedium) },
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
            if (notes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(16.dp),
                ) {
                    KsEmptyState(
                        icon = Icons.Outlined.EditNote,
                        title = "No meeting notes yet",
                        body = "Start taking notes from the More menu during any meeting. Everything stays saved on this device.",
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(notes, key = { it.id }) { note ->
                        KsCard(
                            onClick = { editingNote = note },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("meeting_note_${note.id}"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = note.meetingTitle.ifBlank { "SEEME meeting" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = MeetingFormatters.formatShortDate(note.updatedAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = note.content.ifBlank { "Empty note" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingNote?.let { note ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var draft by remember(note.id) { mutableStateOf(note.content) }
        ModalBottomSheet(
            onDismissRequest = { editingNote = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = note.meetingTitle.ifBlank { "SEEME meeting" },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = MeetingFormatters.formatDateTime(note.updatedAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            editingNote = null
                            pendingDelete = note
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = LocalKsColors.current.danger,
                        )
                    }
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 6,
                    maxLines = 12,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KsSecondaryButton(
                        text = stringResource(R.string.export),
                        icon = Icons.Outlined.Share,
                        enabled = draft.isNotBlank(),
                        onClick = {
                            workspaceViewModel.exportTextFile(
                                context = context,
                                title = "${note.meetingTitle} notes",
                                content = draft,
                            ) { ok ->
                                if (!ok) onShowMessage("Could not export notes.")
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    KsPrimaryButton(
                        text = stringResource(R.string.save),
                        onClick = {
                            workspaceViewModel.updateMeetingNote(note, draft)
                            editingNote = null
                            onShowMessage("Notes saved")
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete meeting notes?") },
            text = { Text("This permanently removes these notes from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        workspaceViewModel.deleteMeetingNote(target.id)
                        pendingDelete = null
                        onShowMessage("Notes deleted")
                    },
                ) {
                    Text(stringResource(R.string.delete), color = LocalKsColors.current.danger)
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
