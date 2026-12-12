package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.repository.Savings
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel

/** How much is in the vault and what compression has saved, on the accent colour. */
@Composable
internal fun VaultCard(photos: Int, videos: Int, bytes: Long, savings: Savings, onMore: (() -> Unit)?) {
    val onAccent = Color.Black
    Column(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.primary)
            .then(
                if (onMore == null) {
                    Modifier
                } else {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.stats_title),
                        onClick = onMore
                    )
                }
            )
            .padding(20.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                VoltLabel(stringResource(R.string.settings_vault), Modifier.weight(1f), onAccent.copy(alpha = 0.7f))
                if (onMore != null) {
                    VoltLabel(
                        stringResource(R.string.settings_more),
                        Modifier.clip(CircleShape).background(onAccent).padding(horizontal = 12.dp, vertical = 7.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            VoltHeading(Format.bytes(bytes), size = 56.sp, color = onAccent)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Count(R.plurals.settings_photos, photos, onAccent)
            Count(R.plurals.settings_videos, videos, onAccent)
        }
        if (savings.count > 0) {
            val left = (savings.afterBytes.toFloat() / savings.beforeBytes.coerceAtLeast(1)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(onAccent.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxWidth(left).fillMaxHeight().clip(CircleShape).background(onAccent))
            }
            VoltLabel(
                pluralStringResource(
                    R.plurals.settings_saved_summary,
                    savings.count,
                    Format.bytes(savings.savedBytes),
                    savings.percent,
                    savings.count
                ),
                color = onAccent,
                size = 12.sp
            )
        }
    }
}

@Composable
private fun Count(label: Int, count: Int, color: Color) {
    Column {
        VoltHeading(count.toString(), size = 32.sp, color = color)
        VoltLabel(pluralStringResource(label, count), color = color.copy(alpha = 0.7f))
    }
}
