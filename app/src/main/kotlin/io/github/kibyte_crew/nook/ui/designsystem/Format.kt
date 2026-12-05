package io.github.kibyte_crew.nook.ui.designsystem

import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

object Format {
    fun bytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes / 1024.0
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return String.format(Locale.getDefault(), if (value >= 100) "%.0f %s" else "%.1f %s", value, units[unit])
    }

    /** "3:24" or "1:02:03". */
    fun duration(ms: Long): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    /** "Fri, 4 Dec", with the year added for other years. */
    fun day(date: LocalDate, today: LocalDate = LocalDate.now()): String {
        val skeleton = if (date.year == today.year) "EEEdMMM" else "EEEdMMMyyyy"
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton)
        return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(date)
    }

    fun month(epochMs: Long): String {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMyyyy")
        val date = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
        return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(date)
    }

    fun date(epochMs: Long): String = day(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate())

    fun time(epochMs: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(epochMs))

    fun dateTime(epochMs: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMs))

    fun coordinates(lat: Double, lon: Double): String = String.format(Locale.US, "%.5f, %.5f", lat, lon)
}
