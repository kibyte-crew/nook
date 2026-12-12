package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.database.AlbumEntity
import io.github.kibyte_crew.nook.data.database.AlbumItemEntity
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.datastore.GalleryFilter
import io.github.kibyte_crew.nook.data.itemEntity
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NoAlbumFilterTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    @After fun close() = db.close()

    private suspend fun setUp(vararg albumsOfA: String) {
        db.itemDao().insert(itemEntity("a", importedAt = 2))
        db.itemDao().insert(itemEntity("b", importedAt = 1))
        albumsOfA.forEach {
            db.albumDao().insert(AlbumEntity(it, it, null, 1, 1, 0))
            db.albumDao().addItems(listOf(AlbumItemEntity(it, "a", 1)))
        }
    }

    private suspend fun assertShown(vararg ids: String) {
        val filter = GalleryFilter.UNSORTED
        val dao = db.itemDao()
        val items = dao.observeActive("TAKEN", null, false, filter.unsorted, false).first()
        assertEquals(ids.toList(), items.map { it.id })
        assertEquals(ids.toList(), dao.observeActiveIds("TAKEN", null, false, filter.unsorted, false).first())
        assertEquals(ids.size, dao.observeActiveCountOfKind(null, false, filter.unsorted, false).first())
    }

    @Test fun `only items in no album are shown`() = runTest {
        setUp("x")

        assertShown("b")
        db.albumDao().delete("x")
        assertShown("a", "b")
    }

    @Test fun `an item still in another album is left out`() = runTest {
        setUp("x", "y")

        db.albumDao().delete("x")

        assertShown("b")
    }
}
