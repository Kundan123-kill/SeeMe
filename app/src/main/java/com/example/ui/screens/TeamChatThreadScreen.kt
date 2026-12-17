package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.TeamChatMessageEntity
import com.example.data.TeamChatThreadEntity
import com.example.data.TeamFolderEntity
import com.example.ui.components.KsCard
import com.example.ui.components.KsEmptyState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.StatusAway
import com.example.ui.theme.StatusOnline
import com.example.util.AppConfig
import com.example.util.MeetingFormatters
import com.example.util.WorkspaceStorage
import com.example.viewmodel.WorkspaceViewModel
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json

private val chatMetaJson = Json { ignoreUnknownKeys = true }

private fun decodeMembers(raw: String): List<String> =
    runCatching { chatMetaJson.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())

private fun decodeReactions(raw: String): Map<String, List<String>> =
    runCatching { chatMetaJson.decodeFromString<Map<String, List<String>>>(raw) }.getOrDefault(emptyMap())

@Composable
fun TeamChatThreadScreen(
    threadId: String,
    displayName: String,
    workspaceViewModel: WorkspaceViewModel,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenShareCode: ((String, String) -> Unit)? = null,
) {
    TeamChatThreadPane(
        threadId = threadId,
        displayName = displayName,
        workspaceViewModel = workspaceViewModel,
        showBackButton = true,
        onBack = onBack,
        onShowMessage = onShowMessage,
        onOpenShareCode = onOpenShareCode,
        modifier = Modifier.fillMaxSize(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamChatThreadPane(
    threadId: String,
    displayName: String,
    workspaceViewModel: WorkspaceViewModel,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenShareCode: ((String, String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val thread by remember(threadId) { workspaceViewModel.observeThread(threadId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val messages by remember(threadId) { workspaceViewModel.observeMessages(threadId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val folders by workspaceViewModel.folders.collectAsStateWithLifecycle()

    var inputText by rememberSaveable(threadId) { mutableStateOf("") }
    var draftLoaded by remember(threadId) { mutableStateOf(false) }
    var replyingTo by remember(threadId) { mutableStateOf<TeamChatMessageEntity?>(null) }
    var editingMessage by remember(threadId) { mutableStateOf<TeamChatMessageEntity?>(null) }
    var actionMessage by remember { mutableStateOf<TeamChatMessageEntity?>(null) }
    var attachMenuExpanded by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var confirmDeleteThread by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val senderName = displayName.ifBlank { "You" }

    DisposableEffect(threadId) {
        workspaceViewModel.setActiveThreadId(threadId)
        onDispose { workspaceViewModel.setActiveThreadId(null) }
    }

    LaunchedEffect(threadId) {
        workspaceViewModel.clearUnread(threadId)
    }

    LaunchedEffect(thread?.id, thread?.draftText) {
        val current = thread ?: return@LaunchedEffect
        if (!draftLoaded) {
            if (current.draftText.isNotEmpty() && inputText.isEmpty()) {
                inputText = current.draftText
            }
            draftLoaded = true
        }
    }

    LaunchedEffect(inputText, draftLoaded, editingMessage) {
        if (!draftLoaded || editingMessage != null) return@LaunchedEffect
        val currentDraft = thread?.draftText ?: ""
        if (inputText == currentDraft) return@LaunchedEffect
        delay(250L)
        workspaceViewModel.updateDraft(threadId, inputText)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            workspaceViewModel.sendAttachment(
                context = context,
                threadId = threadId,
                senderName = senderName,
                uri = uri,
                fallbackName = "photo.jpg",
            ) { ok ->
                if (!ok) onShowMessage("Could not attach image.")
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            workspaceViewModel.sendAttachment(
                context = context,
                threadId = threadId,
                senderName = senderName,
                uri = uri,
                fallbackName = "file",
            ) { ok ->
                if (!ok) onShowMessage("Could not attach file.")
            }
        }
    }

    val members = remember(thread?.membersJson) { decodeMembers(thread?.membersJson.orEmpty()) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    navigationIcon = {
                        if (showBackButton) {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("thread_back_button")) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.back),
                                )
                            }
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (thread?.isGroup == true) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                UserAvatar(
                                    name = thread?.title.orEmpty().ifBlank { "?" },
                                    avatarPath = null,
                                    size = 34.dp,
                                    presenceColor = StatusOnline,
                                )
                            }
                            Column {
                                Text(
                                    text = thread?.title ?: stringResource(R.string.chat_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (thread?.isGroup == true) {
                                        val count = members.size.coerceAtLeast(1)
                                        "$count members · Synced"
                                    } else {
                                        "Synced · attachments stay on device"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                    actions = {
                        thread?.let { current ->
                            if (onOpenShareCode != null && workspaceViewModel.isOwnerOf(current.id)) {
                                IconButton(
                                    onClick = { onOpenShareCode(current.id, current.title) },
                                    modifier = Modifier.testTag("thread_share_code_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = stringResource(R.string.share_code_action),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { workspaceViewModel.setThreadStarred(current.id, !current.isStarred) },
                            ) {
                                Icon(
                                    imageVector = if (current.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                    contentDescription = if (current.isStarred) "Unstar conversation" else "Star conversation",
                                    tint = if (current.isStarred) StatusAway else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { showInfoSheet = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Conversation details",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val activeReply = replyingTo
                val activeEdit = editingMessage
                if (activeReply != null || activeEdit != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LocalKsColors.current.surfaceSubtle)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activeEdit != null) "Editing message" else "Replying to ${activeReply?.senderName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = (activeEdit?.text ?: activeReply?.text.orEmpty())
                                    .ifBlank { activeReply?.attachmentName ?: "Attachment" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = {
                                if (activeEdit != null) {
                                    editingMessage = null
                                    inputText = ""
                                } else {
                                    replyingTo = null
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box {
                        IconButton(
                            onClick = { attachMenuExpanded = true },
                            modifier = Modifier.testTag("thread_attach_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Attach photo or file",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        DropdownMenu(
                            expanded = attachMenuExpanded,
                            onDismissRequest = { attachMenuExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Image") },
                                leadingIcon = { Icon(Icons.Outlined.Image, contentDescription = null) },
                                onClick = {
                                    attachMenuExpanded = false
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("File") },
                                leadingIcon = { Icon(Icons.Outlined.AttachFile, contentDescription = null) },
                                onClick = {
                                    attachMenuExpanded = false
                                    filePicker.launch(arrayOf("*/*"))
                                },
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(LocalKsColors.current.surfaceSubtle)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = "Write a message",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it.take(2000) },
                            maxLines = 5,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("thread_message_input"),
                        )
                    }

                    val canSend = inputText.trim().isNotEmpty()
                    IconButton(
                        enabled = canSend,
                        onClick = {
                            val trimmed = inputText.trim()
                            if (trimmed.isEmpty()) return@IconButton
                            val edit = editingMessage
                            if (edit != null) {
                                workspaceViewModel.editMessage(threadId, edit.id, trimmed)
                                editingMessage = null
                            } else {
                                val reply = replyingTo
                                workspaceViewModel.sendMessage(
                                    threadId = threadId,
                                    senderName = senderName,
                                    text = trimmed,
                                    replyToId = reply?.id,
                                    replyToPreview = reply?.let {
                                        "${it.senderName}: ${it.text.ifBlank { it.attachmentName ?: "Attachment" }.take(60)}"
                                    },
                                )
                                replyingTo = null
                            }
                            inputText = ""
                        },
                        modifier = Modifier.testTag("thread_send_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (canSend) AccentBlue else LocalKsColors.current.surfaceSubtle),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send",
                                tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                KsEmptyState(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = "No messages yet",
                    body = "Send a message or attach a photo or file. Messages sync across devices; attachments stay on this device.",
                    modifier = Modifier.widthIn(max = 380.dp),
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    TeamMessageBubble(
                        message = msg,
                        onLongPress = { actionMessage = msg },
                        onToggleReaction = { emoji ->
                            workspaceViewModel.toggleMessageReaction(msg, emoji, senderName)
                        },
                        onOpenAttachment = {
                            val path = msg.attachmentPath ?: return@TeamMessageBubble
                            if (!WorkspaceStorage.openAttachment(context, path, msg.attachmentMime)) {
                                onShowMessage("Could not open attachment.")
                            }
                        },
                    )
                }
            }
        }
    }

    val selectedMsg = actionMessage
    if (selectedMsg != null) {
        ModalBottomSheet(
            onDismissRequest = { actionMessage = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AppConfig.REACTION_EMOJIS.forEach { emoji ->
                        Surface(
                            onClick = {
                                workspaceViewModel.toggleMessageReaction(selectedMsg, emoji, senderName)
                                actionMessage = null
                            },
                            shape = CircleShape,
                            color = LocalKsColors.current.surfaceSubtle,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MessageActionRow(
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    label = "Reply",
                    onClick = {
                        editingMessage = null
                        replyingTo = selectedMsg
                        actionMessage = null
                    },
                )
                MessageActionRow(
                    icon = if (selectedMsg.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                    label = if (selectedMsg.isStarred) "Unstar message" else "Star message",
                    onClick = {
                        workspaceViewModel.setMessageStarred(selectedMsg.id, !selectedMsg.isStarred, selectedMsg.threadId)
                        actionMessage = null
                    },
                )
                if (selectedMsg.text.isNotBlank()) {
                    MessageActionRow(
                        icon = Icons.Outlined.Edit,
                        label = stringResource(R.string.edit),
                        onClick = {
                            replyingTo = null
                            editingMessage = selectedMsg
                            inputText = selectedMsg.text
                            actionMessage = null
                        },
                    )
                }
                MessageActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.delete),
                    tint = LocalKsColors.current.danger,
                    onClick = {
                        workspaceViewModel.deleteMessage(threadId, selectedMsg)
                        actionMessage = null
                    },
                )
            }
        }
    }

    val currentThread = thread
    if (showInfoSheet && currentThread != null) {
        val isOwner = workspaceViewModel.isOwnerOf(currentThread.id)
        ThreadInfoSheet(
            thread = currentThread,
            members = members,
            localUserName = senderName,
            folders = folders,
            isOwner = isOwner,
            onShareCode = if (onOpenShareCode != null && isOwner) {
                { onOpenShareCode(currentThread.id, currentThread.title) }
            } else {
                null
            },
            onDismiss = { showInfoSheet = false },
            onSelectFolder = { folderId -> workspaceViewModel.setThreadFolder(currentThread.id, folderId) },
            onUpdateMembers = { updated -> workspaceViewModel.updateThreadMembers(currentThread.id, updated) },
            onDeleteThread = {
                showInfoSheet = false
                confirmDeleteThread = true
            },
        )
    }

    if (confirmDeleteThread) {
        AlertDialog(
            onDismissRequest = { confirmDeleteThread = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.chat_delete_title)) },
            text = { Text(stringResource(R.string.chat_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteThread = false
                        workspaceViewModel.deleteThread(threadId)
                        onBack()
                    },
                ) {
                    Text(stringResource(R.string.delete), color = LocalKsColors.current.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteThread = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun TeamMessageBubble(
    message: TeamChatMessageEntity,
    onLongPress: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onOpenAttachment: () -> Unit,
) {
    val isLocal = message.isLocal
    val bubbleBg = if (isLocal) AccentBlue else MaterialTheme.colorScheme.surface
    val bubbleFg = if (isLocal) Color.White else MaterialTheme.colorScheme.onSurface
    val borderColor = if (isLocal) AccentBlue else MaterialTheme.colorScheme.outlineVariant
    val reactions = remember(message.reactionsJson) { decodeReactions(message.reactionsJson) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isLocal) Alignment.End else Alignment.Start,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isLocal) "You" else message.senderName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = MeetingFormatters.formatTimeOnly(message.timestampMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (message.isEdited) {
                Text(
                    text = "(edited)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (message.isStarred) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Starred",
                    tint = StatusAway,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(bubbleBg)
                .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                .combinedClickable(onClick = {}, onLongClick = onLongPress)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!message.replyToPreview.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isLocal) Color.White.copy(alpha = 0.16f) else LocalKsColors.current.surfaceSubtle)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = message.replyToPreview,
                        style = MaterialTheme.typography.labelSmall,
                        color = bubbleFg.copy(alpha = 0.9f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (message.isImageAttachment && !message.attachmentPath.isNullOrBlank()) {
                AsyncImage(
                    model = File(message.attachmentPath),
                    contentDescription = message.attachmentName ?: "Attached photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 220.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenAttachment),
                )
            } else if (message.hasAnyAttachment) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isLocal) Color.White.copy(alpha = 0.18f) else LocalKsColors.current.surfaceSubtle)
                        .clickable(onClick = onOpenAttachment)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = bubbleFg,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = message.attachmentName ?: "Attachment",
                        style = MaterialTheme.typography.bodySmall,
                        color = bubbleFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (message.text.isNotBlank()) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = bubbleFg,
                )
            }
        }
        if (reactions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                reactions.forEach { (emoji, users) ->
                    Surface(
                        onClick = { onToggleReaction(emoji) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = if (users.size > 1) "$emoji ${users.size}" else emoji,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThreadInfoSheet(
    thread: TeamChatThreadEntity,
    members: List<String>,
    localUserName: String,
    folders: List<TeamFolderEntity>,
    isOwner: Boolean,
    onShareCode: (() -> Unit)?,
    onDismiss: () -> Unit,
    onSelectFolder: (String?) -> Unit,
    onUpdateMembers: (List<String>) -> Unit,
    onDeleteThread: () -> Unit,
) {
    var newMember by remember { mutableStateOf("") }
    val otherMembers = remember(members, localUserName) {
        members.filterNot { it.equals(localUserName, ignoreCase = true) }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(text = thread.title, style = MaterialTheme.typography.titleLarge)

            if (folders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Folder",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FolderSelectPill("None", thread.folderId == null) { onSelectFolder(null) }
                        }
                        items(folders, key = { it.id }) { folder ->
                            FolderSelectPill(folder.name, thread.folderId == folder.id) { onSelectFolder(folder.id) }
                        }
                    }
                }
            }

            if (thread.isGroup) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Members (${otherMembers.size + 1})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("$localUserName (You)", style = MaterialTheme.typography.bodyMedium)
                    otherMembers.forEach { member ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = member,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onUpdateMembers(members.filterNot { it == member }) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove member", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newMember,
                            onValueChange = { newMember = it.take(40) },
                            placeholder = { Text("Add member name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            enabled = newMember.trim().isNotEmpty(),
                            onClick = {
                                onUpdateMembers(members + newMember.trim())
                                newMember = ""
                            },
                        ) {
                            Icon(Icons.Outlined.PersonAdd, contentDescription = "Add member", tint = AccentBlue)
                        }
                    }
                }
            }

            if (isOwner) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (onShareCode != null) {
                    MessageActionRow(
                        icon = Icons.Outlined.Key,
                        label = stringResource(R.string.share_code_action),
                        onClick = {
                            onDismiss()
                            onShareCode()
                        },
                    )
                }
                MessageActionRow(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.chat_delete_title),
                    tint = LocalKsColors.current.danger,
                    onClick = onDeleteThread,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamChatShortcutScreen(
    filter: String,
    workspaceViewModel: WorkspaceViewModel,
    onBack: () -> Unit,
    onOpenThread: (String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val threads by workspaceViewModel.threads.collectAsStateWithLifecycle()
    val starredMessages by workspaceViewModel.starredMessages.collectAsStateWithLifecycle()
    val fileMessages by workspaceViewModel.fileMessages.collectAsStateWithLifecycle()
    val folders by workspaceViewModel.folders.collectAsStateWithLifecycle()
    val bookmarks by workspaceViewModel.bookmarks.collectAsStateWithLifecycle()

    var showFolderDialog by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var selectedFolderId by rememberSaveable { mutableStateOf<String?>(null) }

    val title = when (filter) {
        "starred" -> stringResource(R.string.chat_chip_starred)
        "folders" -> stringResource(R.string.chat_chip_folders)
        "drafts" -> stringResource(R.string.chat_chip_drafts)
        "bookmarks" -> stringResource(R.string.chat_chip_bookmarks)
        "files" -> stringResource(R.string.chat_chip_files)
        else -> stringResource(R.string.chat_title)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
                    actions = {
                        if (filter == "folders") {
                            IconButton(onClick = { showFolderDialog = true }) {
                                Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New folder")
                            }
                        } else if (filter == "bookmarks") {
                            IconButton(onClick = { showBookmarkDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add bookmark")
                            }
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (filter) {
                "starred" -> {
                    val starredThreads = threads.filter { it.isStarred }
                    if (starredThreads.isEmpty() && starredMessages.isEmpty()) {
                        item {
                            KsEmptyState(
                                icon = Icons.Outlined.StarBorder,
                                title = "No starred chats yet",
                                body = "Star a conversation or long-press any message to bookmark it here.",
                            )
                        }
                    } else {
                        items(starredThreads, key = { "st_${it.id}" }) { thread ->
                            KsCard {
                                TeamChatRow(thread = thread, selected = false, onClick = { onOpenThread(thread.id) })
                            }
                        }
                        items(starredMessages, key = { "sm_${it.id}" }) { msg ->
                            KsCard(onClick = { onOpenThread(msg.threadId) }) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(msg.senderName, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                        Text(
                                            MeetingFormatters.formatCompactTimestamp(msg.timestampMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = msg.text.ifBlank { msg.attachmentName ?: "Attachment" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                "folders" -> {
                    if (folders.isEmpty()) {
                        item {
                            KsEmptyState(
                                icon = Icons.Outlined.Folder,
                                title = "No folders yet",
                                body = "Group related conversations into folders on this device.",
                                actionLabel = "New folder",
                                onAction = { showFolderDialog = true },
                            )
                        }
                    } else {
                        items(folders, key = { it.id }) { folder ->
                            val count = threads.count { it.folderId == folder.id }
                            val isSelected = selectedFolderId == folder.id
                            KsCard(
                                onClick = { selectedFolderId = if (isSelected) null else folder.id },
                                borderColor = if (isSelected) AccentBlue else MaterialTheme.colorScheme.outlineVariant,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 64.dp)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(Icons.Outlined.Folder, contentDescription = null, tint = AccentBlue)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(folder.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "$count ${if (count == 1) "conversation" else "conversations"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { workspaceViewModel.deleteFolder(folder.id) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete folder",
                                            tint = LocalKsColors.current.danger,
                                        )
                                    }
                                }
                            }
                        }
                        if (selectedFolderId != null) {
                            val inFolder = threads.filter { it.folderId == selectedFolderId }
                            items(inFolder, key = { "ft_${it.id}" }) { thread ->
                                KsCard { TeamChatRow(thread, false, onClick = { onOpenThread(thread.id) }) }
                            }
                        }
                    }
                }
                "drafts" -> {
                    val drafts = threads.filter { it.draftText.isNotBlank() }
                    if (drafts.isEmpty()) {
                        item {
                            KsEmptyState(
                                icon = Icons.Outlined.EditNote,
                                title = "No drafts",
                                body = "Unsent messages you start typing appear here automatically.",
                            )
                        }
                    } else {
                        items(drafts, key = { it.id }) { thread ->
                            KsCard { TeamChatRow(thread, false, onClick = { onOpenThread(thread.id) }) }
                        }
                    }
                }
                "bookmarks" -> {
                    if (bookmarks.isEmpty()) {
                        item {
                            KsEmptyState(
                                icon = Icons.Outlined.BookmarkBorder,
                                title = "No bookmarks yet",
                                body = "Save useful links or quick notes here for easy reference.",
                                actionLabel = "Add bookmark",
                                onAction = { showBookmarkDialog = true },
                            )
                        }
                    } else {
                        items(bookmarks, key = { it.id }) { bookmark ->
                            KsCard(
                                onClick = bookmark.threadId?.let { tid -> { onOpenThread(tid) } },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, tint = AccentBlue)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bookmark.title, style = MaterialTheme.typography.titleMedium)
                                        if (bookmark.detail.isNotBlank()) {
                                            Text(
                                                bookmark.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { workspaceViewModel.deleteBookmark(bookmark.id) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete bookmark",
                                            tint = LocalKsColors.current.danger,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                "files" -> {
                    if (fileMessages.isEmpty()) {
                        item {
                            KsEmptyState(
                                icon = Icons.Outlined.Description,
                                title = "No shared files yet",
                                body = "Images and files attached in Team Chat appear here.",
                            )
                        }
                    } else {
                        items(fileMessages, key = { it.id }) { msg ->
                            KsCard(
                                onClick = {
                                    val path = msg.attachmentPath ?: return@KsCard
                                    if (!WorkspaceStorage.openAttachment(context, path, msg.attachmentMime)) {
                                        onShowMessage("Could not open file.")
                                    }
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (msg.isImageAttachment && !msg.attachmentPath.isNullOrBlank()) {
                                        AsyncImage(
                                            model = File(msg.attachmentPath),
                                            contentDescription = msg.attachmentName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(10.dp)),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Outlined.Description, contentDescription = null, tint = AccentBlue)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            msg.attachmentName ?: "Attachment",
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            "${msg.senderName} · ${MeetingFormatters.formatCompactTimestamp(msg.timestampMillis)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

    if (showFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showFolderDialog = false },
            onCreate = {
                showFolderDialog = false
                workspaceViewModel.createFolder(it)
            },
        )
    }

    if (showBookmarkDialog) {
        var bmTitle by remember { mutableStateOf("") }
        var bmDetail by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Add bookmark") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = bmTitle,
                        onValueChange = { bmTitle = it.take(80) },
                        label = { Text("Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = bmDetail,
                        onValueChange = { bmDetail = it.take(300) },
                        label = { Text("Note or link") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = bmTitle.trim().isNotEmpty(),
                    onClick = {
                        workspaceViewModel.createBookmark(bmTitle, bmDetail)
                        showBookmarkDialog = false
                    },
                ) {
                    Text(stringResource(R.string.save), color = AccentBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
