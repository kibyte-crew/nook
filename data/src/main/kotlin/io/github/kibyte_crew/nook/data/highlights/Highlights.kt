package io.github.kibyte_crew.nook.data.highlights

import io.github.kibyte_crew.nook.data.media.Look
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.pow
import kotlin.random.Random

/** A stretch of the library worth looking back on. [key] carries it through navigation. */
sealed interface HighlightPeriod {
    val key: String

    /** The last 30 days. */
    data object Recent : HighlightPeriod {
        override val key = "recent"
    }

    /** Around today's date, in an earlier year. */
    data class OnThisDay(val year: Int) : HighlightPeriod {
        override val key = "day:$year"
    }

    /** An earlier month of this year. */
    data class Month(val month: YearMonth) : HighlightPeriod {
        override val key = "month:$month"
    }

    data class Year(val year: Int) : HighlightPeriod {
        override val key = "year:$year"
    }

    /** Everything, for a library with no other stretch to show. */
    data object All : HighlightPeriod {
        override val key = "all"
    }

    companion object {
        fun of(key: String): HighlightPeriod? {
            val value = key.substringAfter(':', "")
            return when (key.substringBefore(':')) {
                Recent.key -> Recent
                All.key -> All
                "day" -> value.toIntOrNull()?.let(::OnThisDay)
                "month" -> runCatching { Month(YearMonth.parse(value)) }.getOrNull()
                "year" -> value.toIntOrNull()?.let(::Year)
                else -> null
            }
        }
    }
}

/** A card in the row: the stretch, and the photo on its front. */
data class HighlightCard(val period: HighlightPeriod, val cover: ItemId, val takenAt: Long)

/** An item the picker may choose, with what is known about it. */
data class Candidate(
    val id: ItemId,
    val video: Boolean,
    val takenAt: Long,
    val durationMs: Long?,
    val favorite: Boolean,
    val faces: Boolean,
    /** Null if its thumbnail couldn't be read. */
    val look: Look?
)

/** Fewer than this is not worth a card. */
private const val MIN_ITEMS = 5
private const val RECENT_DAYS = 30L
private const val DAYS_AROUND = 3L
private const val MAX_MONTHS = 3
private const val MAX_CARDS = 10

const val HIGHLIGHT_SIZE = 30
private const val MAX_VIDEOS = 3
private const val MAX_VIDEO_MS = 60_000L

/** Mean brightness, of 255, outside which there is little to see. */
private const val TOO_DARK = 30f
private const val TOO_BRIGHT = 235f

/** Blurred means far less sharp than is usual among its neighbours, as sharpness depends on the scene. */
private const val BLUR_SHARE = 0.15f
private const val BURST_MS = 10_000L
private const val BURST_BITS = 14
private const val COPY_BITS = 4
private const val FAVOURITE_WEIGHT = 3.0
private const val FACES_WEIGHT = 2.0

private fun GridItem.date(zone: ZoneId): LocalDate = Instant.ofEpochMilli(takenAt).atZone(zone).toLocalDate()

/** The items of [period], as of [today]. */
fun itemsIn(period: HighlightPeriod, items: List<GridItem>, today: LocalDate, zone: ZoneId): List<GridItem> =
    items.filter { item ->
        val date = item.date(zone)
        when (period) {
            HighlightPeriod.Recent -> ChronoUnit.DAYS.between(date, today) in 0 until RECENT_DAYS
            HighlightPeriod.All -> true
            is HighlightPeriod.OnThisDay ->
                date.year == period.year &&
                    abs(ChronoUnit.DAYS.between(date.withYear(today.year), today)) <= DAYS_AROUND
            is HighlightPeriod.Month -> YearMonth.from(date) == period.month
            is HighlightPeriod.Year -> date.year == period.year
        }
    }

/** The cards to offer today, nearest memories first. */
fun highlightCards(items: List<GridItem>, today: LocalDate, zone: ZoneId): List<HighlightCard> {
    val years = items.map { it.date(zone).year }.distinct().filter { it < today.year }.sortedDescending()
    val months = (1..MAX_MONTHS).map { YearMonth.from(today).minusMonths(it.toLong()) }.filter { it.year == today.year }
    val periods = years.map { HighlightPeriod.OnThisDay(it) } +
        HighlightPeriod.Recent +
        months.map { HighlightPeriod.Month(it) } +
        years.map { HighlightPeriod.Year(it) }

    fun card(period: HighlightPeriod): HighlightCard? {
        val found = itemsIn(period, items, today, zone)
        if (found.size < MIN_ITEMS) return null
        // The same front all day, another tomorrow.
        val fronts = found.filter { it.kind == ItemKind.PHOTO }.ifEmpty { found }
        val front = fronts.random(Random(today.toEpochDay() * 31 + period.key.hashCode()))
        return HighlightCard(period, front.id, front.takenAt)
    }
    return periods.mapNotNull(::card).take(MAX_CARDS).ifEmpty { listOfNotNull(card(HighlightPeriod.All)) }
}

/**
 * Up to [size] of [candidates] in random order: one of each burst or copy, nothing dark, washed out or
 * blurred, and favourites and faces more often than not.
 */
fun pickHighlights(candidates: List<Candidate>, random: Random, size: Int = HIGHLIGHT_SIZE): List<ItemId> {
    val sharpness = candidates.mapNotNull { it.look?.sharpness }.sorted()
    val usual = if (sharpness.isEmpty()) 0f else sharpness[sharpness.size / 2]
    val worthSeeing = candidates.filter { candidate ->
        val look = candidate.look
        when {
            candidate.favorite -> true
            candidate.video -> (candidate.durationMs ?: 0L) <= MAX_VIDEO_MS
            look == null -> true
            else -> look.brightness in TOO_DARK..TOO_BRIGHT && look.sharpness >= usual * BLUR_SHARE
        }
    }.ifEmpty { candidates }

    val kept = mutableListOf<Candidate>()
    val best = worthSeeing.sortedWith(
        compareByDescending<Candidate> { it.favorite }.thenByDescending { it.faces }
            .thenByDescending { it.look?.sharpness ?: 0f }
    )
    for (candidate in best) {
        if (kept.none { alike(it, candidate) }) kept += candidate
    }

    var videos = 0
    return kept
        // The largest keys win; a heavier weight pulls a key towards one.
        .map { it to random.nextDouble().pow(1.0 / weight(it)) }
        .sortedByDescending { it.second }
        .map { it.first }
        .filter { !it.video || ++videos <= MAX_VIDEOS }
        .take(size)
        .map { it.id }
        .shuffled(random)
}

private fun weight(candidate: Candidate) =
    (if (candidate.favorite) FAVOURITE_WEIGHT else 1.0) * (if (candidate.faces) FACES_WEIGHT else 1.0)

private fun alike(a: Candidate, b: Candidate): Boolean {
    val first = a.look ?: return false
    val second = b.look ?: return false
    if (a.video != b.video) return false
    val apart = (first.hash xor second.hash).countOneBits()
    return apart <= COPY_BITS || (apart <= BURST_BITS && abs(a.takenAt - b.takenAt) <= BURST_MS)
}
