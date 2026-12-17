package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PresentToAll
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.livekit.ConnectionState
import com.example.livekit.FloatingReaction
import com.example.livekit.LiveKitVideoRendererView
import com.example.livekit.MeetingLayoutMode
import com.example.livekit.ParticipantUi
import com.example.media.CameraXPreview
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.StageBackground
import com.example.ui.theme.StageBorder
import com.example.ui.theme.StageTextPrimary
import com.example.ui.theme.StageTextSecondary
import com.example.ui.theme.StageTileSurface
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.motionDuration
import com.example.util.AppConfig
import com.example.viewmodel.MeetingUiState
import io.livekit.android.renderer.TextureViewRenderer
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun MeetingVideoStage(
    state: MeetingUiState,
    hasCameraPermission: Boolean,
    initRenderer: (TextureViewRenderer) -> Unit,
    onCameraError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val participants = state.participants
    val presenter = participants.firstOrNull { it.isScreenSharing }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(StageBackground),
    ) {
        val isLandscape = maxWidth > maxHeight

        when {
            participants.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Connecting to room…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StageTextSecondary,
                    )
                }
            }
            presenter != null -> {
                ScreenShareLayout(
                    presenter = presenter,
                    participants = participants,
                    isLandscape = isLandscape,
                    state = state,
                    hasCameraPermission = hasCameraPermission,
                    initRenderer = initRenderer,
                    onCameraError = onCameraError,
                )
            }
            state.layoutMode == MeetingLayoutMode.SPEAKER && participants.size > 1 -> {
                val active = participants.firstOrNull { it.identity == state.activeSpeakerId }
                    ?: participants.firstOrNull { it.isSpeaking }
                    ?: participants.firstOrNull { !it.isLocal }
                    ?: participants.first()
                val others = participants.filterNot { it.identity == active.identity }
                SpeakerLayout(
                    active = active,
                    others = others,
                    isLandscape = isLandscape,
                    state = state,
                    hasCameraPermission = hasCameraPermission,
                    initRenderer = initRenderer,
                    onCameraError = onCameraError,
                )
            }
            else -> {
                GridLayout(
                    participants = participants,
                    isLandscape = isLandscape,
                    isWide = maxWidth >= 720.dp,
                    state = state,
                    hasCameraPermission = hasCameraPermission,
                    initRenderer = initRenderer,
                    onCameraError = onCameraError,
                )
            }
        }
    }
}

