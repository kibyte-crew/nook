package io.github.kibyte_crew.nook.ui.trash

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.TrashRepository
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Call with what was just moved to Trash, to offer to bring it back. */
val LocalOfferUndo = staticCompositionLocalOf<(Collection<ItemId>) -> Unit> { {} }

@HiltViewModel
class TrashUndoViewModel @Inject constructor(private val trash: TrashRepository) : ViewModel() {
    fun undo(ids: List<ItemId>) {
        viewModelScope.launch { trash.restore(ids) }
    }
}

/**
 * The function behind [LocalOfferUndo], showing its offer in [host]. The host sits above the
 * screens, so the offer outlasts the one that made it; the ids are dropped with it on locking.
 */
@Composable
fun rememberTrashUndo(
    host: SnackbarHostState,
    viewModel: TrashUndoViewModel = hiltViewModel()
): (Collection<ItemId>) -> Unit {
    val scope = rememberCoroutineScope()
    val message = stringResource(R.string.trash_moved)
    val action = stringResource(R.string.action_undo)
    return remember(host, viewModel, message, action) {
        { ids ->
            val moved = ids.toList()
            scope.launch {
                // Only the latest move is offered.
                host.currentSnackbarData?.dismiss()
                val result = host.showSnackbar(message, action, duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed) viewModel.undo(moved)
            }
        }
    }
}
