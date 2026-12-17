package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.LocalKsColors
import com.example.ui.theme.StatusAway
import com.example.ui.theme.WhiteboardInkColors
import com.example.ui.theme.WhiteboardStickyColors
import com.example.util.WbPoint
import com.example.util.WbShape
import com.example.util.WbSticky
import com.example.util.WbStroke
import com.example.util.WbTextItem
import com.example.util.WbTool
import com.example.util.WhiteboardCodec
import com.example.util.WhiteboardDocument
import com.example.viewmodel.WorkspaceViewModel
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val STICKY_W = 220f
private const val STICKY_H = 170f

@Composable
fun WhiteboardEditorScreen(
    whiteboardId: String,
    workspaceViewModel: WorkspaceViewModel,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    onShareCode: ((String, String) -> Unit)? = null,
) {
    WhiteboardEditorContent(
        whiteboardId = whiteboardId,
        workspaceViewModel = workspaceViewModel,
        isModal = false,
        onClose = onBack,
        onShowMessage = onShowMessage,
        onShareCode = onShareCode,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhiteboardEditorContent(
    whiteboardId: String,
    workspaceViewModel: WorkspaceViewModel,
    isModal: Boolean,
    onClose: () -> Unit,
    onShowMessage: (String) -> Unit,
    onShareCode: ((String, String) -> Unit)? = null,
    isLiveMeeting: Boolean = false,
    isHost: Boolean = false,
    isLiveShared: Boolean = false,
    editableByAll: Boolean = false,
    remoteDocument: WhiteboardDocument? = null,
    remoteVersion: Long = 0L,
    onToggleShare: ((Boolean, WhiteboardDocument) -> Unit)? = null,
    onToggleEditableByAll: ((Boolean) -> Unit)? = null,
    onLocalDocumentCommitted: ((WhiteboardDocument) -> Unit)? = null,
) {
    val context = LocalContext.current
    val board by remember(whiteboardId) { workspaceViewModel.observeWhiteboard(whiteboardId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val isReadOnly = isLiveShared && !isHost && !editableByAll

    var loaded by remember(whiteboardId) { mutableStateOf(false) }
    var lastAppliedRemoteVersion by remember(whiteboardId) { mutableLongStateOf(0L) }
    var title by remember(whiteboardId) { mutableStateOf("Untitled whiteboard") }
    var document by remember(whiteboardId) { mutableStateOf(WhiteboardDocument()) }
    var undoStack by remember(whiteboardId) { mutableStateOf<List<WhiteboardDocument>>(emptyList()) }
    var redoStack by remember(whiteboardId) { mutableStateOf<List<WhiteboardDocument>>(emptyList()) }
    var saveStatus by remember(whiteboardId) { mutableStateOf("Saved") }

    var activeTool by remember { mutableStateOf(WbTool.PEN) }
    var activeColor by remember { mutableStateOf(WhiteboardInkColors.first()) }
    var strokeWidth by remember { mutableFloatStateOf(6f) }
    var shapesMenuExpanded by remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    var inProgressStroke by remember { mutableStateOf<WbStroke?>(null) }
    var inProgressShape by remember { mutableStateOf<WbShape?>(null) }

    var pendingStickyPos by remember { mutableStateOf<Offset?>(null) }
    var pendingTextPos by remember { mutableStateOf<Offset?>(null) }
    var editingSticky by remember { mutableStateOf<WbSticky?>(null) }
    var editingText by remember { mutableStateOf<WbTextItem?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val textMeasurer = rememberTextMeasurer()

    LaunchedEffect(board?.id) {
        val current = board ?: return@LaunchedEffect
        if (!loaded) {
            title = current.title
            document = WhiteboardCodec.decode(current.canvasJson)
            loaded = true
        } else if (title == "Untitled whiteboard" && current.title.isNotBlank()) {
            title = current.title
        }
    }

    LaunchedEffect(remoteVersion) {
        if (remoteDocument != null && remoteVersion > lastAppliedRemoteVersion) {
            lastAppliedRemoteVersion = remoteVersion
            document = remoteDocument
            inProgressStroke = null
            inProgressShape = null
            loaded = true
        }
    }

    LaunchedEffect(isReadOnly) {
        if (isReadOnly) {
            activeTool = WbTool.PAN
            inProgressStroke = null
            inProgressShape = null
        }
    }

    LaunchedEffect(loaded, title, document) {
        val current = board ?: return@LaunchedEffect
        if (!loaded) return@LaunchedEffect
        saveStatus = "Saving…"
        delay(600L)
        workspaceViewModel.saveWhiteboardWithThumbnail(context, current, title, document) {
            saveStatus = "Saved"
        }
    }

    DisposableEffect(whiteboardId) {
        onDispose {
            val current = board
            if (loaded && current != null) {
                workspaceViewModel.saveWhiteboardWithThumbnail(context, current, title, document)
            }
        }
    }

    fun commitDocument(next: WhiteboardDocument) {
        if (isReadOnly) return
        undoStack = (undoStack + document).takeLast(40)
        redoStack = emptyList()
        document = next
        onLocalDocumentCommitted?.invoke(next)
    }

    fun undo() {
        if (isReadOnly) return
        val prev = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        redoStack = (redoStack + document).takeLast(40)
        document = prev
        onLocalDocumentCommitted?.invoke(prev)
    }

    fun redo() {
        if (isReadOnly) return
        val next = redoStack.lastOrNull() ?: return
        redoStack = redoStack.dropLast(1)
        undoStack = (undoStack + document).takeLast(40)
        document = next
        onLocalDocumentCommitted?.invoke(next)
    }

    Scaffold(
        containerColor = Color.White,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    navigationIcon = {
                        IconButton(onClick = onClose, modifier = Modifier.testTag("wb_close_button")) {
                            Icon(
                                imageVector = if (isModal) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(if (isModal) R.string.close else R.string.back),
                            )
                        }
                    },
                    title = {
                        Column(
                            modifier = Modifier.clickable(enabled = !isReadOnly) {
                                showRenameDialog = true
                            },
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = saveStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        if (!isReadOnly) {
                            IconButton(enabled = undoStack.isNotEmpty(), onClick = { undo() }) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                            }
                            IconButton(enabled = redoStack.isNotEmpty(), onClick = { redo() }) {
                                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                            }
                        }
                        if (!isModal && onShareCode != null && workspaceViewModel.isOwnerOf(whiteboardId)) {
                            IconButton(
                                onClick = { onShareCode(whiteboardId, title) },
                                modifier = Modifier.testTag("wb_share_code_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.share_code_action),
                                )
                            }
                        }
                        board?.let { current ->
                            IconButton(onClick = { workspaceViewModel.setWhiteboardStarred(current.id, !current.isStarred) }) {
                                Icon(
                                    imageVector = if (current.isStarred) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                    contentDescription = if (current.isStarred) "Unstar" else "Star",
                                    tint = if (current.isStarred) StatusAway else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                workspaceViewModel.exportWhiteboardPng(context, title, document) { ok ->
                                    if (!ok) onShowMessage("Could not export PNG.")
                                }
                            },
                            modifier = Modifier.testTag("wb_export_png"),
                        ) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = stringResource(R.string.wb_export_png))
                        }
                    },
                )
                if (isLiveMeeting && isHost && onToggleShare != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.meeting_wb_share_toggle),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Switch(
                                checked = isLiveShared,
                                onCheckedChange = { onToggleShare(it, document) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = AccentBlue,
                                ),
                                modifier = Modifier.testTag("wb_share_class_switch"),
                            )
                        }
                        if (isLiveShared && onToggleEditableByAll != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.meeting_wb_editable_toggle),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Switch(
                                    checked = editableByAll,
                                    onCheckedChange = onToggleEditableByAll,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = AccentBlue,
                                    ),
                                    modifier = Modifier.testTag("wb_editable_all_switch"),
                                )
                            }
                        }
                    }
                } else if (isReadOnly) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LocalKsColors.current.surfaceSubtle)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.meeting_wb_view_only),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (isLiveShared && !isHost && editableByAll) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.meeting_wb_shared_edit),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            if (!isReadOnly) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding(),
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                // Color & stroke width row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WhiteboardInkColors.forEach { color ->
                        val selected = activeColor == color
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) AccentBlue else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable { activeColor = color },
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    listOf(4f to "S", 8f to "M", 14f to "L").forEach { (w, label) ->
                        val selected = strokeWidth == w
                        Surface(
                            onClick = { strokeWidth = w },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else LocalKsColors.current.surfaceSubtle,
                            border = BorderStroke(1.dp, if (selected) AccentBlue else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) AccentBlue else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                // Tool dock
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WbToolButton(Icons.Outlined.Brush, "Pen", activeTool == WbTool.PEN) { activeTool = WbTool.PEN }
                    WbToolButton(Icons.Outlined.BorderColor, "Highlighter", activeTool == WbTool.HIGHLIGHTER) {
                        activeTool = WbTool.HIGHLIGHTER
                    }
                    WbToolButton(Icons.Outlined.AutoFixNormal, "Eraser", activeTool == WbTool.ERASER) {
                        activeTool = WbTool.ERASER
                    }
                    Box {
                        val isShape = activeTool in listOf(WbTool.RECT, WbTool.CIRCLE, WbTool.LINE, WbTool.ARROW)
                        WbToolButton(Icons.Outlined.Category, "Shapes", isShape) { shapesMenuExpanded = true }
                        DropdownMenu(
                            expanded = shapesMenuExpanded,
                            onDismissRequest = { shapesMenuExpanded = false },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rectangle") },
                                leadingIcon = { Icon(Icons.Outlined.CropSquare, contentDescription = null) },
                                onClick = {
                                    activeTool = WbTool.RECT
                                    shapesMenuExpanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Circle") },
                                leadingIcon = { Icon(Icons.Outlined.Circle, contentDescription = null) },
                                onClick = {
                                    activeTool = WbTool.CIRCLE
                                    shapesMenuExpanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Line") },
                                leadingIcon = { Icon(Icons.Rounded.HorizontalRule, contentDescription = null) },
                                onClick = {
                                    activeTool = WbTool.LINE
                                    shapesMenuExpanded = false
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Arrow") },
                                leadingIcon = { Icon(Icons.Rounded.ArrowOutward, contentDescription = null) },
                                onClick = {
                                    activeTool = WbTool.ARROW
                                    shapesMenuExpanded = false
                                },
                            )
                        }
                    }
                    WbToolButton(Icons.Outlined.StickyNote2, "Sticky note", activeTool == WbTool.STICKY) {
                        activeTool = WbTool.STICKY
                    }
                    WbToolButton(Icons.Outlined.TextFields, "Text", activeTool == WbTool.TEXT) {
                        activeTool = WbTool.TEXT
                    }
                    WbToolButton(Icons.Outlined.OpenWith, "Pan & zoom", activeTool == WbTool.PAN) {
                        activeTool = WbTool.PAN
                    }
                }
            }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.White)
                .clipToBounds(),
        ) {
            val effectiveTool = if (isReadOnly) WbTool.PAN else activeTool
            val canvasModifier = Modifier
                .fillMaxSize()
                .pointerInput(effectiveTool, activeColor, strokeWidth, scale, panOffset, document, isReadOnly) {
                    fun toWorld(screen: Offset): Offset = (screen - panOffset) / scale
                    when (effectiveTool) {
                        WbTool.PAN -> {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(0.4f, 3.5f)
                                val factor = newScale / scale
                                panOffset = (panOffset - centroid) * factor + centroid + pan
                                scale = newScale
                            }
                        }
                        WbTool.PEN, WbTool.HIGHLIGHTER, WbTool.ERASER -> {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val w = toWorld(start)
                                    val width = when (activeTool) {
                                        WbTool.HIGHLIGHTER -> strokeWidth * 3.2f
                                        WbTool.ERASER -> strokeWidth * 3.8f
                                        else -> strokeWidth
                                    }
                                    inProgressStroke = WbStroke(
                                        tool = activeTool,
                                        colorArgb = activeColor.toArgb().toLong(),
                                        strokeWidth = width,
                                        points = listOf(WbPoint(w.x, w.y)),
                                    )
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val w = toWorld(change.position)
                                    val current = inProgressStroke ?: return@detectDragGestures
                                    inProgressStroke = current.copy(points = current.points + WbPoint(w.x, w.y))
                                },
                                onDragEnd = {
                                    inProgressStroke?.let { finished ->
                                        commitDocument(document.copy(strokes = document.strokes + finished))
                                    }
                                    inProgressStroke = null
                                },
                                onDragCancel = { inProgressStroke = null },
                            )
                        }
                        WbTool.RECT, WbTool.CIRCLE, WbTool.LINE, WbTool.ARROW -> {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val w = toWorld(start)
                                    inProgressShape = WbShape(
                                        tool = activeTool,
                                        colorArgb = activeColor.toArgb().toLong(),
                                        strokeWidth = strokeWidth,
                                        startX = w.x,
                                        startY = w.y,
                                        endX = w.x,
                                        endY = w.y,
                                    )
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val w = toWorld(change.position)
                                    val current = inProgressShape ?: return@detectDragGestures
                                    inProgressShape = current.copy(endX = w.x, endY = w.y)
                                },
                                onDragEnd = {
                                    inProgressShape?.let { finished ->
                                        commitDocument(document.copy(shapes = document.shapes + finished))
                                    }
                                    inProgressShape = null
                                },
                                onDragCancel = { inProgressShape = null },
                            )
                        }
                        WbTool.STICKY -> {
                            detectTapGestures { tap ->
                                val w = toWorld(tap)
                                val hit = document.stickies.lastOrNull { s ->
                                    w.x in s.x..(s.x + STICKY_W) && w.y in s.y..(s.y + STICKY_H)
                                }
                                if (hit != null) editingSticky = hit else pendingStickyPos = w
                            }
                        }
                        WbTool.TEXT -> {
                            detectTapGestures { tap ->
                                val w = toWorld(tap)
                                val hit = document.texts.lastOrNull { t ->
                                    w.x in (t.x - 12f)..(t.x + max(140f, t.text.length * 16f)) &&
                                        w.y in (t.y - 36f)..(t.y + 24f)
                                }
                                if (hit != null) editingText = hit else pendingTextPos = w
                            }
                        }
                    }
                }

            Canvas(modifier = canvasModifier.testTag("wb_canvas")) {
                // Subtle dot grid on white surface
                drawDotGrid(scale = scale, offset = panOffset)
                withTransform({
                    translate(panOffset.x, panOffset.y)
                    scale(scale, scale, Offset.Zero)
                }) {
                    document.strokes.forEach { drawStroke(it) }
                    inProgressStroke?.let { drawStroke(it) }
                    document.shapes.forEach { drawShape(it) }
                    inProgressShape?.let { drawShape(it) }
                    document.stickies.forEach { drawSticky(it, textMeasurer) }
                    document.texts.forEach { drawTextItem(it, textMeasurer) }
                }
            }

            if (document.isEmpty && inProgressStroke == null && inProgressShape == null) {
                Text(
                    text = when (activeTool) {
                        WbTool.STICKY -> "Tap anywhere to place a sticky note"
                        WbTool.TEXT -> "Tap anywhere to add text"
                        WbTool.PAN -> "Drag or pinch to pan and zoom"
                        else -> "Draw on the canvas"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9AA6BC),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp),
                )
            }

            // Zoom indicator pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { scale = (scale - 0.25f).coerceIn(0.4f, 3.5f) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "${(scale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .clickable {
                                scale = 1f
                                panOffset = Offset.Zero
                            }
                            .padding(horizontal = 4.dp),
                    )
                    IconButton(onClick = { scale = (scale + 0.25f).coerceIn(0.4f, 3.5f) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Zoom in", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    // Sticky create/edit dialog
    val stickyPos = pendingStickyPos
    val stickyEdit = editingSticky
    if (stickyPos != null || stickyEdit != null) {
        var text by remember(stickyPos, stickyEdit) { mutableStateOf(stickyEdit?.text.orEmpty()) }
        var color by remember(stickyPos, stickyEdit) {
            mutableStateOf(stickyEdit?.let { Color(it.colorArgb.toInt()) } ?: WhiteboardStickyColors.first())
        }
        AlertDialog(
            onDismissRequest = {
                pendingStickyPos = null
                editingSticky = null
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (stickyEdit != null) "Edit sticky note" else "New sticky note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(180) },
                        label = { Text("Note text") },
                        minLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WhiteboardStickyColors.forEach { swatch ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(swatch)
                                    .border(
                                        if (color == swatch) 2.dp else 1.dp,
                                        if (color == swatch) AccentBlue else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(8.dp),
                                    )
                                    .clickable { color = swatch },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = text.trim().isNotEmpty(),
                    onClick = {
                        if (stickyEdit != null) {
                            commitDocument(
                                document.copy(
                                    stickies = document.stickies.map {
                                        if (it.id == stickyEdit.id) it.copy(text = text.trim(), colorArgb = color.toArgb().toLong()) else it
                                    },
                                ),
                            )
                        } else if (stickyPos != null) {
                            val item = WbSticky(
                                id = UUID.randomUUID().toString(),
                                x = stickyPos.x - STICKY_W / 2f,
                                y = stickyPos.y - STICKY_H / 2f,
                                text = text.trim(),
                                colorArgb = color.toArgb().toLong(),
                            )
                            commitDocument(document.copy(stickies = document.stickies + item))
                        }
                        pendingStickyPos = null
                        editingSticky = null
                    },
                ) { Text(stringResource(R.string.save), color = AccentBlue) }
            },
            dismissButton = {
                Row {
                    if (stickyEdit != null) {
                        TextButton(
                            onClick = {
                                commitDocument(document.copy(stickies = document.stickies.filterNot { it.id == stickyEdit.id }))
                                editingSticky = null
                            },
                        ) { Text(stringResource(R.string.delete), color = LocalKsColors.current.danger) }
                    }
                    TextButton(
                        onClick = {
                            pendingStickyPos = null
                            editingSticky = null
                        },
                    ) { Text(stringResource(R.string.cancel)) }
                }
            },
        )
    }

    // Text create/edit dialog
    val textPos = pendingTextPos
    val textEdit = editingText
    if (textPos != null || textEdit != null) {
        var text by remember(textPos, textEdit) { mutableStateOf(textEdit?.text.orEmpty()) }
        AlertDialog(
            onDismissRequest = {
                pendingTextPos = null
                editingText = null
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (textEdit != null) "Edit text" else "Add text") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(120) },
                    label = { Text("Label") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = text.trim().isNotEmpty(),
                    onClick = {
                        if (textEdit != null) {
                            commitDocument(
                                document.copy(
                                    texts = document.texts.map {
                                        if (it.id == textEdit.id) it.copy(text = text.trim()) else it
                                    },
                                ),
                            )
                        } else if (textPos != null) {
                            val item = WbTextItem(
                                id = UUID.randomUUID().toString(),
                                x = textPos.x,
                                y = textPos.y,
                                text = text.trim(),
                                colorArgb = activeColor.toArgb().toLong(),
                            )
                            commitDocument(document.copy(texts = document.texts + item))
                        }
                        pendingTextPos = null
                        editingText = null
                    },
                ) { Text(stringResource(R.string.save), color = AccentBlue) }
            },
            dismissButton = {
                Row {
                    if (textEdit != null) {
                        TextButton(
                            onClick = {
                                commitDocument(document.copy(texts = document.texts.filterNot { it.id == textEdit.id }))
                                editingText = null
                            },
                        ) { Text(stringResource(R.string.delete), color = LocalKsColors.current.danger) }
                    }
                    TextButton(
                        onClick = {
                            pendingTextPos = null
                            editingText = null
                        },
                    ) { Text(stringResource(R.string.cancel)) }
                }
            },
        )
    }

    if (showRenameDialog) {
        var draft by remember(title) { mutableStateOf(title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Rename whiteboard") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(100) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = draft.trim().isNotEmpty(),
                    onClick = {
                        title = draft.trim()
                        showRenameDialog = false
                    },
                ) { Text(stringResource(R.string.save), color = AccentBlue) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun WbToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, AccentBlue) else null,
        modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) AccentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) AccentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

