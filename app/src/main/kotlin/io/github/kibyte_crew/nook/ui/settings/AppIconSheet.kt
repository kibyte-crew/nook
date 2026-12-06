package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AppIcon
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.art
import io.github.kibyte_crew.nook.ui.designsystem.label

/** The colours Nook's icon comes in. Picking one applies it and closes the sheet. */
@Composable
internal fun AppIconSheet(selected: AppIcon, onSelect: (AppIcon) -> Unit, onDismiss: () -> Unit) {
    BottomSheet(onDismiss, stringResource(R.string.settings_app_icon)) { close ->
        val colors = MaterialTheme.colorScheme
        Text(
            stringResource(R.string.app_icon_note),
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        FlowRow(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppIcon.entries.forEach { icon ->
                val chosen = icon == selected
                Column(
                    Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(role = Role.RadioButton) {
                            onSelect(icon)
                            close(onDismiss)
                        }
                        .semantics { this.selected = chosen }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Image(
                        painterResource(icon.art),
                        contentDescription = null,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .then(
                                if (chosen) {
                                    Modifier.border(
                                        3.dp,
                                        colors.primary,
                                        RoundedCornerShape(22.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                    )
                    Text(
                        stringResource(icon.label),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (chosen) colors.primary else colors.onSurface
                    )
                }
            }
        }
    }
}
