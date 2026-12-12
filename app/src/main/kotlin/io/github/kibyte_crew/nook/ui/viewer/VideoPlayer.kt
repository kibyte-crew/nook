package io.github.kibyte_crew.nook.ui.viewer

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import java.io.File

/**
 * Local video playback. Composed only for the visible page, so swiping never leaves audio running.
 * It is clear until the first frame, leaving the thumbnail behind it on screen. The controls are
 * drawn by the viewer, which gets the player through [onAttach] and [onDetach].
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(
    file: File,
    onAttach: (Player) -> Unit,
    onDetach: (Player) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    /** Width over height, if known: the surface then has the video's shape before the player has read it. */
    aspect: Float? = null,
    /** Drawn over the video until its first frame is up: an empty surface is blank. */
    cover: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    val attach by rememberUpdatedState(onAttach)
    val detach by rememberUpdatedState(onDetach)
    var started by remember(file) { mutableStateOf(false) }
    DisposableEffect(file) {
        val created = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
            playWhenReady = true
        }
        created.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() {
                started = true
            }
        })
        player = created
        attach(created)
        onDispose {
            player = null
            detach(created)
            created.release()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player?.pause() }
    Box(modifier) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
            },
            update = { it.player = player },
            onRelease = { it.player = null },
            modifier = if (aspect == null) {
                Modifier.fillMaxSize()
            } else {
                Modifier.align(Alignment.Center).aspectRatio(aspect)
            }
        )
        if (cover != null) {
            AnimatedVisibility(!started, Modifier.fillMaxSize(), EnterTransition.None, fadeOut(tween(MOTION_MS))) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { cover() }
            }
        }
        Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClick = onTap))
    }
}