private fun DrawScope.drawDotGrid(scale: Float, offset: Offset) {
    val step = (44f * scale).coerceAtLeast(18f)
    val startX = ((offset.x % step) + step) % step
    val startY = ((offset.y % step) + step) % step
    var x = startX
    while (x < size.width) {
        var y = startY
        while (y < size.height) {
            drawCircle(color = Color(0xFFDCE1EA), radius = 1.6f, center = Offset(x, y))
            y += step
        }
        x += step
    }
}

private fun DrawScope.drawStroke(stroke: WbStroke) {
    if (stroke.points.isEmpty()) return
    val baseColor = Color(stroke.colorArgb.toInt())
    val color = when (stroke.tool) {
        WbTool.HIGHLIGHTER -> baseColor.copy(alpha = 0.32f)
        WbTool.ERASER -> Color.White
        else -> baseColor
    }
    if (stroke.points.size == 1) {
        val p = stroke.points.first()
        drawCircle(color = color, radius = stroke.strokeWidth / 2f, center = Offset(p.x, p.y))
        return
    }
    val path = Path().apply {
        moveTo(stroke.points.first().x, stroke.points.first().y)
        for (i in 1 until stroke.points.size) {
            lineTo(stroke.points[i].x, stroke.points[i].y)
        }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = stroke.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawShape(shape: WbShape) {
    val color = Color(shape.colorArgb.toInt())
    val left = min(shape.startX, shape.endX)
    val top = min(shape.startY, shape.endY)
    val w = max(1f, kotlin.math.abs(shape.endX - shape.startX))
    val h = max(1f, kotlin.math.abs(shape.endY - shape.startY))
    val style = Stroke(width = shape.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (shape.tool) {
        WbTool.RECT -> drawRoundRect(color, Offset(left, top), Size(w, h), CornerRadius(10f, 10f), style)
        WbTool.CIRCLE -> drawOval(color, Offset(left, top), Size(w, h), style = style)
        WbTool.LINE -> drawLine(color, Offset(shape.startX, shape.startY), Offset(shape.endX, shape.endY), shape.strokeWidth, StrokeCap.Round)
        WbTool.ARROW -> {
            val start = Offset(shape.startX, shape.startY)
            val end = Offset(shape.endX, shape.endY)
            drawLine(color, start, end, shape.strokeWidth, StrokeCap.Round)
            val angle = atan2((shape.endY - shape.startY).toDouble(), (shape.endX - shape.startX).toDouble())
            val headLen = max(18f, shape.strokeWidth * 4f)
            val spread = Math.PI / 6.0
            val p1 = Offset((shape.endX - headLen * cos(angle - spread)).toFloat(), (shape.endY - headLen * sin(angle - spread)).toFloat())
            val p2 = Offset((shape.endX - headLen * cos(angle + spread)).toFloat(), (shape.endY - headLen * sin(angle + spread)).toFloat())
            drawLine(color, end, p1, shape.strokeWidth, StrokeCap.Round)
            drawLine(color, end, p2, shape.strokeWidth, StrokeCap.Round)
        }
        else -> Unit
    }
}

private fun DrawScope.drawSticky(sticky: WbSticky, textMeasurer: TextMeasurer) {
    val topLeft = Offset(sticky.x, sticky.y)
    val rectSize = Size(STICKY_W, STICKY_H)
    drawRoundRect(
        color = Color(sticky.colorArgb.toInt()),
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = CornerRadius(14f, 14f),
    )
    drawRoundRect(
        color = Color(0x28000000),
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = CornerRadius(14f, 14f),
        style = Stroke(width = 1.8f),
    )
    val layout = textMeasurer.measure(
        text = sticky.text,
        style = TextStyle(color = Color(0xFF111827), fontSize = 14.sp, lineHeight = 19.sp),
        constraints = Constraints(maxWidth = (STICKY_W - 28f).toInt(), maxHeight = (STICKY_H - 28f).toInt()),
        overflow = TextOverflow.Ellipsis,
    )
    drawText(layout, topLeft = Offset(sticky.x + 14f, sticky.y + 14f))
}

private fun DrawScope.drawTextItem(item: WbTextItem, textMeasurer: TextMeasurer) {
    val layout = textMeasurer.measure(
        text = item.text,
        style = TextStyle(color = Color(item.colorArgb.toInt()), fontSize = 18.sp),
    )
    drawText(layout, topLeft = Offset(item.x, item.y - layout.size.height * 0.7f))
}
