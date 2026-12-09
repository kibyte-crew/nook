package io.github.kibyte_crew.nook.ui.replaced

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhonelinkErase
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.ConfirmSheet
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading

/** Shown in place of the vault once another phone has taken over this one's backup. */
@Composable
fun ReplacedScreen(viewModel: ReplacedViewModel = hiltViewModel()) {
    val resetting by viewModel.resetting.collectAsStateWithLifecycle()
    var confirming by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(
            Volt.Background
        ).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Icon(Icons.Outlined.PhonelinkErase, null, Modifier.size(56.dp), colors.primary)
        VoltHeading(stringResource(R.string.replaced_title), size = 40.sp)
        Text(
            stringResource(R.string.replaced_body),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 480.dp)
        )
        if (resetting) {
            CircularProgressIndicator()
        } else {
            VoltButton(
                stringResource(R.string.replaced_reset),
                { confirming = true },
                Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                destructive = true
            )
        }
    }
    if (confirming) {
        ConfirmSheet(
            title = stringResource(R.string.replaced_reset_title),
            text = stringResource(R.string.replaced_reset_body),
            confirmLabel = stringResource(R.string.replaced_reset),
            onConfirm = {
                confirming = false
                viewModel.reset()
            },
            onDismiss = { confirming = false },
            destructive = true
        )
    }
}
