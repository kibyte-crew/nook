package io.github.kibyte_crew.nook.data.repository

import io.github.kibyte_crew.nook.data.FakeClock
import io.github.kibyte_crew.nook.data.TestDispatchers
import io.github.kibyte_crew.nook.data.database.toModel
import io.github.kibyte_crew.nook.data.itemEntity
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val MINUTE = 60_000L

class LendRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private val clock = FakeClock()
    private val media = FakeMedia()
    private val record by lazy { File(tmp.root, "lent") }
    private val copies = mutableListOf<File>()
    private val source = LendSource { item ->
        File(tmp.newFolder(), "${item.id.value}.jpg").apply { writeText("x") }.also { copies += it }
    }
    private val repository by lazy { newRepository() }

    private var stamp = LendStamp { file, _ -> file }

    private fun newRepository(at: File = record) =
        LendRepository(source, media, { file, mime -> stamp.apply(file, mime) }, at, clock, TestDispatchers)

    private fun items(vararg ids: String) = ids.map { itemEntity(it).toModel() }

    @Test
    fun `lend puts copies out for ten minutes`() = runTest {
        assertEquals(2, repository.lend(items("a", "b")))
        assertEquals(LentState(2, clock.wall + 10 * MINUTE), repository.state.value)
        assertTrue(copies.none { it.exists() })
        assertTrue(media.names.all { it.matches(Regex("temp-[0-9a-f]{8}\\.jpg")) })
    }

    @Test
    fun `copy is recorded before its bytes are written`() = runTest {
        media.onWrite = { uri -> assertTrue(uri in record.readLines()) }
        assertEquals(1, repository.lend(items("a")))
    }

    @Test
    fun `a second lend keeps both and restarts the timer`() = runTest {
        repository.lend(items("a"))
        clock.advance(5 * MINUTE)
        repository.lend(items("b"))
        assertEquals(LentState(2, clock.wall + 10 * MINUTE), repository.state.value)
    }

    @Test
    fun `failed write leaves nothing behind`() = runTest {
        media.failWrite = 1
        assertEquals(1, repository.lend(items("a", "b")))
        assertEquals(1, media.entries.size)
        assertEquals(1, repository.state.value?.count)
        assertTrue(copies.none { it.exists() })
    }

    @Test
    fun `removeExpired waits for the time`() = runTest {
        repository.lend(items("a"))
        clock.advance(10 * MINUTE - 1)
        repository.removeExpired()
        assertEquals(1, media.entries.size)
        clock.advance(1)
        repository.removeExpired()
        assertTrue(media.entries.isEmpty())
        assertNull(repository.state.value)
    }

    @Test
    fun `extend adds ten minutes up to an hour`() = runTest {
        repository.lend(items("a"))
        repository.extend()
        assertEquals(clock.wall + 20 * MINUTE, repository.state.value?.expiresAtMillis)
        repeat(10) { repository.extend() }
        assertEquals(clock.wall + 60 * MINUTE, repository.state.value?.expiresAtMillis)
    }

    @Test
    fun `a clock moved back removes copies`() = runTest {
        repository.lend(items("a"))
        clock.wall -= 120 * MINUTE
        repository.removeExpired()
        assertTrue(media.entries.isEmpty())
    }

    @Test
    fun `a copy that cannot be deleted stays tracked`() = runTest {
        repository.lend(items("a"))
        media.failDelete = true
        repository.removeAll()
        assertEquals(1, repository.state.value?.count)
        media.failDelete = false
        repository.removeAll()
        assertNull(repository.state.value)
    }

    @Test
    fun `a new instance picks up the record`() = runTest {
        repository.lend(items("a", "b"))
        assertEquals(repository.state.value, newRepository().state.value)
    }

    @Test
    fun `a copy that cannot be made safe is not lent`() = runTest {
        stamp = LendStamp { _, _ -> null }
        assertEquals(0, repository.lend(items("a")))
        assertTrue(media.entries.isEmpty())
        assertTrue(copies.none { it.exists() })
    }

    @Test
    fun `a converted copy is lent under its new type and both files go`() = runTest {
        var converted: File? = null
        stamp = LendStamp { file, _ -> File(file.parentFile, "c.png").apply { writeText("y") }.also { converted = it } }
        repository.lend(items("a"))
        assertTrue(media.names.single().endsWith(".png"))
        assertTrue(converted?.exists() == false && copies.none { it.exists() })
    }

    @Test
    fun `nothing more is lent once it is no longer wanted`() = runTest {
        var wanted = true
        media.onWrite = { wanted = false }
        assertEquals(1, repository.lend(items("a", "b")) { wanted })
        assertEquals(1, media.entries.size)
    }

    @Test
    fun `a record that cannot be saved lends nothing and does not crash`() = runTest {
        val broken = newRepository(File(tmp.root, "missing/lent"))
        assertEquals(0, broken.lend(items("a")))
        assertTrue(media.entries.isEmpty())
    }

    @Test
    fun `extending after the time has passed still gives ten minutes`() = runTest {
        repository.lend(items("a"))
        clock.advance(25 * MINUTE)
        repository.extend()
        assertEquals(clock.wall + 10 * MINUTE, repository.state.value?.expiresAtMillis)
    }

    private class FakeMedia : SharedMedia {
        val entries = mutableSetOf<String>()
        val names = mutableListOf<String>()
        var onWrite: (String) -> Unit = {}
        var failWrite = 0
        var failDelete = false
        private var next = 0

        override fun create(name: String, mime: String, video: Boolean): String {
            names += name
            return "content://media/${next++}".also { entries += it }
        }

        override fun write(uri: String, source: File): Boolean {
            onWrite(uri)
            if (failWrite > 0) {
                failWrite--
                return false
            }
            return true
        }

        override fun delete(uri: String): Boolean {
            if (failDelete) return false
            entries -= uri
            return true
        }
    }
}
