package io.github.kibyte_crew.nook.ui.faces

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.HidingTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.RisingBar
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.VoltSegments
import io.github.kibyte_crew.nook.ui.settings.AiViewModel
import io.github.kibyte_crew.nook.ui.settings.FaceStatus

/** Everyone, in a grid. Long press to choose several. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleScreen(
    onBack: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onReview: () -> Unit,
    onName: () -> Unit,
    onTogether: (List<String>) -> Unit,
    viewModel: FacesViewModel = hiltViewModel(),
    ai: AiViewModel = hiltViewModel()
) {
    val loaded by viewModel.people.collectAsStateWithLifecycle()
    val questions by viewModel.questions.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val people = loaded.orEmpty()
    val grid = rememberLazyGridState()
    var filter by rememberSaveable { mutableStateOf(PeopleFilter.ALL) }
    var search by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var merging by rememberSaveable { mutableStateOf(false) }
    var downloading by rememberSaveable { mutableStateOf(false) }
    val shown = people.matching(filter).filter {
        search.isBlank() || it.name.contains(search.trim(), ignoreCase = true)
    }
    val chosen = people.filter { it.id in picked }
    val selecting = chosen.isNotEmpty()
    val unnamed = people.count { it.name.isBlank() && !it.hidden }
    val haptics = LocalHapticFeedback.current

    fun toggle(id: String) {
        picked = if (id in picked) picked - id else picked + id
    }
    BackHandler(enabled = selecting) { picked = emptyList() }

    Scaffold(
        topBar = {
            HidingTitleBar(
                title = if (selecting) {
                    stringResource(R.string.faces_selected, chosen.size)
                } else {
                    stringResource(R.string.faces_title)
                },
                grid = grid,
                navigationIcon = {
                    IconButton(onClick = { if (selecting) picked = emptyList() else onBack() }) {
                        if (selecting) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.action_cancel))
                        } else {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                        }
                    }
                },
                actions = {
                    if (!selecting && people.size > 1) {
                        IconButton(onClick = { onTogether(emptyList()) }) {
                            Icon(Icons.Outlined.Group, stringResource(R.string.faces_together))
                        }
                    }
                },
                controls = if (people.isEmpty()) {
                    null
                } else {
                    {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            VoltSegments(PeopleFilter.entries, filter, { stringResource(it.label) }, { filter = it })
                        }
                    }
                }
            )
        },
        bottomBar = {
            RisingBar(selecting) {
                Tray(
                    canMerge = chosen.size > 1,
                    hidden = filter == PeopleFilter.HIDDEN,
                    onMerge = { merging = true },
                    onHide = {
                        viewModel.setHidden(picked, filter != PeopleFilter.HIDDEN)
                        picked = emptyList()
                    },
                    onTogether = {
                        onTogether(picked)
                        picked = emptyList()
                    }
                )
            }
        }
    ) { padding ->
        if (loaded == null) return@Scaffold
        AnimatedContent(
            targetState = people.isEmpty(),
            transitionSpec = { fadeIn(tween(MOTION_MS)) togetherWith fadeOut(tween(MOTION_MS)) },
            label = "faces page"
        ) { none ->
            if (none) {
                Nobody(status, onRetry = ai::retry, onTurnOn = { downloading = true })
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
                    item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
                        SearchField(
                            search,
                            stringResource(R.string.faces_search),
                            { search = it },
                            Modifier.animateItem().landing(0)
                        )
                    }
                    status.fraction()?.let { fraction ->
                        item(key = "progress", span = { GridItemSpan(maxLineSpan) }) {
                            Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                VoltLabel(progressText(status), color = Volt.TextDim)
                                FaceProgress(fraction)
                            }
                        }
                    }
                    if (questions > 0 && !selecting && search.isBlank()) {
                        item(key = "review", span = { GridItemSpan(maxLineSpan) }) {
                            FaceCard(
                                Icons.Outlined.Face,
                                pluralStringResource(R.plurals.faces_to_check, questions, questions),
                                onReview,
                                Modifier.animateItem().landing(1)
                            )
                        }
                    }
                    if (unnamed > 0 && !selecting && search.isBlank()) {
                        item(key = "name", span = { GridItemSpan(maxLineSpan) }) {
                            FaceCard(
                                Icons.Outlined.Edit,
                                pluralStringResource(R.plurals.faces_to_name, unnamed, unnamed),
                                onName,
                                Modifier.animateItem().landing(2)
                            )
                        }
                    }
                    if (shown.isEmpty()) {
                        item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                Modifier.animateItem().fillMaxWidth().padding(top = 48.dp).landing(0),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VoltLabel(stringResource(R.string.faces_none_here), size = 12.sp)
                                Text(
                                    stringResource(noneHint(filter, search.isNotBlank())),
                                    color = Volt.TextDim,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    itemsIndexed(shown, key = { _, person -> person.id }) { index, person ->
                        Box(Modifier.animateItem().landing(index + 3), Alignment.Center) {
                            Choice(
                                person,
                                selected = person.id in picked,
                                onClick = { if (selecting) toggle(person.id) else onOpenPerson(person.id) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    toggle(person.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (downloading) DownloadFacesSheet({ downloading = false }, ai)
    val kept = keeper(chosen)
    if (merging && kept != null) {
        ConfirmSheet(
            title = stringResource(R.string.faces_merge_many_title, chosen.size),
            text = stringResource(
                R.string.faces_merge_body,
                kept.name.ifBlank { stringResource(R.string.faces_unnamed) }
            ),
            confirmLabel = stringResource(R.string.faces_merge),
            onConfirm = {
                merging = false
                viewModel.merge(kept.id, picked)
                picked = emptyList()
            },
            onDismiss = { merging = false }
        )
    }
}

/** Why the page is empty. */
@Composable
private fun Nobody(status: FaceStatus, onRetry: () -> Unit, onTurnOn: () -> Unit) {
    when (status) {
        FaceStatus.Off -> FaceState(
            stringResource(R.string.faces_find_title),
            stringResource(R.string.faces_setting_body),
            action = stringResource(R.string.faces_turn_on),
            onAction = onTurnOn
        )
        is FaceStatus.Downloading, is FaceStatus.Scanning -> FaceState(
            stringResource(R.string.faces_looking_title),
            progressText(status),
            busy = true,
            fraction = status.fraction()
        )
        FaceStatus.DownloadFailed -> FaceState(
            stringResource(R.string.faces_failed_title),
            stringResource(R.string.faces_failed_body),
            action = stringResource(R.string.faces_try_again),
            onAction = onRetry
        )
        FaceStatus.Paused -> FaceState(
            stringResource(R.string.faces_paused_title),
            stringResource(R.string.faces_paused)
        )
        is FaceStatus.Waiting -> FaceState(
            stringResource(R.string.faces_waiting_title),
            pluralStringResource(R.plurals.faces_waiting, status.left, status.left)
        )
        is FaceStatus.Ready -> FaceState(
            stringResource(R.string.faces_nobody_title),
            stringResource(R.string.faces_empty)
        )
    }
}

