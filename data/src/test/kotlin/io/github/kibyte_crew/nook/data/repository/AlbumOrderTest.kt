package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.database.AlbumEntity
import io.github.kibyte_crew.nook.data.database.AlbumItemEntity
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.itemEntity
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AlbumOrderTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    @After fun close() = db.close()

    @Test fun `album items come newest taken first`() = runTest {
        // Added in the order a, b, c; taken in the order b (newest), c, a (no capture time: imported at 500).
        db.itemDao().insert(itemEntity("a", capturedAt = null, importedAt = 500))
        db.itemDao().insert(itemEntity("b", capturedAt = 9_000, importedAt = 100))
        db.itemDao().insert(itemEntity("c", capturedAt = 2_000, importedAt = 200))
        db.albumDao().insert(AlbumEntity("album", "Trip", null, 1, 1, 0))
        db.albumDao().addItems(
            listOf(
                AlbumItemEntity("album", "a", 10),
                AlbumItemEntity("album", "b", 20),
                AlbumItemEntity("album", "c", 30)
            )
        )

        assertEquals(listOf("b", "c", "a"), db.albumDao().observeAlbumItems("album", "NEWEST").first().map { it.id })
        assertEquals(listOf("b", "c", "a"), db.albumDao().observeAlbumItemIds("album", "NEWEST").first())
    }

    @Test fun `album items follow the chosen order`() = runTest {
        db.itemDao().insert(itemEntity("a", capturedAt = null, importedAt = 500).copy(mediaSizeBytes = 30))
        db.itemDao().insert(itemEntity("b", capturedAt = 9_000, importedAt = 100).copy(mediaSizeBytes = 10))
        db.itemDao().insert(itemEntity("c", capturedAt = 2_000, importedAt = 200).copy(mediaSizeBytes = 20))
        db.albumDao().insert(AlbumEntity("album", "Trip", null, 1, 1, 0))
        db.albumDao().addItems(
            listOf(
                AlbumItemEntity("album", "a", 10),
                AlbumItemEntity("album", "b", 20),
                AlbumItemEntity("album", "c", 30)
            )
        )

        val expected = mapOf(
            "OLDEST" to listOf("a", "c", "b"),
            "ADDED" to listOf("c", "b", "a"),
            "SIZE" to listOf("a", "c", "b")
        )
        for ((sort, ids) in expected) {
            assertEquals(ids, db.albumDao().observeAlbumItems("album", sort).first().map { it.id }, sort)
            assertEquals(ids, db.albumDao().observeAlbumItemIds("album", sort).first(), sort)
        }
    }
}
