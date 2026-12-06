package io.github.kibyte_crew.nook.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.navigation.enterScreen
import io.github.kibyte_crew.nook.navigation.exitScreen
import io.github.kibyte_crew.nook.ui.designsystem.LocalAppLogo
import io.github.kibyte_crew.nook.ui.designsystem.LockHeading
import io.github.kibyte_crew.nook.ui.designsystem.LockPage
import io.github.kibyte_crew.nook.ui.designsystem.PinCard
import io.github.kibyte_crew.nook.ui.designsystem.PinPad

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinScreen(onDone: () -> Unit, viewModel: PinViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val back = { if (!viewModel.stepBack()) onDone() }
    BackHandler(onBack = back)
    LaunchedEffect(state.done) { if (state.done) onDone() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        LockPage(
            Modifier.padding(padding),
            content = {
                Image(painterResource(LocalAppLogo.current), contentDescription = null, modifier = Modifier.size(72.dp))
                Spacer(Modifier.height(16.dp))
                AnimatedContent(
                    state.stage,
                    transitionSpec = { enterScreen(slide = true) togetherWith exitScreen(slide = true) },
                    label = "pinStage"
                ) { stage ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        LockHeading(stringResource(stage.title(state.task)), stringResource(stage.body(state.task)))
                    }
                }
                Spacer(Modifier.height(20.dp))
                PinCard(
                    length = state.entered.length,
                    isError = state.problem != PinProblem.NONE,
                    message = message(state)
                )
                Spacer(Modifier.height(16.dp))
            },
            bottom = {
                if (state.busy) {
                    CircularProgressIndicator()
                } else {
                    PinPad(onDigit = viewModel::onDigit, onBackspace = viewModel::onBackspace)
                }
                Spacer(Modifier.height(24.dp))
            }
        )
    }
}

private fun PinStage.title(task: PinTask) = when (this) {
    PinStage.CURRENT -> R.string.pin_current_title
    PinStage.NEW -> when (task) {
        PinTask.CHANGE -> R.string.pin_new_title
        PinTask.SET_SECOND -> R.string.pin_second_title
        else -> R.string.pin_set_title
    }
    PinStage.CONFIRM -> R.string.pin_confirm_title
}

private fun PinStage.body(task: PinTask) = when (this) {
    PinStage.CURRENT -> if (task == PinTask.REMOVE) R.string.pin_remove_body else R.string.pin_current_body
    PinStage.NEW -> if (task == PinTask.SET_SECOND) R.string.pin_second_body else R.string.pin_set_body
    PinStage.CONFIRM -> R.string.pin_confirm_body
}

@Composable
private fun message(state: PinState): String = when (state.problem) {
    PinProblem.NONE -> ""
    PinProblem.WRONG -> stringResource(R.string.unlock_wrong_pin)
    PinProblem.MISMATCH -> stringResource(R.string.pin_mismatch)
    PinProblem.TAKEN -> stringResource(R.string.pin_taken)
    PinProblem.WAIT -> pluralStringResource(R.plurals.pin_wait, state.waitSeconds, state.waitSeconds)
    PinProblem.UNAVAILABLE -> stringResource(R.string.unlock_key_unavailable)
}
