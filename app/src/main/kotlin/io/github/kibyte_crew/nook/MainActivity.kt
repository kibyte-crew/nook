package io.github.kibyte_crew.nook

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.navigation.NookRoot
import io.github.kibyte_crew.nook.ui.designsystem.NookTheme
import io.github.kibyte_crew.nook.ui.designsystem.enableDarkEdgeToEdge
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
        if (BuildConfig.DEBUG) {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    settings.settings.map { it.debugAllowScreenshots }.distinctUntilChanged().collect {
                        applySecureWindow(allowScreenshots = it)
                    }
                }
            }
        }
        setContent {
            val accent by remember { settings.settings.map { it.accent } }
                .collectAsStateWithLifecycle(AccentColor.WHITE)
            NookTheme(accent) { NookRoot() }
        }
    }

    /** Home, recents or another app: lock now rather than waiting for the activity to stop. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        appLock.onAppBackgrounded()
    }
}
