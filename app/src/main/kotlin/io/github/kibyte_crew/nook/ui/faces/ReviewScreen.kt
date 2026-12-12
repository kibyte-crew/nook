package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.rememberAsyncImagePainter
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.FaceBox
import io.github.kibyte_crew.nook.data.faces.FaceQuestion
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.ui.designsystem.SheetRow
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.viewer.onScreen

private val FACE = 132.dp
private val CARD = RoundedCornerShape(18.dp)

/** One doubtful or likely face at a time: yes or no. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(onBack: () -> Unit, viewModel: ReviewViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val names by viewModel.names.collectAsStateWithLifecycle()
    LaunchedEffect(state) { if (state == ReviewState.Done) onBack() }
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
            if (asking != null) {
                val question = asking.round.current
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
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
    ) { padding ->
        if (asking != null) {
            val person = people.firstOrNull { it.id == asking.round.current.personId }
            Question(asking, person, Modifier.fillMaxSize().padding(padding))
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

/** The face beside the person's picture, then the whole photo with the face boxed. */
@Composable
private fun Question(asking: ReviewState.Asking, person: PersonSummary?, modifier: Modifier) {
    val question = asking.round.current
    val painter = rememberAsyncImagePainter(asking.picture)
    val loaded by painter.state.collectAsStateWithLifecycle()
    val image = loaded.painter?.intrinsicSize
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VoltHeading(stringResource(R.string.faces_review_question, question.personName), size = 36.sp)
        VoltLabel(
            stringResource(R.string.faces_review_progress, asking.round.position, asking.round.total),
            color = Volt.TextDim,
            size = 12.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Face(painter, image, question.box)
            if (person != null) PersonFace(person, Modifier.size(FACE))
        }
        Photo(painter, image, question.box)
    }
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
                    .border(2.dp, accent, RoundedCornerShape(10.dp))
            )
        }
    }
}
