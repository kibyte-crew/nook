package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.faces.PersonSummary
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.pressDown

/** The people at the top of Albums. */
@Composable
fun FacesRow(
    people: List<PersonSummary>,
    onOpenPerson: (String) -> Unit,
    onSeeAll: () -> Unit,
    modifier: Modifier = Modifier,
    /** While photos are being scanned: how far, and what to call it. */
    progress: Pair<Float, String>? = null
) {
    Column(modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoltLabel(stringResource(R.string.faces_title), color = MaterialTheme.colorScheme.primary)
            TextButton(onClick = onSeeAll) {
                VoltLabel(stringResource(R.string.faces_see_all), color = Volt.TextDim)
            }
        }
        if (progress != null) {
            Column(
                Modifier.padding(start = 18.dp, end = 18.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoltLabel(progress.second, color = Volt.TextDim)
                FaceProgress(progress.first)
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(people, key = { _, person -> person.id }) { index, person ->
                Box(Modifier.animateItem().landing(index)) { PersonTile(person, 72.dp) { onOpenPerson(person.id) } }
            }
        }
    }
}

/** A round picture with the name under it; [count] adds how many photos there are. */
@Composable
internal fun PersonTile(person: PersonSummary, size: Dp, count: String? = null, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier.width(size + 8.dp).pressDown(interaction)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PersonFace(person, Modifier.size(size))
        Text(
            person.name.ifBlank { stringResource(R.string.faces_add_name) },
            style = MaterialTheme.typography.labelLarge,
            color = if (person.name.isBlank()) Volt.TextDim else Volt.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (count != null) Text(count, style = MaterialTheme.typography.labelMedium, color = Volt.TextDim)
    }
}
