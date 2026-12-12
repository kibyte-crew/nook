package io.github.kibyte_crew.nook.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.BottomSheet
import io.github.kibyte_crew.nook.ui.designsystem.SheetRow

/** Something Nook uses and the file in assets holding its licence, which has to ship with it. */
private enum class FontLicence(val family: String, val file: String) {
    BARLOW_CONDENSED("Barlow Condensed", "barlow_condensed-OFL"),
    JETBRAINS_MONO("JetBrains Mono", "jetbrains_mono-OFL"),
    LITERT("LiteRT", "LiteRT-Apache-2.0"),
    YUNET("YuNet face detection model", "YuNet-MIT"),
    SFACE("SFace face recognition model", "SFace-Apache-2.0")
}

/** The list, and then the licence of the one tapped. */
@Composable
internal fun FontLicencesSheet(onDismiss: () -> Unit) {
    var reading by rememberSaveable { mutableStateOf<FontLicence?>(null) }
    val font = reading
    if (font == null) {
        BottomSheet(onDismiss, stringResource(R.string.settings_font_licences)) { close ->
            FontLicence.entries.forEach { entry ->
                SheetRow(Icons.Outlined.TextFields, entry.family) { close { reading = entry } }
            }
            Spacer(Modifier.height(16.dp))
        }
    } else {
        val context = LocalContext.current
        val text = remember(font) {
            context.assets.open("licenses/${font.file}.txt").bufferedReader().use { it.readText() }
        }
        BottomSheet({ reading = null }, font.family) { _ ->
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                Text(text, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
