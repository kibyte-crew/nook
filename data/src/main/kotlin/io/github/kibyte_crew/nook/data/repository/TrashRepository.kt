package io.github.kibyte_crew.nook.data.repository

import androidx.paging.Pager
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.database.ItemDao
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Trash lifecycle: ACTIVE ⇄ TRASHED, then permanent delete. Local only for now: "Delete now"
 * removes local files and leaves a PURGED tombstone. Drive deletion is not built yet.
 */
@Singleton
class TrashRepository @Inject constructor(
    private val db: NookDatabase,
    private val itemDao: ItemDao,
    private val vaultFiles: VaultFiles,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val space: VaultSpace
) {
    fun observeTrashedIds(): Flow<List<ItemId>> =
        visible { decoy, open -> itemDao.observeTrashedIds(decoy, open) }.map { ids -> ids.map(::ItemId) }

    fun pagedTrashed(): Flow<PagingData<GridItem>> = visible { decoy, open ->
        Pager(GRID_PAGING) { itemDao.pagedTrashed(decoy, open) }.flow
    }.map { data -> data.map { it.toModel() } }

    fun observeTrashedCount(): Flow<Int> = visible { decoy, open -> itemDao.observeTrashedCount(decoy, open) }

    /** The open vault's Trash, without what is in locked albums that haven't been opened. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> visible(query: (Boolean, List<String>) -> Flow<T>): Flow<T> =
        combine(space.decoy, space.openAlbums) { decoy, open -> decoy to open.toList() }
            .flatMapLatest { (decoy, open) -> query(decoy, open) }

    suspend fun trash(ids: Collection<ItemId>): Int {
        val now = clock.nowMillis()
        return db.withTransaction { ids.map { it.value }.chunked(QUERY_CHUNK).sumOf { itemDao.trash(it, now) } }
    }

    suspend fun restore(ids: Collection<ItemId>): Int {
        val now = clock.nowMillis()
        return db.withTransaction { ids.map { it.value }.chunked(QUERY_CHUNK).sumOf { itemDao.restore(it, now) } }
    }

    suspend fun deleteNow(ids: Collection<ItemId>): Int = withContext(dispatchers.io) {
        val rows = ids.map { it.value }.chunked(QUERY_CHUNK)
            .flatMap { itemDao.getAll(it) }
            .filter { it.lifecycle.name == "TRASHED" }
        // DB first: a crash after this leaves orphan files (harmless, cleaned later), never a row
        // that points at deleted files.
        val now = clock.nowMillis()
        val count = db.withTransaction {
            rows.map { it.id }.chunked(QUERY_CHUNK).sumOf { itemDao.markPurged(it, now) }
        }
        rows.forEach { vaultFiles.deleteItemFiles(ItemId(it.id), it.mediaExt, it.originalExt) }
        count
    }

    /** How many in the open vault have been in Trash for more than [days]; none if [days] is 0. */
    suspend fun countExpired(days: Int): Int = expired(days, space.decoy.value).size

    /** Deletes those for good. */
    suspend fun purgeExpired(days: Int): Int = deleteNow(expired(days, null))

    private suspend fun expired(days: Int, decoy: Boolean?): List<ItemId> = if (days <= 0) {
        emptyList()
    } else {
        itemDao.getTrashedBefore(clock.nowMillis() - days * DAY_MS, decoy).map(::ItemId)
    }

    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
