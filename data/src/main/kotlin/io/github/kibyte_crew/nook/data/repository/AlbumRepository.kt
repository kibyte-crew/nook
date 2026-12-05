package io.github.kibyte_crew.nook.data.repository

import androidx.paging.Pager
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.database.AlbumDao
import io.github.kibyte_crew.nook.data.database.AlbumEntity
import io.github.kibyte_crew.nook.data.database.AlbumItemEntity
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.toModel
import io.github.kibyte_crew.nook.data.model.Album
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.AlbumSummary
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class AlbumRepository @Inject constructor(
    private val db: NookDatabase,
    private val albumDao: AlbumDao,
    private val clock: Clock
) {
    fun observeSummaries(): Flow<List<AlbumSummary>> = albumDao.observeSummaries().map { rows ->
        rows.map { r ->
            AlbumSummary(
                album = Album(
                    AlbumId(r.id),
                    r.name,
                    r.coverItemId?.let(::ItemId),
                    r.createdAt,
                    r.updatedAt,
                    r.sortOrder
                ),
                itemCount = r.itemCount,
                previewIds = listOfNotNull(r.recent0, r.recent1, r.recent2, r.recent3).map(::ItemId)
            )
        }
    }

    fun observeAlbum(id: AlbumId): Flow<Album?> = albumDao.observe(id.value).map { it?.toModel() }

    fun pagedItems(id: AlbumId): Flow<PagingData<GridItem>> =
        Pager(GRID_PAGING) { albumDao.pagedAlbumItems(id.value) }.flow.map { data -> data.map { it.toModel() } }

    fun observeItemIds(id: AlbumId): Flow<List<ItemId>> =
        albumDao.observeAlbumItemIds(id.value).map { ids -> ids.map(::ItemId) }

    fun observeAlbumsContaining(id: ItemId): Flow<Set<AlbumId>> =
        albumDao.observeAlbumIdsContaining(id.value).map { ids -> ids.mapTo(mutableSetOf(), ::AlbumId) }

    suspend fun create(name: String): AlbumId {
        val clean = validateName(name)
        val now = clock.nowMillis()
        val id = AlbumId.random()
        albumDao.insert(AlbumEntity(id.value, clean, null, now, now, 0))
        return id
    }

    suspend fun rename(id: AlbumId, name: String) = albumDao.rename(id.value, validateName(name), clock.nowMillis())

    /** Deleting an album never deletes its items (they stay in the gallery). */
    suspend fun delete(id: AlbumId) = albumDao.delete(id.value)

    /** Returns how many items were newly added (existing memberships are ignored). */
    suspend fun addItems(id: AlbumId, items: Collection<ItemId>): Int {
        if (items.isEmpty()) return 0
        val now = clock.nowMillis()
        return db.withTransaction {
            val added = albumDao.addItems(items.map { AlbumItemEntity(id.value, it.value, now) }).count { it != -1L }
            if (added > 0) albumDao.touch(id.value, now)
            added
        }
    }

    suspend fun removeItems(id: AlbumId, items: Collection<ItemId>): Int {
        if (items.isEmpty()) return 0
        return db.withTransaction {
            val removed = items.map { it.value }.chunked(QUERY_CHUNK).sumOf { albumDao.removeItems(id.value, it) }
            if (removed > 0) albumDao.touch(id.value, clock.nowMillis())
            removed
        }
    }

    companion object {
        const val MAX_NAME_LENGTH = 50

        fun validateName(name: String): String {
            val clean = name.trim()
            require(clean.isNotEmpty()) { "Album name is empty" }
            require(clean.length <= MAX_NAME_LENGTH) { "Album name is too long" }
            return clean
        }
    }
}
