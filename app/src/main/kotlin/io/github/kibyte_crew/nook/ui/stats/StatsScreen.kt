package io.github.kibyte_crew.nook.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LargeTitleBar
import io.github.kibyte_crew.nook.ui.designsystem.StatusStrip
import io.github.kibyte_crew.nook.ui.designsystem.Volt
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.VoltSegments
import io.github.kibyte_crew.nook.ui.designsystem.riseIn
import io.github.kibyte_crew.nook.ui.onboarding.DotField

private enum class StatsTab(val label: Int) {
    STORAGE(R.string.stats_tab_storage),
    TIME(R.string.stats_tab_time),
    MEDIA(R.string.stats_tab_media),
    BACKUP(R.string.stats_tab_backup)
}

/** Everything Nook can say about the real vault, from what it already keeps. */
@Composable
fun StatsScreen(onBack: () -> Unit, onOpenItem: (ItemId) -> Unit, viewModel: StatsViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(StatsTab.STORAGE) }

    Box(Modifier.fillMaxSize().background(Volt.Background)) {
        DotField(Modifier.matchParentSize())
        Scaffold(topBar = { StatusStrip() }, containerColor = Color.Transparent) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 14.dp, end = 14.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LargeTitleBar(
                    stringResource(R.string.stats_title),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back))
                        }
                    },
                    painted = false
                )
                val now = ui ?: return@Column
                val stats = now.stats
                if (stats.empty) {
                    NothingYet()
                    return@Column
                }
                Column(Modifier.riseIn(0).padding(horizontal = 4.dp).semantics(mergeDescendants = true) {}) {
                    VoltHeading(
                        Format.bytes(stats.storage.totalBytes),
                        size = 60.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    VoltLabel(stringResource(R.string.stats_on_phone), maxLines = 2)
                }
                StatTiles(
                    listOf(
                        stats.photos.toString() to pluralStringResource(R.plurals.settings_photos, stats.photos),
                        stats.videos.toString() to pluralStringResource(R.plurals.settings_videos, stats.videos)
                    ),
                    Modifier.riseIn(1)
                )
                VoltSegments(
                    StatsTab.entries,
                    tab,
                    label = { stringResource(it.label) },
                    onSelect = { tab = it },
                    modifier = Modifier.riseIn(2).fillMaxWidth()
                )
                Column(Modifier.riseIn(3), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (tab) {
                        StatsTab.STORAGE -> StorageTab(stats, viewModel::thumbnail, onOpenItem)
                        StatsTab.TIME -> TimeTab(stats)
                        StatsTab.MEDIA -> MediaTab(stats)
                        StatsTab.BACKUP -> BackupTab(now)
                    }
                }
            }
        }
    }
}