@Composable
private fun progressText(status: FaceStatus): String = when (status) {
    is FaceStatus.Downloading -> stringResource(R.string.faces_downloading, status.percent)
    is FaceStatus.Scanning -> stringResource(R.string.faces_scanning, status.done, status.total)
    else -> ""
}

private fun noneHint(filter: PeopleFilter, searching: Boolean): Int = when {
    searching -> R.string.faces_none_search
    filter == PeopleFilter.HIDDEN -> R.string.faces_none_hidden
    filter == PeopleFilter.NAMED -> R.string.faces_none_named
    filter == PeopleFilter.UNNAMED -> R.string.faces_none_unnamed
    else -> R.string.faces_none_hidden
}

/** A person in the grid; chosen ones shrink inside an accent ring. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Choice(person: PersonSummary, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val ring by animateDpAsState(if (selected) 3.dp else 0.dp, tween(MOTION_MS), label = "ring")
    val size by animateFloatAsState(if (selected) CHOSEN_SCALE else 1f, tween(MOTION_MS), label = "chosen")
    Column(
        Modifier
            .width(96.dp)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val accent = MaterialTheme.colorScheme.primary
        Box(
            Modifier.size(88.dp).then(if (ring > 0.dp) Modifier.border(ring, accent, CircleShape) else Modifier),
            Alignment.Center
        ) {
            PersonFace(
                person,
                Modifier.size(88.dp).graphicsLayer {
                    scaleX = size
                    scaleY = size
                }
            )
        }
        Text(
            person.name.ifBlank { stringResource(R.string.faces_add_name) },
            style = MaterialTheme.typography.labelLarge,
            color = if (person.name.isBlank()) Volt.TextDim else Volt.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
        Text(
            pluralStringResource(R.plurals.item_count, person.photos, person.photos),
            style = MaterialTheme.typography.labelMedium,
            color = Volt.TextDim
        )
    }
}

/** What can be done with the people chosen. */
@Composable
private fun Tray(canMerge: Boolean, hidden: Boolean, onMerge: () -> Unit, onHide: () -> Unit, onTogether: () -> Unit) {
    FlowRow(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Volt.Surface)
            .navigationBarsPadding()
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        VoltButton(
            stringResource(R.string.faces_merge),
            onMerge,
            icon = Icons.AutoMirrored.Outlined.MergeType,
            enabled = canMerge
        )
        VoltButton(
            stringResource(if (hidden) R.string.faces_unhide else R.string.faces_hide),
            onHide,
            icon = if (hidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff
        )
        VoltButton(
            stringResource(R.string.faces_together),
            onTogether,
            icon = Icons.Outlined.Group,
            enabled = canMerge
        )
    }
}

private const val CHOSEN_SCALE = 0.86f
