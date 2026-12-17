package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.cloud.InviteTargetType
import com.example.data.WhiteboardEntity
import com.example.data.WorkspaceDocEntity
import com.example.ui.components.KsCard
import com.example.ui.components.KsEmptyState
import com.example.ui.components.KsSegmentedControl
import com.example.ui.components.SeemeTopBar
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.StatusAway
import com.example.util.MeetingFormatters
import com.example.viewmodel.WorkspaceViewModel
import java.io.File

private enum class DocSort { RECENT, NAME }
private enum class WhiteboardFilter { HISTORY, SHARED, STARRED }

@Composable
fun DocsHubScreen(
    initialSegment: Int,
    ownerName: String,
    workspaceViewModel: WorkspaceViewModel,
    onOpenDoc: (String) -> Unit,
    onOpenWhiteboard: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenShareCode: ((InviteTargetType, String, String) -> Unit)? = null,
    onOpenJoinByCode: (() -> Unit)? = null,
) {
    val docs by workspaceViewModel.docs.collectAsStateWithLifecycle()
    val whiteboards by workspaceViewModel.whiteboards.collectAsStateWithLifecycle()

    var segment by rememberSaveable { mutableIntStateOf(initialSegment.coerceIn(0, 1)) }
    LaunchedEffect(initialSegment) {
        if (initialSegment in 0..1) segment = initialSegment
    }

    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var docSort by rememberSaveable { mutableStateOf(DocSort.RECENT) }
    var wbFilter by rememberSaveable { mutableStateOf(WhiteboardFilter.HISTORY) }

    var renameTarget by remember { mutableStateOf<Triple<Boolean, String, String>?>(null) } // (isDoc, id, currentTitle)
    var deleteDocTarget by remember { mutableStateOf<WorkspaceDocEntity?>(null) }
    var deleteWbTarget by remember { mutableStateOf<WhiteboardEntity?>(null) }

    val q = searchQuery.trim()
    val visibleDocs = remember(docs, q, docSort) {
        val filtered = if (q.isEmpty()) docs else docs.filter {
            it.title.contains(q, ignoreCase = true) || it.previewText.contains(q, ignoreCase = true)
        }
        when (docSort) {
            DocSort.RECENT -> filtered.sortedByDescending { it.updatedAtMillis }
            DocSort.NAME -> filtered.sortedBy { it.title.lowercase() }
        }
    }

    val visibleBoards = remember(whiteboards, q, wbFilter) {
        val byFilter = when (wbFilter) {
            WhiteboardFilter.HISTORY -> whiteboards
            WhiteboardFilter.SHARED -> whiteboards.filter { it.isSharedWithMe }
            WhiteboardFilter.STARRED -> whiteboards.filter { it.isStarred }
        }
        if (q.isEmpty()) byFilter else byFilter.filter {
            it.title.contains(q, ignoreCase = true) || it.ownerName.contains(q, ignoreCase = true)
        }
    }

    fun createNewDoc() {
        workspaceViewModel.createDoc(ownerName = ownerName.ifBlank { "You" }) { id ->
            onOpenDoc(id)
        }
    }

    fun createNewWhiteboard() {
        workspaceViewModel.createWhiteboard(ownerName = ownerName.ifBlank { "You" }) { id ->
            onOpenWhiteboard(id)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        SeemeTopBar(
            title = if (segment == 0) {
                stringResource(R.string.docs_segment_docs)
            } else {
                stringResource(R.string.docs_segment_whiteboards)
            },
            searchQuery = searchQuery,
            searchActive = searchActive,
            searchPlaceholder = if (segment == 0) "Search docs" else "Search whiteboards",
            onSearchActiveChange = { searchActive = it },
            onSearchQueryChange = { searchQuery = it },
            action = {
                if (onOpenJoinByCode != null) {
                    IconButton(
                        onClick = onOpenJoinByCode,
                        modifier = Modifier.testTag("docs_hub_join_code"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = stringResource(R.string.join_code_action),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                IconButton(
                    onClick = { if (segment == 0) createNewDoc() else createNewWhiteboard() },
                    modifier = Modifier.testTag("docs_hub_create_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (segment == 0) {
                            stringResource(R.string.docs_new_doc)
                        } else {
                            stringResource(R.string.docs_new_whiteboard)
                        },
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
                    .widthIn(max = 800.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "segment") {
                    KsSegmentedControl(
                        options = listOf(
                            stringResource(R.string.docs_segment_docs),
                            stringResource(R.string.docs_segment_whiteboards),
                        ),
                        selectedIndex = segment,
                        onSelect = { segment = it },
                        modifier = Modifier.testTag("docs_segment_control"),
                    )
                }

                if (segment == 0) {
                    item(key = "doc_sort") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HubFilterChip(
                                label = stringResource(R.string.docs_sort_recent),
                                selected = docSort == DocSort.RECENT,
                                onClick = { docSort = DocSort.RECENT },
                            )
                            HubFilterChip(
                                label = stringResource(R.string.docs_sort_name),
                                selected = docSort == DocSort.NAME,
                                onClick = { docSort = DocSort.NAME },
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "${visibleDocs.size} ${if (visibleDocs.size == 1) "doc" else "docs"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (visibleDocs.isEmpty()) {
                        item(key = "docs_empty") {
                            KsEmptyState(
                                icon = Icons.Outlined.Description,
                                title = if (q.isNotEmpty()) "No matching documents" else stringResource(R.string.docs_empty_title),
                                body = if (q.isNotEmpty()) "Try another search term." else stringResource(R.string.docs_empty_body),
                                actionLabel = if (q.isEmpty()) stringResource(R.string.docs_new_doc) else null,
                                onAction = if (q.isEmpty()) ({ createNewDoc() }) else null,
                            )
                        }
                    } else {
                        item(key = "docs_list") {
                            KsCard(modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    visibleDocs.forEachIndexed { index, doc ->
                                        val isOwner = workspaceViewModel.isOwnerOf(doc.id)
                                        DocListRow(
                                            doc = doc,
                                            onClick = { onOpenDoc(doc.id) },
                                            onToggleStar = { workspaceViewModel.setDocStarred(doc.id, !doc.isStarred) },
                                            onRename = { renameTarget = Triple(true, doc.id, doc.title) },
                                            onDuplicate = {
                                                workspaceViewModel.duplicateDoc(doc.id)
                                                onShowMessage("Document duplicated")
                                            },
                                            onDelete = { deleteDocTarget = doc },
                                            onShareCode = if (onOpenShareCode != null && isOwner) {
                                                { onOpenShareCode(InviteTargetType.DOC, doc.id, doc.title) }
                                            } else {
                                                null
                                            },
                                            canDelete = isOwner,
                                        )
                                        if (index < visibleDocs.lastIndex) {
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
                } else {
                    item(key = "wb_filters") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                HubFilterChip(
                                    label = stringResource(R.string.wb_filter_history),
                                    selected = wbFilter == WhiteboardFilter.HISTORY,
                                    onClick = { wbFilter = WhiteboardFilter.HISTORY },
                                    modifier = Modifier.testTag("wb_filter_history"),
                                )
                            }
                            item {
                                HubFilterChip(
                                    label = stringResource(R.string.wb_filter_shared),
                                    selected = wbFilter == WhiteboardFilter.SHARED,
                                    onClick = { wbFilter = WhiteboardFilter.SHARED },
                                    modifier = Modifier.testTag("wb_filter_shared"),
                                )
                            }
                            item {
                                HubFilterChip(
                                    label = stringResource(R.string.wb_filter_starred),
                                    selected = wbFilter == WhiteboardFilter.STARRED,
                                    onClick = { wbFilter = WhiteboardFilter.STARRED },
                                    modifier = Modifier.testTag("wb_filter_starred"),
                                )
                            }
                        }
                    }

                    if (visibleBoards.isEmpty()) {
                        item(key = "wb_empty") {
                            val (icon, title, body, cta) = when {
                                q.isNotEmpty() -> Quad(Icons.Outlined.Draw, "No matching whiteboards", "Try another search term.", null)
                                wbFilter == WhiteboardFilter.SHARED -> Quad(
                                    Icons.Outlined.Group,
                                    stringResource(R.string.wb_empty_shared_title),
                                    stringResource(R.string.wb_empty_shared_body),
                                    null,
                                )
                                wbFilter == WhiteboardFilter.STARRED -> Quad(
                                    Icons.Outlined.StarBorder,
                                    stringResource(R.string.wb_empty_starred_title),
                                    stringResource(R.string.wb_empty_starred_body),
                                    null,
                                )
                                else -> Quad(
                                    Icons.Outlined.Draw,
                                    stringResource(R.string.wb_empty_title),
                                    stringResource(R.string.wb_empty_body),
                                    stringResource(R.string.docs_new_whiteboard),
                                )
                            }
                            KsEmptyState(
                                icon = icon,
                                title = title,
                                body = body,
                                actionLabel = cta,
                                onAction = if (cta != null) ({ createNewWhiteboard() }) else null,
                            )
                        }
                    } else {
                        item(key = "wb_list") {
                            KsCard(modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    visibleBoards.forEachIndexed { index, board ->
                                        val isOwner = workspaceViewModel.isOwnerOf(board.id)
                                        WhiteboardListRow(
                                            board = board,
                                            onClick = { onOpenWhiteboard(board.id) },
                                            onToggleStar = { workspaceViewModel.setWhiteboardStarred(board.id, !board.isStarred) },
                                            onRename = { renameTarget = Triple(false, board.id, board.title) },
                                            onDuplicate = {
                                                workspaceViewModel.duplicateWhiteboard(board.id)
                                                onShowMessage("Whiteboard duplicated")
                                            },
                                            onDelete = { deleteWbTarget = board },
                                            onShareCode = if (onOpenShareCode != null && isOwner) {
                                                { onOpenShareCode(InviteTargetType.WHITEBOARD, board.id, board.title) }
                                            } else {
                                                null
                                            },
                                            canDelete = isOwner,
                                        )
                                        if (index < visibleBoards.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                                modifier = Modifier.padding(start = 84.dp),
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
    }

    renameTarget?.let { (isDoc, id, currentTitle) ->
        var draft by remember(id) { mutableStateOf(currentTitle) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.rename)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(100) },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.trim().isNotEmpty(),
                    onClick = {
                        if (isDoc) workspaceViewModel.renameDoc(id, draft) else workspaceViewModel.renameWhiteboard(id, draft)
                        renameTarget = null
                    },
                ) {
                    Text(stringResource(R.string.save), color = AccentBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    deleteDocTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteDocTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete document?") },
            text = { Text("\"${target.title}\" will be permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        workspaceViewModel.deleteDoc(target.id)
                        deleteDocTarget = null
                    },
                ) { Text(stringResource(R.string.delete), color = LocalKsColors.current.danger) }
            },
            dismissButton = {
                TextButton(onClick = { deleteDocTarget = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    deleteWbTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteWbTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete whiteboard?") },
            text = { Text("\"${target.title}\" will be permanently removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        workspaceViewModel.deleteWhiteboard(target)
                        deleteWbTarget = null
                    },
                ) { Text(stringResource(R.string.delete), color = LocalKsColors.current.danger) }
            },
            dismissButton = {
                TextButton(onClick = { deleteWbTarget = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun HubFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) AccentBlue else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DocListRow(
    doc: WorkspaceDocEntity,
    onClick: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onShareCode: (() -> Unit)? = null,
    canDelete: Boolean = true,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .testTag("doc_row_${doc.id}"),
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
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = doc.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (doc.previewText.isNotBlank()) {
                Text(
                    text = doc.previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "Modified ${MeetingFormatters.formatShortDate(doc.updatedAtMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onToggleStar) {
            Icon(
                imageVector = if (doc.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                contentDescription = if (doc.isStarred) "Unstar" else "Star",
                tint = if (doc.isStarred) StatusAway else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.rename)) },
                    leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.duplicate)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onDuplicate()
                    },
                )
                if (onShareCode != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share_code_action)) },
                        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onShareCode()
                        },
                    )
                }
                if (canDelete) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete), color = LocalKsColors.current.danger) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = LocalKsColors.current.danger) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WhiteboardListRow(
    board: WhiteboardEntity,
    onClick: () -> Unit,
    onToggleStar: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onShareCode: (() -> Unit)? = null,
    canDelete: Boolean = true,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val hasThumb = !board.thumbnailPath.isNullOrBlank() && File(board.thumbnailPath).exists()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .testTag("wb_row_${board.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .width(58.dp)
                .height(46.dp),
        ) {
            if (hasThumb) {
                AsyncImage(
                    model = File(board.thumbnailPath!!),
                    contentDescription = "${board.title} thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Draw,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = board.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = board.ownerName.ifBlank { "You" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = "Modified ${MeetingFormatters.formatShortDate(board.updatedAtMillis)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onToggleStar) {
            Icon(
                imageVector = if (board.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                contentDescription = if (board.isStarred) "Unstar" else "Star",
                tint = if (board.isStarred) StatusAway else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.rename)) },
                    leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.duplicate)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onDuplicate()
                    },
                )
                if (onShareCode != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share_code_action)) },
                        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onShareCode()
                        },
                    )
                }
                if (canDelete) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete), color = LocalKsColors.current.danger) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = LocalKsColors.current.danger) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}
