package io.github.kibyte_crew.nook.data.database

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
    version = 1,
    exportSchema = true
)
abstract class NookDatabase : RoomDatabase() {
    abstract fun itemDao(): ItemDao

    abstract fun albumDao(): AlbumDao

    abstract fun uploadSessionDao(): UploadSessionDao

    abstract fun thumbPackDao(): ThumbPackDao

    abstract fun remoteCacheDao(): RemoteCacheDao

    abstract fun syncMetaDao(): SyncMetaDao

    companion object {
        const val NAME = "nook.db"
    }
}
