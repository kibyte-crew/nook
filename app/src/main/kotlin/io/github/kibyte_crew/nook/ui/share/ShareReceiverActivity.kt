package io.github.kibyte_crew.nook.ui.share

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.kibyte_crew.nook.applySecureWindow
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.ui.designsystem.LocalCensored
import io.github.kibyte_crew.nook.ui.designsystem.Look
import io.github.kibyte_crew.nook.ui.designsystem.NookTheme
import io.github.kibyte_crew.nook.ui.designsystem.enableDarkEdgeToEdge
import io.github.kibyte_crew.nook.ui.designsystem.look
import javax.inject.Inject
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Share target. Exported, so everything in the intent is untrusted. */
@AndroidEntryPoint
class ShareReceiverActivity : FragmentActivity() {
    private val viewModel: ShareViewModel by viewModels()

    @Inject lateinit var appLock: AppLock

    @Inject lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        applySecureWindow()
        enableDarkEdgeToEdge()
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                settings.settings.map { it.allowScreenshots }.distinctUntilChanged().collect {
                    applySecureWindow(allowScreenshots = it)
                }
            }
        }
        viewModel.start(sharedUris(intent))
        setContent {
            val look by remember { settings.settings.map { it.look } }
                .collectAsStateWithLifecycle(null as Look?)
            val shown = look ?: NookSettings().look
            // Censored until the setting has been read, so nothing shows clear for a moment.
            val censored by remember { settings.settings.map { it.censorThumbnails } }.collectAsStateWithLifecycle(true)
            NookTheme(shown.theme, shown.accent, shown.glassTint, ready = look != null, font = shown.font) {
                CompositionLocalProvider(LocalCensored provides censored) {
                    ShareScreen(viewModel, onClose = ::finish)
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        appLock.onAppBackgrounded()
    }

    private fun sharedUris(intent: Intent): List<Uri> {
        val uris = when (intent.action) {
            Intent.ACTION_SEND ->
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> emptyList()
        }
        // content:// from other apps only: a file:// path or our own provider could otherwise be
        // used to make Nook read its private files on a stranger's behalf.
        return uris.filterNotNull().filter {
            it.scheme == ContentResolver.SCHEME_CONTENT && it.authority?.contains(packageName) == false
        }
    }
}
