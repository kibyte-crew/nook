package io.github.kibyte_crew.nook.ui.designsystem

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId

/** The most items that can be selected at once. */
const val MAX_SELECTION = 300

/** Multi-selection shared by the grids. Survives rotation. */
class SelectionState(initial: Set<ItemId> = emptySet()) {
    var ids by mutableStateOf(initial)
        private set

    /** Told when something couldn't be selected because of [MAX_SELECTION]. */
    var onLimit: () -> Unit = {}

    val active: Boolean get() = ids.isNotEmpty()

    val count: Int get() = ids.size

    /** True when everything that can be selected out of [total] items is. */
    fun isFull(total: Int): Boolean = total > 0 && count >= minOf(total, MAX_SELECTION)

    fun toggle(id: ItemId) {
        when {
            id in ids -> ids = ids - id
            count < MAX_SELECTION -> ids = ids + id
            else -> onLimit()
        }
    }

    /** Takes the first [MAX_SELECTION] in the order shown. */
    fun selectAll(all: Collection<ItemId>) {
        ids = all.take(MAX_SELECTION).toSet()
        if (all.size > MAX_SELECTION) onLimit()
    }

    fun clear() {
        ids = emptySet()
    }

    /** A drag: [base], what was chosen when it began, with [range] added or taken away. */
    fun drag(base: Set<ItemId>, range: List<ItemId>, adding: Boolean) {
        if (!adding) {
            ids = base - range.toSet()
            return
        }
        val extra = range.filterNot { it in base }
        val room = MAX_SELECTION - base.size
        val next = base + extra.take(room)
        if (extra.size > room && next != ids) onLimit()
        ids = next
    }

    companion object {
        val Saver: Saver<SelectionState, Any> = listSaver(
            save = { state -> state.ids.map { it.value } },
            restore = { saved -> SelectionState(saved.map(::ItemId).toSet()) }
        )
    }
}

@Composable
fun rememberSelectionState(): SelectionState {
    val state = rememberSaveable(saver = SelectionState.Saver) { SelectionState() }
    val context = LocalContext.current
    val message = stringResource(R.string.selection_limit, MAX_SELECTION)
    state.onLimit = { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    return state
}
