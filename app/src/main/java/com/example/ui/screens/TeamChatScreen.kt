package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.TeamChatThreadEntity
import com.example.data.TeamFolderEntity
import com.example.ui.components.KsCard
import com.example.ui.components.KsEmptyState
import com.example.ui.components.KsSectionLabel
import com.example.ui.components.SeemeTopBar
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.StatusAway
import com.example.ui.theme.StatusOnline
import com.example.util.MeetingFormatters
import com.example.viewmodel.WorkspaceViewModel

@Composable
fun TeamChatScreen(
    displayName: String,
    workspaceViewModel: WorkspaceViewModel,
    onOpenThread: (String) -> Unit,
    onOpenShortcut: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenJoinByCode: (() -> Unit)? = null,
    onOpenShareCode: ((String, String) -> Unit)? = null,
) {
    val threads by workspaceViewModel.threads.collectAsStateWithLifecycle()
    val folders by workspaceViewModel.folders.collectAsStateWithLifecycle()
    val starredMessages by workspaceViewModel.starredMessages.collectAsStateWithLifecycle()
    val bookmarks by workspaceViewModel.bookmarks.collectAsStateWithLifecycle()
    val fileMessages by workspaceViewModel.fileMessages.collectAsStateWithLifecycle()

    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showNewChatDialog by rememberSaveable { mutableStateOf(false) }
    var showNewFolderDialog by rememberSaveable { mutableStateOf(false) }
    var selectedThreadId by rememberSaveable { mutableStateOf<String?>(null) }

    val draftCount = remember(threads) { threads.count { it.draftText.isNotBlank() } }
    val starredCount = remember(threads, starredMessages) {
        threads.count { it.isStarred } + starredMessages.size
    }

    val q = searchQuery.trim()
    val filteredThreads = remember(threads, q) {
        if (q.isEmpty()) threads else threads.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.lastMessagePreview.contains(q, ignoreCase = true) ||
                it.draftText.contains(q, ignoreCase = true)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val isTwoPane = maxWidth >= 840.dp
        if (isTwoPane) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .width(368.dp)
                        .fillMaxHeight(),
                ) {
                    TeamChatListPane(
                        threads = filteredThreads,
                        hasAnyThreads = threads.isNotEmpty(),
                        selectedId = selectedThreadId,
                        searchQuery = searchQuery,
                        searchActive = searchActive,
                        starredCount = starredCount,
                        foldersCount = folders.size,
                        draftsCount = draftCount,
                        bookmarksCount = bookmarks.size,
                        filesCount = fileMessages.size,
                        onSearchActiveChange = { searchActive = it },
                        onSearchQueryChange = { searchQuery = it },
                        onOpenShortcut = onOpenShortcut,
                        onNewChat = { showNewChatDialog = true },
                        onNewFolder = { showNewFolderDialog = true },
                        onOpenJoinByCode = onOpenJoinByCode,
                        onSelectThread = { selectedThreadId = it },
                    )
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val activeId = selectedThreadId?.takeIf { id -> threads.any { it.id == id } }
                    ?: threads.firstOrNull()?.id
                if (activeId == null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        KsEmptyState(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = stringResource(R.string.chat_empty_title),
                            body = stringResource(R.string.chat_empty_body),
                            actionLabel = stringResource(R.string.chat_new_chat),
                            onAction = { showNewChatDialog = true },
                            modifier = Modifier.widthIn(max = 400.dp),
                        )
                    }
                } else {
                    TeamChatThreadPane(
                        threadId = activeId,
                        displayName = displayName,
                        workspaceViewModel = workspaceViewModel,
                        showBackButton = false,
                        onBack = { selectedThreadId = null },
                        onShowMessage = onShowMessage,
                        onOpenShareCode = onOpenShareCode,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        } else {
            TeamChatListPane(
                threads = filteredThreads,
                hasAnyThreads = threads.isNotEmpty(),
                selectedId = null,
                searchQuery = searchQuery,
                searchActive = searchActive,
                starredCount = starredCount,
                foldersCount = folders.size,
                draftsCount = draftCount,
                bookmarksCount = bookmarks.size,
                filesCount = fileMessages.size,
                onSearchActiveChange = { searchActive = it },
                onSearchQueryChange = { searchQuery = it },
                onOpenShortcut = onOpenShortcut,
                onNewChat = { showNewChatDialog = true },
                onNewFolder = { showNewFolderDialog = true },
                onOpenJoinByCode = onOpenJoinByCode,
                onSelectThread = onOpenThread,
            )
        }
    }

    if (showNewChatDialog) {
        NewChatDialog(
            folders = folders,
            onDismiss = { showNewChatDialog = false },
            onCreate = { title, isGroup, members, folderId ->
                showNewChatDialog = false
                workspaceViewModel.createThread(
                    title = title,
                    isGroup = isGroup,
                    members = members,
                    folderId = folderId,
                    ownerName = displayName,
                ) { createdId ->
                    selectedThreadId = createdId
                    onOpenThread(createdId)
                }
            },
        )
    }

    if (showNewFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showNewFolderDialog = false },
            onCreate = { name ->
                showNewFolderDialog = false
                workspaceViewModel.createFolder(name)
                onShowMessage("Folder created")
            },
        )
    }
}

