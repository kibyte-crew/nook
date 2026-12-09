package io.github.kibyte_crew.nook.ui.designsystem

import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.model.Residency
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class GridEntryTest {
    private val utc: ZoneId = ZoneOffset.UTC
    private val base = LocalDate.of(2026, 12, 9).atStartOfDay(utc).toInstant().toEpochMilli()
    private val hour = 3_600_000L

    private fun item(id: String, takenAt: Long) = GridItem(
        id = ItemId(id),
        kind = ItemKind.PHOTO,
        durationMs = null,
        processingState = ProcessingState.DONE,
        backupState = BackupState.NOT_BACKED_UP,
        residency = Residency.LOCAL_FULL,
        trashedAt = null,
        takenAt = takenAt
    )

    /** [n] items on one date, newest first. */
    private fun day(n: Int, date: Long = base, prefix: String = "d") =
        (1..n).map { item("$prefix$it", date + (24 - it) * hour) }

    private fun shapes(entries: List<GridEntry>) = entries.map {
        when (it) {
            is GridEntry.Day -> "day"
            is GridEntry.Left -> "left"
            is GridEntry.Cell -> it.shape.name
            is GridEntry.Stack -> "stack"
        }
    }

    @Test fun `one item is wide`() =
        assertEquals(listOf("day", "WIDE"), shapes(dayEntries(day(1), shaped = true, zone = utc)))

    @Test fun `two are halves`() =
        assertEquals(listOf("day", "HALF", "HALF"), shapes(dayEntries(day(2), shaped = true, zone = utc)))

    @Test fun `three are large and a stack`() {
        val entries = dayEntries(day(3), shaped = true, zone = utc)
        assertEquals(listOf("day", "LARGE", "stack"), shapes(entries))
        val stack = entries[2] as GridEntry.Stack
        assertEquals(listOf("d2", "d3"), listOf(stack.top.id.value, stack.bottom.id.value))
    }

    @Test fun `four are one wide and three squares`() =
        assertEquals(
            listOf("day", "WIDE", "SQUARE", "SQUARE", "SQUARE"),
            shapes(dayEntries(day(4), shaped = true, zone = utc))
        )

    @Test fun `five or more are even`() {
        for (n in 5..6) {
            assertEquals(
                listOf("day") + List(n) { "SQUARE" },
                shapes(dayEntries(day(n), shaped = true, zone = utc))
            )
        }
    }

    @Test fun `unshaped days keep headings and squares`() =
        assertEquals(
            listOf("day", "SQUARE", "SQUARE", "SQUARE"),
            shapes(dayEntries(day(3), shaped = false, zone = utc))
        )

    @Test fun `evenEntries has no headings`() =
        assertEquals(List(3) { "SQUARE" }, shapes(evenEntries(day(3))))

    @Test fun `a day heading lists its ids`() {
        val heading = dayEntries(day(3), shaped = true, zone = utc).first() as GridEntry.Day
        assertEquals(listOf("d1", "d2", "d3"), heading.ids.map { it.value })
        assertEquals(LocalDate.of(2026, 12, 9).toEpochDay(), heading.epochDay)
    }

    @Test fun `midnight splits days in the given zone`() {
        val late = item("late", base + 23 * hour + 30 * 60_000)
        val early = item("early", base + 30 * 60_000)
        assertEquals(1, dayEntries(listOf(late, early), true, utc).count { it is GridEntry.Day })
        // An hour west of UTC the early item is still the evening before.
        assertEquals(2, dayEntries(listOf(late, early), true, ZoneOffset.ofHours(-1)).count { it is GridEntry.Day })
    }

    @Test fun `shrinking a day changes its shape and keys stay unique`() {
        val other = day(2, base - 24 * hour, prefix = "o")
        for (n in 5 downTo 1) {
            val entries = dayEntries(day(n) + other, shaped = true, zone = utc)
            assertEquals(entries.size, entries.map { it.key }.toSet().size, "keys for n=$n")
        }
        assertEquals("stack", shapes(dayEntries(day(3), true, utc)).last())
        assertEquals(listOf("day", "HALF", "HALF"), shapes(dayEntries(day(2), true, utc)))
    }

    @Test fun `a press on a stack picks the half under it`() {
        val stack = dayEntries(day(3), true, utc)[2]
        assertEquals(listOf("d2"), stack.idsAt(0.2f).map { it.value })
        assertEquals(listOf("d3"), stack.idsAt(0.8f).map { it.value })
    }

    @Test fun `a whole stack gives both`() {
        val stack = dayEntries(day(3), true, utc)[2]
        assertEquals(listOf("d2", "d3"), stack.idsAt(null).map { it.value })
    }

    @Test fun `a heading gives nothing to drag`() {
        assertTrue(dayEntries(day(3), true, utc).first().idsAt(null).isEmpty())
    }
}
