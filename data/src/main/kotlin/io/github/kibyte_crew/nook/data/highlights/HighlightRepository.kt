package io.github.kibyte_crew.nook.data.highlights

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.faces.FaceRepository
import io.github.kibyte_crew.nook.data.media.PictureJudge
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** How many of a long stretch are looked at, so that a show starts quickly. */
private const val SAMPLE = 150

/** The highlights of the open vault. Nothing is stored: they are worked out when asked for. */
class HighlightRepository @Inject constructor(
    private val items: ItemRepository,
    private val faces: FaceRepository,
    private val judge: PictureJudge,
    private val clock: Clock,
    private val dispatchers: AppDispatchers
) {
    private fun today(zone: ZoneId): LocalDate = Instant.ofEpochMilli(clock.nowMillis()).atZone(zone).toLocalDate()

    fun observeCards(): Flow<List<HighlightCard>> = items.observeActive()
        .map { all -> ZoneId.systemDefault().let { highlightCards(all, today(it), it) } }
        .flowOn(dispatchers.default)

    /** What to show for [period], different each time. */
    suspend fun pick(period: HighlightPeriod): List<ItemId> = withContext(dispatchers.default) {
        val zone = ZoneId.systemDefault()
        val random = Random(clock.nowMillis())
        val found = itemsIn(period, items.observeActive().first(), today(zone), zone)
        val sample = found.shuffled(random).take(SAMPLE)
        val details = items.getItems(sample.map { it.id }).associateBy { it.id }
        val withFaces = faces.itemsWithFaces()
        val candidates = withContext(dispatchers.io) {
            sample.map { item ->
                Candidate(
                    item.id,
                    item.kind == ItemKind.VIDEO,
                    item.takenAt,
                    item.durationMs,
                    favorite = details[item.id]?.favorite == true,
                    faces = item.id in withFaces,
                    look = judge.look(items.thumbnailFile(item.id))
                )
            }
        }
        pickHighlights(candidates, random)
    }
}
