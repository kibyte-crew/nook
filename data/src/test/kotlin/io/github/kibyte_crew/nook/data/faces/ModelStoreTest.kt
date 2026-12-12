package io.github.kibyte_crew.nook.data.faces

import io.github.kibyte_crew.nook.data.TestDispatchers
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val one = "detector".toByteArray()
    private val two = "recognizer-weights".toByteArray()
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }
    private fun file(name: String, bytes: ByteArray) =
        ModelFile(name, "https://example.invalid/$name", sha(bytes), bytes.size.toLong())
    private val set =
        ModelSet("t", listOf(file(ModelManifest.DETECTOR, one), file(ModelManifest.RECOGNIZER, two)), 0.5f)

    /** What the server sends for each file; [cut] drops the connection halfway. */
    private val served = mutableMapOf(ModelManifest.DETECTOR to one, ModelManifest.RECOGNIZER to two)
    private var cut = false
    private var code = 200

    private val http = OkHttpClient.Builder().addInterceptor { chain ->
        val bytes = served.getValue(chain.request().url.pathSegments.last())
        val source = if (cut) {
            object : ForwardingSource(Buffer().write(bytes, 0, bytes.size / 2)) {
                override fun read(sink: Buffer, byteCount: Long): Long =
                    super.read(sink, byteCount).also { if (it == -1L) throw IOException("cut") }
            }.buffer()
        } else {
            Buffer().write(bytes)
        }
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("x")
            .body(source.asResponseBody()).build()
    }.build()

    private val dir by lazy { File(tmp.root, "models") }
    private val store by lazy {
        ModelStore(dir, set, http, VaultFiles(tmp.newFolder("f"), tmp.newFolder("c")), TestDispatchers)
    }

    @Test fun `good files are installed`() = runTest {
        var last = 0f
        assertEquals(DownloadResult.OK, store.download { last = it })
        assertEquals(1f, last)
        assertNotNull(store.installed())
    }

    @Test fun `wrong contents are refused and not kept`() = runTest {
        served[ModelManifest.RECOGNIZER] = ByteArray(two.size)

        assertEquals(DownloadResult.BAD_FILE, store.download {})
        assertNull(store.installed())
        assertEquals(listOf(ModelManifest.DETECTOR), dir.list()!!.toList())
    }

    @Test fun `a longer file is refused`() = runTest {
        served[ModelManifest.DETECTOR] = one + one

        assertEquals(DownloadResult.BAD_FILE, store.download {})
        assertNull(store.installed())
    }

    @Test fun `a dropped connection leaves nothing half done and can be retried`() = runTest {
        cut = true
        assertEquals(DownloadResult.OFFLINE, store.download {})
        assertNull(store.installed())
        assertEquals(emptyList(), dir.list()!!.toList())

        cut = false
        assertEquals(DownloadResult.OK, store.download {})
        assertNotNull(store.installed())
    }

    @Test fun `a file that isn't there is not called being offline`() = runTest {
        code = 404
        assertEquals(DownloadResult.BAD_FILE, store.download {})
    }

    @Test fun `a server fault can be tried again by itself`() = runTest {
        code = 503
        assertEquals(DownloadResult.OFFLINE, store.download {})
    }

    @Test fun `delete removes them`() = runTest {
        store.download {}
        store.delete()
        assertNull(store.installed())
    }
}
