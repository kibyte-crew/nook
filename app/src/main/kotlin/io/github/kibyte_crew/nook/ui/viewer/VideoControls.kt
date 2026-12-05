package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.Format
import kotlinx.coroutines.delay

private const val REFRESH_MS = 100L
private val TrackRest = Color(0x4DFFFFFF)

/** One slim line: play, elapsed time, seek bar, length, loop and sound. */
@Composable
fun VideoControls(player: Player, modifier: Modifier = Modifier) {
    var position by remember(player) { mutableLongStateOf(0L) }
    var duration by remember(player) { mutableLongStateOf(0L) }
    var playing by remember(player) { mutableStateOf(false) }
    var muted by remember(player) { mutableStateOf(player.volume == 0f) }
    var looping by remember(player) { mutableStateOf(player.repeatMode == Player.REPEAT_MODE_ONE) }
    var scrub by remember(player) { mutableStateOf<Float?>(null) }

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

    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = {
                if (playing) {
                    player.pause()
                } else {
                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                    player.play()
                }
                playing = !playing
            }
        ) {
            Icon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                stringResource(if (playing) R.string.video_pause else R.string.video_play),
                tint = Color.White
            )
        }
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
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        )
        Time(duration)
        IconButton(
            onClick = {
                looping = !looping
                player.repeatMode = if (looping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                // Turning it on after the end starts the video again.
                if (looping && player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            },
            modifier = Modifier
                .clip(CircleShape)
                .background(if (looping) TrackRest else Color.Transparent)
                .semantics { selected = looping }
        ) {
            Icon(
                Icons.Rounded.Repeat,
                stringResource(R.string.video_loop),
                tint = if (looping) MaterialTheme.colorScheme.primary else Color.White
            )
        }
        IconButton(
            onClick = {
                muted = !muted
                player.volume = if (muted) 0f else 1f
            }
        ) {
            Icon(
                if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                stringResource(if (muted) R.string.video_unmute else R.string.video_mute),
                tint = Color.White
            )
        }
    }
}

/** A hairline track with a small thumb. Tap to jump, or drag to scrub. */
@Composable
private fun SeekBar(
    fraction: Float,
    label: String,
    onSeek: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val seek by rememberUpdatedState(onSeek)
    val finish by rememberUpdatedState(onSeekFinished)
    Canvas(
        modifier
            .height(40.dp)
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
                    seek((offset.x / size.width).coerceIn(0f, 1f))
                    finish()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(onDragEnd = { finish() }, onDragCancel = { finish() }) { change, _ ->
                    change.consume()
                    seek((change.position.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        val y = center.y
        val x = size.width * fraction
        val stroke = 3.dp.toPx()
        drawLine(TrackRest, Offset(0f, y), Offset(size.width, y), stroke, StrokeCap.Round)
        drawLine(Color.White, Offset(0f, y), Offset(x, y), stroke, StrokeCap.Round)
        drawCircle(Color.White, 6.dp.toPx(), Offset(x, y))
    }
}

@Composable
private fun Time(ms: Long) {
    Text(Format.duration(ms), color = Color.White, style = MaterialTheme.typography.labelMedium)
}
