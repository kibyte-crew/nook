package io.github.kibyte_crew.nook.ui.designsystem

import java.time.LocalDate
import java.util.Locale
import kotlin.test.assertEquals
import org.junit.Test

class DayTextTest {
    private val today = LocalDate.of(2026, 12, 9)

    @Test fun `a day this year shows month and weekday`() =
        assertEquals(
            DayText("07", "Dec · Monday"),
            dayText(LocalDate.of(2026, 12, 7).toEpochDay(), today, Locale.UK)
        )

    @Test fun `a day in another year adds the year`() =
        assertEquals(
            DayText("02", "Mar 2025 · Sunday"),
            dayText(LocalDate.of(2025, 3, 2).toEpochDay(), today, Locale.UK)
        )

    @Test fun `today keeps the same form`() =
        assertEquals(DayText("09", "Dec · Wednesday"), dayText(today.toEpochDay(), today, Locale.UK))
}
