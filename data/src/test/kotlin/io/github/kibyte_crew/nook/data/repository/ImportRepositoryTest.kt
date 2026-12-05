package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.SilentLogger
import io.github.kibyte_crew.nook.data.TestDispatchers
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.media.MediaMetadata
import io.github.kibyte_crew.nook.data.media.MediaMetadataReader
import io.github.kibyte_crew.nook.data.media.ThumbnailGenerator
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ProcessingState
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.IOException
import java.io.InputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImportRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val clock = FakeClock()
    private val files by lazy { VaultFiles(tmp.newFolder("files"), tmp.newFolder("cache")) }

    private val metadata = object : MediaMetadataReader {
        override fun read(file: java.io.File, kind: io.github.kibyte_crew.nook.data.model.ItemKind, mime: String) =
            MediaMetadata(
                capturedAt = 1_000,
                latitude = null,
                longitude = null,
                width = 40,
                height = 30,
                durationMs = null,
                make = null,
                model = null
            )
    }
    private val thumbnails = ThumbnailGenerator { _, _, output ->
        output.writeText("thumb")
        true
    }

    private val importer by lazy {
        ImportRepository(
            db, db.itemDao(), db.albumDao(), files, metadata, thumbnails, clock, TestDispatchers, SilentLogger,
            VaultSpace()
        )
    }
    private val trash by lazy { TrashRepository(db, db.itemDao(), files, clock, TestDispatchers, VaultSpace()) }

    @After
    fun close() = db.close()

    private class Source(
        private val content: String,
        override val mime: String? = "image/jpeg",
        private val fail: Boolean = false
    ) : ImportSource {
        override val displayName = "photo.jpg"
        override val sizeBytes = content.length.toLong()
        override val uriString: String? = null
        override val sourceDeletable = false

        override fun open(): InputStream = if (fail) throw IOException("gone") else content.byteInputStream()
    }

    private suspend fun import(vararg sources: ImportSource) =
        (importer.import(sources.toList(), null).last() as ImportEvent.Finished).summary

    @Test
    fun `imports a file, its thumbnail and its row`() = runTest {
        val summary = import(Source("one"))
        val id = summary.addedIds.single()
        val item = assertNotNull(db.itemDao().get(id.value))
        assertEquals(ProcessingState.KEPT_AS_IS, item.processingState)
        assertEquals("one", files.mediaFile(id, "jpg").readText())
        assertTrue(files.thumbFile(id).exists())
        assertFalse(files.stagingDir.resolve(id.value).exists())
    }

    @Test
    fun `identical content is skipped`() = runTest {
        val summary = import(Source("same"), Source("same"))
        assertEquals(1, summary.added)
        assertEquals(1, summary.alreadyInVault)
        assertEquals(1, files.mediaDir.listFiles()!!.size)
    }

    @Test
    fun `a duplicate of a trashed item is reported as in Trash`() = runTest {
        trash.trash(import(Source("a")).addedIds)
        val again = import(Source("a"))
        assertEquals(0, again.added)
        assertEquals(1, again.inTrash)
    }

    @Test
    fun `permanently deleted content can be imported again`() = runTest {
        val id = import(Source("a")).addedIds.single()
        trash.trash(listOf(id))
        assertEquals(1, trash.deleteNow(listOf(id)))
        assertFalse(files.mediaFile(id, "jpg").exists())
        assertFalse(files.thumbFile(id).exists())
        assertEquals(1, import(Source("a")).added)
    }

    @Test
    fun `delete now ignores items that are not in Trash`() = runTest {
        val id = import(Source("a")).addedIds.single()
        assertEquals(0, trash.deleteNow(listOf(id)))
        assertTrue(files.mediaFile(id, "jpg").exists())
    }

    @Test
    fun `one bad source does not stop the others`() = runTest {
        val summary = import(Source("x", fail = true), Source("y", mime = "text/plain"), Source("z"))
        assertEquals(1, summary.added)
        assertEquals(1, summary.failed)
        assertEquals(1, summary.unsupported)
    }

    @Test
    fun `shared batch is imported after staging and then removed`() = runTest {
        val batch = importer.stageInbox(listOf(Source("shared"))) { _, _, _ -> }
        assertEquals(0, db.itemDao().observeActiveCount(decoy = false).first())
        importer.importInbox(batch, null).last()
        assertEquals(1, db.itemDao().observeActiveCount(decoy = false).first())
        assertFalse(files.inboxDir.resolve(batch.batchId).exists())
    }

    @Test
    fun `restore brings an item back`() = runTest {
        val ids: List<ItemId> = import(Source("a")).addedIds
        trash.trash(ids)
        assertEquals(1, trash.restore(ids))
        assertEquals(1, db.itemDao().observeActiveCount(decoy = false).first())
    }
}
