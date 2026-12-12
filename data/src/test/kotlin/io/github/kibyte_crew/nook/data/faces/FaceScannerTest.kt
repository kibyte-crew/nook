package io.github.kibyte_crew.nook.data.faces

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.SilentLogger
import io.github.kibyte_crew.nook.data.TestDispatchers
import io.github.kibyte_crew.nook.data.common.NetworkState
import io.github.kibyte_crew.nook.data.common.PowerState
import io.github.kibyte_crew.nook.data.database.FaceScanEntity
import io.github.kibyte_crew.nook.data.database.ItemEntity
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.datastore.PreferencesSettingsRepository
import io.github.kibyte_crew.nook.data.itemEntity
import io.github.kibyte_crew.nook.data.media.FaceEngine
import io.github.kibyte_crew.nook.data.media.FaceSession
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.model.ItemKind
import io.github.kibyte_crew.nook.data.model.Residency
import io.github.kibyte_crew.nook.data.security.VaultSpace
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import io.github.kibyte_crew.nook.data.sync.Fetched
import io.github.kibyte_crew.nook.data.sync.RemoteFetch
import java.io.File
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FaceScannerTest {
    @get:Rule val tmp = TemporaryFolder()

    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NookDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val dao = db.faceDao()
    private val settings by lazy {
        PreferencesSettingsRepository(PreferenceDataStoreFactory.create { tmp.newFile("s.preferences_pb") })
    }
    private val files by lazy { VaultFiles(tmp.newFolder("files"), tmp.newFolder("cache")) }
    private var set = ModelSet(
        "m",
        listOf(ModelFile(ModelManifest.DETECTOR, "u", "s", 1), ModelFile(ModelManifest.RECOGNIZER, "u", "s", 1)),
        0.363f
    )

    /** What the engine was given, by the file's first line. */
    private val scanned = mutableListOf<String>()
    private var result: (String) -> List<FoundFace>? = { listOf(face()) }
    private var whileScanning: suspend () -> Unit = {}
    private val engine = FaceEngine {
        object : FaceSession {
            override fun scan(image: File): List<FoundFace>? {
                val content = image.readText()
                scanned += content
                runBlocking { whileScanning() }
                return result(content)
            }

            override fun faceAt(image: File, x: Float, y: Float, span: Float): FoundFace? = null

            override fun crop(image: File, box: FaceBox) = "crop of ${image.readText()}".toByteArray()

            override fun close() = Unit
        }
    }
    private var unmetered = true
    private var battery = 100
    private var hot = false
    private val downloads = mutableListOf<File>()
    private var refusal: Fetched.Why? = null
    private val remote = object : RemoteFetch {
        override suspend fun fetchTemp(id: ItemId, original: Boolean, target: File): Fetched {
            refusal?.let { return Fetched.Failed(it) }
            target.parentFile?.mkdirs()
            target.writeText("drive ${if (original) "original" else "media"} $id")
            downloads += target
            return Fetched.Ready(target)
        }
    }

    private val scanner by lazy { newScanner() }

    private fun newScanner(): FaceScanner {
        val models = File(tmp.root, "models").apply { mkdirs() }
        set.files.forEach { File(models, it.name).writeText("x") }
        return FaceScanner(
            db,
            engine,
            ModelStore(models, set, OkHttpClient(), files, TestDispatchers),
            set,
            FaceRepository(db, FakeClock(), VaultSpace(), set),
            settings,
            FaceImages(
                files,
                remote,
                settings,
                object : NetworkState {
                    override fun isUnmetered() = unmetered
                }
            ),
            object : PowerState {
                override fun current() = battery
                override fun isOverheating() = hot
            },
            TestDispatchers,
            SilentLogger
        )
    }

    @After fun close() = db.close()

    private fun face() = FoundFace(FaceBox(0.1f, 0.1f, 0.3f, 0.3f), normalised(floatArrayOf(1f, 0f)))

    /** A photo with its full-size file and thumbnail on the phone unless said otherwise. */
    private suspend fun photo(id: String, local: Boolean = true, edit: (ItemEntity) -> ItemEntity = { it }) {
        val entity = edit(itemEntity(id).copy(driveMediaFileId = "d-$id"))
            .let { if (local) it else it.copy(residency = Residency.THUMB_ONLY) }
        db.itemDao().insert(entity)
        files.thumbFile(ItemId(id)).apply { parentFile?.mkdirs() }.writeText("thumbnail $id")
        if (local) files.mediaFile(ItemId(id), "webp").apply { parentFile?.mkdirs() }.writeText("media $id")
    }

    private suspend fun on() = settings.setFaceRecognition(true)

    @Test fun `a new way of finding faces scans done photos once more, keeping names`() = runTest {
        on()
        photo("a")
        scanner.run()
        val person = dao.facesOf("a").single().personId!!
        dao.rename(person, "Anna", 1)
        scanned.clear()

        set = set.copy(scanId = "m2")
        val again = newScanner()
        assertEquals(ScanOutcome.DONE, again.run())
        assertEquals(ScanOutcome.DONE, again.run())

        assertEquals(listOf("media a"), scanned)
        assertEquals(person, dao.facesOf("a").single().personId)
        assertEquals("Anna", dao.people().single().name)
    }

    @Test fun `nothing happens while it is off`() = runTest {
        photo("a")
        assertEquals(ScanOutcome.NOT_READY, scanner.run())
        assertEquals(emptyList(), scanned)
    }

    @Test fun `the kept original is preferred and thumbnails are never read`() = runTest {
        on()
        photo("a") { it.copy(hasKeptOriginal = true, originalExt = "jpg") }
        files.originalFile(ItemId("a"), "jpg").apply { parentFile?.mkdirs() }.writeText("original a")

        assertEquals(ScanOutcome.DONE, scanner.run())

        assertEquals(listOf("original a"), scanned)
        assertEquals(1, dao.facesOf("a").size)
    }

    @Test fun `a freed-up photo is downloaded, scanned and deleted again`() = runTest {
        on()
        photo("a", local = false)

        scanner.run()

        assertEquals(listOf("drive media a"), scanned)
        assertFalse(downloads.single().exists())
        assertEquals(Residency.THUMB_ONLY, db.itemDao().getAll(listOf("a")).single().residency)
    }

    @Test fun `the download is deleted even if scanning throws`() = runTest {
        on()
        photo("a", local = false)
        result = { error("broken") }

        scanner.run()

        assertFalse(downloads.single().exists())
    }

    @Test fun `on mobile data local photos are scanned and freed ones wait`() = runTest {
        on()
        unmetered = false
        photo("a")
        photo("b", local = false)

        assertEquals(ScanOutcome.WAITING, scanner.run())

        assertEquals(listOf("media a"), scanned)
        assertEquals(0, dao.scan("b", "m")?.attempts ?: 0)
    }

    @Test fun `a try is counted before scanning and three is the limit`() = runTest {
        on()
        photo("a")
        photo("b")
        dao.upsertScan(FaceScanEntity("b", "m", 3, false))
        var during: Int? = null
        whileScanning = { during = dao.scan("a", "m")?.attempts }

        scanner.run()

        assertEquals(1, during)
        assertEquals(listOf("media a"), scanned)
    }

    @Test fun `a photo that can't be decoded is not tried again`() = runTest {
        on()
        photo("a")
        result = { null }

        scanner.run()
        scanner.run()

        assertEquals(1, scanned.size)
        assertEquals(true, dao.scan("a", "m")?.done)
    }

    @Test fun `turned off while scanning, nothing is written`() = runTest {
        on()
        photo("a")
        photo("b")
        whileScanning = { settings.setFaceRecognition(false) }

        scanner.run()

        assertEquals(1, scanned.size)
        assertEquals(emptyList(), dao.facesOf("a"))
        // Only the try counted before the switch went off.
        assertEquals(false, dao.scan("a", "m")?.done)
        assertEquals(emptyList(), dao.people())
    }

    @Test fun `decoy, trashed, video and unprocessed items are left alone`() = runTest {
        on()
        photo("d") { it.copy(decoy = true) }
        photo("v") { it.copy(kind = ItemKind.VIDEO) }
        db.itemDao().insert(itemEntity("t", lifecycle = io.github.kibyte_crew.nook.data.model.Lifecycle.TRASHED))
        photo("p") { it.copy(processingState = io.github.kibyte_crew.nook.data.model.ProcessingState.PENDING) }

        scanner.run()

        assertEquals(emptyList(), scanned)
    }

    @Test fun `a low battery or a hot phone pauses it`() = runTest {
        on()
        photo("a")
        battery = 1
        assertEquals(ScanOutcome.PAUSED, scanner.run())
        battery = 100
        hot = true
        assertEquals(ScanOutcome.PAUSED, scanner.run())
        assertEquals(emptyList(), scanned)
    }

    @Test fun `people get a cover cut from the full-size photo`() = runTest {
        on()
        photo("a", local = false)

        scanner.run()

        assertContentEquals("crop of drive media a".toByteArray(), dao.people().single().cover)
    }

    @Test fun `photos that arrive during a run are scanned in it`() = runTest {
        on()
        photo("a")
        photo("late") { it.copy(processingState = io.github.kibyte_crew.nook.data.model.ProcessingState.PENDING) }
        // Straight to the database: the scan is holding one of Room's own threads here.
        whileScanning = {
            db.openHelper.writableDatabase.execSQL("UPDATE items SET processingState = 'DONE' WHERE id = 'late'")
        }

        scanner.run()

        assertEquals(listOf("media a", "media late"), scanned)
    }

    @Test fun `a passing Drive error doesn't use up a try`() = runTest {
        on()
        photo("a", local = false)
        refusal = Fetched.Why.OTHER

        assertEquals(ScanOutcome.WAITING, scanner.run())

        assertEquals(0, dao.scan("a", "m")?.attempts ?: 0)
    }

    @Test fun `what there is to do changes when photos arrive, not while they are scanned`() = runTest {
        on()
        photo("a")
        val before = scanner.observeWork().first()
        dao.upsertScan(FaceScanEntity("a", "m", 1, true))
        val scannedOne = scanner.observeWork().first()
        photo("b")
        val arrived = scanner.observeWork().first()

        assertEquals(before.copy(any = false), scannedOne)
        assertEquals(true, arrived.any)
        assertEquals(2, arrived.photos)
    }

    @Test fun `progress counts what is done`() = runTest {
        on()
        photo("a")
        photo("b", local = false)
        unmetered = false

        scanner.run()

        assertEquals(1 to 2, scanner.observeProgress().first())
        assertEquals(true, scanner.observeWork().first().any)
    }
}
