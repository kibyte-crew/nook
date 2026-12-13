package io.github.kibyte_crew.nook.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val SCANNABLE =
    "lifecycle = 'ACTIVE' AND decoy = 0 AND kind = 'PHOTO' AND processingState IN ('DONE', 'KEPT_AS_IS')"

/** Tried this often without finishing, a photo is given up on. */
private const val SETTLED = "s.itemId = items.id AND s.modelId = :modelId AND (s.done = 1 OR s.attempts >= 3)"

/** Every face a missing cover could be cut from: per person the chosen one first, then the biggest. */
private const val COVER_NEEDS = """
    SELECT p.id AS personId, f.id AS faceId, f.itemId, f.`left`, f.top, f.`right`, f.bottom
    FROM people p JOIN faces f ON f.personId = p.id JOIN items i ON i.id = f.itemId
    WHERE p.cover IS NULL AND f.`left` IS NOT NULL AND i.lifecycle = 'ACTIVE' AND i.decoy = 0
    ORDER BY p.id, f.id IS p.coverFaceId DESC, (f.`right` - f.`left`) * (f.bottom - f.top) DESC
"""

class ScanProgress(val done: Int, val total: Int)

/**
 * Whether anything is left, and the two counts that change when something new turns up: scanning
 * photos changes neither.
 */
data class FaceWorkload(val any: Boolean, val photos: Int, val coverless: Int)

