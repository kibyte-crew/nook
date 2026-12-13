package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.data.faces.nameTaken
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class NameViewModel @Inject constructor(
    private val faces: FaceRepository,
    private val items: ItemRepository,
    settings: SettingsRepository
) : ViewModel() {
    val people = shownPeople(faces, settings)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as List<PersonSummary>?)

    val names = faces.observeNames()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** A few of their photos, to tell who it is by. */
    suspend fun samples(person: String): List<File> =
        faces.observePersonItems(person).first().take(SAMPLES).map { items.thumbnailFile(it.id) }

    fun name(person: String, name: String) {
        viewModelScope.launch { faces.rename(person, name) }
    }

    /** [unnamed] turns out to be someone already known. */
    fun merge(unnamed: String, known: String) {
        viewModelScope.launch { faces.merge(unnamed, known) }
    }

    fun hide(person: String) {
        viewModelScope.launch { faces.setHidden(person, true) }
    }

    private companion object {
        const val SAMPLES = 3
    }
}

/** The unnamed, one after another, those in most photos first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NameScreen(onBack: () -> Unit, viewModel: NameViewModel = hiltViewModel()) {
    val people by viewModel.people.collectAsStateWithLifecycle()
    val names by viewModel.names.collectAsStateWithLifecycle()
    // Fixed on arrival, so naming someone doesn't shift the rest along.
    var queue by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(people) {
        if (queue == null) queue = people?.filter { it.name.isBlank() && !it.hidden }?.map { it.id }
    }
    val ids = queue ?: return
    // Past the last, or nobody to begin with.
    LaunchedEffect(index, ids) { if (index >= ids.size) onBack() }
    if (index >= ids.size) return

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.action_done))
                    }
                },
                actions = {
                    VoltLabel(
                        stringResource(R.string.faces_review_progress, index + 1, ids.size),
                        Modifier.padding(end = 16.dp)
                    )
                }
            )
        }
    ) { padding ->
        AnimatedContent(
            targetState = index,
            transitionSpec = {
                (slideInHorizontally(tween(MOTION_MS)) { it / 3 } + fadeIn(tween(MOTION_MS)))
                    .togetherWith(slideOutHorizontally(tween(MOTION_MS)) { -it / 3 } + fadeOut(tween(MOTION_MS)))
            },
            label = "who",
            modifier = Modifier.fillMaxSize().padding(padding).imePadding()
        ) { at ->
            val person = people?.firstOrNull { it.id == ids.getOrNull(at) }
            if (person == null) {
                // Merged or gone since the list was made.
                LaunchedEffect(at) { if (at == index && people != null) index++ }
            } else {
                Who(
                    person,
                    known = people.orEmpty().filter { it.name.isNotBlank() && !it.hidden },
                    taken = names,
                    viewModel = viewModel,
                    onNext = { if (at == index) index++ }
                )
            }
        }
    }
}

@Composable
private fun Who(
    person: PersonSummary,
    known: List<PersonSummary>,
    taken: List<String>,
    viewModel: NameViewModel,
    onNext: () -> Unit
) {
    var typed by rememberSaveable(person.id) { mutableStateOf("") }
    var samples by rememberSaveable(person.id) { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(person.id) { samples = viewModel.samples(person.id).map { it.path } }
    val matching = known.filter { typed.isBlank() || it.name.contains(typed.trim(), ignoreCase = true) }
    val used = nameTaken(typed, taken)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VoltHeading(stringResource(R.string.faces_who), Modifier.landing(0), size = 36.sp, maxLines = 2)
        PersonFace(person, Modifier.landing(1).size(168.dp))
        VoltLabel(
            pluralStringResource(R.plurals.faces_appears, person.photos, person.photos),
            Modifier.landing(2),
            maxLines = 2
        )
        Row(Modifier.landing(3), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            samples.forEach {
                AsyncImage(
                    File(it),
                    contentDescription = null,
                    Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )
            }
        }
        SearchField(typed, stringResource(R.string.faces_type_name), {
            typed = it.take(NAME_LIMIT)
        }, Modifier.landing(4))
        if (used) {
            // Someone has it: tapping their face below says it is the same person.
            VoltLabel(stringResource(R.string.faces_tap_same), maxLines = 2)
        }
        LazyRow(
            Modifier.fillMaxWidth().landing(5),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(matching, key = { it.id }) { other ->
                Column(
                    Modifier.animateItem().width(64.dp).clickable(role = Role.Button) {
                        viewModel.merge(person.id, other.id)
                        onNext()
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PersonFace(other, Modifier.size(52.dp))
                    Text(other.name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
        FlowRow(
            Modifier.landing(6),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VoltButton(stringResource(R.string.faces_skip), onNext)
            VoltButton(
                stringResource(R.string.faces_hide),
                {
                    viewModel.hide(person.id)
                    onNext()
                }
            )
            VoltButton(
                stringResource(R.string.action_save),
                {
                    viewModel.name(person.id, typed)
                    onNext()
                },
                enabled = typed.isNotBlank() && !used
            )
        }
        Box(Modifier.size(8.dp))
    }
}

private const val NAME_LIMIT = 60
