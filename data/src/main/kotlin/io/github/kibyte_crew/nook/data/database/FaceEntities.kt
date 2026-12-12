package io.github.kibyte_crew.nook.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Who put a face with its person. Names are persisted; only append. */
enum class FaceSource { APP, USER }

@Entity(tableName = "people")
data class PersonEntity(
    @PrimaryKey val id: String,
    /** Empty while unnamed. */
    val name: String,
    /** The face the user chose for [cover], if any. */
    val coverFaceId: String?,
    /** A small picture of the face, so it stays sharp when the photo itself is only in Drive. */
    val cover: ByteArray?,
    val createdAt: Long,
    val updatedAt: Long,
    /** Left out of the people shown; their faces are still matched. */
    @ColumnInfo(defaultValue = "0") val hidden: Boolean = false
)

@Entity(
    tableName = "faces",
    indices = [
        Index(value = ["itemId"], name = "idx_faces_itemId"),
        Index(value = ["personId"], name = "idx_faces_personId")
    ],
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class FaceEntity(
    @PrimaryKey val id: String,
    val itemId: String,
    /** Fractions of the upright picture; all null, like [embedding], for a tag added by hand. */
    val left: Float?,
    val top: Float?,
    val right: Float?,
    val bottom: Float?,
    val embedding: ByteArray?,
    /** The model set that made [embedding]. */
    val modelId: String?,
    val personId: String?,
    val assignedBy: FaceSource
)

/** "This is not them": the app never puts the face back with that person. */
@Entity(
    tableName = "face_rejections",
    primaryKeys = ["faceId", "personId"],
    indices = [Index(value = ["personId"], name = "idx_face_rejections_personId")],
    foreignKeys = [
        ForeignKey(
            entity = FaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["faceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["personId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FaceRejectionEntity(val faceId: String, val personId: String)

/** Which items have been looked at, and how often it has been tried. */
@Entity(
    tableName = "face_scans",
    primaryKeys = ["itemId", "modelId"],
    foreignKeys = [
        ForeignKey(
            entity = ItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FaceScanEntity(
    val itemId: String,
    val modelId: String,
    @ColumnInfo(defaultValue = "0") val attempts: Int,
    @ColumnInfo(defaultValue = "0") val done: Boolean
)