@Composable
private fun TeamChatListPane(
    threads: List<TeamChatThreadEntity>,
    hasAnyThreads: Boolean,
    selectedId: String?,
    searchQuery: String,
    searchActive: Boolean,
    starredCount: Int,
    foldersCount: Int,
    draftsCount: Int,
    bookmarksCount: Int,
    filesCount: Int,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenShortcut: (String) -> Unit,
    onNewChat: () -> Unit,
    onNewFolder: () -> Unit,
    onOpenJoinByCode: (() -> Unit)?,
    onSelectThread: (String) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SeemeTopBar(
                title = stringResource(R.string.chat_title),
                searchQuery = searchQuery,
                searchActive = searchActive,
                searchPlaceholder = "Search conversations",
                onSearchActiveChange = onSearchActiveChange,
                onSearchQueryChange = onSearchQueryChange,
                action = {
                    if (onOpenJoinByCode != null) {
                        IconButton(
                            onClick = onOpenJoinByCode,
                            modifier = Modifier.testTag("team_chat_join_code"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = stringResource(R.string.join_code_action),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    IconButton(
                        onClick = onNewFolder,
                        modifier = Modifier.testTag("team_chat_new_folder"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = "New folder",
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
                    contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp),
                ) {
                    item(key = "shortcuts") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                ChatShortcutChip(
                                    icon = Icons.Outlined.StarBorder,
                                    label = stringResource(R.string.chat_chip_starred),
                                    count = starredCount,
                                    onClick = { onOpenShortcut("starred") },
                                    modifier = Modifier.testTag("chat_chip_starred"),
                                )
                            }
                            item {
                                ChatShortcutChip(
                                    icon = Icons.Outlined.Folder,
                                    label = stringResource(R.string.chat_chip_folders),
                                    count = foldersCount,
                                    onClick = { onOpenShortcut("folders") },
                                    modifier = Modifier.testTag("chat_chip_folders"),
                                )
                            }
                            item {
                                ChatShortcutChip(
                                    icon = Icons.Outlined.EditNote,
                                    label = stringResource(R.string.chat_chip_drafts),
                                    count = draftsCount,
                                    onClick = { onOpenShortcut("drafts") },
                                    modifier = Modifier.testTag("chat_chip_drafts"),
                                )
                            }
                            item {
                                ChatShortcutChip(
                                    icon = Icons.Outlined.BookmarkBorder,
                                    label = stringResource(R.string.chat_chip_bookmarks),
                                    count = bookmarksCount,
                                    onClick = { onOpenShortcut("bookmarks") },
                                    modifier = Modifier.testTag("chat_chip_bookmarks"),
                                )
                            }
                            item {
                                ChatShortcutChip(
                                    icon = Icons.Outlined.Description,
                                    label = stringResource(R.string.chat_chip_files),
                                    count = filesCount,
                                    onClick = { onOpenShortcut("files") },
                                    modifier = Modifier.testTag("chat_chip_files"),
                                )
                            }
                        }
                    }

                    item(key = "local_notice") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Smartphone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.chat_local_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    item(key = "messages_label") {
                        KsSectionLabel(
                            text = stringResource(R.string.chat_messages_header),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                        )
                    }

                    if (threads.isEmpty()) {
                        item(key = "empty") {
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                KsEmptyState(
                                    icon = Icons.Outlined.ChatBubbleOutline,
                                    title = if (hasAnyThreads) "No matching conversations" else stringResource(R.string.chat_empty_title),
                                    body = if (hasAnyThreads) "Try a different search query." else stringResource(R.string.chat_empty_body),
                                    actionLabel = if (!hasAnyThreads) stringResource(R.string.chat_new_chat) else null,
                                    onAction = if (!hasAnyThreads) onNewChat else null,
                                )
                            }
                        }
                    } else {
                        item(key = "messages_card") {
                            KsCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    threads.forEachIndexed { index, thread ->
                                        TeamChatRow(
                                            thread = thread,
                                            selected = thread.id == selectedId,
                                            onClick = { onSelectThread(thread.id) },
                                        )
                                        if (index < threads.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                                modifier = Modifier.padding(start = 72.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onNewChat,
            shape = CircleShape,
            containerColor = AccentBlue,
            contentColor = Color.White,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = if (LocalKsColors.current.isDark) 0.dp else 3.dp,
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("team_chat_new_fab"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.chat_new_chat),
            )
        }
    }
}

@Composable
private fun ChatShortcutChip(
    icon: ImageVector,
    label: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 40.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (count > 0) "$label · $count" else label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun TeamChatRow(
    thread: TeamChatThreadEntity,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val draftPrefix = stringResource(R.string.chat_draft_prefix)
    val rowBg = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("team_thread_${thread.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (thread.isGroup) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Group,
                    contentDescription = "Group chat",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            UserAvatar(
                name = thread.title.ifBlank { "?" },
                avatarPath = null,
                size = 44.dp,
                presenceColor = StatusOnline,
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = thread.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (thread.isStarred) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Starred",
                        tint = StatusAway,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                val ts = if (thread.lastMessageTimeMillis > 0L) thread.lastMessageTimeMillis else thread.createdAtMillis
                Text(
                    text = MeetingFormatters.formatCompactTimestamp(ts),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (thread.draftText.isNotBlank()) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = AccentBlue, fontWeight = FontWeight.Medium)) {
                                append("$draftPrefix ")
                            }
                            append(thread.draftText.trim())
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    if (thread.lastMessageHasImage) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = "Photo",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = thread.lastMessagePreview.ifBlank { "No messages yet" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (thread.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AccentBlue)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (thread.unreadCount > 99) "99+" else thread.unreadCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewChatDialog(
    folders: List<TeamFolderEntity>,
    onDismiss: () -> Unit,
    onCreate: (title: String, isGroup: Boolean, members: List<String>, folderId: String?) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var isGroup by rememberSaveable { mutableStateOf(false) }
    var membersInput by rememberSaveable { mutableStateOf("") }
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        title = { Text(stringResource(R.string.chat_new_chat)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it.take(80)
                        if (showError) showError = false
                    },
                    label = { Text(if (isGroup) "Group name" else "Conversation name") },
                    placeholder = { Text(if (isGroup) "e.g. Design team" else "e.g. Project notes") },
                    isError = showError,
                    supportingText = if (showError) {
                        { Text("Please enter a name.") }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_chat_title_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Group conversation", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Keep a member list for this thread.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = isGroup, onCheckedChange = { isGroup = it })
                }
                if (isGroup) {
                    OutlinedTextField(
                        value = membersInput,
                        onValueChange = { membersInput = it.take(240) },
                        label = { Text("Members (comma-separated)") },
                        placeholder = { Text("Add names") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (folders.isNotEmpty()) {
                    Text(
                        text = "Folder (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FolderSelectPill(
                                label = "None",
                                selected = selectedFolderId == null,
                                onClick = { selectedFolderId = null },
                            )
                        }
                        items(folders, key = { it.id }) { folder ->
                            FolderSelectPill(
                                label = folder.name,
                                selected = selectedFolderId == folder.id,
                                onClick = { selectedFolderId = folder.id },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.trim().isEmpty()) {
                        showError = true
                        return@TextButton
                    }
                    val members = membersInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onCreate(title.trim(), isGroup, members, selectedFolderId)
                },
                modifier = Modifier.testTag("new_chat_create_button"),
            ) {
                Text(stringResource(R.string.create), color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
internal fun FolderSelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
internal fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        title = { Text("New folder") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text("Folder name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = { onCreate(name.trim()) },
            ) {
                Text(stringResource(R.string.create), color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
