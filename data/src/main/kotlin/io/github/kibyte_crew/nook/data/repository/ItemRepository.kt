package io.github.kibyte_crew.nook.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import io.github.kibyte_crew.nook.data.database.GridItemRow
import io.github.kibyte_crew.nook.data.database.ItemDao
import io.github.kibyte_crew.nook.data.database.toModel
import io.github.kibyte_crew.nook.data.datastore.GalleryFilter
import io.github.kibyte_crew.nook.data.datastore.GalleryView
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Ids per query. SQLite before 3.32 (Android 11) allows 999 values, minus the other arguments. */
internal const val QUERY_CHUNK = 900

/** What compression has saved: [count] photos that took [beforeBytes] and now take [afterBytes]. */
data class Savings(val count: Int = 0, val beforeBytes: Long = 0, val afterBytes: Long = 0) {
    val savedBytes: Long get() = (beforeBytes - afterBytes).coerceAtLeast(0)
    val percent: Int get() = if (beforeBytes == 0L) 0 else (savedBytes * 100 / beforeBytes).toInt()
}

internal val GRID_PAGING = PagingConfig(pageSize = 120, prefetchDistance = 120, enablePlaceholders = true)

/** For the gallery: date headings can't be counted into placeholders, which made positions jump. */
private val GROUPED_PAGING = PagingConfig(pageSize = 120, prefetchDistance = 120, enablePlaceholders = false)

internal fun GridItemRow.toModel() = GridItem(
    id = ItemId(id),
    kind = kind,
    durationMs = durationMs,
    processingState = processingState,
    backupState = backupState,
    residency = residency,
    trashedAt = trashedAt,
    sizeBytes = mediaSizeBytes,
    takenAt = takenAt
)

@Singleton
class ItemRepository @Inject constructor(
    private val itemDao: ItemDao,
    private val vaultFiles: VaultFiles
) {
    fun pagedActive(view: GalleryView = GalleryView()): Flow<PagingData<GridItem>> =
        Pager(GROUPED_PAGING) { itemDao.pagedActive(view.sort.name, view.filter.kind?.name) }
            .flow.map { data -> data.map { it.toModel() } }

    fun observeActiveIds(view: GalleryView = GalleryView()): Flow<List<ItemId>> =
        itemDao.observeActiveIds(view.sort.name, view.filter.kind?.name).map { ids -> ids.map(::ItemId) }

    fun observeActiveCount(filter: GalleryFilter): Flow<Int> = itemDao.observeActiveCountOfKind(filter.kind?.name)

    fun observeActiveCount(): Flow<Int> = itemDao.observeActiveCount()

    fun observeItem(id: ItemId): Flow<Item?> = itemDao.observe(id.value).map { it?.toModel() }

    fun observeLocalMediaBytes(): Flow<Long> = itemDao.observeLocalMediaBytes()

    fun observeSavings(): Flow<Savings> =
        itemDao.observeSavings().map { Savings(it.count, it.beforeBytes, it.afterBytes) }

    fun observePendingBackupCount(): Flow<Int> = itemDao.observePendingBackupCount()

    suspend fun countNotBackedUp(): Int = itemDao.countNotBackedUp()

    fun thumbnailFile(id: ItemId): File = vaultFiles.thumbFile(id)

    /** Full file if present locally; null when only the thumbnail is on this phone. */
    fun localMediaFile(item: Item): File? = vaultFiles.mediaFile(item.id, item.mediaExt).takeIf { it.exists() }
}
