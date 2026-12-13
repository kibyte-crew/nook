package io.github.kibyte_crew.nook.ui.faces

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.pressDown
import io.github.kibyte_crew.nook.ui.designsystem.riseIn
import io.github.kibyte_crew.nook.ui.settings.AiViewModel
import io.github.kibyte_crew.nook.ui.settings.FaceStatus

/** Rises into place when first shown, one after another; those far down the page don't wait their turn. */
internal fun Modifier.landing(order: Int): Modifier = riseIn(minOf(order, LAST_TO_WAIT), STAGGER_MS)

/** How far through downloading or scanning, or null when neither is going on. */
internal fun FaceStatus.fraction(): Float? = when (this) {
    is FaceStatus.Downloading -> percent / 100f
    is FaceStatus.Scanning -> if (total > 0) done.toFloat() / total else 0f
    else -> null
}

/** A thin bar that glides to each new value. */
@Composable
internal fun FaceProgress(fraction: Float, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(MOTION_MS * 2), label = "faces progress")
    Box(modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Volt.Outline)) {
        Box(
            Modifier.fillMaxWidth().height(4.dp).graphicsLayer {
                translationX = -size.width * (1f - shown)
            }.background(MaterialTheme.colorScheme.primary)
        )
    }
}

/** A pill to type a search into. */
@Composable
internal fun SearchField(value: String, hint: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(Volt.Surface)
            .border(1.5.dp, if (value.isEmpty()) Volt.Surface else accent, CircleShape)
            .padding(start = 16.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = Volt.TextDim)
        BasicTextField(
            value,
            onChange,
            Modifier.weight(1f).semantics { contentDescription = hint },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Volt.Text),
            cursorBrush = SolidColor(accent),
            decorationBox = { field ->
                Box {
                    if (value.isEmpty()) Text(hint, color = Volt.TextDim)
                    field()
                }
            }
        )
        if (value.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) {
                Icon(Icons.Rounded.Close, stringResource(R.string.faces_search_clear))
            }
        }
    }
}

/** A row that leads somewhere, such as to the faces still to be checked. */
@Composable
internal fun FaceCard(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .pressDown(interaction)
            .clip(RoundedCornerShape(18.dp))
            .background(Volt.Surface)
            .clickable(interaction, LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent)
        VoltLabel(label, Modifier.weight(1f), color = Volt.Text, size = 12.sp, maxLines = 2)
        VoltLabel("›", color = accent, size = 16.sp)
    }
}

/** A whole page saying why there is nobody to show, with a face that breathes while Nook is busy. */
@Composable
internal fun FaceState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    fraction: Float? = null,
    action: String? = null,
    onAction: () -> Unit = {}
) {
    val accent = MaterialTheme.colorScheme.primary
    val breath by rememberInfiniteTransition(label = "faces busy")
        .animateFloat(1f, BREATH, infiniteRepeatable(tween(BREATH_MS), RepeatMode.Reverse), label = "breath")
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .landing(0)
                .size(112.dp)
                .graphicsLayer {
                    scaleX = if (busy) breath else 1f
                    scaleY = if (busy) breath else 1f
                }
                .clip(CircleShape)
                .background(Volt.Surface),
            Alignment.Center
        ) { Icon(Icons.Outlined.Face, contentDescription = null, Modifier.size(56.dp), tint = accent) }
        VoltHeading(title, Modifier.landing(1), size = 32.sp, maxLines = 3)
        Text(body, Modifier.landing(2), color = Volt.TextDim, textAlign = TextAlign.Center)
        if (fraction != null) FaceProgress(fraction, Modifier.landing(3))
        if (action != null) VoltButton(action, onAction, Modifier.landing(3))
    }
}

/** Asked before the face models are downloaded. */
@Composable
fun DownloadFacesSheet(onDismiss: () -> Unit, viewModel: AiViewModel = hiltViewModel()) {
    val size = stringResource(R.string.faces_download_body, Format.bytes(viewModel.downloadBytes))
    val mobile = stringResource(R.string.faces_download_mobile)
    ConfirmSheet(
        title = stringResource(R.string.faces_download_title),
        text = if (viewModel.onMobileData()) "$size\n\n$mobile" else size,
        confirmLabel = stringResource(R.string.faces_download_confirm),
        onConfirm = {
            onDismiss()
            viewModel.turnOn()
        },
        onDismiss = onDismiss
    )
}

private const val LAST_TO_WAIT = 11
private const val STAGGER_MS = 35
private const val BREATH = 1.08f
private const val BREATH_MS = 900
