package io.github.kibyte_crew.nook.data.faces

import androidx.room.withTransaction
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.database.FaceDao
import io.github.kibyte_crew.nook.data.database.FaceEntity
import io.github.kibyte_crew.nook.data.database.FaceRejectionEntity
import io.github.kibyte_crew.nook.data.database.FaceScanEntity
import io.github.kibyte_crew.nook.data.database.FaceSource
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.PersonEntity
import io.github.kibyte_crew.nook.data.model.GridItem
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.repository.QUERY_CHUNK
import io.github.kibyte_crew.nook.data.repository.toModel
import io.github.kibyte_crew.nook.data.security.VaultSpace
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** A detected face and a stored one are the same face if their boxes overlap this much. */
private const val SAME_PLACE = 0.5f

/** How the faces on one photo stood, to put them back. */
class FacesBefore internal constructor(
    internal val item: String,
    internal val faces: List<FaceEntity>,
    internal val rejections: Map<String, List<String>>,
    internal val people: List<PersonEntity>
)

/** Suggestions can be looser than grouping, since a person confirms them. */
private const val LIKENESS = 0.7f
private const val SUGGESTIONS = 3

/** People and their faces. The decoy vault has none. */
@Singleton
class FaceRepository @Inject constructor(
    private val db: NookDatabase,
    private val clock: Clock,
    private val space: VaultSpace,
    private val models: ModelSet
) {
    private val dao: FaceDao get() = db.faceDao()

    /** Items somebody's face is in. */
    suspend fun itemsWithFaces(): Set<ItemId> =
        if (space.decoy.value) emptySet() else dao.itemsWithFaces().mapTo(mutableSetOf(), ::ItemId)

    fun observePeople(): Flow<List<PersonSummary>> = realVault(emptyList()) {
        dao.observePeople().map { rows ->
            rows.map { PersonSummary(it.id, it.name, it.photos, it.cover, it.fallbackItem?.let(::ItemId), it.hidden) }
        }
    }

    /** The people on [item], for its details. */
    fun observePeopleOn(item: ItemId): Flow<List<PersonSummary>> = realVault(emptyList()) {
        dao.observePeopleOn(item.value).map { rows ->
            rows.map { PersonSummary(it.id, it.name, it.photos, it.cover, it.fallbackItem?.let(::ItemId), it.hidden) }
        }
    }

    /** Every name in use, including people with no photo to show just now. */
    fun observeNames(): Flow<List<String>> = realVault(emptyList()) { dao.observeNames() }

    fun observePersonItems(personId: String): Flow<List<GridItem>> = realVault(emptyList()) {
        dao.observePersonItems(personId).map { rows -> rows.map { it.toModel() } }
    }

    fun observeFaces(item: ItemId): Flow<List<PhotoFace>> = realVault(emptyList()) {
        dao.observeFaces(item.value).map { rows ->
            rows.map { row ->
                val box = if (row.left != null && row.top != null && row.right != null && row.bottom != null) {
                    FaceBox(row.left, row.top, row.right, row.bottom)
                } else {
                    null
                }
                PhotoFace(row.id, box, row.personId, row.name.orEmpty())
            }
        }
    }

    /** What there is to ask the user about, in the order to ask it. */
    fun observeReview(): Flow<List<FaceQuestion>> = realVault(emptyList()) {
        combine(dao.observeReviewFaces(models.id), dao.observeRejections()) { rows, rejections ->
            val faces = rows.map { row ->
                val box = if (row.left != null && row.top != null && row.right != null && row.bottom != null) {
                    FaceBox(row.left, row.top, row.right, row.bottom)
                } else {
                    null
                }
                ReviewFace(
                    row.id,
                    ItemId(row.itemId),
                    box,
                    row.personId,
                    row.name.orEmpty(),
                    row.assignedBy == FaceSource.USER,
                    row.embedding?.let(::decodeEmbedding),
                    row.hidden
                )
            }
            FaceReview.questions(faces, rejections.map { it.faceId to it.personId }.toSet())
        }
    }

    /** "That isn't them", for a face that is under no name and stays where it is. */
    suspend fun reject(faceId: String, personId: String) = db.withTransaction {
        // Either may have gone while the question was on screen.
        if (dao.face(faceId) != null && dao.people().any { it.id == personId }) {
            dao.insertRejection(FaceRejectionEntity(faceId, personId))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> realVault(decoyValue: T, contents: () -> Flow<T>): Flow<T> =
        space.decoy.flatMapLatest { decoy -> if (decoy) flowOf(decoyValue) else contents() }

    /**
     * Stores what one scan found. A face already known at the same place keeps its person and
     * rejections; new ones join the closest person or start a group.
     */
    suspend fun recordScan(item: ItemId, modelId: String, found: List<FoundFace>) = db.withTransaction {
        val old = dao.facesOf(item.value)
        val unclaimed = old.filter { it.box() != null }.toMutableList()
        val kept = found.map { face ->
            val same = unclaimed.maxByOrNull { it.box()!!.iou(face.box) }?.takeIf {
                it.box()!!.iou(face.box) >=
                    SAME_PLACE
            }
            if (same != null) unclaimed.remove(same)
            face to same
        }
        // Gone from where the detector looks now: a tag the user made stays, the app's own doesn't.
        unclaimed.forEach { face ->
            if (face.assignedBy == FaceSource.USER && face.personId != null) {
                // One tapped by the user keeps its pattern, unless another model made it.
                if (face.modelId != modelId) dao.updateFace(face.copy(embedding = null, modelId = null))
            } else {
                dao.deleteFace(face.id)
            }
        }
        val taken = kept.mapNotNull { it.second?.personId }.toMutableSet()
        taken += unclaimed.filter { it.assignedBy == FaceSource.USER }.mapNotNull { it.personId }
        val people = centroids(modelId)
        val byHand = old.filter { it.box() == null }
        kept.forEach { (face, same) ->
            val row = same?.copy(
                left = face.box.left,
                top = face.box.top,
                right = face.box.right,
                bottom = face.box.bottom,
                embedding = encodeEmbedding(face.embedding),
                modelId = modelId
            ) ?: FaceEntity(
                newId(), item.value, face.box.left, face.box.top, face.box.right, face.box.bottom,
                encodeEmbedding(face.embedding), modelId, null, FaceSource.APP
            )
            if (same != null) dao.updateFace(row) else dao.insertFace(row)
            if (row.personId == null) place(row, face.embedding, people, taken, byHand)
        }
        val before = dao.scan(item.value, models.scanId)?.attempts ?: 1
        dao.upsertScan(FaceScanEntity(item.value, models.scanId, before, true))
        tidy()
    }

    /** Gives a face without a person the closest one, or a new one. */
    private suspend fun place(
        face: FaceEntity,
        embedding: FloatArray,
        people: List<Candidate>,
        taken: MutableSet<String>,
        byHand: List<FaceEntity>
    ) {
        val excluded = taken + dao.rejectionsOf(face.id)
        val match = Grouping.match(embedding, people, excluded, models.matchThreshold)
        val person = match ?: newPerson("")
        taken += person
        // A tag added by hand for someone now found becomes this face.
        val replaced = byHand.filter { it.personId == person }
        replaced.forEach { dao.deleteFace(it.id) }
        val assignedBy = if (replaced.isEmpty()) FaceSource.APP else FaceSource.USER
        dao.updateFace(face.copy(personId = person, assignedBy = assignedBy))
    }

    private suspend fun centroids(modelId: String): List<Candidate> = dao.embeddings(modelId)
        .groupBy({ it.personId }, { decodeEmbedding(it.embedding) })
        .map { (person, vectors) ->
            val sum = FloatArray(vectors.first().size)
            vectors.forEach { vector -> vector.indices.forEach { sum[it] += vector[it] } }
            Candidate(person, normalised(sum))
        }

    suspend fun assign(faceId: String, personId: String) = db.withTransaction {
        dao.face(faceId)?.let {
            dao.deleteRejection(faceId, personId)
            dao.updateFace(it.copy(personId = personId, assignedBy = FaceSource.USER))
            tidy()
        }
        Unit
    }

    suspend fun assignNew(faceId: String, name: String): String = db.withTransaction {
        newPerson(name).also { assign(faceId, it) }
    }

    suspend fun addByHand(item: ItemId, personId: String) = db.withTransaction {
        if (dao.facesOf(item.value).none { it.personId == personId }) {
            dao.insertFace(
                FaceEntity(newId(), item.value, null, null, null, null, null, null, personId, FaceSource.USER)
            )
        }
    }

    suspend fun addByHandNew(item: ItemId, name: String): String = db.withTransaction {
        newPerson(name).also { addByHand(item, it) }
    }

    /** A face the user pointed at; [embedding] is null if it couldn't be read, so it only holds the name. */
    suspend fun addTapped(item: ItemId, box: FaceBox, embedding: FloatArray?, personId: String) = db.withTransaction {
        dao.facesOf(item.value).filter { it.personId == personId && it.box() == null }.forEach { dao.deleteFace(it.id) }
        dao.insertFace(
            FaceEntity(
                newId(), item.value, box.left, box.top, box.right, box.bottom, embedding?.let(::encodeEmbedding),
                models.id.takeIf { embedding != null }, personId, FaceSource.USER
            )
        )
    }

    suspend fun addTappedNew(item: ItemId, box: FaceBox, embedding: FloatArray?, name: String): String =
        db.withTransaction { newPerson(name).also { addTapped(item, box, embedding, it) } }

    suspend fun setHidden(personId: String, hidden: Boolean) = dao.setHidden(personId, hidden, clock.nowMillis())

    /** Ignored if someone else already has the name. */
    suspend fun rename(personId: String, name: String) = db.withTransaction {
        val owner = named(name)
        if (owner == null || owner == personId) dao.rename(personId, name.trim(), clock.nowMillis())
    }

    private suspend fun named(name: String): String? =
        dao.people().firstOrNull { nameTaken(name, listOf(it.name)) }?.id

    /** Everything of [from] becomes [into], which keeps its name. */
    suspend fun merge(from: String, into: String) = db.withTransaction {
        if (from != into) {
            dao.moveFaces(from, into)
            dao.moveRejections(from, into)
            dao.deletePerson(from)
            tidy()
        }
    }

    suspend fun notThisPerson(personId: String, items: Collection<ItemId>) = db.withTransaction {
        items.map { it.value }.chunked(QUERY_CHUNK).flatMap { dao.facesOfPerson(personId, it) }.forEach { face ->
            if (face.box() == null) {
                dao.deleteFace(face.id)
            } else {
                dao.insertRejection(FaceRejectionEntity(face.id, personId))
                dao.updateFace(face.copy(personId = null, assignedBy = FaceSource.APP))
            }
        }
        tidy()
    }

    suspend fun removeFace(faceId: String) = db.withTransaction {
        dao.deleteFace(faceId)
        tidy()
    }

    /**
     * Makes the person's face in [item] their picture; it is cut later, from the full-size photo.
     * False if they were tagged there by hand, so there is no face to cut.
     */
    suspend fun useAsCover(personId: String, item: ItemId): Boolean = db.withTransaction {
        val face = dao.facesOfPerson(personId, listOf(item.value)).firstOrNull { it.box() != null }
        face?.let { dao.setCover(personId, it.id, null) }
        face != null
    }

    /** Forgets this person and where they were seen. The photos stay. */
    suspend fun removePerson(personId: String) = db.withTransaction {
        dao.deleteFacesOfPerson(personId)
        dao.deletePerson(personId)
        tidy()
    }

    /** Takes note of the faces on [item] and whoever they are, or [alsoPerson] may become. */
    suspend fun before(item: ItemId, alsoPerson: String): FacesBefore = db.withTransaction {
        val faces = dao.facesOf(item.value)
        val wanted = faces.mapNotNull { it.personId }.toSet() + alsoPerson
        FacesBefore(
            item.value,
            faces,
            faces.associate { it.id to dao.rejectionsOf(it.id) },
            dao.people().filter { it.id in wanted }
        )
    }

    /** Puts the faces on a photo back as [before] found them. */
    suspend fun restore(before: FacesBefore) = db.withTransaction {
        val people = dao.people().map { it.id }.toMutableSet()
        before.people.filter { it.id !in people }.forEach {
            dao.insertPerson(it)
            people += it.id
        }
        val now = dao.facesOf(before.item).associateBy { it.id }
        val kept = before.faces.map { it.id }.toSet()
        now.keys.filter { it !in kept }.forEach { dao.deleteFace(it) }
        before.faces.forEach { face ->
            // Someone merged away since can't be given their face back.
            val back = face.copy(personId = face.personId?.takeIf { it in people })
            if (face.id in now) dao.updateFace(back) else dao.insertFace(back)
            dao.deleteRejectionsOf(face.id)
            before.rejections[face.id].orEmpty().filter { it in people }
                .forEach { dao.insertRejection(FaceRejectionEntity(face.id, it)) }
        }
        // A picture dropped because its face moved away comes back with it.
        before.people.forEach { dao.setCover(it.id, it.coverFaceId, it.cover) }
        tidy()
    }

    /** Who the face [embedding] describes might be, closest first. */
    suspend fun looksLike(embedding: FloatArray?): List<String> =
        if (embedding == null || space.decoy.value) emptyList() else closest(embedding, models.id)

    suspend fun looksLikeFace(faceId: String): List<String> {
        val face = dao.face(faceId)?.takeIf { it.modelId == models.id && !space.decoy.value }
        val embedding = face?.embedding ?: return emptyList()
        return closest(decodeEmbedding(embedding), models.id).filter { it != face.personId }
    }

    private suspend fun closest(embedding: FloatArray, modelId: String) =
        Grouping.closest(embedding, centroids(modelId), models.matchThreshold * LIKENESS, SUGGESTIONS)

    suspend fun clearAll() = dao.clearAll()

    private suspend fun tidy() = dao.deleteEmptyPeople()

    /** The person of that name if there is one, so there are never two. */
    private suspend fun newPerson(name: String): String {
        named(name)?.let { return it }
        val now = clock.nowMillis()
        val id = newId()
        dao.insertPerson(PersonEntity(id, name.trim(), null, null, now, now))
        return id
    }

    private fun newId() = UUID.randomUUID().toString()

    private fun FaceEntity.box(): FaceBox? = if (left != null && top != null && right != null && bottom != null) {
        FaceBox(left, top, right, bottom)
    } else {
        null
    }
}
