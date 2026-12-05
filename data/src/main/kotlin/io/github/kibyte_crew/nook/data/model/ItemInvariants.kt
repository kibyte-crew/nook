package io.github.kibyte_crew.nook.data.model

/**
 * Forbidden state combinations of an item.
 * Room has no CHECK constraint support, so every write path validates through this instead.
 */
object ItemInvariants {
    fun violations(item: Item): List<String> = buildList {
        if (item.residency == Residency.THUMB_ONLY &&
            item.backupState != BackupState.BACKED_UP &&
            item.lifecycle != Lifecycle.PURGED
        ) {
            add("THUMB_ONLY requires BACKED_UP")
        }
        if (item.residency == Residency.CACHED && item.backupState != BackupState.BACKED_UP) {
            add("CACHED requires BACKED_UP")
        }
        if (item.lifecycle != Lifecycle.ACTIVE &&
            (item.backupState == BackupState.UPLOADING || item.backupState == BackupState.VERIFYING)
        ) {
            add("non-ACTIVE items must not be uploading")
        }
        if (!item.processingState.isTerminal &&
            item.backupState in setOf(BackupState.UPLOADING, BackupState.VERIFYING, BackupState.BACKED_UP)
        ) {
            add("cannot upload before processing is terminal")
        }
        if (item.lifecycle == Lifecycle.PURGED && item.residency != Residency.THUMB_ONLY) {
            add("PURGED requires THUMB_ONLY")
        }
        if (item.trashedAt != null && item.lifecycle == Lifecycle.ACTIVE) add("ACTIVE must not have trashedAt")
        if (item.trashedAt == null && item.lifecycle == Lifecycle.TRASHED) add("TRASHED requires trashedAt")
        if (item.width <= 0 || item.height <= 0) add("dimensions must be positive")
        if (item.mediaSizeBytes <= 0) add("mediaSizeBytes must be positive")
        item.latitude?.let { if (it !in -90.0..90.0) add("latitude out of range") }
        item.longitude?.let { if (it !in -180.0..180.0) add("longitude out of range") }
        item.durationMs?.let { if (it < 0) add("durationMs negative") }
        if (item.attemptCount < 0) add("attemptCount negative")
    }

    fun requireValid(item: Item) {
        val v = violations(item)
        require(v.isEmpty()) { "Invalid item state: ${v.joinToString()}" }
    }
}
