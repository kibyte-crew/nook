package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.rememberAsyncImagePainter
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.FaceBox
import io.github.kibyte_crew.nook.data.faces.FaceQuestion
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.SheetRow
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.viewer.onScreen
import kotlinx.coroutines.launch

private val FACE = 132.dp
private val CARD = RoundedCornerShape(18.dp)

/** One doubtful or likely face at a time: yes or no, by button or swipe. Each answer can be undone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(onBack: () -> Unit, viewModel: ReviewViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val names by viewModel.names.collectAsStateWithLifecycle()
    val asking = state as? ReviewState.Asking
    // The question the "who is it" sheet is for.
    var saidNo by remember(asking?.round?.current) { mutableStateOf<FaceQuestion?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                    }
                }
            )
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
                UndoBar(asking?.undo ?: (state as? ReviewState.Done)?.undo, viewModel::undo)
                if (asking != null) {
                    val question = asking.round.current
                    Row(
                        Modifier.fillMaxWidth().landing(3),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoltButton(
                            stringResource(R.string.faces_review_no),
                            { saidNo = question },
                            Modifier.weight(1f),
                            icon = Icons.Rounded.Close,
                            enabled = !asking.round.answering,
                            destructive = true
                        )
                        VoltButton(
                            stringResource(R.string.faces_review_yes),
                            { viewModel.yes(question) },
                            Modifier.weight(1f),
                            icon = Icons.Rounded.Check,
                            enabled = !asking.round.answering
                        )
                    }
                }
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = state,
            contentKey = { (it as? ReviewState.Asking)?.round?.current?.faceId ?: it::class },
            transitionSpec = {
                (slideInHorizontally(tween(MOTION_MS)) { it / 3 } + fadeIn(tween(MOTION_MS)))
                    .togetherWith(slideOutHorizontally(tween(MOTION_MS)) { -it / 3 } + fadeOut(tween(MOTION_MS)))
            },
            label = "question",
            modifier = Modifier.fillMaxSize().padding(padding)
        ) { shown ->
            when (shown) {
                is ReviewState.Asking -> Question(
                    shown,
                    people.firstOrNull { it.id == shown.round.current.personId },
                    onYes = { viewModel.yes(shown.round.current) },
                    onNo = { saidNo = shown.round.current }
                )
                is ReviewState.Done -> FaceState(
                    stringResource(R.string.faces_checked_title),
                    stringResource(R.string.faces_checked_body),
                    action = stringResource(R.string.action_done),
                    onAction = onBack
                )
                ReviewState.Loading -> Box(Modifier.fillMaxSize())
            }
        }
    }

    saidNo?.let { question ->
        PersonPicker(
            people.filter { it.id != question.personId },
            onPick = { viewModel.someoneElse(question, it) },
            onNew = { viewModel.newName(question, it) },
            onDismiss = { saidNo = null },
            taken = names
        ) { close ->
            SheetRow(Icons.Outlined.PersonOff, stringResource(R.string.faces_review_unknown)) {
                close { viewModel.dontKnow(question) }
            }
            SheetRow(Icons.Outlined.DeleteForever, stringResource(R.string.faces_not_face), destructive = true) {
                close { viewModel.notAFace(question) }
            }
        }
    }
}

/** What was just answered, with a way back. */
@Composable
private fun UndoBar(undo: Undo?, onUndo: () -> Unit) {
    // Kept while the bar leaves.
    val last = remember { mutableStateOf(undo) }
    if (undo != null) last.value = undo
    AnimatedVisibility(
        undo != null,
        enter = expandVertically(tween(MOTION_MS)) + fadeIn(tween(MOTION_MS)),
        exit = shrinkVertically(tween(MOTION_MS)) + fadeOut(tween(MOTION_MS))
    ) {
        val shown = last.value ?: return@AnimatedVisibility
        Row(
            Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(CircleShape).background(Volt.Surface)
                .padding(start = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoltLabel(
                stringResource(
                    if (shown.yes) R.string.faces_marked else R.string.faces_marked_not,
                    shown.name.ifBlank { stringResource(R.string.faces_unnamed) }
                ),
                Modifier.weight(1f),
                color = Volt.Text,
                maxLines = 2
            )
            VoltLabel(
                stringResource(R.string.action_undo),
                Modifier.clickable(role = Role.Button, onClick = onUndo).padding(horizontal = 18.dp, vertical = 14.dp),
                color = MaterialTheme.colorScheme.primary,
                size = 13.sp
            )
        }
    }
}

/** The face beside the person's picture, then the whole photo with the face boxed. Swipeable. */
@Composable
private fun Question(asking: ReviewState.Asking, person: PersonSummary?, onYes: () -> Unit, onNo: () -> Unit) {
    val question = asking.round.current
    val painter = rememberAsyncImagePainter(asking.picture)
    val loaded by painter.state.collectAsStateWithLifecycle()
    val image = loaded.painter?.intrinsicSize
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val yes by rememberUpdatedState(onYes)
    val no by rememberUpdatedState(onNo)
    val far = with(LocalDensity.current) { SWIPE.toPx() }
    Column(
        Modifier
            .fillMaxSize()
            .draggable(
                rememberDraggableState { scope.launch { drag.snapTo(drag.value + it) } },
                Orientation.Horizontal,
                enabled = !asking.round.answering,
                onDragStopped = {
                    if (drag.value > far) {
                        yes()
                    } else if (drag.value < -far) {
                        no()
                    }
                    drag.animateTo(0f, tween(MOTION_MS))
                }
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VoltHeading(
            stringResource(R.string.faces_review_question, question.personName),
            Modifier.landing(0),
            size = 36.sp,
            maxLines = 3
        )
        VoltLabel(
            stringResource(R.string.faces_review_progress, asking.round.position, asking.round.total),
            Modifier.landing(1),
            color = Volt.TextDim,
            size = 12.sp
        )
        FaceProgress((asking.round.position - 1f) / asking.round.total)
        Column(
            Modifier.graphicsLayer {
                translationX = drag.value
                rotationZ = drag.value / far * TILT
            },
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.landing(2), Alignment.Center) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Face(painter, image, question.box)
                    if (person != null) PersonFace(person, Modifier.size(FACE))
                }
                // What letting go here would answer.
                Verdict(drag.value > 0, { (kotlin.math.abs(drag.value) / far).coerceIn(0f, 1f) })
            }
            Box(Modifier.landing(3)) { Photo(painter, image, question.box) }
        }
    }
}

