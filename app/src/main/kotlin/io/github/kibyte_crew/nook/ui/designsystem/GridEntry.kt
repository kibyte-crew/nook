package io.github.kibyte_crew.nook.ui.designsystem

import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import java.time.Instant
import java.time.ZoneId

/** How a tile is cut. Spans are in sixths of the row: 6, 3, 4 and 2. */
enum class TileShape(val span: Int) { WIDE(6), HALF(3), LARGE(4), SQUARE(2) }

/** One slot in a media grid. */
sealed interface GridEntry {
    /** Unique within a grid; the list item key. */
    val key: String

    /** A full-width date heading, with the ids of the day's items. */
    data class Day(val epochDay: Long, val ids: List<ItemId>) : GridEntry {
        override val key get() = "day-$epochDay"
    }

    /** A full-width heading in Trash: how many days these items have left. */
    data class Left(val days: Int, val ids: List<ItemId>) : GridEntry {
        override val key get() = "left-$days"
    }

    data class Cell(val item: GridItem, val shape: TileShape = TileShape.SQUARE) : GridEntry {
        override val key get() = item.id.value
    }

    /** Two small tiles one above the other, beside a large one. */
    data class Stack(val top: GridItem, val bottom: GridItem) : GridEntry {
        override val key get() = "stack-${top.id.value}"
    }
}

/** Every item as a plain square, with no headings. */
fun evenEntries(items: List<GridItem>): List<GridEntry> = items.map { GridEntry.Cell(it) }

/**
 * Items sorted by date taken, grouped by day with a heading each. When [shaped], a day of one to four
 * items is cut to fill the row: 1 wide; 2 halves; 3 one large and a stack; 4 one wide and three squares.
 */
fun dayEntries(items: List<GridItem>, shaped: Boolean, zone: ZoneId = ZoneId.systemDefault()): List<GridEntry> {
    val out = ArrayList<GridEntry>(items.size + items.size / MIN_EVEN_DAY + 1)
    var start = 0
    while (start < items.size) {
        val day = dayOf(items[start], zone)
        var end = start + 1
        while (end < items.size && dayOf(items[end], zone) == day) end++
        val group = items.subList(start, end)
        out += GridEntry.Day(day, group.map { it.id })
        out += if (shaped) shapedDay(group) else evenEntries(group)
        start = end
    }
    return out
}

private const val MIN_EVEN_DAY = 5

private fun dayOf(item: GridItem, zone: ZoneId) = Instant.ofEpochMilli(
    item.takenAt
).atZone(zone).toLocalDate().toEpochDay()

internal fun shapedDay(group: List<GridItem>): List<GridEntry> = when (group.size) {
    1 -> listOf(GridEntry.Cell(group[0], TileShape.WIDE))
    2 -> group.map { GridEntry.Cell(it, TileShape.HALF) }
    3 -> listOf(GridEntry.Cell(group[0], TileShape.LARGE), GridEntry.Stack(group[1], group[2]))
    4 -> listOf(GridEntry.Cell(group[0], TileShape.WIDE)) + group.drop(1).map { GridEntry.Cell(it) }
    else -> evenEntries(group)
}

/**
 * The items under a press. [within] is how far down the entry the finger is, from 0 to 1; null means
 * the whole entry. Headings give nothing.
 */
fun GridEntry.idsAt(within: Float?): List<ItemId> = when (this) {
    is GridEntry.Day, is GridEntry.Left -> emptyList()
    is GridEntry.Cell -> listOf(item.id)
    is GridEntry.Stack -> when {
        within == null -> listOf(top.id, bottom.id)
        within < HALFWAY -> listOf(top.id)
        else -> listOf(bottom.id)
    }
}

private const val HALFWAY = 0.5f

/** The column count at which day layouts are cut to shape; any other count gives an even grid. */
const val SHAPED_COLUMNS = 3

/** What a grid shows: the shaped layout and the even one, so a pinch can switch between them live. */
class GridModel(val shaped: List<GridEntry>, val flat: List<GridEntry>, val count: Int) {
    /** Every item, in the order shown. */
    fun allIds(): List<ItemId> = flat.flatMap { it.idsAt(null) }

    fun forColumns(columns: Int): List<GridEntry> = if (columns == SHAPED_COLUMNS) shaped else flat

    companion object {
        val Empty = GridModel(emptyList(), emptyList(), 0)

        /** [headings] off gives plain squares, as for a grid sorted by size. */
        fun of(items: List<GridItem>, headings: Boolean): GridModel = if (headings) {
            GridModel(dayEntries(items, shaped = true), dayEntries(items, shaped = false), items.size)
        } else {
            evenEntries(items).let { GridModel(it, it, items.size) }
        }
    }
}

/** The first item an entry shows, or null for a heading. */
fun GridEntry.firstItem(): GridItem? = when (this) {
    is GridEntry.Day, is GridEntry.Left -> null
    is GridEntry.Cell -> item
    is GridEntry.Stack -> top
}
