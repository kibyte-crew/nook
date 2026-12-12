package io.github.kibyte_crew.nook.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.pressDown

// The controls of the first run and of Restore.

/** The small grey text under headings and titles. */
@Composable
internal fun Note(text: String, modifier: Modifier = Modifier, color: Color = Volt.TextDim) {
    Text(text, modifier, color = color, style = NOTE)
}

/** The main action: an accent pill with tall capitals. Grows with large text. */
@Composable
internal fun FirstRunButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .fillMaxWidth()
            .pressDown(interaction)
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(interaction, null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        Alignment.Center
    ) { VoltHeading(text, size = 22.sp, color = Color.Black) }
}

/** The quiet action under the button. An empty [text] keeps its space and does nothing. */
@Composable
internal fun FirstRunLink(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clickable(enabled = text.isNotEmpty(), role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp),
        Alignment.Center
    ) { VoltLabel(text, align = TextAlign.Center) }
}

/** A title with a note under it, below a hairline, with anything that goes at the end. */
@Composable
internal fun FirstRunRow(title: String, note: String, modifier: Modifier = Modifier, end: @Composable () -> Unit = {}) {
    HorizontalDivider(color = Volt.Divider)
    Row(
        modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            VoltHeading(title, size = 24.sp)
            Note(note)
        }
        end()
    }
}

/** The switch of the first run. The row it sits in is what is toggled. */
@Composable
internal fun FirstRunSwitch(on: Boolean) {
    val track by animateColorAsState(
        if (on) MaterialTheme.colorScheme.primary else Volt.Outline,
        tween(MOTION_MS),
        label = "track"
    )
    val at by animateDpAsState(if (on) 23.dp else 3.dp, tween(MOTION_MS), label = "thumb")
    Box(Modifier.size(46.dp, 26.dp).clip(CircleShape).background(track), Alignment.CenterStart) {
        Box(Modifier.offset(x = at).size(20.dp).clip(CircleShape).background(if (on) Color.Black else Volt.Text))
    }
}

/** The flat card that offers, or confirms, a restore. */
@Composable
internal fun FirstRunCard(title: String, note: String, end: String, modifier: Modifier = Modifier) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Volt.Surface)
            .then(modifier)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Note(note)
        }
        VoltHeading(end, size = 26.sp, color = MaterialTheme.colorScheme.primary)
    }
}

private val NOTE = TextStyle(fontSize = 13.sp, lineHeight = 19.sp)