@Composable
private fun Verdict(yes: Boolean, strength: () -> Float) {
    val colour = if (yes) MaterialTheme.colorScheme.primary else Volt.Destructive
    VoltHeading(
        stringResource(if (yes) R.string.faces_review_yes else R.string.faces_review_no),
        Modifier.graphicsLayer { alpha = strength() }.clip(CircleShape).background(colour)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        size = 32.sp,
        color = androidx.compose.ui.graphics.Color.Black
    )
}

@Composable
private fun Face(painter: Painter, image: Size?, box: FaceBox) {
    Box(
        Modifier
            .size(FACE)
            .clip(CARD)
            .background(Volt.Surface)
            .clipToBounds()
            .drawBehind {
                if (image == null) return@drawBehind
                val at = faceCrop(box, image, size.width)
                translate(at.left, at.top) { with(painter) { draw(at.size) } }
            }
    )
}

@Composable
private fun Photo(painter: Painter, image: Size?, box: FaceBox) {
    if (image == null || image.width <= 0 || image.height <= 0) return
    val accent = MaterialTheme.colorScheme.primary
    // The box closes in on the face as the question arrives.
    val closing = remember { Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(box) { closing.animateTo(0f, tween(MOTION_MS * 2)) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val viewport = Size(constraints.maxWidth.toFloat(), constraints.maxWidth * image.height / image.width)
        val face = onScreen(box, image, viewport)
        with(LocalDensity.current) {
            Box(
                Modifier
                    .size(viewport.width.toDp(), viewport.height.toDp())
                    .clip(CARD)
                    .drawBehind { with(painter) { draw(size) } }
            )
            Box(
                Modifier
                    .offset(face.left.toDp(), face.top.toDp())
                    .size(face.width.toDp(), face.height.toDp())
                    .graphicsLayer {
                        scaleX = 1f + closing.value
                        scaleY = 1f + closing.value
                        alpha = 1f - closing.value
                    }
                    .border(2.dp, accent, RoundedCornerShape(10.dp))
            )
        }
    }
}

private val SWIPE = 96.dp
private const val TILT = 4f
