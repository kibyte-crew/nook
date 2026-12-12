package io.github.kibyte_crew.nook.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.TestDispatchers
import io.github.kibyte_crew.nook.data.database.FaceEntity
import io.github.kibyte_crew.nook.data.database.FaceScanEntity
import io.github.kibyte_crew.nook.data.database.FaceSource
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.PersonEntity
import io.github.kibyte_crew.nook.data.itemEntity
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.Lifecycle
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PurgeFacesTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, NookDatabase::class.java).allowMainThreadQueries().build()
    private val faces = db.faceDao()
    private val trash = TrashRepository(
        db,
        db.itemDao(),
        VaultFiles(File(context.filesDir, "f"), File(context.cacheDir, "c")),
        FakeClock(),
        TestDispatchers,
        VaultSpace()
    )

    @After fun close() = db.close()

    private fun face(id: String, item: String, person: String) =
        FaceEntity(id, item, null, null, null, null, null, null, person, FaceSource.USER)

    @Test fun `deleting for good takes the item's faces, its scans and people left with none`() = runTest {
        db.itemDao().insert(itemEntity("gone", lifecycle = Lifecycle.TRASHED))
        db.itemDao().insert(itemEntity("kept"))
        faces.insertPerson(PersonEntity("only-gone", "A", null, null, 1, 1))
        faces.insertPerson(PersonEntity("both", "B", null, null, 1, 1))
        faces.insertFace(face("f1", "gone", "only-gone"))
        faces.insertFace(face("f2", "gone", "both"))
        faces.insertFace(face("f3", "kept", "both"))
        faces.upsertScan(FaceScanEntity("gone", "m", 1, true))

        trash.deleteNow(listOf(ItemId("gone")))

        assertEquals(emptyList(), faces.facesOf("gone"))
        assertEquals(null, faces.scan("gone", "m"))
        assertEquals(listOf("both"), faces.people().map { it.id })
        assertEquals(listOf("f3"), faces.facesOf("kept").map { it.id })
    }
}
