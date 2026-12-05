package io.github.kibyte_crew.nook.data.model

/** Minimal projection for grid cells. */
data class GridItem(
    val id: ItemId,
    val kind: ItemKind,
    val durationMs: Long?,
    val processingState: ProcessingState,
    val backupState: BackupState,
    val residency: Residency,
    val trashedAt: Long?,
    /** Capture time if known, else import time. */
    val takenAt: Long,
    val sizeBytes: Long = 0
)
