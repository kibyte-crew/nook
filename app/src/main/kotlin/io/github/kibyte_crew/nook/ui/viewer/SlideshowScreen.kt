package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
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
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.highlights.HighlightPeriod
import io.github.kibyte_crew.nook.data.highlights.HighlightRepository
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
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.gallery.highlightTitle
import java.io.File
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class SlideshowViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val items: ItemRepository,
    private val remote: RemoteMedia,
    albums: AlbumRepository,
    sorts: AlbumSortRepository,
    faces: FaceRepository,
    highlights: HighlightRepository
) : ViewModel() {
    private val route = savedState.toRoute<SlideshowRoute>()
    private val albumId = AlbumId(route.albumId.orEmpty())
    private val personId = route.personId

    /** Set when this is a highlight rather than an album or a person. */
    val period = route.highlight?.let(HighlightPeriod::of)

    /** A person's photos run through the years, so each says its year. */
    val dated = personId != null || period == HighlightPeriod.All

    /** Null while loading; empty if there is nothing, or the album has been shut again. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val ids = when {
        period != null -> flow { emit(highlights.pick(period)) }
        // Oldest first.
        personId != null -> faces.observePersonItems(personId).map { items -> items.asReversed().map { it.id } }
        else -> sorts.observe(albumId).flatMapLatest { albums.observeItemIds(albumId, it) }
    }.stateIn(
        viewModelScope,
        if (period != null) SharingStarted.Lazily else SharingStarted.WhileSubscribed(5_000),
        null
    )

    val name = if (personId != null) {
        faces.observePeople().map { people -> people.firstOrNull { it.id == personId }?.name.orEmpty() }
    } else {
        albums.observeAlbum(albumId).map { it?.name.orEmpty() }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /** Has the next one ready, so a photo that is only in Drive doesn't stop the show. */
    suspend fun prepare(id: ItemId) {
        items.getItems(listOf(id)).firstOrNull()?.let { mediaFile(it) }
    }

    fun observeItem(id: ItemId): Flow<Item?> = items.observeItem(id)

    /** The item's file, brought back from Drive if need be. */
    suspend fun mediaFile(item: Item): File? = items.localMediaFile(item)
        ?: (remote.fetch(item.id) as? Fetched.Ready)?.file
}

private const val PHOTO_MS = 4_000L
private const val TICK_MS = 50L

/** A press shorter than this moves on or back; a longer one only held the show. */
private const val TAP_MS = 250L
private const val ZOOM = 0.08f
private const val FADE_MS = 600

/**
 * The album, one after another. Photos stay a few seconds, videos play through. Tap the right side
 * for the next one and the left for the one before, hold to pause, swipe down to close.
 */
