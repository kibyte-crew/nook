package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import kotlinx.coroutines.delay

private const val REFRESH_MS = 100L
private const val SKIP_MS = 10_000L
private const val TALL_PLAY = 44

/** The other buttons, a little smaller held upright where the row is crowded. */
private const val TALL_SIDE = 40
private const val WIDE_SIDE = 40
private const val WIDE_PLAY = 44
private val THUMB = 7.dp
private val TrackRest = Color(0x4DFFFFFF)

/**
 * A timeline from edge to edge, the times under its ends, then the buttons. [wide] is a screen
 * held sideways, where loop and sound sit together at the right.
 */
@Composable
fun VideoControls(
    player: Player,
    wide: Boolean,
    modifier: Modifier = Modifier,
    /** Keeps the frame at this place as a photo; null where saving isn't offered. */
    onSaveFrame: ((position: Long) -> Unit)? = null
) {
    var position by remember(player) { mutableLongStateOf(0L) }
    var duration by remember(player) { mutableLongStateOf(0L) }
    var playing by remember(player) { mutableStateOf(false) }
    var muted by remember(player) { mutableStateOf(player.volume == 0f) }
    var scrub by remember(player) { mutableStateOf<Float?>(null) }
    var speed by remember(player) { mutableFloatStateOf(player.playbackParameters.speed) }

    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0)
            duration = player.duration.coerceAtLeast(0)
            playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED
            delay(REFRESH_MS)
        }
    }

    val fraction = scrub ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val shownPosition = scrub?.let { (it * duration).toLong() } ?: position
    val seekLabel = stringResource(R.string.video_seek)

    fun skip(ms: Long) {
        val target = (player.currentPosition + ms).coerceIn(0, duration)
        player.seekTo(target)
        position = target
    }

    val side = if (wide) WIDE_SIDE else TALL_SIDE
    val playPause: @Composable () -> Unit = {
        ViewerButton(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            stringResource(if (playing) R.string.video_pause else R.string.video_play),
            size = if (wide) WIDE_PLAY else TALL_PLAY,
            tint = Color.Black,
            fill = MaterialTheme.colorScheme.primary
        ) {
            if (playing) {
                player.pause()
            } else {
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                player.play()
            }
            playing = !playing
        }
    }
    val back: @Composable () -> Unit = {
        ViewerButton(Icons.Rounded.Replay10, stringResource(R.string.video_back), size = side, plain = true) {
            skip(-SKIP_MS)
        }
    }
    val forward: @Composable () -> Unit = {
        ViewerButton(Icons.Rounded.Forward10, stringResource(R.string.video_forward), size = side, plain = true) {
            skip(SKIP_MS)
        }
    }
    val sound: @Composable () -> Unit = {
        ViewerButton(
            if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            stringResource(if (muted) R.string.video_unmute else R.string.video_mute),
            size = side,
            plain = true
        ) {
            muted = !muted
            player.volume = if (muted) 0f else 1f
        }
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            if (onSaveFrame != null) {
                ViewerButton(Icons.Rounded.PhotoCamera, stringResource(R.string.video_save_frame), size = WIDE_SIDE) {
                    player.pause()
                    onSaveFrame(player.currentPosition)
                }
            }
            SpeedButton(speed) {
                speed = SPEEDS[(SPEEDS.indexOf(speed) + 1) % SPEEDS.size]
                player.setPlaybackSpeed(speed)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Time(shownPosition)
            SeekBar(
                fraction = fraction,
                label = seekLabel,
                onSeek = {
                    scrub = it
                    player.seekTo((it * duration).toLong())
                },
                onSeekFinished = {
                    position = ((scrub ?: fraction) * duration).toLong()
                    scrub = null
                },
                modifier = Modifier.weight(1f)
            )
            Time(duration)
        }
        if (wide) {
            Box(Modifier.fillMaxWidth()) {
                Box(Modifier.align(Alignment.CenterStart)) { RotateButton(side) }
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    back()
                    playPause()
                    forward()
                }
                Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LoopButton(player)
                    sound()
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RotateButton(side)
                back()
                playPause()
                forward()
                sound()
            }
        }
    }
}

/** Repeats the video; shown at the top, away from the rotate button it resembles. */
@Composable
internal fun LoopButton(player: Player) {
    var looping by remember(player) { mutableStateOf(player.repeatMode == Player.REPEAT_MODE_ONE) }
    ViewerButton(
        Icons.Rounded.Repeat,
        stringResource(R.string.video_loop),
        Modifier.semantics { selected = looping },
        tint = if (looping) Color.Black else Color.White,
        fill = if (looping) MaterialTheme.colorScheme.primary else ViewerGlass
    ) {
        looping = !looping
        player.repeatMode = if (looping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        // Turning it on after the end starts the video again.
        if (looping && player.playbackState == Player.STATE_ENDED) player.seekTo(0)
    }
}

/** Where along the track [x] falls, allowing for the thumb's room at each end. */
private fun fractionAt(x: Float, width: Float, inset: Float) = ((x - inset) / (width - inset * 2)).coerceIn(0f, 1f)

/** A thick accent track. Tap to jump, or drag to scrub. */
@Composable
private fun SeekBar(
    fraction: Float,
    label: String,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val seek by rememberUpdatedState(onSeek)
    val finish by rememberUpdatedState(onSeekFinished)
    Canvas(
        modifier
            .height(28.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                setProgress {
                    seek(it.coerceIn(0f, 1f))
                    finish()
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    seek(fractionAt(offset.x, size.width.toFloat(), THUMB.toPx()))
                    finish()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(onDragEnd = { finish() }, onDragCancel = { finish() }) { change, _ ->
                    change.consume()
                    seek(fractionAt(change.position.x, size.width.toFloat(), THUMB.toPx()))
                }
            }
    ) {
        val y = center.y
        val start = THUMB.toPx()
        val end = size.width - start
        val x = start + (end - start) * fraction
        val stroke = 3.dp.toPx()
        drawLine(TrackRest, Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
        drawLine(accent, Offset(start, y), Offset(x, y), stroke, StrokeCap.Round)
    }
}

@Composable
private fun Time(ms: Long) {
    VoltLabel(Format.duration(ms), color = Color.White.copy(alpha = 0.7f), size = 11.sp)
}

/** Steps through the speeds; shows the one in use. */
@Composable
private fun SpeedButton(speed: Float, onClick: () -> Unit) {
    val label = stringResource(
        R.string.video_speed,
        if (speed % 1f ==
            0f
        ) {
            speed.toInt().toString()
        } else {
            speed.toString()
        }
    )
    Box(
        Modifier
            .heightIn(min = WIDE_SIDE.dp)
            .widthIn(min = 56.dp)
            .clip(CircleShape)
            .background(ViewerGlass)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        Alignment.Center
    ) {
        VoltLabel(label, color = Color.White, size = 12.sp)
    }
}

private val SPEEDS = listOf(1f, 1.5f, 2f, 0.5f)
