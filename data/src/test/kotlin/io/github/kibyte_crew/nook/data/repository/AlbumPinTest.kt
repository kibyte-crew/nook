package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.security.VaultSpace
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AlbumPinTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val clock = FakeClock()
    private val albums = AlbumRepository(db, db.albumDao(), clock, VaultSpace())

    @After fun close() = db.close()

    private suspend fun names() = albums.observeSummaries().first().map { it.album.name }

    @Test fun `pinned albums come first`() = runTest {
        val old = albums.create("old")
        clock.wall += 1
        albums.create("new")

        albums.setPinned(old, true)
        assertEquals(listOf("old", "new"), names())

        albums.setPinned(old, false)
        assertEquals(listOf("new", "old"), names())
    }

    @Test fun `a pinned album stays pinned after renaming`() = runTest {
        val id = albums.create("a")

        albums.setPinned(id, true)
        albums.rename(id, "b")

        assertTrue(albums.observeSummaries().first().single().album.pinned)
    }
}
