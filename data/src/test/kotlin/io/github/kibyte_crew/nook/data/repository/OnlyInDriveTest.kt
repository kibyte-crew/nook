package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.itemEntity
import io.github.kibyte_crew.nook.data.model.BackupState
import io.github.kibyte_crew.nook.data.model.Residency
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OnlyInDriveTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    @After fun close() = db.close()

    @Test fun `only items with no full copy on the phone are counted`() = runTest {
        db.itemDao().insert(itemEntity("here"))
        db.itemDao().insert(
            itemEntity("away", backupState = BackupState.BACKED_UP).copy(residency = Residency.THUMB_ONLY)
        )
        db.itemDao().insert(
            itemEntity("cached", backupState = BackupState.BACKED_UP).copy(residency = Residency.CACHED)
        )

        assertEquals(1, db.itemDao().countOnlyInDrive(listOf("here", "away", "cached")))
    }
}
