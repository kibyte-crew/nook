package io.github.kibyte_crew.nook.data.repository

import androidx.room.withTransaction
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.database.AlbumDao
import io.github.kibyte_crew.nook.data.database.AlbumEntity
import io.github.kibyte_crew.nook.data.database.AlbumItemEntity
import io.github.kibyte_crew.nook.data.database.AlbumSummaryRow
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.toModel
import io.github.kibyte_crew.nook.data.datastore.AlbumSort
import io.github.kibyte_crew.nook.data.model.Album
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.AlbumSummary
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.security.VaultSpace
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Singleton
class AlbumRepository @Inject constructor(
    private val db: NookDatabase,
    private val albumDao: AlbumDao,
    private val clock: Clock,
    private val space: VaultSpace
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSummaries(): Flow<List<AlbumSummary>> = space.decoy.flatMapLatest { albumDao.observeSummaries(it) }
        .map { rows -> rows.map(::summary) }

    private fun summary(r: AlbumSummaryRow): AlbumSummary {
        val recent = listOfNotNull(r.recent0, r.recent1, r.recent2, r.recent3)
        val cover = r.chosenCover
        return AlbumSummary(
            album = Album(
                AlbumId(r.id),
                r.name,
                r.coverItemId?.let(::ItemId),
                r.createdAt,
                r.updatedAt,
                r.sortOrder,
                r.locked
            ),
            itemCount = r.itemCount,
            // A locked album shows nothing of what is in it.
            previewIds = if (r.locked) emptyList() else (cover?.let(::listOf) ?: recent).map(::ItemId),
            chosenCover = cover != null
        )
    }

    fun observeAlbum(id: AlbumId): Flow<Album?> = albumDao.observe(id.value).map { it?.toModel() }

    fun observeItems(id: AlbumId, sort: AlbumSort = AlbumSort.NEWEST): Flow<List<GridItem>> =
        whenOpen(id, emptyList()) {
            albumDao.observeAlbumItems(id.value, sort.name).map { rows -> rows.map { it.toModel() } }
        }

    fun observeItemIds(id: AlbumId, sort: AlbumSort = AlbumSort.NEWEST): Flow<List<ItemId>> =
        whenOpen(id, emptyList()) {
            albumDao.observeAlbumItemIds(id.value, sort.name).map { ids -> ids.map(::ItemId) }
        }

    /** [closed] instead of the contents while the album is locked and hasn't been opened. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> whenOpen(id: AlbumId, closed: T, contents: () -> Flow<T>): Flow<T> =
        combine(albumDao.observe(id.value), space.openAlbums) { album, open ->
            album?.locked == true && id.value !in open
        }
            .distinctUntilChanged()
            .flatMapLatest { shut -> if (shut) flowOf(closed) else contents() }

    suspend fun setCover(id: AlbumId, item: ItemId?) = albumDao.setCover(id.value, item?.value)

    suspend fun setPinned(id: AlbumId, pinned: Boolean) =
        albumDao.setSortOrder(id.value, if (pinned) PINNED_ORDER else 0)

    suspend fun setLocked(id: AlbumId, locked: Boolean) = albumDao.setLocked(id.value, locked)

    fun observeAlbumsContaining(id: ItemId): Flow<Set<AlbumId>> =
        albumDao.observeAlbumIdsContaining(id.value).map { ids -> ids.mapTo(mutableSetOf(), ::AlbumId) }

    suspend fun create(name: String): AlbumId {
        val clean = validateName(name)
        val now = clock.nowMillis()
        val id = AlbumId.random()
        albumDao.insert(AlbumEntity(id.value, clean, null, now, now, 0, decoy = space.decoy.value))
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

    /** Puts [items] in [to] and takes them out of [from]. Returns how many left [from]. */
    suspend fun move(from: AlbumId, to: AlbumId, items: Collection<ItemId>): Int {
        if (from == to) return 0
        return db.withTransaction {
            addItems(to, items)
            removeItems(from, items)
        }
    }

    companion object {
        const val MAX_NAME_LENGTH = 50
        private const val PINNED_ORDER = -1

        fun validateName(name: String): String {
            val clean = name.trim()
            require(clean.isNotEmpty()) { "Album name is empty" }
            require(clean.length <= MAX_NAME_LENGTH) { "Album name is too long" }
            return clean
        }
    }
}
