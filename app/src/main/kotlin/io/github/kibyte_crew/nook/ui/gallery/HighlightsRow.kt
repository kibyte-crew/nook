package io.github.kibyte_crew.nook.ui.gallery

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.highlights.HighlightPeriod
import io.github.kibyte_crew.nook.data.highlights.HighlightRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import io.github.kibyte_crew.nook.ui.designsystem.Format
import io.github.kibyte_crew.nook.ui.designsystem.LocalCensored
import io.github.kibyte_crew.nook.ui.designsystem.VoltHeading
import io.github.kibyte_crew.nook.ui.designsystem.VoltLabel
import io.github.kibyte_crew.nook.ui.designsystem.censor
import io.github.kibyte_crew.nook.ui.designsystem.pressDown
import io.github.kibyte_crew.nook.ui.designsystem.riseIn
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class HighlightsViewModel @Inject constructor(
    highlights: HighlightRepository,
    private val items: ItemRepository
) : ViewModel() {
    val cards = highlights.observeCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun thumbnailFile(id: io.github.kibyte_crew.nook.data.model.ItemId) = items.thumbnailFile(id)
}

/** A stretch's name. [takenAt] is any moment within it. */
@Composable
internal fun highlightTitle(period: HighlightPeriod, takenAt: Long? = null): String = when (period) {
    HighlightPeriod.Recent -> stringResource(R.string.highlight_recent)
    HighlightPeriod.All -> stringResource(R.string.highlight_all)
    is HighlightPeriod.Year -> stringResource(R.string.highlight_year, period.year)
    is HighlightPeriod.OnThisDay -> (LocalDate.now().year - period.year).let {
        pluralStringResource(R.plurals.highlight_years_ago, it, it)
    }
    is HighlightPeriod.Month -> Format.month(
        takenAt ?: period.month.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    )
}

/**
 * The cards above the library. It keeps a sliver of height while there is nothing to show, so the
 * grid stays at its top when the cards arrive.
 */
@Composable
internal fun HighlightsRow(
    enabled: Boolean,
    onOpen: (HighlightPeriod) -> Unit,
    viewModel: HighlightsViewModel = hiltViewModel()
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val censored = LocalCensored.current
    // Wider with larger text, so the names still fit.
    val width = 132.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
    Column(Modifier.heightIn(min = 1.dp)) {
        if (cards.isEmpty()) return@Column
        VoltLabel(
            stringResource(R.string.highlights),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            itemsIndexed(cards, key = { _, card -> card.period.key }) { index, card ->
                val interaction = remember { MutableInteractionSource() }
                val context = LocalContext.current
                Box(
                    Modifier
                        .animateItem()
                        .riseIn(index)
                        .width(width)
                        .height(180.dp)
                        .pressDown(interaction)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable(
                            interaction,
                            LocalIndication.current,
                            enabled = enabled,
                            role = Role.Button
                        ) { onOpen(card.period) }
                        .semantics(mergeDescendants = true) {}
                ) {
                    AsyncImage(
                        model = remember(card.cover, censored) {
                            ImageRequest.Builder(context)
                                .data(viewModel.thumbnailFile(card.cover))
                                .crossfade(true)
                                .censor(censored)
                                .build()
                        },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().censor(censored)
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color(0xD9000000))
                        )
                    )
                    VoltHeading(
                        highlightTitle(card.period, card.takenAt),
                        Modifier.align(Alignment.BottomStart).padding(12.dp),
                        size = 22.sp,
                        color = Color.White,
                        maxLines = 3
                    )
                }
            }
        }
    }
}
