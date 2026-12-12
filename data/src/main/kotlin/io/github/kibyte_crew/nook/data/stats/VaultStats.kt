package io.github.kibyte_crew.nook.data.stats

import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.Lifecycle
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.model.Residency
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** One item as the Stats page needs it. Real vault only, active or in Trash. */
data class StatsRow(
    val id: String,
    val kind: ItemKind,
    val mediaExt: String,
    val width: Int,
    val height: Int,
    val durationMs: Long?,
    val hasLocation: Boolean,
    val capturedAt: Long?,
    val importedAt: Long,
    val mediaSizeBytes: Long,
    val originalSizeBytes: Long?,
    val hasKeptOriginal: Boolean,
    val processingState: ProcessingState,
    val backupState: BackupState,
    val residency: Residency,
    val lifecycle: Lifecycle,
    val favorite: Boolean,
    val inAlbum: Boolean
)

data class VaultStats(
    val photos: Int,
    val videos: Int,
    val storage: StorageStats,
    val savings: SavingStats,
    val backup: BackupStats,
    val time: TimeStats,
    val video: VideoStats,
    val photo: PhotoStats,
    val organising: OrganisingStats,
    /** Nothing in the vault, not even in Trash. */
    val empty: Boolean
)

data class LargeItem(val id: ItemId, val bytes: Long)

data class StorageStats(
    val photoBytes: Long,
    val videoBytes: Long,
    val originalBytes: Long,
    val trashBytes: Long,
    val averagePhotoBytes: Long,
    val averageVideoBytes: Long,
    val largest: List<LargeItem>,
    val thumbnailBytes: Long = 0,
    val cacheBytes: Long = 0,
    val freeBytes: Long = 0
) {
    /** Full files on this phone, the same total the Settings card shows. */
    val totalBytes: Long get() = photoBytes + videoBytes + originalBytes + trashBytes
}

data class SavingStats(
    val compressed: Int,
    val beforeBytes: Long,
    val afterBytes: Long,
    val photoSavedBytes: Long,
    val videoSavedBytes: Long,
    val keptAsIs: Int,
    val waiting: Int,
    val biggestBytes: Long
) {
    val savedBytes: Long get() = (beforeBytes - afterBytes).coerceAtLeast(0)
    val percent: Int get() = if (beforeBytes == 0L) 0 else (savedBytes * 100 / beforeBytes).toInt()
}

data class BackupStats(val total: Int, val backedUp: Int, val waiting: Int, val failed: Int, val onlyInDrive: Int)

/** A null [year] is everything older than the years shown. */
data class Bar(val year: Int?, val count: Int)

data class MonthCount(val month: YearMonth, val count: Int)

data class TimeStats(
    val years: List<Bar>,
    val imports: List<MonthCount>,
    val oldest: Long?,
    val newest: Long?,
    val busiestDay: LocalDate?,
    val busiestCount: Int
)

enum class Resolution { UHD, FULL_HD, HD, LOWER }

data class VideoStats(
    val totalMs: Long,
    val averageMs: Long,
    val longestMs: Long,
    val resolutions: Map<Resolution, Int>
)

enum class Shape { PORTRAIT, LANDSCAPE, SQUARE }

data class PhotoStats(
    val types: List<Pair<String, Int>>,
    val shapes: Map<Shape, Int>,
    val averageMegapixels: Double,
    val withLocation: Int
)

data class OrganisingStats(val favourites: Int, val inNoAlbum: Int, val albums: Int = 0, val biggestAlbum: Int = 0)

/** Leeway for a camera clock a little ahead; later than this, the date is wrong. */
private const val FUTURE_LEEWAY_MS = 24L * 60 * 60 * 1000
private const val MAX_YEAR_BARS = 6
private const val IMPORT_MONTHS = 6
private const val LARGEST = 4
private const val FILE_TYPES = 3
private const val UHD_SIDE = 2160
private const val FULL_HD_SIDE = 1080
private const val HD_SIDE = 720
private const val PIXELS_PER_MEGAPIXEL = 1_000_000.0

/** Every number on the Stats page that comes from the items themselves. */
fun computeStats(rows: List<StatsRow>, now: Long, zone: ZoneId): VaultStats {
    val kept = rows.filter { it.lifecycle == Lifecycle.ACTIVE || it.lifecycle == Lifecycle.TRASHED }
    val active = kept.filter { it.lifecycle == Lifecycle.ACTIVE }
    val photos = active.filter { it.kind == ItemKind.PHOTO }
    val videos = active.filter { it.kind == ItemKind.VIDEO }
    return VaultStats(
        photos = photos.size,
        videos = videos.size,
        storage = storage(kept, photos, videos),
        savings = savings(kept),
        backup = backup(active),
        time = time(active, now, zone),
        video = video(videos),
        photo = photo(photos),
        organising = OrganisingStats(active.count { it.favorite }, active.count { !it.inAlbum }),
        empty = kept.isEmpty()
    )
}

private val StatsRow.originalOnPhone get() = if (hasKeptOriginal) originalSizeBytes ?: 0L else 0L

private fun storage(kept: List<StatsRow>, photos: List<StatsRow>, videos: List<StatsRow>): StorageStats {
    val (trashed, active) = kept.filter { it.residency == Residency.LOCAL_FULL }
        .partition { it.lifecycle == Lifecycle.TRASHED }
    val bytesOf = { kind: ItemKind -> active.filter { it.kind == kind }.sumOf { it.mediaSizeBytes } }
    return StorageStats(
        photoBytes = bytesOf(ItemKind.PHOTO),
        videoBytes = bytesOf(ItemKind.VIDEO),
        originalBytes = active.sumOf { it.originalOnPhone },
        trashBytes = trashed.sumOf { it.mediaSizeBytes + it.originalOnPhone },
        averagePhotoBytes = averageSize(photos),
        averageVideoBytes = averageSize(videos),
        largest = active.sortedByDescending { it.mediaSizeBytes }.take(LARGEST)
            .map { LargeItem(ItemId(it.id), it.mediaSizeBytes) }
    )
}

