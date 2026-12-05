package io.github.kibyte_crew.nook

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.kibyte_crew.nook.data.datastore.NookSettings
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.navigation.NookRoot
import io.github.kibyte_crew.nook.ui.designsystem.LocalCensored
import io.github.kibyte_crew.nook.ui.designsystem.Look
import io.github.kibyte_crew.nook.ui.designsystem.NookTheme
import io.github.kibyte_crew.nook.ui.designsystem.enableDarkEdgeToEdge
import io.github.kibyte_crew.nook.ui.designsystem.look
import javax.inject.Inject
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Single activity. FragmentActivity because BiometricPrompt needs one. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var settings: SettingsRepository

    @Inject lateinit var appLock: AppLock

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
        setContent {
            val look by remember { settings.settings.map { it.look } }
                .collectAsStateWithLifecycle(null as Look?)
            val shown = look ?: NookSettings().look
            // Censored until the setting has been read, so nothing shows clear for a moment.
            val censored by remember { settings.settings.map { it.censorThumbnails } }.collectAsStateWithLifecycle(true)
            NookTheme(shown.theme, shown.accent, shown.glassTint, ready = look != null, font = shown.font) {
                CompositionLocalProvider(LocalCensored provides censored) {
                    NookRoot()
                }
            }
        }
    }

    /** Home, recents or another app: lock now rather than waiting for the activity to stop. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        appLock.onAppBackgrounded()
    }
}
