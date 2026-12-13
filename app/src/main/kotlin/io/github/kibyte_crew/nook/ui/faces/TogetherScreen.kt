package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.navigation.TogetherRoute
import io.github.kibyte_crew.nook.ui.designsystem.GridModel
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.MediaGrid
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The items every one of [people] is on, newest first. */
internal fun inAll(people: List<List<GridItem>>): List<GridItem> {
    if (people.size < 2) return emptyList()
    val rest = people.drop(1).map { list -> list.mapTo(HashSet()) { it.id } }
    return people.first().filter { item -> rest.all { item.id in it } }
}

@HiltViewModel
class TogetherViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val faces: FaceRepository,
    private val items: ItemRepository,
    private val settings: SettingsRepository
) : ViewModel() {
    val chosen = savedState.getStateFlow(CHOSEN, savedState.toRoute<TogetherRoute>().people)

    val people = shownPeople(faces, settings)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val shared = chosen
        .flatMapLatest { joined ->
            val ids = ids(joined)
            if (ids.size < 2) {
                flowOf(emptyList())
            } else {
                combine(ids.map(faces::observePersonItems)) { inAll(it.toList()) }
            }
        }
        .map { GridModel.of(it, headings = true) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as GridModel?)

    val columns = settings.settings.map { it.gridColumns }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 4)

    fun add(id: String) {
        savedState[CHOSEN] = (ids(chosen.value) + id).joinToString(",")
    }

    fun remove(id: String) {
        savedState[CHOSEN] = (ids(chosen.value) - id).joinToString(",")
    }

    fun thumbnailFile(id: ItemId): File = items.thumbnailFile(id)

    fun setColumns(value: Int) {
        viewModelScope.launch { settings.setGridColumns(value) }
    }

    fun ids(joined: String) = joined.split(',').filter { it.isNotEmpty() }

    private companion object {
        const val CHOSEN = "chosen"
    }
}

/** Only the photos with everyone picked in them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TogetherScreen(
    onBack: () -> Unit,
    /** An item tapped, with everyone picked, comma separated. */
    onOpenItem: (ItemId, String) -> Unit,
    viewModel: TogetherViewModel = hiltViewModel()
) {
    val joined by viewModel.chosen.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val model by viewModel.shared.collectAsStateWithLifecycle()
    val columns by viewModel.columns.collectAsStateWithLifecycle()
    val ids = viewModel.ids(joined)
    val chosen = ids.mapNotNull { id -> people.firstOrNull { it.id == id } }
    var adding by rememberSaveable { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    Scaffold(
        topBar = {
            HidingTitleBar(
                title = stringResource(R.string.faces_together),
                grid = grid,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            MediaGrid(
                model = model ?: GridModel.Empty,
                columns = columns,
                selection = emptySet(),
                state = grid,
                thumbnailFor = viewModel::thumbnailFile,
                onClick = { onOpenItem(it.id, joined) },
                onLongClick = {},
                onColumnsChange = viewModel::setColumns,
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding()
                ),
                header = {
                    Column(
                        Modifier.fillMaxWidth().animateContentSize().padding(bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Chosen(chosen, onRemove = viewModel::remove, onAdd = { adding = true })
                        val count = model?.count ?: 0
                        VoltLabel(
                            when {
                                chosen.size < 2 -> stringResource(R.string.faces_pick_two)
                                count == 0 -> stringResource(R.string.faces_none_together)
                                else -> pluralStringResource(R.plurals.item_count, count, count)
                            },
                            Modifier.landing(2).padding(horizontal = 24.dp),
                            maxLines = 2
                        )
                    }
                }
            )
        }
    }
    if (adding) {
        PersonPicker(
            people.filter { it.id !in ids && !it.hidden },
            onPick = {
                adding = false
                viewModel.add(it)
            },
            onNew = {},
            onDismiss = { adding = false },
            title = stringResource(R.string.faces_add_person),
            allowNew = false
        )
    }
}

/** The faces picked, each tapped to take it out again, and a button for one more. */
@Composable
private fun Chosen(chosen: List<PersonSummary>, onRemove: (String) -> Unit, onAdd: () -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth().landing(1),
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
    ) {
        items(chosen, key = { it.id }) { person ->
            val name = person.name.ifBlank { stringResource(R.string.faces_unnamed) }
            val remove = stringResource(R.string.faces_remove, name)
            Column(
                Modifier.animateItem().width(80.dp)
                    .clickable(role = Role.Button) { onRemove(person.id) }
                    .semantics { contentDescription = remove },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PersonFace(person, Modifier.size(72.dp))
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
        item(key = "add") {
            val add = stringResource(R.string.faces_add_person)
            Box(
                Modifier.animateItem().size(72.dp).clip(CircleShape).background(Volt.Surface)
                    .clickable(role = Role.Button, onClick = onAdd),
                Alignment.Center
            ) { Icon(Icons.Outlined.PersonAdd, add, tint = MaterialTheme.colorScheme.primary) }
        }
    }
}
