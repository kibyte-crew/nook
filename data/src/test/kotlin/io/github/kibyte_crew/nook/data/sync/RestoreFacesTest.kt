package io.github.kibyte_crew.nook.data.sync

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.database.FaceEntity
import io.github.kibyte_crew.nook.data.database.FaceRejectionEntity
import io.github.kibyte_crew.nook.data.database.FaceScanEntity
import io.github.kibyte_crew.nook.data.database.FaceSource
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.PersonEntity
import io.github.kibyte_crew.nook.data.itemEntity
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RestoreFacesTest {
    @get:Rule val tmp = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val old = Room.databaseBuilder(context, NookDatabase::class.java, "old").allowMainThreadQueries().build()
    private val new = Room.inMemoryDatabaseBuilder(context, NookDatabase::class.java).allowMainThreadQueries().build()

    @After fun close() {
        old.close()
        new.close()
    }

    private fun face(id: String, item: String, person: String) =
        FaceEntity(id, item, 0f, 0f, 1f, 1f, byteArrayOf(1, 2), "m", person, FaceSource.USER)

    private fun <T> source(path: String, block: (SQLiteDatabase) -> T): T =
        SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY).use(block)

    @Test fun `people, faces and scans come back, without those of missing photos`() = runTest {
        val dao = old.faceDao()
        old.itemDao().insert(itemEntity("here"))
        old.itemDao().insert(itemEntity("gone"))
        dao.insertPerson(PersonEntity("p1", "Sam", "f1", byteArrayOf(9), 1, 2))
        dao.insertPerson(PersonEntity("p2", "Only in the lost photo", "f2", null, 1, 2))
        dao.insertFace(face("f1", "here", "p1"))
        dao.insertFace(face("f2", "gone", "p2"))
        dao.insertRejection(FaceRejectionEntity("f1", "p2"))
        dao.upsertScan(FaceScanEntity("here", "m", 1, true))
        dao.upsertScan(FaceScanEntity("gone", "m", 1, true))

        val faces = source(old.openHelper.writableDatabase.path!!) { readFaces(it, setOf("here")) }
        new.itemDao().insert(itemEntity("here"))
        faces.write(new.openHelper.writableDatabase)

        assertTrue(faces.hasPeople)
        val person = new.faceDao().people().single()
        assertEquals("Sam", person.name)
        assertContentEquals(byteArrayOf(9), person.cover)
        assertEquals(FaceSource.USER, new.faceDao().facesOf("here").single().assignedBy)
        assertEquals(true, new.faceDao().scan("here", "m")?.done)
        assertEquals(emptyList(), new.faceDao().facesOf("gone"))
        // The rejection pointed at someone who didn't come back.
        assertEquals(emptyList(), new.faceDao().rejectionsOf("f1"))
    }

    @Test fun `an older backup without face tables still restores`() = runTest {
        val path = tmp.newFile("v2.db").path
        SQLiteDatabase.openOrCreateDatabase(path, null).use { it.execSQL("CREATE TABLE albums (id TEXT)") }

        val faces = source(path) { readFaces(it, emptySet()) }
        faces.write(new.openHelper.writableDatabase)

        assertFalse(faces.hasPeople)
    }
}
