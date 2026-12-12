package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.itemEntity
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EditDateTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, NookDatabase::class.java).allowMainThreadQueries().build()

    @After fun close() = db.close()

    @Test fun `a new date replaces the old one`() = runTest {
        db.itemDao().insert(itemEntity("a"))

        db.itemDao().setCapturedAt("a", 1_000L, 2_000L)

        val item = db.itemDao().getAll(listOf("a")).single()
        assertEquals(1_000L, item.capturedAt)
        assertEquals(2_000L, item.updatedAt)
    }
}