@Composable
private fun ScreenShareLayout(
    presenter: ParticipantUi,
    participants: List<ParticipantUi>,
    isLandscape: Boolean,
    state: MeetingUiState,
    hasCameraPermission: Boolean,
    initRenderer: (TextureViewRenderer) -> Unit,
    onCameraError: (String?) -> Unit,
) {
    val mainTile: @Composable (Modifier) -> Unit = { mod ->
        Box(
            modifier = mod
                .background(StageTileSurface)
                .border(1.dp, AccentBlue),
            contentAlignment = Alignment.Center,
        ) {
            val track = presenter.screenShareTrack
            if (track != null && state.connectionState != ConnectionState.LOCAL_ONLY) {
                LiveKitVideoRendererView(
                    track = track,
                    initRenderer = initRenderer,
                    mirror = false,
                    blurEnabled = false,
                    fitContain = true,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PresentToAll,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = if (presenter.isLocal) "You are presenting your screen" else "${presenter.name} is presenting",
                        style = MaterialTheme.typography.titleMedium,
                        color = StageTextPrimary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Text(
                text = if (presenter.isLocal) "Your screen" else "${presenter.name}'s screen",
                style = MaterialTheme.typography.labelSmall,
                color = StageTextPrimary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BrandNavy.copy(alpha = 0.85f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }

    if (isLandscape) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            mainTile(Modifier.weight(1f).fillMaxHeight())
            LazyColumn(
                modifier = Modifier
                    .width(172.dp)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(participants, key = { it.identity }) { p ->
                    ParticipantVideoTile(
                        participant = p,
                        state = state,
                        hasCameraPermission = hasCameraPermission,
                        initRenderer = initRenderer,
                        onCameraError = onCameraError,
                        compact = true,
                        cornerRadius = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 10f),
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            mainTile(Modifier.weight(1f).fillMaxWidth())
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                items(participants, key = { it.identity }) { p ->
                    ParticipantVideoTile(
                        participant = p,
                        state = state,
                        hasCameraPermission = hasCameraPermission,
                        initRenderer = initRenderer,
                        onCameraError = onCameraError,
                        compact = true,
                        cornerRadius = 12.dp,
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(4f / 3f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeakerLayout(
    active: ParticipantUi,
    others: List<ParticipantUi>,
    isLandscape: Boolean,
    state: MeetingUiState,
    hasCameraPermission: Boolean,
    initRenderer: (TextureViewRenderer) -> Unit,
    onCameraError: (String?) -> Unit,
) {
    val localSelf = others.firstOrNull { it.isLocal }
    val remoteOthers = others.filterNot { it.isLocal }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val mainWithFloating: @Composable (Modifier) -> Unit = { mod ->
            BoxWithConstraints(modifier = mod) {
                ParticipantVideoTile(
                    participant = active,
                    state = state,
                    hasCameraPermission = hasCameraPermission,
                    initRenderer = initRenderer,
                    onCameraError = onCameraError,
                    cornerRadius = 0.dp,
                    modifier = Modifier.fillMaxSize(),
                )
                if (localSelf != null) {
                    DraggableSelfViewTile(
                        participant = localSelf,
                        state = state,
                        hasCameraPermission = hasCameraPermission,
                        initRenderer = initRenderer,
                        onCameraError = onCameraError,
                        containerWidthPx = constraints.maxWidth.toFloat(),
                        containerHeightPx = constraints.maxHeight.toFloat(),
                    )
                }
            }
        }

        if (remoteOthers.isEmpty()) {
            mainWithFloating(Modifier.fillMaxSize())
        } else if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                mainWithFloating(Modifier.weight(1f).fillMaxHeight())
                LazyColumn(
                    modifier = Modifier
                        .width(172.dp)
                        .fillMaxHeight()
                        .padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(remoteOthers, key = { it.identity }) { p ->
                        ParticipantVideoTile(
                            participant = p,
                            state = state,
                            hasCameraPermission = hasCameraPermission,
                            initRenderer = initRenderer,
                            onCameraError = onCameraError,
                            compact = true,
                            cornerRadius = 12.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f),
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                mainWithFloating(Modifier.weight(1f).fillMaxWidth())
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    items(remoteOthers, key = { it.identity }) { p ->
                        ParticipantVideoTile(
                            participant = p,
                            state = state,
                            hasCameraPermission = hasCameraPermission,
                            initRenderer = initRenderer,
                            onCameraError = onCameraError,
                            compact = true,
                            cornerRadius = 12.dp,
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(4f / 3f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DraggableSelfViewTile(
    participant: ParticipantUi,
    state: MeetingUiState,
    hasCameraPermission: Boolean,
    initRenderer: (TextureViewRenderer) -> Unit,
    onCameraError: (String?) -> Unit,
    containerWidthPx: Float,
    containerHeightPx: Float,
) {
    val density = LocalDensity.current
    val tileWidthDp = 104.dp
    val tileHeightDp = 144.dp
    val marginPx = with(density) { 12.dp.toPx() }
    val tileWidthPx = with(density) { tileWidthDp.toPx() }
    val tileHeightPx = with(density) { tileHeightDp.toPx() }
    val maxX = (containerWidthPx - tileWidthPx - marginPx).coerceAtLeast(marginPx)
    val maxY = (containerHeightPx - tileHeightPx - marginPx).coerceAtLeast(marginPx)

    var initialized by remember { mutableStateOf(false) }
    var offsetX by remember { mutableFloatStateOf(maxX) }
    var offsetY by remember { mutableFloatStateOf(maxY) }

    LaunchedEffect(maxX, maxY) {
        if (!initialized && containerWidthPx > 0f && containerHeightPx > 0f) {
            offsetX = maxX
            offsetY = maxY
            initialized = true
        } else {
            offsetX = offsetX.coerceIn(marginPx, maxX)
            offsetY = offsetY.coerceIn(marginPx, maxY)
        }
    }

    ParticipantVideoTile(
        participant = participant,
        state = state,
        hasCameraPermission = hasCameraPermission,
        initRenderer = initRenderer,
        onCameraError = onCameraError,
        compact = true,
        cornerRadius = 12.dp,
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .size(width = tileWidthDp, height = tileHeightDp)
            .pointerInput(maxX, maxY) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxX)
                    offsetY = (offsetY + dragAmount.y).coerceIn(marginPx, maxY)
                }
            },
    )
}

@Composable
private fun GridLayout(
    participants: List<ParticipantUi>,
    isLandscape: Boolean,
    isWide: Boolean,
    state: MeetingUiState,
    hasCameraPermission: Boolean,
    initRenderer: (TextureViewRenderer) -> Unit,
    onCameraError: (String?) -> Unit,
) {
    val pageSize = if (!isLandscape && !isWide) {
        if (participants.size <= 4) 4 else 6
    } else if (isWide) {
        12
    } else {
        9
    }
    val pages = remember(participants, pageSize) {
        participants.take(AppConfig.MAX_PARTICIPANTS_GRID).chunked(pageSize)
    }

    if (pages.size <= 1) {
        ResponsiveGridPage(
            items = pages.firstOrNull().orEmpty(),
            isLandscape = isLandscape,
            state = state,
            hasCameraPermission = hasCameraPermission,
            initRenderer = initRenderer,
            onCameraError = onCameraError,
            renderVideo = true,
        )
    } else {
        val pagerState = rememberPagerState(pageCount = { pages.size })
        Column(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { pageIndex ->
                ResponsiveGridPage(
                    items = pages[pageIndex],
                    isLandscape = isLandscape,
                    state = state,
                    hasCameraPermission = hasCameraPermission,
                    initRenderer = initRenderer,
                    onCameraError = onCameraError,
                    renderVideo = pagerState.currentPage == pageIndex,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${pages.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = StageTextPrimary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(BrandNavy.copy(alpha = 0.9f))
                        .border(1.dp, StageBorder, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ResponsiveGridPage(
    items: List<ParticipantUi>,
    isLandscape: Boolean,
    state: MeetingUiState,
    hasCameraPermission: Boolean,
    initRenderer: (TextureViewRenderer) -> Unit,
    onCameraError: (String?) -> Unit,
    renderVideo: Boolean,
) {
    val count = items.size
    val columns = when {
        count <= 1 -> 1
        count <= 4 -> 2
        count <= 6 -> if (isLandscape) 3 else 2
        count <= 9 -> 3
        count <= 12 -> if (isLandscape) 4 else 3
        count <= 16 -> 4
        else -> ceil(sqrt(count.toDouble())).toInt().coerceAtMost(5)
    }
    val rows = items.chunked(columns)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StageBackground),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                rowItems.forEach { participant ->
                    ParticipantVideoTile(
                        participant = participant,
                        state = state,
                        hasCameraPermission = hasCameraPermission,
                        initRenderer = initRenderer,
                        onCameraError = onCameraError,
                        compact = count >= 6,
                        renderVideo = renderVideo,
                        cornerRadius = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
fun ParticipantVideoTile(
    participant: ParticipantUi,
    state: MeetingUiState,
    hasCameraPermission: Boolean,
    initRenderer: (TextureViewRenderer) -> Unit,
    onCameraError: (String?) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    renderVideo: Boolean = true,
    cornerRadius: Dp = 0.dp,
) {
    val reduceMotion = LocalReduceMotion.current
    val shape = RoundedCornerShape(cornerRadius)
    val restingBorderColor = if (cornerRadius > 0.dp) StageBorder else Color.Transparent
    val borderColor by animateColorAsState(
        targetValue = if (participant.isSpeaking) AccentBlue else restingBorderColor,
        animationSpec = tween(motionDuration(180, reduceMotion)),
        label = "speaker_ring",
    )
    val borderWidth = when {
        participant.isSpeaking -> 2.dp
        cornerRadius > 0.dp -> 1.dp
        else -> 0.dp
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(StageTileSurface)
            .then(if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        when {
            !renderVideo -> {
                UserAvatar(
                    name = participant.name,
                    avatarPath = participant.avatarPath,
                    size = if (compact) 40.dp else 68.dp,
                )
            }
            participant.isLocal &&
                state.connectionState == ConnectionState.LOCAL_ONLY &&
                participant.isCameraEnabled &&
                hasCameraPermission &&
                state.cameraError == null -> {
                CameraXPreview(
                    useFrontCamera = state.useFrontCamera,
                    mirror = state.mirrorVideo,
                    blurEnabled = state.isBlurEnabled,
                    onError = onCameraError,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            participant.isCameraEnabled && participant.videoTrack != null -> {
                LiveKitVideoRendererView(
                    track = participant.videoTrack,
                    initRenderer = initRenderer,
                    mirror = participant.isLocal && state.useFrontCamera && state.mirrorVideo,
                    blurEnabled = participant.isLocal && state.isBlurEnabled,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                UserAvatar(
                    name = participant.name,
                    avatarPath = participant.avatarPath,
                    size = if (compact) 40.dp else 72.dp,
                )
            }
        }

        if (participant.isHandRaised) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(WarningAmber)
                    .padding(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FrontHand,
                    contentDescription = "Hand raised",
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 14.dp else 16.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(if (compact) 6.dp else 8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(BrandNavy.copy(alpha = 0.82f))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!participant.isMicEnabled) {
                Icon(
                    imageVector = Icons.Rounded.MicOff,
                    contentDescription = "Muted",
                    tint = DangerRed,
                    modifier = Modifier.size(12.dp),
                )
            }
            val label = buildString {
                append(participant.name)
                if (participant.isLocal && !compact) append(" (You)")
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = StageTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FloatingReactionsOverlay(
    reactions: List<FloatingReaction>,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        reactions.forEach { reaction ->
            androidx.compose.runtime.key(reaction.id) {
                val progress = remember { Animatable(0f) }
                LaunchedEffect(reaction.id) {
                    if (reduceMotion) {
                        progress.snapTo(0.25f)
                    } else {
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
                        )
                    }
                }
                val x = (widthPx * reaction.horizontalFraction).roundToInt()
                val y = (heightPx * (0.82f - progress.value * 0.55f)).roundToInt()
                val alpha = if (reduceMotion) 1f else (1f - (progress.value - 0.55f).coerceAtLeast(0f) / 0.45f)

                Column(
                    modifier = Modifier
                        .offset { IntOffset(x, y) }
                        .alpha(alpha.coerceIn(0f, 1f)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(text = reaction.emoji, fontSize = 28.sp)
                    Text(
                        text = reaction.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = StageTextPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BrandNavy.copy(alpha = 0.82f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}
