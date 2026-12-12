package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.TestDispatchers
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.itemEntity
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TrashRestoreTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, NookDatabase::class.java).allowMainThreadQueries().build()
    private val clock = FakeClock()
    private val albums = AlbumRepository(db, db.albumDao(), clock, VaultSpace())
    private val trash = TrashRepository(
        db,
        db.itemDao(),
        VaultFiles(File(context.filesDir, "f"), File(context.cacheDir, "c")),
        clock,
        TestDispatchers,
        VaultSpace()
    )

    @After fun close() = db.close()

    @Test fun `restoring keeps the favourite and the album`() = runTest {
        db.itemDao().insert(itemEntity("a"))
        db.itemDao().setFavorite("a", true, clock.wall)
        val album = albums.create("album")
        albums.addItems(album, setOf(ItemId("a")))

        trash.trash(listOf(ItemId("a")))
        trash.restore(listOf(ItemId("a")))

        assertTrue(db.itemDao().getAll(listOf("a")).single().favorite)
        assertEquals(listOf(ItemId("a")), albums.observeItemIds(album).first())
    }
}
