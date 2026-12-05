package io.github.kibyte_crew.nook.ui.albums

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.ExternalFlow
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.ui.lock.deviceHasScreenLock
import io.github.kibyte_crew.nook.ui.lock.rememberDeviceAuth
import javax.inject.Inject

@HiltViewModel
class AlbumPromptViewModel @Inject constructor(private val appLock: AppLock, private val space: VaultSpace) :
    ViewModel() {
    fun asking() = appLock.beginExternalFlow(ExternalFlow.DEVICE_AUTH)

    fun answered() = appLock.endExternalFlow()

    fun opened(id: AlbumId) = space.openAlbum(id.value)
}

/**
 * Asks for the fingerprint or screen lock, opens the album and then runs [then]. Without a screen
 * lock on the phone there is nothing to ask for, so a locked album stays shut.
 */
@Composable
fun rememberAlbumPrompt(viewModel: AlbumPromptViewModel = hiltViewModel()): (AlbumId, then: () -> Unit) -> Unit {
    val ask = rememberDeviceAuth(viewModel::asking, viewModel::answered)
    val secure = deviceHasScreenLock()
    val context = LocalContext.current
    val needed = stringResource(R.string.album_lock_needs_screen_lock)
    return { id, then ->
        if (!secure) {
            Toast.makeText(context.applicationContext, needed, Toast.LENGTH_LONG).show()
        } else {
            ask {
                viewModel.opened(id)
                then()
            }
        }
    }
}