class CoverNeed(
    val personId: String,
    val faceId: String,
    val itemId: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

class PersonEmbedding(val personId: String, val embedding: ByteArray)

class ReviewRow(
    val id: String,
    val itemId: String,
    val left: Float?,
    val top: Float?,
    val right: Float?,
    val bottom: Float?,
    val personId: String?,
    val name: String?,
    val assignedBy: FaceSource,
    val embedding: ByteArray?,
    val hidden: Boolean
)

class PersonRow(
    val id: String,
    val name: String,
    val photos: Int,
    val cover: ByteArray?,
    val fallbackItem: String?,
    val hidden: Boolean
)

class PhotoFaceRow(
    val id: String,
    val left: Float?,
    val top: Float?,
    val right: Float?,
    val bottom: Float?,
    val personId: String?,
    val name: String?
)

@Dao
interface FaceDao {
    /** What is still to be scanned, photos on this phone first, then the newest. */
    @Query(
        "SELECT * FROM items WHERE $SCANNABLE " +
            "AND NOT EXISTS (SELECT 1 FROM face_scans s WHERE $SETTLED) " +
            "ORDER BY residency = 'THUMB_ONLY', importedAt DESC, id"
    )
    suspend fun scanQueue(modelId: String): List<ItemEntity>

    @Query("SELECT EXISTS (SELECT 1 FROM items WHERE id = :itemId AND $SCANNABLE)")
    suspend fun isScannable(itemId: String): Boolean

    @Query(
        "SELECT COUNT(CASE WHEN EXISTS (SELECT 1 FROM face_scans s WHERE $SETTLED) THEN 1 END) AS done, " +
            "COUNT(*) AS total FROM items WHERE $SCANNABLE"
    )
    fun observeProgress(modelId: String): Flow<ScanProgress>

    @Query(
        "SELECT (EXISTS (SELECT 1 FROM items WHERE $SCANNABLE " +
            "AND NOT EXISTS (SELECT 1 FROM face_scans s WHERE $SETTLED)) " +
            "OR EXISTS (SELECT 1 FROM people p JOIN faces f ON f.personId = p.id JOIN items i ON i.id = f.itemId " +
            "WHERE p.cover IS NULL AND f.`left` IS NOT NULL AND i.lifecycle = 'ACTIVE' AND i.decoy = 0)) AS any, " +
            "(SELECT COUNT(*) FROM items WHERE $SCANNABLE) AS photos, " +
            "(SELECT COUNT(*) FROM people WHERE cover IS NULL) AS coverless"
    )
    fun observeWork(modelId: String): Flow<FaceWorkload>

    @Query(COVER_NEEDS)
    suspend fun coverNeeds(): List<CoverNeed>

    @Insert
    suspend fun insertPerson(person: PersonEntity)

    @Insert
    suspend fun insertFace(face: FaceEntity)

    @Upsert
    suspend fun upsertScan(scan: FaceScanEntity)

    @Query("SELECT * FROM people ORDER BY createdAt, id")
    suspend fun people(): List<PersonEntity>

    @Query("SELECT DISTINCT itemId FROM faces")
    suspend fun itemsWithFaces(): List<String>

    @Query("SELECT * FROM faces WHERE itemId = :itemId ORDER BY id")
    suspend fun facesOf(itemId: String): List<FaceEntity>

    @Query("SELECT * FROM face_scans WHERE itemId = :itemId AND modelId = :modelId")
    suspend fun scan(itemId: String, modelId: String): FaceScanEntity?

    @Query("DELETE FROM faces WHERE itemId IN (:itemIds)")
    suspend fun deleteFaces(itemIds: List<String>)

    @Query("DELETE FROM face_scans WHERE itemId IN (:itemIds)")
    suspend fun deleteScans(itemIds: List<String>)

    /** Everything known about faces in these items. */
    @Transaction
    suspend fun deleteForItems(itemIds: List<String>) {
        deleteFaces(itemIds)
        deleteScans(itemIds)
    }

    @Query("DELETE FROM people WHERE id NOT IN (SELECT personId FROM faces WHERE personId IS NOT NULL)")
    suspend fun deletePeopleWithoutFaces()

    /** A cover is a piece of a photo: it must not outlive the face it was cut from. */
    @Query(
        """
        UPDATE people SET cover = NULL, coverFaceId = NULL
        WHERE (cover IS NOT NULL OR coverFaceId IS NOT NULL)
          AND NOT EXISTS (SELECT 1 FROM faces f WHERE f.id = people.coverFaceId AND f.personId = people.id)
        """
    )
    suspend fun dropStaleCovers()

    /** Removes people with no faces, and covers whose face is gone. */
    @Transaction
    suspend fun deleteEmptyPeople() {
        deletePeopleWithoutFaces()
        dropStaleCovers()
    }

    @Query("SELECT * FROM faces WHERE id = :id")
    suspend fun face(id: String): FaceEntity?

    @Update
    suspend fun updateFace(face: FaceEntity)

    @Query("DELETE FROM faces WHERE personId = :personId")
    suspend fun deleteFacesOfPerson(personId: String)

    @Query("DELETE FROM face_rejections WHERE faceId = :faceId")
    suspend fun deleteRejectionsOf(faceId: String)

    @Query("DELETE FROM faces WHERE id = :id")
    suspend fun deleteFace(id: String)

    @Query("SELECT * FROM faces WHERE personId = :personId AND itemId IN (:itemIds)")
    suspend fun facesOfPerson(personId: String, itemIds: List<String>): List<FaceEntity>

    @Query("UPDATE faces SET personId = :into WHERE personId = :from")
    suspend fun moveFaces(from: String, into: String)

    @Query("UPDATE OR IGNORE face_rejections SET personId = :into WHERE personId = :from")
    suspend fun moveRejections(from: String, into: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRejection(rejection: FaceRejectionEntity)

    @Query("DELETE FROM face_rejections WHERE faceId = :faceId AND personId = :personId")
    suspend fun deleteRejection(faceId: String, personId: String)

    @Query("SELECT personId FROM face_rejections WHERE faceId = :faceId")
    suspend fun rejectionsOf(faceId: String): List<String>

    @Query(
        "SELECT personId, embedding FROM faces " +
            "WHERE modelId = :modelId AND personId IS NOT NULL AND embedding IS NOT NULL"
    )
    suspend fun embeddings(modelId: String): List<PersonEmbedding>

    /** Every face on a visible photo, with its pattern if the current model made it. */
    @Query(
        """
        SELECT f.id, f.itemId, f.`left`, f.top, f.`right`, f.bottom, f.personId, p.name, f.assignedBy,
          CASE WHEN f.modelId = :modelId THEN f.embedding END AS embedding,
          COALESCE(p.hidden, 0) AS hidden
        FROM faces f
        JOIN items i ON i.id = f.itemId AND i.lifecycle = 'ACTIVE' AND i.decoy = 0
        LEFT JOIN people p ON p.id = f.personId
        """
    )
    fun observeReviewFaces(modelId: String): Flow<List<ReviewRow>>

    @Query("SELECT * FROM face_rejections")
    fun observeRejections(): Flow<List<FaceRejectionEntity>>

    @Query("SELECT name FROM people WHERE name != ''")
    fun observeNames(): Flow<List<String>>

    @Query("UPDATE people SET hidden = :hidden, updatedAt = :now WHERE id = :id")
    suspend fun setHidden(id: String, hidden: Boolean, now: Long)

    @Query("UPDATE people SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: String, name: String, now: Long)

    @Query("DELETE FROM people WHERE id = :id")
    suspend fun deletePerson(id: String)

    @Query("UPDATE people SET coverFaceId = :faceId, cover = :cover WHERE id = :id")
    suspend fun setCover(id: String, faceId: String?, cover: ByteArray?)

    /** Named and hidden people with a visible photo, and other unnamed groups with at least two. */
    @Query(
        """
        SELECT p.id, p.name,
          COUNT(DISTINCT i.id) AS photos,
          CASE WHEN EXISTS (SELECT 1 FROM faces cf JOIN items ci ON ci.id = cf.itemId
              WHERE cf.id = p.coverFaceId AND ci.lifecycle = 'ACTIVE' AND ci.decoy = 0) THEN p.cover END AS cover,
          MAX(i.id) AS fallbackItem, p.hidden
        FROM people p
        JOIN faces f ON f.personId = p.id
        JOIN items i ON i.id = f.itemId AND i.lifecycle = 'ACTIVE' AND i.decoy = 0
        GROUP BY p.id
        HAVING p.name != '' OR p.hidden OR COUNT(DISTINCT i.id) >= 2
        ORDER BY p.name = '', photos DESC, p.createdAt
        """
    )
    fun observePeople(): Flow<List<PersonRow>>

    /** Everyone on one photo, including an unnamed group too small to be listed. */
    @Query(
        """
        SELECT p.id, p.name,
          (SELECT COUNT(DISTINCT i.id) FROM faces af JOIN items i ON i.id = af.itemId
              WHERE af.personId = p.id AND i.lifecycle = 'ACTIVE' AND i.decoy = 0) AS photos,
          CASE WHEN EXISTS (SELECT 1 FROM faces cf JOIN items ci ON ci.id = cf.itemId
              WHERE cf.id = p.coverFaceId AND ci.lifecycle = 'ACTIVE' AND ci.decoy = 0) THEN p.cover END AS cover,
          f.itemId AS fallbackItem, p.hidden
        FROM faces f
        JOIN people p ON p.id = f.personId
        JOIN items o ON o.id = f.itemId AND o.decoy = 0
        WHERE f.itemId = :itemId
        GROUP BY p.id
        ORDER BY p.name = '', photos DESC
        """
    )
    fun observePeopleOn(itemId: String): Flow<List<PersonRow>>

    @Query(
        """
        SELECT id, kind, durationMs, processingState, backupState, residency, mediaSizeBytes, trashedAt,
          COALESCE(capturedAt, importedAt) AS takenAt
        FROM items
        WHERE lifecycle = 'ACTIVE' AND decoy = 0 AND id IN (SELECT itemId FROM faces WHERE personId = :personId)
        ORDER BY COALESCE(capturedAt, importedAt) DESC, importedAt DESC
        """
    )
    fun observePersonItems(personId: String): Flow<List<GridItemRow>>

    @Query(
        """
        SELECT f.id, f.`left`, f.top, f.`right`, f.bottom, f.personId, p.name
        FROM faces f LEFT JOIN people p ON p.id = f.personId
        WHERE f.itemId = :itemId ORDER BY f.`left`, f.id
        """
    )
    fun observeFaces(itemId: String): Flow<List<PhotoFaceRow>>

    @Query("DELETE FROM face_rejections")
    suspend fun clearRejections()

    @Query("DELETE FROM faces")
    suspend fun clearFaces()

    @Query("DELETE FROM people")
    suspend fun clearPeople()

    @Query("DELETE FROM face_scans")
    suspend fun clearScans()

    /** Forgets every face, person and name. */
    @Transaction
    suspend fun clearAll() {
        clearRejections()
        clearFaces()
        clearPeople()
        clearScans()
    }
}
