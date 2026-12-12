package io.github.kibyte_crew.nook.data.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec

@DeleteColumn(tableName = "albums", columnName = "locked")
class DropAlbumLock : AutoMigrationSpec

@Database(
    entities = [
        ItemEntity::class,
        AlbumEntity::class,
        AlbumItemEntity::class,
        UploadSessionEntity::class,
        ThumbPackEntity::class,
        ThumbPackEntryEntity::class,
        RemoteCacheEntryEntity::class,
        SyncMetaEntity::class,
        PersonEntity::class,
        FaceEntity::class,
        FaceRejectionEntity::class,
        FaceScanEntity::class
    ],
    version = 4,
    // 1 to 2 added columns, each with a default. 2 to 3 added the face tables and dropped the album lock.
    // 3 to 4 added hiding a person.
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3, spec = DropAlbumLock::class),
        AutoMigration(from = 3, to = 4)
    ],
    exportSchema = true
)
abstract class NookDatabase : RoomDatabase() {
    abstract fun itemDao(): ItemDao

    abstract fun albumDao(): AlbumDao

    abstract fun uploadSessionDao(): UploadSessionDao

    abstract fun backupDao(): BackupDao

    abstract fun thumbPackDao(): ThumbPackDao

    abstract fun remoteCacheDao(): RemoteCacheDao

    abstract fun syncMetaDao(): SyncMetaDao

    abstract fun faceDao(): FaceDao

    companion object {
        const val NAME = "nook.db"
    }
}
