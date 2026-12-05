package io.github.kibyte_crew.nook.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.designsystem.LockHeading
import io.github.kibyte_crew.nook.ui.designsystem.LockPage
import io.github.kibyte_crew.nook.ui.designsystem.PinCard
import io.github.kibyte_crew.nook.ui.designsystem.PinPad

@Composable
fun WelcomeScreen(onNewVault: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painterResource(R.drawable.app_art),
            contentDescription = null,
            modifier = Modifier.size(128.dp)
        )
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium)
        Text(
            stringResource(R.string.welcome_subhead),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.welcome_tagline), textAlign = TextAlign.Center)
        Spacer(Modifier.height(40.dp))
        Button(onClick = onNewVault, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.welcome_new_vault))
        }
        Spacer(Modifier.height(8.dp))
        // Restore needs Drive backup, which is not built yet.
        OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.welcome_restore_coming_soon))
        }
        Spacer(Modifier.height(32.dp))
        Text(
            stringResource(R.string.made_by),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewOrRestoreScreen(onBack: () -> Unit, onBackUpLater: () -> Unit) {
    Scaffold(topBar = { BackBar(onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.backup_choice_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.backup_choice_body))
            Spacer(Modifier.height(16.dp))
            // Sign-in arrives with Drive backup.
            Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.backup_choice_sign_in_coming_soon))
            }
            TextButton(onClick = onBackUpLater, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.backup_choice_later))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetPinScreen(onBack: () -> Unit, viewModel: SetPinViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { BackBar(if (state.confirming) viewModel::restart else onBack) }) { padding ->
        LockPage(
            Modifier.padding(padding),
            content = {
                Image(painterResource(R.drawable.app_art), contentDescription = null, modifier = Modifier.size(72.dp))
                Spacer(Modifier.height(16.dp))
                LockHeading(
                    stringResource(if (state.confirming) R.string.pin_confirm_title else R.string.pin_set_title),
                    stringResource(if (state.confirming) R.string.pin_confirm_body else R.string.pin_set_body)
                )
                Spacer(Modifier.height(20.dp))
                PinCard(
                    length = state.entered.length,
                    isError = state.mismatch,
                    message = if (state.mismatch) stringResource(R.string.pin_mismatch) else ""
                )
                Spacer(Modifier.height(16.dp))
            },
            bottom = {
                if (state.saving) {
                    CircularProgressIndicator()
                } else {
                    PinPad(onDigit = viewModel::onDigit, onBackspace = viewModel::onBackspace)
                }
                Spacer(Modifier.height(24.dp))
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackBar(onBack: () -> Unit, title: String = "") {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    )
}
