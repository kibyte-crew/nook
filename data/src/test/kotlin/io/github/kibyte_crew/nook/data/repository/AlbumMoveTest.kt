package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.itemEntity
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.security.VaultSpace
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AlbumMoveTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val albums = AlbumRepository(db, db.albumDao(), FakeClock(), VaultSpace())

    @After fun close() = db.close()

    private suspend fun setUp(inSource: List<String>, inTarget: List<String>): Pair<AlbumId, AlbumId> {
        (inSource + inTarget).distinct().forEach { db.itemDao().insert(itemEntity(it)) }
        val source = albums.create("Source")
        val target = albums.create("Target")
        albums.addItems(source, inSource.map(::ItemId))
        albums.addItems(target, inTarget.map(::ItemId))
        return source to target
    }

    private suspend fun contents(id: AlbumId) = albums.observeItemIds(id).first().map { it.value }.sorted()

    @Test fun `move adds to the target and removes from the source`() = runTest {
        val (source, target) = setUp(listOf("a", "b"), emptyList())

        assertEquals(1, albums.move(source, target, listOf(ItemId("a"))))
        assertEquals(listOf("b"), contents(source))
        assertEquals(listOf("a"), contents(target))
    }

    @Test fun `an item already in the target just leaves the source`() = runTest {
        val (source, target) = setUp(listOf("a"), listOf("a"))

        assertEquals(1, albums.move(source, target, listOf(ItemId("a"))))
        assertEquals(emptyList(), contents(source))
        assertEquals(listOf("a"), contents(target))
    }

    @Test fun `moving to the same album does nothing`() = runTest {
        val (source, _) = setUp(listOf("a"), emptyList())

        assertEquals(0, albums.move(source, source, listOf(ItemId("a"))))
        assertEquals(listOf("a"), contents(source))
    }
}
