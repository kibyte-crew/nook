package io.github.kibyte_crew.nook.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.datastore.AccentColor
import io.github.kibyte_crew.nook.data.datastore.MediaQuality
import io.github.kibyte_crew.nook.ui.backup.LocalGoogleServices
import io.github.kibyte_crew.nook.ui.designsystem.AccentSwatches
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.lock.deviceHasScreenLock
import io.github.kibyte_crew.nook.ui.lock.rememberDeviceAuth
import kotlinx.coroutines.launch

private const val PAGES = 4
private const val BAND_SHARE = 0.4f

/** First run: what Nook does, the starting choices, and optional locks. Swipe or tap through. */
@Composable
fun OnboardingScreen(onSetPin: () -> Unit, onRestore: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val pager = rememberPagerState { PAGES }
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val restored = prefs.ownsBackup && prefs.backupAccount != null
    val scope = rememberCoroutineScope()
    fun show(page: Int) {
        scope.launch { pager.animateScrollToPage(page) }
    }
    BackHandler(enabled = pager.currentPage > 0) { show(pager.currentPage - 1) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Volt.Background)) {
        // The words get the same top share of the screen on every page; the rest is for the page itself.
        // Measured from the very top of the screen, so the status bar is part of that share.
        val band = maxHeight * BAND_SHARE - WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        DotField(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            // One band for all the pages, above the pager, so its rows never start over.
            MarqueeBand(stringArrayResource(R.array.onboarding_marquee), Modifier.fillMaxWidth().height(band))
            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                when (page) {
                    0 -> WelcomePage(restored, prefs.accent, viewModel::setAccent, onRestore)
                    1 -> FeaturesPage()
                    2 -> PreferencesPage(viewModel)
                    else -> PrivacyPage(viewModel, onSetPin)
                }
            }
            Dots(pager.currentPage)
            val last = pager.currentPage == PAGES - 1
            FirstRunButton(
                stringResource(if (last) R.string.onboarding_start else R.string.onboarding_next),
                { if (last) viewModel.finish() else show(pager.currentPage + 1) },
                Modifier.padding(horizontal = 24.dp).widthIn(max = 480.dp)
            )
            // Skipping keeps every default, including no lock.
            FirstRunLink(if (last) "" else stringResource(R.string.onboarding_skip), viewModel::finish)
        }
    }
}

/** One page's content, resting at the bottom of the space below the marquee with [foot] under it. */
@Composable
private fun Page(foot: @Composable ColumnScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val width = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
            // Spare height goes above, so what there is to read and tap sits by the buttons.
            Spacer(Modifier.weight(1f))
            Column(width, verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
            Column(width, content = foot)
        }
    }
}

@Composable
private fun WelcomePage(
    restored: Boolean,
    accent: AccentColor,
    onAccent: (AccentColor) -> Unit,
    onRestore: () -> Unit
) = Page(
    foot = {
        if (restored) {
            FirstRunCard(
                stringResource(R.string.restore_done_title),
                stringResource(R.string.restore_done_welcome),
                "✓"
            )
        } else if (LocalGoogleServices.current) {
            FirstRunCard(
                stringResource(R.string.restore_title),
                stringResource(R.string.restore_welcome_body),
                "›",
                Modifier.clickable(role = Role.Button, onClick = onRestore)
            )
        }
    }
) {
    VoltHeading(stringResource(R.string.app_name), size = 72.sp)
    Note(stringResource(R.string.welcome_tagline))
    AccentSwatches(accent, onAccent)
}

@Composable
private fun FeaturesPage() = Page {
    VoltHeading(stringResource(R.string.onboarding_features_title), size = 44.sp)
    FeatureTiles()
}

@Composable
private fun PreferencesPage(
    viewModel: OnboardingViewModel
) = Page {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    VoltHeading(stringResource(R.string.onboarding_preferences_title), size = 44.sp)
    Note(stringResource(R.string.onboarding_preferences_body))
    Column(Modifier.selectableGroup()) {
        QualityChoice(
            R.string.quality_compressed,
            R.string.quality_compressed_body,
            preferences.defaultQuality == MediaQuality.COMPRESSED
        ) { viewModel.setQuality(MediaQuality.COMPRESSED) }
        QualityChoice(
            R.string.quality_original,
            R.string.quality_original_body,
            preferences.defaultQuality == MediaQuality.ORIGINAL
        ) { viewModel.setQuality(MediaQuality.ORIGINAL) }
    }
}

@Composable
private fun QualityChoice(title: Int, body: Int, chosen: Boolean, onSelect: () -> Unit) {
    HorizontalDivider(color = Volt.Divider)
    Column(
        Modifier.fillMaxWidth().selectable(chosen, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 10.dp)
    ) {
        VoltHeading(
            stringResource(title),
            size = 44.sp,
            color = if (chosen) MaterialTheme.colorScheme.primary else Volt.TextDim
        )
        Note(stringResource(body), color = if (chosen) Volt.Text else Volt.TextDim)
    }
}

@Composable
private fun PrivacyPage(viewModel: OnboardingViewModel, onSetPin: () -> Unit) =
    Page {
        val locks by viewModel.locks.collectAsStateWithLifecycle()
        val hasScreenLock = deviceHasScreenLock()
        val ask = rememberDeviceAuth(viewModel::onDeviceAuthAsking, viewModel::onDeviceAuthAnswered)
        val fingerprint = locks?.deviceAuth == true
        val pin = locks?.pin == true

        VoltHeading(stringResource(R.string.onboarding_privacy_title), size = 44.sp)
        Note(stringResource(R.string.onboarding_privacy_body))
        Column {
            FirstRunRow(
                stringResource(R.string.settings_fingerprint),
                stringResource(
                    if (hasScreenLock) R.string.settings_fingerprint_body else R.string.settings_fingerprint_none
                ),
                Modifier.toggleable(fingerprint, enabled = hasScreenLock, role = Role.Switch) {
                    ask { viewModel.setDeviceAuthLock(!fingerprint) }
                }
            ) { FirstRunSwitch(fingerprint) }
            FirstRunRow(
                stringResource(if (pin) R.string.onboarding_pin_set else R.string.settings_set_pin),
                stringResource(R.string.onboarding_pin_body),
                if (pin) Modifier else Modifier.clickable(role = Role.Button, onClick = onSetPin)
            ) { VoltHeading(if (pin) "✓" else "→", size = 30.sp, color = MaterialTheme.colorScheme.primary) }
        }
    }

@Composable
private fun Dots(current: Int) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(PAGES) { page ->
            val width by animateDpAsState(if (page == current) 28.dp else 12.dp, tween(MOTION_MS), label = "dot")
            val fill by animateColorAsState(
                if (page == current) colors.primary else Volt.Outline,
                tween(MOTION_MS),
                label = "dotColor"
            )
            Box(Modifier.width(width).height(6.dp).clip(CircleShape).background(fill))
        }
    }
}
