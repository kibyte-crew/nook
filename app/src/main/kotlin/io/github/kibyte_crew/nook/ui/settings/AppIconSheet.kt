package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AppIcon
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.art
import io.github.kibyte_crew.nook.ui.designsystem.label

/** The looks Nook's icon comes in. Picking one applies it and closes the sheet. */
@Composable
internal fun AppIconSheet(selected: AppIcon, onSelect: (AppIcon) -> Unit, onDismiss: () -> Unit) {
    BottomSheet(onDismiss, stringResource(R.string.settings_app_icon)) { close ->
        Text(
            stringResource(R.string.app_icon_note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppIcon.entries.chunked(COLUMNS).forEach { rowIcons ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowIcons.forEach { icon ->
                        IconTile(icon, icon == selected) {
                            onSelect(icon)
                            close(onDismiss)
                        }
                    }
                    repeat(COLUMNS - rowIcons.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private const val COLUMNS = 4

@Composable
private fun RowScope.IconTile(icon: AppIcon, chosen: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .weight(1f)
            .clip(shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = chosen }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.fillMaxWidth(0.86f).aspectRatio(1f)) {
            Image(
                painterResource(icon.art),
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(22.dp))
                    .then(
                        if (chosen) {
                            Modifier.border(3.dp, colors.primary, RoundedCornerShape(22.dp))
                        } else {
                            Modifier
                        }
                    )
            )
            if (chosen) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .background(colors.primary, CircleShape)
                        .padding(3.dp)
                        .size(14.dp)
                )
            }
        }
        Text(
            stringResource(icon.label),
            style = MaterialTheme.typography.labelMedium,
            color = if (chosen) colors.primary else colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
        if (icon == AppIcon.PLUM) {
            Text(
                stringResource(R.string.icon_default),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSecondaryContainer,
                modifier = Modifier
                    .background(colors.secondaryContainer, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        } else {
            Spacer(Modifier.height(DEFAULT_CHIP_HEIGHT))
        }
    }
}

private val DEFAULT_CHIP_HEIGHT = 20.dp
