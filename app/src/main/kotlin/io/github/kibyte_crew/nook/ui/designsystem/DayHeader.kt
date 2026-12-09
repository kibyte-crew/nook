package io.github.kibyte_crew.nook.ui.designsystem

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.kibyte_crew.nook.R
import io.github.kibyte_crew.nook.data.model.ItemId
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The big number and the line of small text beside it for one day. */
data class DayText(val number: String, val title: String)

/** The year is added outside [today]'s year. */
fun dayText(epochDay: Long, today: LocalDate, locale: Locale): DayText {
    val date = LocalDate.ofEpochDay(epochDay)
    val month = DateTimeFormatter.ofPattern(if (date.year == today.year) "MMM" else "MMM yyyy", locale).format(date)
    val weekday = DateTimeFormatter.ofPattern("EEEE", locale).format(date)
    return DayText("%02d".format(date.dayOfMonth), "$month · $weekday")
}

/** A day's heading in a grid. While choosing, the count reads "2 of 3 selected". */
@Composable
fun DayHeader(day: GridEntry.Day, selection: Set<ItemId>, modifier: Modifier = Modifier) {
    val text = dayText(day.epochDay, LocalDate.now(), LocalLocale.current.platformLocale)
    val chosen = if (selection.isEmpty()) 0 else day.ids.count { it in selection }
    val detail = if (selection.isEmpty()) {
        pluralStringResource(R.plurals.item_count, day.ids.size, day.ids.size)
    } else {
        stringResource(R.string.day_selected_of, chosen, day.ids.size)
    }
    BigNumberHeader(
        text.number,
        text.title,
        detail,
        modifier.semantics { heading() }.padding(start = 12.dp, top = 18.dp, bottom = 8.dp)
    )
}

/** A Trash group's heading: days left in big numbers, red for the group closest to deletion. */
@Composable
fun LeftHeader(left: GridEntry.Left, selection: Set<ItemId>, urgent: Boolean, modifier: Modifier = Modifier) {
    val chosen = if (selection.isEmpty()) 0 else left.ids.count { it in selection }
    val detail = if (selection.isEmpty()) {
        pluralStringResource(R.plurals.item_count, left.ids.size, left.ids.size)
    } else {
        stringResource(R.string.day_selected_of, chosen, left.ids.size)
    }
    BigNumberHeader(
        left.days.toString(),
        stringResource(R.string.trash_days_left),
        detail,
        modifier.semantics { heading() }.padding(start = 12.dp, top = 18.dp, bottom = 8.dp),
        color = if (urgent) Volt.Destructive else MaterialTheme.colorScheme.primary
    )
}
