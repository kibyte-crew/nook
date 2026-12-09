package io.github.kibyte_crew.nook.ui.trash

import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.ui.designsystem.GridEntry
import io.github.kibyte_crew.nook.ui.designsystem.evenEntries
import io.github.kibyte_crew.nook.ui.designsystem.shapedDay
import java.time.Instant
import java.time.ZoneId

private const val DAY_MS = 86_400_000L

/** Whole days until an item is deleted for good, rounding up; 0 once it is overdue. */
fun daysLeft(trashedAt: Long, trashDays: Int, now: Long): Int {
    val remaining = trashedAt + trashDays * DAY_MS - now
    return if (remaining <= 0) 0 else ((remaining + DAY_MS - 1) / DAY_MS).toInt()
}

/**
 * Trash in groups. With a [trashDays] period, one group per number of days left, fewest first, so
 * [items] must come oldest first. With no period, one group per deletion date, so [items] must come
 * newest first. When [shaped], a small group is cut to fill the row like a day in the library.
 */
fun trashEntries(
    items: List<GridItem>,
    trashDays: Int,
    now: Long,
    zone: ZoneId,
    shaped: Boolean
): List<GridEntry> {
    fun key(item: GridItem): Long {
        val at = item.trashedAt ?: item.takenAt
        return if (trashDays > 0) {
            daysLeft(at, trashDays, now).toLong()
        } else {
            Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toEpochDay()
        }
    }
    val out = ArrayList<GridEntry>(items.size + items.size / 2)
    var start = 0
    while (start < items.size) {
        val group = key(items[start])
        var end = start + 1
        while (end < items.size && key(items[end]) == group) end++
        val slice = items.subList(start, end)
        val ids = slice.map { it.id }
        out += if (trashDays > 0) GridEntry.Left(group.toInt(), ids) else GridEntry.Day(group, ids)
        out += if (shaped) shapedDay(slice) else evenEntries(slice)
        start = end
    }
    return out
}
