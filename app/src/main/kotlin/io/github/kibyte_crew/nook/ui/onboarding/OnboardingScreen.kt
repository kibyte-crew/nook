package io.github.kibyte_crew.nook.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.ui.backup.LocalGoogleServices
import io.github.kibyte_crew.nook.ui.designsystem.MOTION_MS
import io.github.kibyte_crew.nook.ui.designsystem.QualityPicker
import io.github.kibyte_crew.nook.ui.designsystem.SuccessGreen
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltButton
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.panel
import io.github.kibyte_crew.nook.ui.lock.deviceHasScreenLock
import io.github.kibyte_crew.nook.ui.lock.rememberDeviceAuth
import kotlinx.coroutines.launch

private const val PAGES = 4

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

    Column(
        Modifier.fillMaxSize().background(Volt.Background).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            when (page) {
                0 -> WelcomePage(restored, onRestore)
                1 -> FeaturesPage()
                2 -> PreferencesPage(viewModel)
                else -> PrivacyPage(viewModel, onSetPin)
            }
        }
        Dots(pager.currentPage)
        val last = pager.currentPage == PAGES - 1
        VoltButton(
            stringResource(if (last) R.string.onboarding_start else R.string.onboarding_next),
            { if (last) viewModel.finish() else show(pager.currentPage + 1) },
            Modifier.padding(horizontal = 24.dp).widthIn(max = 480.dp).fillMaxWidth()
        )
        // Skipping keeps every default, including no lock.
        TextButton(onClick = viewModel::finish, enabled = !last) {
            Text(if (last) "" else stringResource(R.string.onboarding_skip))
        }
    }
}

@Composable
private fun Page(scrolls: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().then(
            if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier
        ).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        content = content
    )
}

@Composable
private fun Heading(title: Int, body: Int) {
    VoltHeading(stringResource(title), size = 40.sp)
    Text(
        stringResource(body),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun WelcomePage(restored: Boolean, onRestore: () -> Unit) = Page(scrolls = false) {
    Collage(Modifier.weight(1f, fill = false))
    VoltHeading(stringResource(R.string.app_name), size = 72.sp)
    Heading(R.string.welcome_subhead, R.string.welcome_tagline)
    if (restored) {
        InfoCard(Icons.Outlined.CloudDone, R.string.restore_done_title, R.string.restore_done_welcome) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = SuccessGreen)
        }
    } else if (LocalGoogleServices.current) {
        InfoCard(
            Icons.Outlined.CloudDownload,
            R.string.restore_title,
            R.string.restore_welcome_body,
            Modifier.clickable(role = Role.Button, onClick = onRestore)
        ) { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(R.string.made_by),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.outline
    )
}

@Composable
private fun FeaturesPage() = Page {
    Heading(R.string.onboarding_features_title, R.string.onboarding_features_body)
    InfoCard(Icons.Outlined.Shield, R.string.feature_private_title, R.string.feature_private_body)
    InfoCard(Icons.Outlined.Compress, R.string.feature_space_title, R.string.feature_space_body)
    InfoCard(Icons.Outlined.PhotoAlbum, R.string.feature_albums_title, R.string.feature_albums_body)
}

@Composable
private fun PreferencesPage(viewModel: OnboardingViewModel) = Page {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    Heading(R.string.onboarding_preferences_title, R.string.onboarding_preferences_body)
    Text(stringResource(R.string.settings_default_quality), style = MaterialTheme.typography.titleMedium)
    QualityPicker(preferences.defaultQuality, viewModel::setQuality, Modifier.widthIn(max = 480.dp))
}

@Composable
private fun PrivacyPage(viewModel: OnboardingViewModel, onSetPin: () -> Unit) = Page {
    val locks by viewModel.locks.collectAsStateWithLifecycle()
    val hasScreenLock = deviceHasScreenLock()
    val ask = rememberDeviceAuth(viewModel::onDeviceAuthAsking, viewModel::onDeviceAuthAnswered)
    val fingerprint = locks?.deviceAuth == true
    val pin = locks?.pin == true

    Heading(R.string.onboarding_privacy_title, R.string.onboarding_privacy_body)
    InfoCard(
        Icons.Outlined.Fingerprint,
        R.string.settings_fingerprint,
        if (hasScreenLock) R.string.settings_fingerprint_body else R.string.settings_fingerprint_none,
        Modifier.toggleable(fingerprint, enabled = hasScreenLock, role = Role.Switch) {
            ask { viewModel.setDeviceAuthLock(!fingerprint) }
        }
    ) { Switch(fingerprint, onCheckedChange = null, enabled = hasScreenLock) }
    InfoCard(
        Icons.Outlined.Password,
        if (pin) R.string.onboarding_pin_set else R.string.settings_set_pin,
        R.string.onboarding_pin_body,
        if (pin) Modifier else Modifier.clickable(role = Role.Button, onClick = onSetPin)
    ) { if (pin) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
}

@Composable
internal fun InfoCard(
    icon: ImageVector,
    title: Int,
    body: Int,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) = InfoCard(icon, stringResource(title), stringResource(body), modifier, trailing)

@Composable
internal fun InfoCard(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .panel(RoundedCornerShape(24.dp), Volt.Surface)
            .then(modifier)
            .heightIn(min = 80.dp)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Volt.Background),
            Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        trailing()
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

/**
 * A few tiles cut like the library's day layouts, flat accent and surface colours with an icon each.
 * No photographs: none with a licence that allows bundling could be verified, and a user's own
 * pictures must never show here.
 */
@Composable
private fun Collage(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val gap = 4.dp
    // Gives way to the rest of the page on a short screen, so the page never needs to scroll.
    Column(
        modifier.widthIn(max = 320.dp).fillMaxWidth().heightIn(min = 96.dp, max = 300.dp).clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        CollageTile(Icons.Outlined.Image, accent, Color.Black, Modifier.fillMaxWidth().weight(1f))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
            CollageTile(Icons.Outlined.Videocam, Volt.Surface, accent, Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                CollageTile(Icons.Outlined.PhotoAlbum, Volt.Surface, Volt.Text, Modifier.fillMaxWidth().weight(1f))
                CollageTile(
                    Icons.Outlined.Shield,
                    accent.copy(alpha = 0.55f),
                    Color.Black,
                    Modifier.fillMaxWidth().weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CollageTile(icon: ImageVector, fill: Color, content: Color, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(fill), Alignment.Center) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(32.dp))
    }
}
