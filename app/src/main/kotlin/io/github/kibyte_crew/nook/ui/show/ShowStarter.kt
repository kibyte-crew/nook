package io.github.kibyte_crew.nook.ui.show

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions

/** Returns what starts a show of the items given: it asks first, and says if there is no lock. */
@Composable
fun rememberShowStarter(viewModel: ShowViewModel = hiltViewModel()): (List<ItemId>) -> Unit {
    var asking by remember { mutableStateOf<List<ItemId>?>(null) }
    val canShow by viewModel.canShow.collectAsStateWithLifecycle()
    asking?.let { ids ->
        BottomSheet({ asking = null }, stringResource(R.string.show_title)) { close ->
            val locked = canShow == true
            Text(
                stringResource(if (locked) R.string.show_body else R.string.show_needs_lock),
                Modifier.padding(horizontal = 24.dp)
            )
            if (locked) {
                SheetActions(
                    confirmLabel = stringResource(R.string.show_start),
                    onConfirm = { close { viewModel.start(ids, pin = false) } },
                    onCancel = { close { asking = null } }
                )
                TextButton(
                    onClick = { close { viewModel.start(ids, pin = true) } },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) { Text(stringResource(R.string.show_start_pinned)) }
            } else {
                SheetActions(stringResource(R.string.action_ok), { close { asking = null } })
            }
        }
    }
    return { asking = it.takeIf(List<ItemId>::isNotEmpty) }
}
