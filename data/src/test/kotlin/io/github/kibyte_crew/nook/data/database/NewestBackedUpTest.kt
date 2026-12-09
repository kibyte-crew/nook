package io.github.kibyte_crew.nook.data.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.itemEntity
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.Lifecycle
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NewestBackedUpTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    @After fun close() = db.close()

    @Test fun `the three newest plain backed-up items, newest first`() = runTest {
        val done = BackupState.BACKED_UP
        // Plain ones: p1 oldest to p4 newest.
        listOf(1, 2, 3, 4).forEach {
            db.itemDao().insert(itemEntity("p$it", capturedAt = it * 1_000L, backupState = done))
        }
        // Newer than all of them, but each is left out.
        db.itemDao().insert(itemEntity("locked", capturedAt = 10_000, backupState = done))
        db.itemDao().insert(itemEntity("decoy", capturedAt = 11_000, backupState = done, decoy = true))
        db.itemDao().insert(
            itemEntity("trashed", capturedAt = 12_000, backupState = done, lifecycle = Lifecycle.TRASHED)
        )
        db.itemDao().insert(itemEntity("waiting", capturedAt = 13_000))
        db.albumDao().insert(AlbumEntity("vault", "Private", null, 1, 1, 0, locked = true))
        db.albumDao().addItems(listOf(AlbumItemEntity("vault", "locked", 1)))

        assertEquals(listOf("p4", "p3", "p2"), db.backupDao().observeNewestBackedUp().first())
    }
}
