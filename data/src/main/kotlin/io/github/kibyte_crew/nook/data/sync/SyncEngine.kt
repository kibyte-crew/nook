package io.github.kibyte_crew.nook.data.sync

/**
 * Sync engine entry points. Only this package schedules WorkManager work.
 * There is no backup yet, so nothing implements this.
 */
interface SyncEngine {
    suspend fun enqueueSyncWork()
}
