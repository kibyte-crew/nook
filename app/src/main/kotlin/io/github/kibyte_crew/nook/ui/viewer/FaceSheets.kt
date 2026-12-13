package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PhotoFace
import io.github.kibyte_crew.nook.data.faces.TapResult
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.designsystem.SheetRow
import io.github.kibyte_crew.nook.ui.faces.PersonPicker

/** The sheet for a tapped box, or for tagging someone who has none. */
@Composable
internal fun FaceSheets(
    item: ItemId,
    face: PhotoFace?,
    adding: Boolean,
    /** A face just pointed at, waiting for a name. */
    tapped: TapResult.New?,
    viewModel: FaceTagViewModel,
    people: List<io.github.kibyte_crew.nook.data.faces.PersonSummary>,
    onDone: () -> Unit
) {
    val names by viewModel.names.collectAsStateWithLifecycle()

    val suggested by produceState(emptyList<String>(), face?.id, tapped) {
        value = when {
            tapped != null -> viewModel.looksLike(tapped)
            face != null -> viewModel.looksLike(face)
            else -> emptyList()
        }
    }

    fun then(action: () -> Unit) {
        onDone()
        action()
    }
    if (tapped != null) {
        PersonPicker(
            people,
            onPick = { then { viewModel.addTapped(tapped, it) } },
            onNew = { then { viewModel.addTappedNew(tapped, it) } },
            onDismiss = onDone,
            taken = names,
            title = stringResource(R.string.faces_who),
            suggested = suggested
        ) {
            if (tapped.embedding == null) {
                Text(
                    stringResource(R.string.faces_unread),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }
    } else if (face != null) {
        PersonPicker(
            people.filter { it.id != face.personId },
            onPick = { then { viewModel.assign(face, it) } },
            onNew = { then { viewModel.name(face, it) } },
            onDismiss = onDone,
            taken = names,
            title = face.name.ifBlank { stringResource(R.string.faces_who) },
            suggested = suggested
        ) { close ->
            if (face.personId != null) {
                SheetRow(Icons.Outlined.PersonRemove, stringResource(R.string.faces_not_person)) {
                    close { then { viewModel.notThisPerson(face, item) } }
                }
            }
            SheetRow(Icons.Outlined.DeleteForever, stringResource(R.string.faces_not_face), destructive = true) {
                close { then { viewModel.remove(face) } }
            }
        }
    } else if (adding) {
        PersonPicker(
            people,
            onPick = { then { viewModel.add(item, it) } },
            onNew = { then { viewModel.addNew(item, it) } },
            onDismiss = onDone,
            taken = names,
            title = stringResource(R.string.faces_add_person)
        )
    }
}