private fun averageSize(rows: List<StatsRow>) = if (rows.isEmpty()) 0L else rows.sumOf { it.mediaSizeBytes } / rows.size

private fun savings(kept: List<StatsRow>): SavingStats {
    val compressed = kept.filter {
        it.processingState == ProcessingState.DONE && !it.hasKeptOriginal && it.originalSizeBytes != null
    }
    val saved = { row: StatsRow -> (row.originalSizeBytes ?: 0L) - row.mediaSizeBytes }
    val savedOf = { kind: ItemKind -> compressed.filter { it.kind == kind }.sumOf(saved).coerceAtLeast(0) }
    return SavingStats(
        compressed = compressed.size,
        beforeBytes = compressed.sumOf { it.originalSizeBytes ?: 0L },
        afterBytes = compressed.sumOf { it.mediaSizeBytes },
        photoSavedBytes = savedOf(ItemKind.PHOTO),
        videoSavedBytes = savedOf(ItemKind.VIDEO),
        keptAsIs = kept.count { it.processingState == ProcessingState.KEPT_AS_IS },
        waiting = kept.count { it.lifecycle == Lifecycle.ACTIVE && !it.processingState.isTerminal },
        biggestBytes = compressed.maxOfOrNull(saved)?.coerceAtLeast(0) ?: 0L
    )
}

private fun backup(active: List<StatsRow>): BackupStats {
    val backedUp = active.count { it.backupState == BackupState.BACKED_UP }
    val failed = active.count {
        it.backupState == BackupState.FAILED || it.backupState == BackupState.BLOCKED_QUOTA
    }
    return BackupStats(
        total = active.size,
        backedUp = backedUp,
        waiting = active.size - backedUp - failed,
        failed = failed,
        onlyInDrive = active.count { it.residency != Residency.LOCAL_FULL }
    )
}

private fun time(active: List<StatsRow>, now: Long, zone: ZoneId): TimeStats {
    val date = { millis: Long -> Instant.ofEpochMilli(millis).atZone(zone).toLocalDate() }
    val taken = { row: StatsRow -> row.capturedAt?.takeIf { it <= now + FUTURE_LEEWAY_MS } }
    val captured = active.mapNotNull(taken)
    val busiest = captured.groupingBy(date).eachCount().entries
        .maxWithOrNull(compareBy<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })
    val imported = active.groupingBy { YearMonth.from(date(it.importedAt)) }.eachCount()
    val thisMonth = YearMonth.from(date(now))
    return TimeStats(
        years = yearBars(active.map { date(taken(it) ?: it.importedAt).year }),
        imports = (IMPORT_MONTHS - 1 downTo 0).map { back ->
            val month = thisMonth.minusMonths(back.toLong())
            MonthCount(month, imported[month] ?: 0)
        },
        oldest = captured.minOrNull(),
        newest = captured.maxOrNull(),
        busiestDay = busiest?.key,
        busiestCount = busiest?.value ?: 0
    )
}

/** Every year from the first to the last, older ones folded together when there are too many. */
private fun yearBars(years: List<Int>): List<Bar> {
    if (years.isEmpty()) return emptyList()
    val counts = years.groupingBy { it }.eachCount()
    val all = (years.min()..years.max()).map { Bar(it, counts[it] ?: 0) }
    if (all.size <= MAX_YEAR_BARS) return all
    val shown = all.takeLast(MAX_YEAR_BARS - 1)
    return listOf(Bar(null, years.size - shown.sumOf { it.count })) + shown
}

private fun video(videos: List<StatsRow>): VideoStats {
    val lengths = videos.mapNotNull { row -> row.durationMs?.takeIf { it > 0 } }
    return VideoStats(
        totalMs = lengths.sum(),
        averageMs = if (lengths.isEmpty()) 0L else lengths.sum() / lengths.size,
        longestMs = lengths.maxOrNull() ?: 0L,
        resolutions = videos.filter { it.sized }.groupingBy { resolution(minOf(it.width, it.height)) }.eachCount()
    )
}

/** Import stores 1 for a side it could not read. */
private val StatsRow.sized get() = width > 1 && height > 1

private fun resolution(shortSide: Int) = when {
    shortSide >= UHD_SIDE -> Resolution.UHD
    shortSide >= FULL_HD_SIDE -> Resolution.FULL_HD
    shortSide >= HD_SIDE -> Resolution.HD
    else -> Resolution.LOWER
}

private fun photo(photos: List<StatsRow>): PhotoStats {
    val sized = photos.filter { it.sized }
    val types = photos.groupingBy { it.mediaExt.uppercase() }.eachCount().entries.sortedByDescending { it.value }
    val others = types.drop(FILE_TYPES).sumOf { it.value }
    return PhotoStats(
        types = types.take(FILE_TYPES).map { it.key to it.value } +
            if (others > 0) listOf(OTHER_TYPE to others) else emptyList(),
        shapes = sized.groupingBy {
            when {
                it.height > it.width -> Shape.PORTRAIT
                it.width > it.height -> Shape.LANDSCAPE
                else -> Shape.SQUARE
            }
        }.eachCount(),
        averageMegapixels = if (sized.isEmpty()) {
            0.0
        } else {
            sized.sumOf { it.width.toLong() * it.height } / PIXELS_PER_MEGAPIXEL / sized.size
        },
        withLocation = photos.count { it.hasLocation }
    )
}

/** The name standing for every file type past the common ones. */
const val OTHER_TYPE = ""
