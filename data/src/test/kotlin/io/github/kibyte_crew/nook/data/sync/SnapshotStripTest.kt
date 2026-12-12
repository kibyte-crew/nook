package io.github.kibyte_crew.nook.data.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.database.FaceEntity
import io.github.kibyte_crew.nook.data.database.FaceRejectionEntity
import io.github.kibyte_crew.nook.data.database.FaceScanEntity
import io.github.kibyte_crew.nook.data.database.FaceSource
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.PersonEntity
import io.github.kibyte_crew.nook.data.itemEntity
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SnapshotStripTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val dao = db.faceDao()

    @After fun close() = db.close()

    private fun face(id: String, item: String, person: String) =
        FaceEntity(id, item, 0f, 0f, 1f, 1f, null, "m", person, FaceSource.APP)

    private fun count(table: String) = db.openHelper.writableDatabase.query("SELECT COUNT(*) FROM $table").use {
        it.moveToFirst()
        it.getInt(0)
    }

    @Test fun `nothing of the decoy vault's faces leaves the phone`() = runTest {
        db.itemDao().insert(itemEntity("real"))
        db.itemDao().insert(itemEntity("decoy").copy(decoy = true))
        dao.insertPerson(PersonEntity("p1", "Kept", null, null, 0, 0))
        dao.insertPerson(PersonEntity("p2", "Hidden", "f2", byteArrayOf(1), 0, 0))
        dao.insertFace(face("f1", "real", "p1"))
        dao.insertFace(face("f2", "decoy", "p2"))
        dao.insertRejection(FaceRejectionEntity("f1", "p2"))
        dao.insertRejection(FaceRejectionEntity("f2", "p1"))
        dao.upsertScan(FaceScanEntity("real", "m", 1, true))
        dao.upsertScan(FaceScanEntity("decoy", "m", 1, true))

        LibrarySnapshot.STRIP.forEach(db.openHelper.writableDatabase::execSQL)

        assertEquals(listOf("p1"), dao.people().map { it.id })
        assertEquals(1, count("faces"))
        assertEquals(1, count("face_scans"))
        assertEquals(0, count("face_rejections"))
    }
}
