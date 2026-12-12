package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.database.AlbumEntity
import io.github.kibyte_crew.nook.data.database.AlbumItemEntity
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.itemEntity
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.Lifecycle
import io.github.kibyte_crew.nook.data.security.VaultSpace
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Locked albums are gone: an item in any album shows in it, its previews and Trash. */
@RunWith(RobolectricTestRunner::class)
class FormerlyLockedAlbumTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val albums = AlbumRepository(db, db.albumDao(), FakeClock(), VaultSpace())

    @After fun close() = db.close()

    @Test fun `its items show in the album, its previews and Trash`() = runTest {
        db.itemDao().insert(itemEntity("x"))
        db.itemDao().insert(itemEntity("y", lifecycle = Lifecycle.TRASHED))
        db.albumDao().insert(AlbumEntity("a", "Private", null, 1, 1, 0))
        db.albumDao().addItems(listOf(AlbumItemEntity("a", "x", 1), AlbumItemEntity("a", "y", 1)))

        assertEquals(listOf(ItemId("x")), albums.observeItemIds(AlbumId("a")).first())
        assertEquals(listOf(ItemId("x")), albums.observeSummaries().first().single().previewIds)
        assertEquals(1, db.itemDao().observeTrashedCount(false).first())
    }
}
