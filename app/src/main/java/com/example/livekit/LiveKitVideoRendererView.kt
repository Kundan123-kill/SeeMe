package com.example.livekit

import android.os.Build
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.livekit.android.renderer.TextureViewRenderer
import io.livekit.android.room.track.VideoTrack
import livekit.org.webrtc.RendererCommon

@Composable
fun LiveKitVideoRendererView(
    track: VideoTrack,
    initRenderer: (TextureViewRenderer) -> Unit,
    mirror: Boolean,
    blurEnabled: Boolean,
    fitContain: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val renderer = remember {
        TextureViewRenderer(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
    }

    DisposableEffect(renderer) {
        runCatching { initRenderer(renderer) }
        onDispose {
            runCatching { renderer.release() }
        }
    }

    DisposableEffect(renderer, track) {
        runCatching { track.addRenderer(renderer) }
        onDispose {
            runCatching { track.removeRenderer(renderer) }
        }
    }

    val blurModifier = if (blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(14.dp)
    } else {
        Modifier
    }

    AndroidView(
        factory = { renderer },
        update = { view ->
            view.setMirror(mirror)
            view.setScalingType(
                if (fitContain) {
                    RendererCommon.ScalingType.SCALE_ASPECT_FIT
                } else {
                    RendererCommon.ScalingType.SCALE_ASPECT_FILL
                },
            )
        },
        modifier = modifier.then(blurModifier),
    )
}