@Composable
fun SlideshowScreen(onBack: () -> Unit, viewModel: SlideshowViewModel = hiltViewModel()) {
    val ids by viewModel.ids.collectAsStateWithLifecycle()
    run {
        val list = ids
        if (list == null) {
            // Choosing a highlight's photos takes a moment.
            Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
            return@run
        }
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
    var paused by remember { mutableStateOf(false) }
    // How far through the one on screen.
    var progress by remember(step) { mutableFloatStateOf(0f) }
    val index = step.mod(ids.size)
    val named by viewModel.name.collectAsStateWithLifecycle()
    val name = viewModel.period?.let { highlightTitle(it) } ?: named
    val shownItem by remember(ids[index]) { viewModel.observeItem(ids[index]) }.collectAsStateWithLifecycle(null)
    val year = shownItem?.takeIf { viewModel.dated }?.let {
        Instant.ofEpochMilli(it.displayTime).atZone(ZoneId.systemDefault()).year
    }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    SystemBars(visible = false)
    LaunchedEffect(index, ids) { viewModel.prepare(ids[(index + 1) % ids.size]) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Crossfade(step, animationSpec = tween(FADE_MS), label = "slide") { shown ->
            Slide(
                id = ids[shown.mod(ids.size)],
                current = shown == step,
                paused = paused,
                viewModel = viewModel,
                onProgress = { if (shown == step) progress = it },
                onDone = { if (shown == step) step++ }
            )
        }
        Gestures(
            onHold = { paused = it },
            onPrevious = { step-- },
            onNext = { step++ },
            onClose = onBack
        )
        Box(Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(8.dp)) {
            ViewerButton(Icons.Outlined.Close, stringResource(R.string.slideshow_close), onClick = onBack)
        }
        StoryBar(
            name = listOfNotNull(name.takeIf { it.isNotBlank() }, year?.toString()).joinToString(" · "),
            index = index,
            count = ids.size,
            progress = { progress },
            // Forwards or back to that place in the album.
            onJump = { step += it - index },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/** The whole screen as one control, above the pictures. */
@Composable
private fun Gestures(onHold: (Boolean) -> Unit, onPrevious: () -> Unit, onNext: () -> Unit, onClose: () -> Unit) {
    val hold by rememberUpdatedState(onHold)
    val previous by rememberUpdatedState(onPrevious)
    val next by rememberUpdatedState(onNext)
    val close by rememberUpdatedState(onClose)
    val nextLabel = stringResource(R.string.slideshow_next)
    val previousLabel = stringResource(R.string.slideshow_previous)
    Box(
        Modifier
            .fillMaxSize()
            .semantics {
                onClick(nextLabel) {
                    next()
                    true
                }
                customActions = listOf(
                    CustomAccessibilityAction(previousLabel) {
                        previous()
                        true
                    }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    // Present so that a long press isn't taken for a tap.
                    onLongPress = {},
                    onPress = { at ->
                        hold(true)
                        val began = System.nanoTime()
                        val released = tryAwaitRelease()
                        hold(false)
                        if (released && (System.nanoTime() - began) / NANOS_PER_MS < TAP_MS) {
                            if (at.x < size.width / 3) previous() else next()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                var pulled = 0f
                detectVerticalDragGestures(
                    onDragStart = { pulled = 0f },
                    onDragEnd = { if (pulled > CLOSE_PULL.toPx()) close() }
                ) { change, amount ->
                    change.consume()
                    pulled += amount
                }
            }
    )
}

/** The album's name and place in it, a bar for this one, and a line for all of them to drag along. */
@Composable
private fun StoryBar(
    name: String,
    index: Int,
    count: Int,
    progress: () -> Float,
    onJump: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val jump by rememberUpdatedState(onJump)
    val seekLabel = stringResource(R.string.slideshow_position)
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xB3000000))))
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VoltLabel(name, Modifier.weight(1f), color = Color.White)
            VoltLabel(stringResource(R.string.slideshow_count, index + 1, count), color = Color.White)
        }
        Canvas(Modifier.fillMaxWidth().height(5.dp)) {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(BarRest, cornerRadius = round)
            drawRoundRect(accent, size = size.copy(width = size.width * progress()), cornerRadius = round)
        }
        if (count > 1) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .semantics {
                        contentDescription = seekLabel
                        progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..(count - 1).toFloat())
                        setProgress {
                            jump(it.roundToInt().coerceIn(0, count - 1))
                            true
                        }
                    }
                    .pointerInput(count) {
                        detectTapGestures { jump(placeAt(it.x, size.width, count)) }
                    }
                    .pointerInput(count) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            jump(placeAt(change.position.x, size.width, count))
                        }
                    }
            ) {
                val stroke = 2.dp.toPx()
                val y = center.y
                val x = size.width * (index + 1) / count
                drawLine(BarRest, Offset(0f, y), Offset(size.width, y), stroke, StrokeCap.Round)
                drawLine(Color.White, Offset(0f, y), Offset(x, y), stroke, StrokeCap.Round)
                drawCircle(Color.White, 4.dp.toPx(), Offset(x, y))
            }
        }
    }
}

private fun placeAt(x: Float, width: Int, count: Int) = (x / width * count).toInt().coerceIn(0, count - 1)

private val BarRest = Color(0x4DFFFFFF)
private val CLOSE_PULL = 120.dp
private const val NANOS_PER_MS = 1_000_000L

@Composable
private fun Slide(
    id: ItemId,
    current: Boolean,
    paused: Boolean,
    viewModel: SlideshowViewModel,
    onProgress: (Float) -> Unit,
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
        Media(shown, answer.getOrNull(), current, paused, onProgress, onDone)
    }
}

/** [file] is null if it couldn't be had. */
@Composable
private fun Media(
    shown: Item,
    file: File?,
    current: Boolean,
    paused: Boolean,
    onProgress: (Float) -> Unit,
    onDone: () -> Unit
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val video = shown.kind == ItemKind.VIDEO && file != null
    if (!video) {
        var elapsed by remember { mutableLongStateOf(0L) }
        var still by remember { mutableStateOf(false) }
        AsyncImage(
            model = file,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                // Drifts closer while it shows, unless animations are removed.
                val scale = if (still) 1f else 1f + ZOOM * elapsed / PHOTO_MS
                scaleX = scale
                scaleY = scale
            }
        )
        LaunchedEffect(current, paused) {
            still = coroutineContext[MotionDurationScale]?.scaleFactor == 0f
            if (current && !paused) {
                // Only counts down while it can be seen. Counted here rather than animated, so that
                // removing animations doesn't rush the show.
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    while (elapsed < PHOTO_MS) {
                        delay(TICK_MS)
                        elapsed += TICK_MS
                        onProgress((elapsed.toFloat() / PHOTO_MS).coerceAtMost(1f))
                    }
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
    VideoPlayer(file!!, { player = it }, { if (player === it) player = null }, {}, Modifier.fillMaxSize())
    val attached = player ?: return
    LaunchedEffect(attached, paused) { attached.playWhenReady = !paused }
    LaunchedEffect(attached) {
        while (true) {
            val length = attached.duration
            if (length > 0) onProgress((attached.currentPosition.toFloat() / length).coerceIn(0f, 1f))
            delay(TICK_MS)
        }
    }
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
