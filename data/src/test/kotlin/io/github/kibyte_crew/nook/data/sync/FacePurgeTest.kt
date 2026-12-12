package io.github.kibyte_crew.nook.data.sync

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.SilentLogger
import io.github.kibyte_crew.nook.data.TestDispatchers
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.datastore.PreferencesSettingsRepository
import io.github.kibyte_crew.nook.data.drive.DriveFile
import io.github.kibyte_crew.nook.data.drive.SnapshotDrive
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FacePurgeTest {
    @get:Rule val tmp = TemporaryFolder()

    private val db = Room.databaseBuilder(
        ApplicationProvider.getApplicationContext(),
        NookDatabase::class.java,
        "purge"
    ).allowMainThreadQueries().build()
    private val settings by lazy {
        PreferencesSettingsRepository(PreferenceDataStoreFactory.create { tmp.newFile("s.preferences_pb") })
    }
    private var offline = false
    private var duringUpload: suspend () -> Unit = {}
    private val copies = mutableListOf("db_2.db.gz", "db_1.db.gz")
    private val drive = object : SnapshotDrive {
        override suspend fun upload(
            token: String,
            name: String,
            mime: String,
            file: File,
            md5: String,
            props: Map<String, String>
        ): String {
            if (offline) throw IOException("offline")
            duringUpload()
            copies.add(0, name)
            return name
        }

        override suspend fun snapshots(token: String) = copies.map { DriveFile(id = it, name = it) }

        override suspend fun delete(token: String, id: String) {
            copies.remove(id)
        }
    }
    private val clock = FakeClock()
    private val library by lazy {
        val files = VaultFiles(tmp.newFolder("files"), tmp.newFolder("cache"))
        LibrarySnapshot(db, drive, settings, files, clock, TestDispatchers, SilentLogger)
    }

    @After fun close() = db.close()

    private suspend fun pending() = settings.settings.first().facePurgePending

    @Test fun `after a reset only the new copy is left`() = runTest {
        settings.setFacePurgePending(true)

        library.sync("t")

        assertEquals(1, copies.size)
        assertEquals(false, pending())
    }

    @Test fun `a reset during an upload is still owed afterwards`() = runTest {
        // Pending, then reset again while the copy taken before that reset is on its way up.
        settings.setFacePurgePending(true)
        duringUpload = { settings.setFacePurgePending(true) }

        library.sync("t")

        assertEquals(true, pending())
    }

    @Test fun `old copies go even if the library hasn't changed since the last one`() = runTest {
        library.sync("t")
        val newest = copies.first()
        settings.setFacePurgePending(true)

        library.sync("t")

        assertEquals(listOf(newest), copies)
        assertEquals(false, pending())
    }

    @Test fun `nothing is deleted if the new copy can't be uploaded`() = runTest {
        settings.setFacePurgePending(true)
        offline = true

        assertFailsWith<IOException> { library.sync("t") }

        assertEquals(2, copies.size)
        assertEquals(true, pending())
    }
}
