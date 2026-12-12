package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.data.faces.nameTaken
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.CloseSheet
import io.github.kibyte_crew.nook.ui.designsystem.SheetActions

private const val NAME_LENGTH = 60

/** Choose who this is, from those there are or by a new name. */
@Composable
fun PersonPicker(
    people: List<PersonSummary>,
    onPick: (String) -> Unit,
    onNew: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.faces_who),
    allowNew: Boolean = true,
    /** Names someone already has; a new person can't take one. */
    taken: List<String> = emptyList(),
    /** Other things to do about the same face. */
    more: @Composable ColumnScope.(CloseSheet) -> Unit = {}
) {
    var name by rememberSaveable { mutableStateOf("") }
    BottomSheet(onDismiss, title) { close ->
        if (people.isNotEmpty()) {
            LazyRow(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(people, key = { it.id }) { person ->
                    Column(
                        Modifier.width(72.dp).clickable(role = Role.Button) { close { onPick(person.id) } },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PersonFace(person, Modifier.size(64.dp))
                        Text(
                            person.name.ifBlank { stringResource(R.string.faces_unnamed) },
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
        if (!allowNew) {
            more(close)
            Row(Modifier.padding(top = 12.dp)) { SheetActions(onCancel = { close(onDismiss) }) }
            return@BottomSheet
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(NAME_LENGTH) },
            label = { Text(stringResource(R.string.faces_new_name)) },
            singleLine = true,
            isError = nameTaken(name, taken),
            supportingText = if (nameTaken(name, taken)) {
                { Text(stringResource(R.string.faces_name_taken)) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
        )
        more(close)
        Row(Modifier.padding(top = 12.dp)) {
            SheetActions(
                confirmLabel = stringResource(R.string.action_save),
                onConfirm = { close { onNew(name) } },
                onCancel = { close(onDismiss) },
                enabled = name.isNotBlank() && !nameTaken(name, taken)
            )
        }
    }
}

/** A person's picture, round. */
@Composable
fun PersonFace(person: PersonSummary, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        Alignment.Center
    ) {
        Icon(Icons.Outlined.Face, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        person.cover?.let {
            AsyncImage(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}
