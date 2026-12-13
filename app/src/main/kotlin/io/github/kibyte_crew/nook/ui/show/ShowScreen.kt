package io.github.kibyte_crew.nook.ui.show

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.viewer.RestoreOrientationOnLeave
import io.github.kibyte_crew.nook.ui.viewer.SystemBars
import io.github.kibyte_crew.nook.ui.viewer.VideoControls
import io.github.kibyte_crew.nook.ui.viewer.VideoPlayer
import io.github.kibyte_crew.nook.ui.viewer.ViewerButton
import java.io.File
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage

/**
 * Only the chosen photos and videos, to swipe through. Nothing can be shared, saved, deleted or
 * looked up, and the only way out locks Nook, as does leaving it.
 */
@Composable
fun ShowScreen(showing: Showing, viewModel: ShowViewModel = hiltViewModel()) {
    val activity = LocalActivity.current
    val pager = rememberPagerState { showing.ids.size }
    var chrome by rememberSaveable { mutableStateOf(true) }
    var player by remember { mutableStateOf<Player?>(null) }
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    fun leave() {
        runCatching { activity?.stopLockTask() }
        viewModel.lock()
    }
    BackHandler { leave() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) leave()
    }
    LaunchedEffect(Unit) { if (showing.pin) runCatching { activity?.startLockTask() } }
    // However the show ends, the pin goes with it.
    DisposableEffect(Unit) {
        onDispose { if (activity?.isChangingConfigurations != true) runCatching { activity?.stopLockTask() } }
    }
    SystemBars(visible = chrome)
    RestoreOrientationOnLeave()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, key = { showing.ids[it].value }) { page ->
            Page(
                id = showing.ids[page],
                active = page == pager.settledPage,
                viewModel = viewModel,
                onTap = { chrome = !chrome },
                onAttach = { player = it },
                onDetach = { if (player === it) player = null }
            )
        }
        if (chrome) {
            Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)) {
                ViewerButton(Icons.Outlined.Lock, stringResource(R.string.show_close), onClick = ::leave)
            }
            VoltLabel(
                stringResource(R.string.slideshow_count, pager.currentPage + 1, showing.ids.size),
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(20.dp),
                color = Color.White
            )
            player?.let {
                VideoControls(it, wide, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun Page(
    id: ItemId,
    active: Boolean,
    viewModel: ShowViewModel,
    onTap: () -> Unit,
    onAttach: (Player) -> Unit,
    onDetach: (Player) -> Unit
) {
    val item by remember(id) { viewModel.observeItem(id) }.collectAsStateWithLifecycle(null)
    val shown = item ?: return
    val file by produceState<File?>(null, shown.id, shown.mediaExt, shown.mediaSizeBytes) {
        value = viewModel.mediaFile(shown)
    }
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        val media = file
        if (media == null) {
            CircularProgressIndicator(color = Color.White)
        } else if (shown.kind == ItemKind.VIDEO) {
            // Only the one on screen has a player, so nothing is heard from the next.
            if (active) VideoPlayer(media, onAttach, onDetach, onTap, Modifier.fillMaxSize())
        } else {
            ZoomableAsyncImage(
                model = media,
                contentDescription = stringResource(R.string.cd_photo),
                modifier = Modifier.fillMaxSize(),
                onClick = { onTap() }
            )
        }
    }
}
