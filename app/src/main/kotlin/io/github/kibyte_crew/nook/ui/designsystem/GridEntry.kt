package io.github.kibyte_crew.nook.ui.designsystem

import androidx.paging.PagingData
import androidx.paging.insertSeparators
import androidx.paging.map
import io.github.kibyte_crew.nook.data.model.GridItem
import java.time.Instant
import java.time.ZoneId

/** One slot in a media grid. */
sealed interface GridEntry {
    data class Cell(val item: GridItem) : GridEntry

    /** A full-width date heading. */
    data class Day(val epochDay: Long) : GridEntry
}

fun PagingData<GridItem>.asCells(): PagingData<GridEntry> = map { GridEntry.Cell(it) }

/** Adds a heading wherever the date changes. The items must already be sorted by date taken. */
fun PagingData<GridItem>.groupedByDay(zone: ZoneId = ZoneId.systemDefault()): PagingData<GridEntry> {
    fun day(entry: GridEntry?) = (entry as? GridEntry.Cell)?.let {
        Instant.ofEpochMilli(it.item.takenAt).atZone(zone).toLocalDate().toEpochDay()
    }
    return asCells().insertSeparators { before, after ->
        val next = day(after)
        if (next != null && next != day(before)) GridEntry.Day(next) else null
    }
}
