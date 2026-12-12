package io.github.kibyte_crew.nook.data.stats

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.database.AlbumDao
import io.github.kibyte_crew.nook.data.database.ItemDao
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform

/** At most one value per [ms]: the first at once, then whatever is newest. */
internal fun <T> Flow<T>.paced(ms: Long): Flow<T> = conflate().transform {
    emit(it)
    delay(ms)
}

/** How often a busy vault is worked out again: backup writes several times per file. */
private const val PACE_MS = 1_000L

/** The numbers behind the Stats page. Always the real vault, whichever one is open. */
@Singleton
class StatsRepository @Inject constructor(
    private val itemDao: ItemDao,
    private val albumDao: AlbumDao,
    private val vaultFiles: VaultFiles,
    private val clock: Clock,
    private val dispatchers: AppDispatchers
) {
    fun observe(): Flow<VaultStats> =
        combine(
            itemDao.observeStatsRows(),
            albumDao.observeSummaries(false),
            ::Pair
        ).paced(PACE_MS).map { (rows, albums) ->
            val stats = computeStats(rows, clock.nowMillis(), ZoneId.systemDefault())
            stats.copy(
                // Summed per item: measuring the folders would take in the decoy vault's files too.
                storage = stats.storage.copy(
                    thumbnailBytes = rows.sumOf { vaultFiles.thumbFile(ItemId(it.id)).length() },
                    cacheBytes = rows.sumOf { vaultFiles.cachedFile(ItemId(it.id), it.mediaExt).length() },
                    freeBytes = vaultFiles.freeSpaceBytes()
                ),
                organising = stats.organising.copy(
                    albums = albums.size,
                    biggestAlbum = albums.maxOfOrNull { it.itemCount } ?: 0
                )
            )
        }.flowOn(dispatchers.io)
}
