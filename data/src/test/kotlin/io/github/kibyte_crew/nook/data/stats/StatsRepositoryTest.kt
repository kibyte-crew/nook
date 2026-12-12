package io.github.kibyte_crew.nook.data.stats

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.TestDispatchers
import io.github.kibyte_crew.nook.data.database.AlbumEntity
import io.github.kibyte_crew.nook.data.database.AlbumItemEntity
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.itemEntity
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StatsRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val files by lazy { VaultFiles(folder.newFolder("files"), folder.newFolder("cache")) }

    @After fun close() = db.close()

    private fun repository() = StatsRepository(db.itemDao(), db.albumDao(), files, FakeClock(), TestDispatchers)

    private fun write(file: File, size: Int) {
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(size))
    }

    private suspend fun album(id: String, item: String, decoy: Boolean = false) {
        db.albumDao().insert(AlbumEntity(id, id, null, 1, 1, 0, decoy = decoy))
        db.albumDao().addItems(listOf(AlbumItemEntity(id, item, 1)))
    }

    @Test fun `decoy items, files and albums are never counted`() = runTest {
        db.itemDao().insert(itemEntity("real"))
        db.itemDao().insert(itemEntity("other", decoy = true))
        write(files.thumbFile(ItemId("real")), 7)
        write(files.thumbFile(ItemId("other")), 100)
        album("a", "real")
        album("b", "other", decoy = true)

        val stats = repository().observe().first()

        assertEquals(1, stats.photos)
        assertEquals(7L, stats.storage.thumbnailBytes)
        assertEquals(1, stats.organising.albums)
        assertEquals(1, stats.organising.biggestAlbum)
    }

    @Test fun `album membership and cache size are read`() = runTest {
        db.itemDao().insert(itemEntity("in"))
        db.itemDao().insert(itemEntity("out"))
        write(files.cachedFile(ItemId("out"), "webp"), 5)
        album("a", "in")

        val stats = repository().observe().first()

        assertEquals(1, stats.organising.inNoAlbum)
        assertEquals(5L, stats.storage.cacheBytes)
    }
}
