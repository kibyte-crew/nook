package io.github.kibyte_crew.nook.ui.viewer

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.ui.designsystem.VaultThumbnail
import java.io.File

/**
 * In portrait with something to swipe to, photo or video, so the two look alike. Not until the pager
 * is [placed] on the item that was opened, so it starts there instead of sliding across to it.
 */
fun stripShown(landscape: Boolean, count: Int, placed: Boolean): Boolean = placed && !landscape && count > 1

private val THUMB = 44.dp
private val GAP = 6.dp

/**
 * A row of the items being swiped through, the current one centred and ringed in the accent. It only
 * shows where you are: it follows the photo as it is paged, and cannot be tapped or dragged.
 */
@Composable
fun ThumbnailStrip(ids: List<ItemId>, current: Int, thumbnailFor: (ItemId) -> File, modifier: Modifier = Modifier) {
    val state =
        rememberLazyListState(initialFirstVisibleItemIndex = current.coerceIn(0, (ids.size - 1).coerceAtLeast(0)))

    BoxWithConstraints(modifier.fillMaxWidth().height(THUMB)) {
        // Room at each end, so the first and last items can also sit in the middle.
        val side = ((maxWidth - THUMB) / 2).coerceAtLeast(0.dp)
        LaunchedEffect(current) { state.animateScrollToItem(current.coerceIn(0, (ids.size - 1).coerceAtLeast(0))) }
        LazyRow(
            state = state,
            userScrollEnabled = false,
            contentPadding = PaddingValues(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(GAP)
        ) {
            items(ids.size, key = { ids[it].value }) { index ->
                val ring = if (index == current) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
                VaultThumbnail(
                    ids[index],
                    thumbnailFor(ids[index]),
                    Modifier.size(THUMB).clip(RoundedCornerShape(10.dp)).then(ring)
                )
            }
        }
    }
}
