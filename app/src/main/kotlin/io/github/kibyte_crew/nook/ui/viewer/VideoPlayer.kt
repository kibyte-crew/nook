package io.github.kibyte_crew.nook.ui.viewer

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import java.io.File
import kotlinx.coroutines.delay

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
    cover: (@Composable () -> Unit)? = null,
    /** Where to begin, and where it was each time it is left. */
    startAt: Long = 0L,
    onLeft: (position: Long, duration: Long) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    val attach by rememberUpdatedState(onAttach)
    val detach by rememberUpdatedState(onDetach)
    var started by remember(file) { mutableStateOf(false) }
    val left by rememberUpdatedState(onLeft)
    val tap by rememberUpdatedState(onTap)
    // How far the last double tap jumped, shown for a moment.
    var skipped by remember { mutableStateOf<Int?>(null) }
    var skips by remember { mutableIntStateOf(0) }
    LaunchedEffect(skips) {
        delay(SKIP_SHOWN_MS)
        skipped = null
    }
    DisposableEffect(file) {
        val created = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            if (startAt > 0) seekTo(startAt)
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
            left(created.currentPosition, created.duration)
            player = null
            detach(created)
            created.release()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        player?.let {
            it.pause()
            left(it.currentPosition, it.duration)
        }
    }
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
        // A tap shows or hides the controls; a double tap on either side jumps ten seconds.
        Box(
            Modifier
                .fillMaxSize()
                .semantics {
                    onClick {
                        tap()
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { tap() },
                        onDoubleTap = { at ->
                            val playing = player ?: return@detectTapGestures
                            val seconds = if (at.x < size.width / 2) -SKIP_SECONDS else SKIP_SECONDS
                            val end = playing.duration.coerceAtLeast(0)
                            playing.seekTo((playing.currentPosition + seconds * 1000L).coerceIn(0, end))
                            skipped = seconds
                            skips++
                        }
                    )
                }
        )
        skipped?.let {
            VoltLabel(
                stringResource(if (it < 0) R.string.video_skipped_back else R.string.video_skipped_on),
                Modifier.align(if (it < 0) Alignment.CenterStart else Alignment.CenterEnd).padding(40.dp),
                color = Color.White,
                size = 16.sp
            )
        }
    }
}

private const val SKIP_SECONDS = 10
private const val SKIP_SHOWN_MS = 700L
