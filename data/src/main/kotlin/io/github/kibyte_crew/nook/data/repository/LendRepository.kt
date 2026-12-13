package io.github.kibyte_crew.nook.data.repository

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.model.Item
import io.github.kibyte_crew.nook.data.model.ItemKind
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Makes a temporary file of an item, in a folder of its own, which the caller then owns. Null if it couldn't. */
fun interface LendSource {
    suspend fun copyFor(item: Item): File?
}

/** The phone's shared storage, limited to entries Nook made. */
interface SharedMedia {
    /** A new entry, hidden until written, or null if the phone refused. */
    fun create(name: String, mime: String, video: Boolean): String?

    fun write(uri: String, source: File): Boolean

    /** True once there is nothing left for Nook to remove. */
    fun delete(uri: String): Boolean
}

/** Makes a copy safe to leave Nook. */
fun interface LendStamp {
    /** The file to lend, which may be a new one beside [file], or null if it can't be made safe. */
    fun apply(file: File, mime: String): File?
}

data class LentState(val count: Int, val expiresAtMillis: Long)

/**
 * Temporary copies in the phone's gallery, for uploading somewhere else. All share one removal
 * time. [record] lists them, so they are still removed if Nook dies.
 */
class LendRepository(
    private val source: LendSource,
    private val media: SharedMedia,
    private val stamp: LendStamp,
    private val record: File,
    private val clock: Clock,
    private val dispatchers: AppDispatchers
) {
    private data class Lent(val expiresAt: Long, val uris: List<String>)

    private val mutex = Mutex()
    private var lent = load()

    private val _state = MutableStateFlow(stateOf(lent))

    /** Null when nothing is out. */
    val state: StateFlow<LentState?> = _state.asStateFlow()

    /**
     * Returns how many were lent, stopping once [wanted] says no. The removal time of copies
     * already out starts again.
     */
    suspend fun lend(items: List<Item>, wanted: () -> Boolean = { true }): Int = change {
        val before = lent
        val expiresAt = clock.nowMillis() + LEND_MS
        val count = items.count { lendOne(it, expiresAt, wanted) }
        if (count == 0 && before.uris.isNotEmpty()) save(lent.copy(expiresAt = before.expiresAt))
        count
    }

    suspend fun extend() = change {
        if (lent.uris.isNotEmpty()) {
            val now = clock.nowMillis()
            // From now if the time has passed but the removal hasn't run yet.
            save(lent.copy(expiresAt = minOf(maxOf(lent.expiresAt, now) + LEND_MS, now + MAX_LEND_MS)))
        }
    }

    suspend fun removeAll() = change { remove() }

    suspend fun removeExpired() = change {
        val left = lent.expiresAt - clock.nowMillis()
        // Further off than a lend can be means the clock was moved back.
        if (left <= 0 || left > MAX_LEND_MS) remove()
    }

    private suspend fun <T> change(block: suspend () -> T): T = withContext(dispatchers.io) {
        mutex.withLock { block() }
    }

    private suspend fun lendOne(item: Item, expiresAt: Long, wanted: () -> Boolean): Boolean {
        val copy = (if (wanted()) source.copyFor(item) else null) ?: return false
        return try {
            val safe = stamp.apply(copy, mimeOf(copy, item))
            // Asked again here: copying can take long enough for the answer to change.
            safe != null && wanted() && put(safe, item, expiresAt)
        } finally {
            // The folder is the copy's own, and may hold a converted file too.
            copy.parentFile?.deleteRecursively()
        }
    }

    private fun put(file: File, item: Item, expiresAt: Long): Boolean {
        // Nothing of Nook's or the source's name, so a disguise holds.
        val name = "temp-${UUID.randomUUID().toString().take(8)}.${file.extension}"
        val uri = media.create(name, mimeOf(file, item), item.kind == ItemKind.VIDEO) ?: return false
        // Recorded before any bytes are written, so a partial copy is never forgotten.
        val written = save(Lent(expiresAt, lent.uris + uri)) && media.write(uri, file)
        if (!written && media.delete(uri)) save(lent.copy(uris = lent.uris - uri))
        return written
    }

    private fun remove() = save(lent.copy(uris = lent.uris.filterNot(media::delete)))

    private fun mimeOf(copy: File, item: Item) = when (copy.extension.lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "mp4" -> "video/mp4"
        else -> item.mime
    }

    private fun load(): Lent {
        val lines = if (record.exists()) record.readLines().filter { it.isNotBlank() } else emptyList()
        return Lent(lines.firstOrNull()?.toLongOrNull() ?: 0, lines.drop(1))
    }

    /** False if it couldn't be written down. What is in memory changes either way. */
    private fun save(next: Lent): Boolean {
        lent = next
        _state.value = stateOf(next)
        return try {
            if (next.uris.isEmpty()) {
                record.delete() || !record.exists()
            } else {
                val draft = File(record.path + ".new")
                draft.writeText((listOf(next.expiresAt.toString()) + next.uris).joinToString("\n"))
                draft.renameTo(record)
            }
        } catch (_: IOException) {
            // Most likely the phone is full.
            false
        }
    }

    private fun stateOf(of: Lent) = if (of.uris.isEmpty()) null else LentState(of.uris.size, of.expiresAt)

    private companion object {
        const val LEND_MS = 600_000L
        const val MAX_LEND_MS = 3_600_000L
    }
}
