package io.github.kibyte_crew.nook.data.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        ItemEntity::class,
        AlbumEntity::class,
        AlbumItemEntity::class,
        UploadSessionEntity::class,
        ThumbPackEntity::class,
        ThumbPackEntryEntity::class,
        RemoteCacheEntryEntity::class,
        SyncMetaEntity::class
    ],
    version = 2,
    // Added columns only, each with a default.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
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

    companion object {
        const val NAME = "nook.db"
    }
}
