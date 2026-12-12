package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.navigation.toRoute
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.data.repository.AlbumSortRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.data.sync.Fetched
import io.github.kibyte_crew.nook.data.sync.RemoteMedia
import io.github.kibyte_crew.nook.navigation.SlideshowRoute
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class SlideshowViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val items: ItemRepository,
    private val remote: RemoteMedia,
    albums: AlbumRepository,
    sorts: AlbumSortRepository
) : ViewModel() {
    private val albumId = AlbumId(savedState.toRoute<SlideshowRoute>().albumId)

    /** Null while loading; empty if there is nothing, or the album has been shut again. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val ids = sorts.observe(albumId)
        .flatMapLatest { albums.observeItemIds(albumId, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun observeItem(id: ItemId): Flow<Item?> = items.observeItem(id)

    /** The item's file, brought back from Drive if need be. */
    suspend fun mediaFile(item: Item): File? = items.localMediaFile(item)
        ?: (remote.fetch(item.id) as? Fetched.Ready)?.file
}

private const val PHOTO_MS = 4_000L
private const val FADE_MS = 600

/** The album, one after another. Photos stay a few seconds, videos play through; a tap pauses. */
@Composable
fun SlideshowScreen(onBack: () -> Unit, viewModel: SlideshowViewModel = hiltViewModel()) {
    val ids by viewModel.ids.collectAsStateWithLifecycle()
    run {
        val list = ids ?: return@run
        if (list.isEmpty()) {
            LaunchedEffect(Unit) { onBack() }
        } else {
            Show(list, onBack, viewModel)
        }
    }
}

@Composable
private fun Show(ids: List<ItemId>, onBack: () -> Unit, viewModel: SlideshowViewModel) {
    // Counts on and on, so the same item can come round again.
    var step by rememberSaveable { mutableIntStateOf(0) }
    var paused by rememberSaveable { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    SystemBars(visible = paused)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = null,
                indication = null,
                onClickLabel = stringResource(if (paused) R.string.slideshow_resume else R.string.slideshow_pause)
            ) { paused = !paused }
    ) {
        Crossfade(step, animationSpec = tween(FADE_MS), label = "slide") { shown ->
            val id = ids[shown % ids.size]
            Slide(
                id = id,
                current = shown == step,
                paused = paused,
                viewModel = viewModel,
                onTap = { paused = !paused },
                onDone = { if (shown == step) step++ }
            )
        }
        if (paused) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(72.dp)
            )
            Box(Modifier.safeDrawingPadding().padding(8.dp)) {
                ViewerButton(Icons.Outlined.Close, stringResource(R.string.slideshow_close), onClick = onBack)
            }
        }
    }
}

@Composable
private fun Slide(
    id: ItemId,
    current: Boolean,
    paused: Boolean,
    viewModel: SlideshowViewModel,
    onTap: () -> Unit,
    onDone: () -> Unit
) {
    val item by remember(id) { viewModel.observeItem(id) }.collectAsStateWithLifecycle(null)
    val shown = item ?: return
    // Null inside while it's being looked for; the count to the next slide waits for the answer.
    val found by produceState<Result<File?>?>(null, shown.id, shown.mediaExt, shown.mediaSizeBytes) {
        value = Result.success(viewModel.mediaFile(shown))
    }
    val answer = found
    if (answer == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Color.White) }
    } else {
        Media(shown, answer.getOrNull(), current, paused, onTap, onDone)
    }
}

/** [file] is null if it couldn't be had. */
@Composable
private fun Media(
    shown: Item,
    file: File?,
    current: Boolean,
    paused: Boolean,
    onTap: () -> Unit,
    onDone: () -> Unit
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val video = shown.kind == ItemKind.VIDEO && file != null
    if (!video) {
        AsyncImage(
            model = file,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        LaunchedEffect(current, paused) {
            if (current && !paused) {
                // Only counts down while it can be seen.
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    delay(PHOTO_MS)
                    onDone()
                }
            }
        }
        // Gone from the phone: move on rather than stop on a blank screen.
        return
    }
    // A video that is fading out has no player.
    if (!current) return
    var player by remember { mutableStateOf<Player?>(null) }
    VideoPlayer(file!!, { player = it }, { if (player === it) player = null }, onTap, Modifier.fillMaxSize())
    val attached = player ?: return
    LaunchedEffect(attached, paused) { attached.playWhenReady = !paused }
    // The player pauses itself when Nook leaves the screen.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (!paused) attached.play() }
    DisposableEffect(attached) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) onDone()
            }

            // One that can't be played must not stop the show.
            override fun onPlayerError(error: PlaybackException) = onDone()
        }
        attached.addListener(listener)
        onDispose { attached.removeListener(listener) }
    }
}
