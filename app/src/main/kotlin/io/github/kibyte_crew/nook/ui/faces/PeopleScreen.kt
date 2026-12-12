package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.EmptyState
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.VoltSegments

/** Everyone, in a grid. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleScreen(
    onBack: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onReview: () -> Unit,
    viewModel: FacesViewModel = hiltViewModel()
) {
    val canReview by viewModel.canReview.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val grid = rememberLazyGridState()
    var filter by rememberSaveable { mutableStateOf(PeopleFilter.ALL) }
    val shown = people.matching(filter)
    Scaffold(
        topBar = {
            HidingTitleBar(
                title = stringResource(R.string.faces_title),
                grid = grid,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                controls = if (people.isEmpty()) {
                    null
                } else {
                    { FilterBar(filter) { filter = it } }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            if (people.isEmpty()) {
                EmptyState(icon = Icons.Outlined.Face, message = stringResource(R.string.faces_empty))
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(108.dp),
                    state = grid,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = padding.calculateBottomPadding() + 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    if (canReview) {
                        item(key = "review", span = { GridItemSpan(maxLineSpan) }) { ReviewBanner(onReview) }
                    }
                    if (shown.isEmpty()) {
                        item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                            Box(Modifier.fillMaxWidth().padding(top = 48.dp), Alignment.Center) {
                                VoltLabel(stringResource(R.string.faces_none_here), size = 12.sp)
                            }
                        }
                    }
                    items(shown, key = { it.id }) { person ->
                        Box(Modifier.wrapContentWidth()) {
                            PersonTile(
                                person,
                                88.dp,
                                pluralStringResource(R.plurals.item_count, person.photos, person.photos)
                            ) { onOpenPerson(person.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterBar(selected: PeopleFilter, onSelect: (PeopleFilter) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        VoltSegments(PeopleFilter.entries, selected, { stringResource(it.label) }, onSelect)
    }
}

/** Offers to go through the faces Nook is unsure of. */
@Composable
private fun ReviewBanner(onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Volt.Surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Face, contentDescription = null, tint = accent)
        VoltLabel(
            stringResource(R.string.faces_review),
            Modifier.weight(1f),
            color = Volt.Text,
            size = 12.sp,
            maxLines = 2
        )
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = accent)
    }
}
