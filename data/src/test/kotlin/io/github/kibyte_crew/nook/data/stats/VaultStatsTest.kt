package io.github.kibyte_crew.nook.data.stats

import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.Lifecycle
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.model.Residency
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

private val zone = ZoneId.of("Asia/Kolkata")

private fun at(iso: String) = Instant.parse(iso).toEpochMilli()

private val now = at("2026-12-13T06:00:00Z")

private fun row(
    id: String,
    kind: ItemKind = ItemKind.PHOTO,
    width: Int = 40,
    height: Int = 30,
    durationMs: Long? = null,
    capturedAt: Long? = null,
    importedAt: Long = now,
    size: Long = 10,
    originalSize: Long? = null,
    keptOriginal: Boolean = false,
    processing: ProcessingState = ProcessingState.DONE,
    backup: BackupState = BackupState.NOT_BACKED_UP,
    residency: Residency = Residency.LOCAL_FULL,
    lifecycle: Lifecycle = Lifecycle.ACTIVE
) = StatsRow(
    id = id, kind = kind, mediaExt = "webp", width = width, height = height, durationMs = durationMs,
    hasLocation = false, capturedAt = capturedAt, importedAt = importedAt, mediaSizeBytes = size,
    originalSizeBytes = originalSize, hasKeptOriginal = keptOriginal, processingState = processing,
    backupState = backup, residency = residency, lifecycle = lifecycle, favorite = false, inAlbum = false
)

private fun stats(vararg rows: StatsRow) = computeStats(rows.toList(), now, zone)

class VaultStatsTest {
    @Test fun `an empty vault is empty`() {
        val s = stats()
        assertTrue(s.empty)
        assertEquals(0L, s.storage.totalBytes)
        assertTrue(s.time.years.isEmpty())
    }

    @Test fun `the split adds up to the headline`() {
        val s = stats(
            row("p", size = 100, originalSize = 50, keptOriginal = true),
            row("v", kind = ItemKind.VIDEO, size = 200),
            row("t", size = 30, lifecycle = Lifecycle.TRASHED)
        ).storage
        assertEquals(listOf(100L, 200L, 50L, 30L), listOf(s.photoBytes, s.videoBytes, s.originalBytes, s.trashBytes))
        assertEquals(380L, s.totalBytes)
    }

    @Test fun `a drive-only item counts but takes no space`() {
        val s = stats(row("a", residency = Residency.THUMB_ONLY, backup = BackupState.BACKED_UP))
        assertEquals(1, s.photos)
        assertEquals(0L, s.storage.totalBytes)
        assertEquals(1, s.backup.onlyInDrive)
        assertTrue(s.storage.largest.isEmpty())
    }

    @Test fun `only trash leaves every group empty`() {
        val s = stats(row("t", lifecycle = Lifecycle.TRASHED, capturedAt = now))
        assertEquals(0, s.photos)
        assertEquals(10L, s.storage.trashBytes)
        assertTrue(s.time.years.isEmpty())
        assertEquals(0L, s.storage.averagePhotoBytes)
    }

    @Test fun `savings split by kind, kept originals left out`() {
        val s = stats(
            row("p", size = 40, originalSize = 100),
            row("v", kind = ItemKind.VIDEO, size = 200, originalSize = 300),
            row("k", size = 10, originalSize = 90, keptOriginal = true)
        ).savings
        assertEquals(2, s.compressed)
        assertEquals(160L, s.savedBytes)
        assertEquals(60L, s.photoSavedBytes)
        assertEquals(100L, s.videoSavedBytes)
        assertEquals(40, s.percent)
        assertEquals(100L, s.biggestBytes)
    }

    @Test fun `failed and out of quota are both failed`() {
        val s = stats(
            row("a", backup = BackupState.FAILED),
            row("b", backup = BackupState.BLOCKED_QUOTA),
            row("c", backup = BackupState.QUEUED),
            row("d", backup = BackupState.BACKED_UP)
        ).backup
        assertEquals(listOf(4, 1, 1, 2), listOf(s.total, s.backedUp, s.waiting, s.failed))
    }

    @Test fun `older years fold into Earlier`() {
        val s = stats(*(2018..2025).map { row("y$it", capturedAt = at("$it-06-01T00:00:00Z")) }.toTypedArray())
        assertEquals(listOf(Bar(null, 3)) + (2021..2025).map { Bar(it, 1) }, s.time.years)
    }

    @Test fun `gap years show as zero`() {
        val s = stats(
            row("a", capturedAt = at("2022-06-01T00:00:00Z")),
            row("b", capturedAt = at("2024-06-01T00:00:00Z"))
        )
        assertEquals(listOf(Bar(2022, 1), Bar(2023, 0), Bar(2024, 1)), s.time.years)
    }

    @Test fun `dates use the phone's time zone`() {
        val s = stats(row("a", capturedAt = at("2025-12-31T20:00:00Z")))
        assertEquals(listOf(Bar(2026, 1)), s.time.years)
        assertEquals(LocalDate.of(2026, 1, 1), s.time.busiestDay)
    }

    @Test fun `busiest tie goes to the later day`() {
        val s = stats(
            row("a", capturedAt = at("2024-03-01T06:00:00Z")),
            row("b", capturedAt = at("2025-03-01T06:00:00Z"))
        )
        assertEquals(LocalDate.of(2025, 3, 1), s.time.busiestDay)
        assertEquals(1, s.time.busiestCount)
    }

    @Test fun `no capture date means no oldest or busiest`() {
        val s = stats(row("a")).time
        assertNull(s.oldest)
        assertNull(s.busiestDay)
    }

    @Test fun `six months of imports include empty ones`() {
        val s = stats(row("a")).time.imports
        assertEquals(6, s.size)
        assertEquals(MonthCount(YearMonth.of(2026, 7), 0), s.first())
        assertEquals(MonthCount(YearMonth.of(2026, 12), 1), s.last())
    }

    @Test fun `resolution goes by the shorter side`() {
        fun video(id: String, w: Int, h: Int) = row(id, ItemKind.VIDEO, w, h, durationMs = 1_000)
        val s = stats(video("a", 1080, 1920), video("b", 3840, 2160), video("c", 640, 480)).video
        assertEquals(mapOf(Resolution.FULL_HD to 1, Resolution.UHD to 1, Resolution.LOWER to 1), s.resolutions)
        assertEquals(3_000L, s.totalMs)
    }

    @Test fun `unknown size is left out of shape`() {
        val s = stats(row("a", width = 1, height = 1), row("b", width = 3000, height = 4000)).photo
        assertEquals(mapOf(Shape.PORTRAIT to 1), s.shapes)
        assertEquals(12.0, s.averageMegapixels)
    }

    @Test fun `a capture date in the future counts as unknown`() {
        val s = stats(
            row("a", capturedAt = at("2025-06-01T00:00:00Z")),
            row("b", capturedAt = at("2099-01-01T00:00:00Z"), importedAt = now)
        ).time
        assertEquals(listOf(Bar(2025, 1), Bar(2026, 1)), s.years)
        assertEquals(at("2025-06-01T00:00:00Z"), s.newest)
    }
}
