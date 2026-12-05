package io.github.kibyte_crew.nook.data.storage

import io.github.kibyte_crew.nook.data.model.ItemId
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultFilesTest {
    @get:Rule val tmp = TemporaryFolder()

    private val files by lazy { VaultFiles(tmp.newFolder("files"), tmp.newFolder("cache")) }

    @Test
    fun `copy computes both digests in one pass`() {
        val result = files.copyIntoStaging("abc".byteInputStream(), ItemId("a"), "jpg")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", result.sha256)
        assertEquals("900150983cd24fb0d6963f7d28e17f72", result.md5)
        assertEquals(3, result.sizeBytes)
    }

    @Test
    fun `commit moves the staged file into media`() {
        val id = ItemId("a")
        val staged = files.copyIntoStaging("abc".byteInputStream(), id, "jpg").file
        val committed = files.commitMedia(id, "jpg", staged)
        assertEquals("abc", committed.readText())
        assertFalse(staged.exists())
    }

    @Test
    fun `startup cleanup removes old inbox batches but not one created since the process started`() {
        val startedAt = System.currentTimeMillis()
        val old = files.inboxBatchDir("old").apply { setLastModified(startedAt - 60_000) }
        val fresh = files.inboxBatchDir("fresh").apply { setLastModified(startedAt + 60_000) }
        files.cleanupStaging(startedAt)
        assertFalse(old.exists())
        assertTrue(fresh.exists())
    }

    @Test
    fun `startup cleanup keeps recent staging`() {
        val dir = files.stagingDirFor(ItemId("recent"))
        files.cleanupStaging(System.currentTimeMillis())
        assertTrue(dir.exists())
        files.cleanupStaging(System.currentTimeMillis() + 2 * VaultFiles.STALE_STAGING_MS)
        assertFalse(File(files.stagingDir, "recent").exists())
    }
}
