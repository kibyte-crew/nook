package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.pluralStringResource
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
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel

private const val NAME_LENGTH = 60

/**
 * Choose who this is, from those there are or by a new name. The one field both searches and names.
 * Without [allowNew] it is a searchable list.
 */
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
    /** Who it looks like, shown first. */
    suggested: List<String> = emptyList(),
    /** Other things to do about the same face. */
    more: @Composable ColumnScope.(CloseSheet) -> Unit = {}
) {
    var typed by rememberSaveable { mutableStateOf("") }
    val matching = people.filter { typed.isBlank() || it.name.contains(typed.trim(), ignoreCase = true) }
    val likely = suggested.mapNotNull { id -> people.firstOrNull { it.id == id } }.filter { typed.isBlank() }
    BottomSheet(onDismiss, title) { close ->
        fun pick(id: String) = close { onPick(id) }
        if (allowNew) {
            if (likely.isNotEmpty()) {
                VoltLabel(
                    stringResource(R.string.faces_looks_like),
                    Modifier.padding(horizontal = 24.dp),
                    color = MaterialTheme.colorScheme.primary
                )
                Faces(likely, ::pick)
                VoltLabel(stringResource(R.string.faces_everyone), Modifier.padding(horizontal = 24.dp))
            }
            if (matching.isNotEmpty()) Faces(matching, ::pick)
        }
        SearchField(
            typed,
            stringResource(if (allowNew) R.string.faces_new_or_search else R.string.faces_search),
            { typed = it.take(NAME_LENGTH) },
            Modifier.padding(horizontal = 24.dp)
        )
        if (!allowNew) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                itemsIndexed(matching, key = { _, person -> person.id }) { index, person ->
                    PersonRow(person, Modifier.animateItem().landing(index)) { pick(person.id) }
                }
            }
            more(close)
            SheetActions(onCancel = { close(onDismiss) })
            return@BottomSheet
        }
        val used = nameTaken(typed, taken)
        if (used) {
            VoltLabel(stringResource(R.string.faces_name_taken), Modifier.padding(horizontal = 24.dp), maxLines = 2)
        }
        more(close)
        SheetActions(
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = { close { onNew(typed) } },
            onCancel = { close(onDismiss) },
            enabled = typed.isNotBlank() && !used
        )
    }
}

/** A sideways row of faces to tap. */
@Composable
private fun Faces(people: List<PersonSummary>, onPick: (String) -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(people, key = { _, person -> person.id }) { index, person ->
            Column(
                Modifier.animateItem().landing(index).width(72.dp).clickable(role = Role.Button) { onPick(person.id) },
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

@Composable
private fun PersonRow(person: PersonSummary, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PersonFace(person, Modifier.size(48.dp))
        Column(Modifier.weight(1f)) {
            Text(
                person.name.ifBlank { stringResource(R.string.faces_unnamed) },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                pluralStringResource(R.plurals.item_count, person.photos, person.photos),
                style = MaterialTheme.typography.labelMedium,
                color = Volt.TextDim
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
