package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.StatusAway
import com.example.util.DocBlock
import com.example.util.DocBlockType
import com.example.util.DocCodec
import com.example.viewmodel.WorkspaceViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocEditorScreen(
    docId: String,
    workspaceViewModel: WorkspaceViewModel,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenShareCode: ((String, String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val doc by remember(docId) { workspaceViewModel.observeDoc(docId) }
        .collectAsStateWithLifecycle(initialValue = null)

    var loaded by remember(docId) { mutableStateOf(false) }
    var title by remember(docId) { mutableStateOf("") }
    var blocks by remember(docId) { mutableStateOf(listOf(DocBlock())) }
    var focusedBlockId by remember(docId) { mutableStateOf<String?>(null) }
    var saveStatus by remember(docId) { mutableStateOf("Saved") }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(doc?.id) {
        val current = doc ?: return@LaunchedEffect
        if (!loaded) {
            title = if (current.title == "Untitled document") "" else current.title
            blocks = DocCodec.decode(current.blocksJson)
            focusedBlockId = blocks.firstOrNull()?.id
            loaded = true
        }
    }

    LaunchedEffect(loaded, title, blocks) {
        val current = doc ?: return@LaunchedEffect
        if (!loaded) return@LaunchedEffect
        saveStatus = "Saving…"
        delay(350L)
        workspaceViewModel.saveDoc(current, title, blocks)
        saveStatus = "Saved"
    }

    DisposableEffect(docId) {
        onDispose {
            val current = doc
            if (loaded && current != null) {
                workspaceViewModel.saveDoc(current, title, blocks)
            }
        }
    }

    val activeBlock = blocks.firstOrNull { it.id == focusedBlockId } ?: blocks.lastOrNull()

    fun updateActiveBlock(transform: (DocBlock) -> DocBlock) {
        val targetId = activeBlock?.id ?: return
        blocks = blocks.map { if (it.id == targetId) transform(it) else it }
    }

    fun toggleBlockType(type: DocBlockType) {
        updateActiveBlock { block ->
            block.copy(type = if (block.type == type) DocBlockType.PARAGRAPH else type)
        }
    }

    fun appendBlock(type: DocBlockType = DocBlockType.PARAGRAPH) {
        val created = DocBlock(type = type)
        blocks = blocks + created
        focusedBlockId = created.id
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("doc_editor_back")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    title = {
                        Text(
                            text = saveStatus,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    actions = {
                        doc?.let { current ->
                            val isOwner = workspaceViewModel.isOwnerOf(current.id)
                            if (onOpenShareCode != null && isOwner) {
                                IconButton(
                                    onClick = {
                                        onOpenShareCode(current.id, title.trim().ifBlank { current.title })
                                    },
                                    modifier = Modifier.testTag("doc_editor_share_code"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = stringResource(R.string.share_code_action),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            IconButton(onClick = { workspaceViewModel.setDocStarred(current.id, !current.isStarred) }) {
                                Icon(
                                    imageVector = if (current.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                    contentDescription = if (current.isStarred) "Unstar" else "Star",
                                    tint = if (current.isStarred) StatusAway else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        text = { Text("Export as text") },
                                        leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            val plain = DocCodec.toPlainText(title, blocks)
                                            workspaceViewModel.exportTextFile(context, title.ifBlank { "document" }, plain) { ok ->
                                                if (!ok) onShowMessage("Could not export document.")
                                            }
                                        },
                                    )
                                    if (isOwner) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.delete), color = LocalKsColors.current.danger) },
                                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = LocalKsColors.current.danger) },
                                            onClick = {
                                                menuExpanded = false
                                                loaded = false
                                                workspaceViewModel.deleteDoc(current.id)
                                                onBack()
                                            },
                                        )
                                    }
                                }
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FormatTextChip("H1", activeBlock?.type == DocBlockType.H1) { toggleBlockType(DocBlockType.H1) }
                    FormatTextChip("H2", activeBlock?.type == DocBlockType.H2) { toggleBlockType(DocBlockType.H2) }
                    FormatIconChip(Icons.Rounded.FormatBold, "Bold", activeBlock?.bold == true) {
                        updateActiveBlock { it.copy(bold = !it.bold) }
                    }
                    FormatIconChip(Icons.Rounded.FormatItalic, "Italic", activeBlock?.italic == true) {
                        updateActiveBlock { it.copy(italic = !it.italic) }
                    }
                    FormatIconChip(
                        Icons.AutoMirrored.Rounded.FormatListBulleted,
                        "Bullet list",
                        activeBlock?.type == DocBlockType.BULLET,
                    ) { toggleBlockType(DocBlockType.BULLET) }
                    FormatIconChip(
                        Icons.Rounded.FormatListNumbered,
                        "Numbered list",
                        activeBlock?.type == DocBlockType.NUMBERED,
                    ) { toggleBlockType(DocBlockType.NUMBERED) }
                    FormatIconChip(
                        Icons.Outlined.CheckBox,
                        "Checklist",
                        activeBlock?.type == DocBlockType.CHECKLIST,
                    ) { toggleBlockType(DocBlockType.CHECKLIST) }
                    FormatIconChip(Icons.Rounded.Add, "Add block", false) {
                        appendBlock(
                            when (activeBlock?.type) {
                                DocBlockType.BULLET, DocBlockType.NUMBERED, DocBlockType.CHECKLIST -> activeBlock.type
                                else -> DocBlockType.PARAGRAPH
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "title") {
                    Box(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        if (title.isEmpty()) {
                            Text(
                                text = "Untitled document",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                        BasicTextField(
                            value = title,
                            onValueChange = { title = it.replace("\n", "").take(100) },
                            textStyle = MaterialTheme.typography.headlineLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(AccentBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doc_editor_title"),
                        )
                    }
                }

                itemsIndexed(blocks, key = { _, b -> b.id }) { index, block ->
                    val numberedOrdinal = remember(blocks, index) {
                        var count = 0
                        for (i in index downTo 0) {
                            if (blocks[i].type == DocBlockType.NUMBERED) count++ else break
                        }
                        count
                    }
                    val fontSize = when (block.type) {
                        DocBlockType.H1 -> 22.sp
                        DocBlockType.H2 -> 18.sp
                        else -> 15.sp
                    }
                    val weight = when {
                        block.type == DocBlockType.H1 || block.type == DocBlockType.H2 -> FontWeight.SemiBold
                        block.bold -> FontWeight.Bold
                        else -> FontWeight.Normal
                    }
                    val style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = fontSize,
                        lineHeight = (fontSize.value * 1.4f).sp,
                        fontWeight = weight,
                        fontStyle = if (block.italic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = if (block.type == DocBlockType.CHECKLIST && block.checked) {
                            TextDecoration.LineThrough
                        } else {
                            TextDecoration.None
                        },
                        color = if (block.type == DocBlockType.CHECKLIST && block.checked) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when (block.type) {
                            DocBlockType.BULLET -> {
                                Text(
                                    text = "•",
                                    style = style,
                                    color = AccentBlue,
                                    modifier = Modifier.padding(end = 10.dp),
                                )
                            }
                            DocBlockType.NUMBERED -> {
                                Text(
                                    text = "$numberedOrdinal.",
                                    style = style,
                                    color = AccentBlue,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            }
                            DocBlockType.CHECKLIST -> {
                                Checkbox(
                                    checked = block.checked,
                                    onCheckedChange = { checked ->
                                        blocks = blocks.map { if (it.id == block.id) it.copy(checked = checked) else it }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = AccentBlue),
                                    modifier = Modifier.size(40.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            else -> Unit
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 4.dp),
                        ) {
                            if (block.text.isEmpty() && (index == 0 || focusedBlockId == block.id)) {
                                Text(
                                    text = when (block.type) {
                                        DocBlockType.H1 -> "Heading 1"
                                        DocBlockType.H2 -> "Heading 2"
                                        DocBlockType.CHECKLIST -> "To-do item"
                                        DocBlockType.BULLET, DocBlockType.NUMBERED -> "List item"
                                        DocBlockType.PARAGRAPH -> "Start writing…"
                                    },
                                    style = style,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                )
                            }
                            BasicTextField(
                                value = block.text,
                                onValueChange = { incoming ->
                                    if (incoming.contains('\n')) {
                                        val parts = incoming.split('\n', limit = 2)
                                        val before = parts[0]
                                        val after = parts.getOrElse(1) { "" }
                                        val mutable = blocks.toMutableList()
                                        if (before.isEmpty() && block.type != DocBlockType.PARAGRAPH && block.type != DocBlockType.H1 && block.type != DocBlockType.H2) {
                                            mutable[index] = block.copy(type = DocBlockType.PARAGRAPH, text = "")
                                        } else {
                                            mutable[index] = block.copy(text = before)
                                            val nextType = when (block.type) {
                                                DocBlockType.BULLET, DocBlockType.NUMBERED, DocBlockType.CHECKLIST -> block.type
                                                else -> DocBlockType.PARAGRAPH
                                            }
                                            val newBlock = DocBlock(type = nextType, text = after)
                                            mutable.add(index + 1, newBlock)
                                            focusedBlockId = newBlock.id
                                        }
                                        blocks = mutable
                                    } else {
                                        blocks = blocks.map { if (it.id == block.id) it.copy(text = incoming) else it }
                                    }
                                },
                                textStyle = style,
                                cursorBrush = SolidColor(AccentBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { if (it.isFocused) focusedBlockId = block.id },
                            )
                        }

                        if (blocks.size > 1 && focusedBlockId == block.id) {
                            IconButton(
                                onClick = {
                                    val mutable = blocks.toMutableList()
                                    mutable.removeAt(index)
                                    blocks = mutable
                                    focusedBlockId = mutable.getOrNull((index - 1).coerceAtLeast(0))?.id
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove line",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                item(key = "bottom_space") {
                    Spacer(modifier = Modifier.height(120.dp))
                }
            }
        }
    }
}

@Composable
private fun FormatTextChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (active) BorderStroke(1.dp, AccentBlue) else null,
        modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) AccentBlue else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun FormatIconChip(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (active) BorderStroke(1.dp, AccentBlue) else null,
        modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) AccentBlue else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
