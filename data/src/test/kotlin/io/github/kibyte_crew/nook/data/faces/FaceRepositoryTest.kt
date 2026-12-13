package io.github.kibyte_crew.nook.data.faces

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.database.FaceSource
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.PersonEntity
import io.github.kibyte_crew.nook.data.itemEntity
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.Lifecycle
import io.github.kibyte_crew.nook.data.security.VaultSpace
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FaceRepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val dao = db.faceDao()
    private val space = VaultSpace()
    private val faces = FaceRepository(db, FakeClock(), space, ModelManifest.CURRENT)
    private val model = ModelManifest.CURRENT.id

    @After fun close() = db.close()

    private val left = FaceBox(0.1f, 0.1f, 0.3f, 0.3f)
    private val right = FaceBox(0.6f, 0.1f, 0.8f, 0.3f)

    private fun anna(box: FaceBox = left) = FoundFace(box, normalised(floatArrayOf(1f, 0.05f, 0f)))
    private fun ben(box: FaceBox = right) = FoundFace(box, normalised(floatArrayOf(0f, 1f, 0.05f)))

    private suspend fun photos(vararg ids: String) = ids.forEach { db.itemDao().insert(itemEntity(it)) }

    private suspend fun scan(item: String, vararg found: FoundFace, modelId: String = model) =
        faces.recordScan(ItemId(item), modelId, found.toList())

    private suspend fun face(item: String) = dao.facesOf(item).single()

    private suspend fun shown() = faces.observePeople().first()

    @Test fun `an answer can be taken back`() = runTest {
        photos("a", "b")
        scan("a", anna())
        scan("b", anna())
        val person = face("a").personId!!
        faces.rename(person, "Anna")
        val before = faces.before(ItemId("b"), person)

        faces.notThisPerson(person, listOf(ItemId("b")))
        faces.assignNew(face("b").id, "Bea")
        faces.restore(before)

        assertEquals(person, face("b").personId)
        assertEquals(emptyList<String>(), dao.rejectionsOf(face("b").id))
        assertEquals(listOf("Anna"), dao.people().map { it.name })
    }

    @Test fun `a face marked as not a face can be brought back`() = runTest {
        photos("a")
        scan("a", anna())
        val face = face("a")
        val before = faces.before(ItemId("a"), face.personId!!)

        faces.removeFace(face.id)
        faces.restore(before)

        assertEquals(face.id, face("a").id)
        assertEquals(face.personId, face("a").personId)
    }

    @Test fun `removing a person forgets their faces only`() = runTest {
        photos("a")
        scan("a", anna(), ben())
        val (first, second) = dao.facesOf("a").map { it.personId!! }

        faces.removePerson(first)

        assertEquals(listOf(second), dao.facesOf("a").map { it.personId })
        assertEquals(listOf(second), dao.people().map { it.id })
    }

    @Test fun `a chosen photo becomes the picture, waiting to be cut`() = runTest {
        photos("a", "b")
        scan("a", anna())
        scan("b", anna())
        val person = face("a").personId!!
        dao.setCover(person, face("a").id, byteArrayOf(1))

        assertEquals(true, faces.useAsCover(person, ItemId("b")))

        assertEquals(face("b").id, dao.people().single().coverFaceId)
        assertEquals(null, dao.people().single().cover)
    }

    private val maya = normalised(floatArrayOf(1f, 0f, 0f))

    /** Close enough to [maya] to join them, loose enough to be doubted. */
    private val like = normalised(floatArrayOf(0.45f, 0.893f, 0f))

    /** Not close enough to join, close enough to ask. */
    private val maybe = normalised(floatArrayOf(0.4f, 0.917f, 0f))

    private fun found(embedding: FloatArray) = FoundFace(left, embedding)

    private suspend fun questions() = faces.observeReview().first()

    /** Two sure faces of one person in a and b, and [third] in c. */
    private suspend fun threePhotos(third: FloatArray): String {
        photos("a", "b", "c")
        scan("a", found(maya))
        scan("b", found(maya))
        scan("c", found(third))
        return face("a").personId!!
    }

    @Test fun `a doubtful match is asked about until confirmed`() = runTest {
        val person = threePhotos(like)
        faces.rename(person, "Maya")

        val question = questions().single()
        assertEquals("c" to QuestionKind.DOUBTFUL, question.item.value to question.kind)
        faces.assign(question.faceId, person)

        assertEquals(emptyList(), questions())
    }

    @Test fun `naming a person suggests unnamed faces like them, until rejected`() = runTest {
        val person = threePhotos(maybe)
        assertEquals(emptyList(), questions())
        faces.rename(person, "Maya")
        val before = face("c").personId

        val question = questions().single()
        assertEquals("c" to QuestionKind.SUGGESTION, question.item.value to question.kind)
        faces.reject(question.faceId, person)

        assertEquals(emptyList(), questions())
        assertEquals(before, face("c").personId)
    }

    @Test fun `trashed photos and the decoy vault are not asked about`() = runTest {
        val person = threePhotos(like)
        faces.rename(person, "Maya")

        space.enter(decoy = true)
        assertEquals(emptyList(), questions())
        space.enter(decoy = false)

        db.openHelper.writableDatabase.execSQL("UPDATE items SET lifecycle = 'TRASHED' WHERE id = 'c'")
        assertEquals(emptyList(), questions())
    }

    @Test fun `rejecting a face or person that is gone does nothing`() = runTest {
        val person = threePhotos(like)

        faces.reject("missing", person)
        faces.reject(face("c").id, "missing")
    }

    @Test fun `a hidden person is marked, still matched and not asked about`() = runTest {
        val person = threePhotos(like)
        faces.rename(person, "Maya")

        faces.setHidden(person, true)

        assertEquals(true, shown().single().hidden)
        assertEquals(emptyList(), questions())
        photos("d")
        scan("d", found(maya))
        assertEquals(person, face("d").personId)

        faces.setHidden(person, false)
        assertEquals(false, shown().single().hidden)
    }

    @Test fun `two people never get the same name`() = runTest {
        photos("a", "b", "c")
        scan("a", anna())
        scan("b", ben())
        val anna = face("a").personId!!
        faces.rename(anna, "Anna")

        faces.rename(face("b").personId!!, " anna ")
        assertEquals(listOf("", "Anna"), dao.people().map { it.name }.sorted())

        assertEquals(anna, faces.addByHandNew(ItemId("c"), "ANNA"))
        assertEquals(anna, faces.assignNew(face("b").id, "Anna"))
        assertEquals(1, dao.people().size)
    }

    @Test fun `a person can change the case of their own name`() = runTest {
        photos("a")
        val person = faces.addByHandNew(ItemId("a"), "anna")

        faces.rename(person, "Anna")

        assertEquals("Anna", dao.people().single().name)
    }

    @Test fun `a tapped face joins matching and a rescan keeps it`() = runTest {
        photos("a", "b")
        scan("a")
        val person = faces.addTappedNew(ItemId("a"), left, anna().embedding, "Anna")

        scan("a")
        scan("b", anna())

        assertEquals(person, face("b").personId)
        assertEquals(FaceSource.USER, face("a").assignedBy)
        assertEquals(model, face("a").modelId)
    }

    @Test fun `a tapped box with no readable face holds only the name`() = runTest {
        photos("a")
        val person = faces.addByHandNew(ItemId("a"), "Anna")

        faces.addTapped(ItemId("a"), left, null, person)

        assertEquals(left.left, face("a").left)
        assertNull(face("a").embedding)
        assertNull(face("a").modelId)
    }

    @Test fun `a photo tagged by hand has no face to use as a picture`() = runTest {
        photos("a")
        val person = faces.addByHandNew(ItemId("a"), "Anna")

        assertEquals(false, faces.useAsCover(person, ItemId("a")))
    }

    @Test fun `similar faces in different photos are one person`() = runTest {
        photos("a", "b")
        scan("a", anna())
        scan("b", anna())

        assertEquals(face("a").personId, face("b").personId)
        assertEquals(2, shown().single().photos)
        assertEquals(
            listOf("a", "b"),
            faces.observePersonItems(shown().single().id).first().map {
                it.id.value
            }.sorted()
        )
    }

    @Test fun `two faces in one photo are never one person`() = runTest {
        photos("a")
        scan("a", anna(), anna(right))

        assertEquals(2, dao.facesOf("a").map { it.personId }.toSet().size)
    }

    @Test fun `an unnamed group shows from two photos, a named one from the first`() = runTest {
        photos("a")
        scan("a", anna())
        assertEquals(emptyList(), shown())

        faces.rename(face("a").personId!!, "Anna")
        assertEquals("Anna", shown().single().name)
    }

    @Test fun `trashed and decoy photos don't count, and the decoy vault shows nobody`() = runTest {
        photos("a")
        db.itemDao().insert(itemEntity("t", lifecycle = Lifecycle.TRASHED))
        db.itemDao().insert(itemEntity("d", decoy = true))
        scan("a", anna())
        scan("t", anna())
        scan("d", anna())
        faces.rename(face("a").personId!!, "Anna")

        assertEquals(1, shown().single().photos)
        space.enter(decoy = true)
        assertEquals(emptyList(), shown())
    }

    @Test fun `not this person takes the face out and a rescan leaves it out`() = runTest {
        photos("a", "b")
        scan("a", anna())
        scan("b", anna())
        val person = face("b").personId!!

        faces.notThisPerson(person, listOf(ItemId("b")))
        assertNull(face("b").personId)
        scan("b", anna())

        assertNotEquals(person, face("b").personId)
    }

    @Test fun `a face the user assigned is never moved or dropped`() = runTest {
        photos("a", "b")
        scan("a", anna())
        scan("b", ben())
        val annaId = face("a").personId!!
        faces.assign(face("b").id, annaId)

        scan("b", ben())
        assertEquals(annaId, face("b").personId)
        assertEquals(FaceSource.USER, face("b").assignedBy)

        // The detector may miss it next time.
        scan("b")
        assertEquals(annaId, face("b").personId)
    }

    @Test fun `a new model carries tags over by position and drops old embeddings`() = runTest {
        photos("a", "b")
        scan("a", anna())
        scan("b", ben())
        val person = face("a").personId!!
        faces.assign(face("a").id, person)
        faces.addByHand(ItemId("b"), person)

        scan("a", ben(FaceBox(0.11f, 0.1f, 0.31f, 0.3f)), modelId = "next")

        assertEquals(person, face("a").personId)
        assertEquals("next", face("a").modelId)
        assertEquals(FaceSource.USER, face("a").assignedBy)
        assertEquals(1, dao.facesOf("b").count { it.left == null && it.personId == person })
    }

    @Test fun `merge keeps the target's name and moves faces`() = runTest {
        photos("a", "b")
        scan("a", anna())
        scan("b", ben())
        val from = face("b").personId!!
        val into = face("a").personId!!
        faces.rename(into, "Anna")
        faces.rename(from, "Annie")

        faces.merge(from, into)

        assertEquals(into, face("b").personId)
        assertEquals(listOf("Anna"), dao.people().map { it.name })
    }

    @Test fun `adding by hand twice makes one tag`() = runTest {
        photos("a")
        val person = faces.addByHandNew(ItemId("a"), "Cara")
        faces.addByHand(ItemId("a"), person)

        assertEquals(1, dao.facesOf("a").size)
        assertEquals("Cara", faces.observeFaces(ItemId("a")).first().single().name)
    }

    @Test fun `a cover goes with the face it was cut from`() = runTest {
        photos("a", "b")
        scan("a", anna())
        scan("b", anna())
        val person = face("a").personId!!
        dao.setCover(person, face("a").id, byteArrayOf(1))

        faces.removeFace(face("a").id)

        assertNull(dao.people().single { it.id == person }.cover)
    }

    @Test fun `clear all forgets everything`() = runTest {
        photos("a")
        scan("a", anna())
        faces.clearAll()

        assertEquals(emptyList<PersonEntity>(), dao.people())
        assertEquals(emptyList(), dao.facesOf("a"))
        assertNull(dao.scan("a", model))
    }
}
