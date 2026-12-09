package io.github.kibyte_crew.nook.ui.trash

import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.model.Residency
import io.github.kibyte_crew.nook.ui.designsystem.GridEntry
import io.github.kibyte_crew.nook.ui.designsystem.TileShape
import io.github.kibyte_crew.nook.ui.designsystem.idsAt
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class TrashGroupsTest {
    private val day = 86_400_000L
    private val now = 100 * day

    private fun item(id: String, trashedAt: Long) = GridItem(
        ItemId(id),
        ItemKind.PHOTO,
        null,
        ProcessingState.DONE,
        BackupState.NOT_BACKED_UP,
        Residency.LOCAL_FULL,
        trashedAt,
        takenAt = 0
    )

    @Test fun `a fresh item has the whole period left`() = assertEquals(30, daysLeft(now, 30, now))

    @Test fun `days left is the ceiling of the time remaining`() =
        assertEquals(1, daysLeft(now - 29 * day - 1, 30, now))

    @Test fun `an overdue item has none left`() = assertEquals(0, daysLeft(now - 40 * day, 30, now))

    @Test fun `with a period, groups are countdowns with the fewest days first`() {
        // Oldest trashed first, as the query gives them: 2 days left, then 2, then 30.
        val items = listOf(item("a", now - 28 * day - day / 2), item("b", now - 28 * day), item("c", now))
        val entries = trashEntries(items, 30, now, ZoneOffset.UTC, shaped = true)

        assertEquals(listOf(2, 30), entries.filterIsInstance<GridEntry.Left>().map { it.days })
        assertEquals(listOf("a", "b"), (entries[0] as GridEntry.Left).ids.map { it.value })
        // Two items fill the row as halves; one fills it wide.
        assertEquals(TileShape.HALF, (entries[1] as GridEntry.Cell).shape)
        assertEquals(TileShape.WIDE, (entries[4] as GridEntry.Cell).shape)
    }

    @Test fun `a countdown heading selects nothing when dragged over`() {
        val left = GridEntry.Left(3, listOf(ItemId("a")))
        assertTrue(left.idsAt(null).isEmpty())
    }

    @Test fun `with no period, groups are the deletion date, newest first`() {
        val items = listOf(item("a", 60 * day + 5), item("b", 60 * day), item("c", 10 * day))
        val entries = trashEntries(items, 0, now, ZoneOffset.UTC, shaped = true)

        assertEquals(listOf(60L, 10L), entries.filterIsInstance<GridEntry.Day>().map { it.epochDay })
    }

    @Test fun `an even grid has plain squares under the headings`() {
        val items = listOf(item("a", now), item("b", now))
        val entries = trashEntries(items, 30, now, ZoneOffset.UTC, shaped = false)

        assertEquals(
            listOf(TileShape.SQUARE, TileShape.SQUARE),
            entries.filterIsInstance<GridEntry.Cell>().map {
                it.shape
            }
        )
    }
}
