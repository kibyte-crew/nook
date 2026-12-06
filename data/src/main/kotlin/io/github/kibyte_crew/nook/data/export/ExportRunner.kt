package io.github.kibyte_crew.nook.data.export

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.database.BackupDao
import io.github.kibyte_crew.nook.data.database.ItemEntity
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import io.github.kibyte_crew.nook.data.sync.Fetched
import io.github.kibyte_crew.nook.data.sync.RemoteMedia
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod

sealed interface ExportScope {
    data object Everything : ExportScope

    data class Albums(val ids: Set<String>) : ExportScope
}

/** [password] is for this export only and is wiped when it ends. */
class ExportPlan(
    val scope: ExportScope,
    val includeOriginals: Boolean,
    val splitBytes: Long,
    val folder: Uri,
    val password: CharArray
)

sealed interface ExportState {
    data object Idle : ExportState

    data class Running(val done: Int, val total: Int) : ExportState

    data class Done(val items: Int, val files: Int) : ExportState

    data class Failed(val why: Why) : ExportState

    enum class Why { NOTHING, DOWNLOAD, WRITE, OTHER }
}

@Serializable
private data class AlbumFile(val path: String, val zip: String)

@Serializable
private data class AlbumList(val name: String, val files: List<AlbumFile>)

@Serializable
private data class Index(val app: String, val exportedAt: String, val albums: List<AlbumList>)

private class Entry(val item: ItemEntity, val path: String, val originalPath: String?)

/**
 * Writes the library to password-protected ZIPs in a folder the user picked. The ZIPs hold the
 * files as they are (no compression) in `YYYY/MM/`, with `albums.json` saying which album each
 * belongs to. The password lives only in memory, for this one run.
 */
@Singleton
class ExportRunner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: BackupDao,
    private val files: VaultFiles,
    private val remote: RemoteMedia,
    dispatchers: AppDispatchers,
    private val logger: Logger
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val _state = MutableStateFlow<ExportState>(ExportState.Idle)
    val state: StateFlow<ExportState> = _state.asStateFlow()
    private var job: Job? = null
    private val json = Json { prettyPrint = true }

    fun start(plan: ExportPlan): Boolean {
        if (_state.value is ExportState.Running) return false
        _state.value = ExportState.Running(0, 0)
        job = scope.launch {
            _state.value = try {
                export(plan)
            } catch (e: CancellationException) {
                _state.value = ExportState.Idle
                throw e
            } catch (e: IOException) {
                logger.w(TAG, "Export couldn't be written", e)
                ExportState.Failed(ExportState.Why.WRITE)
            } finally {
                plan.password.fill(' ')
            }
        }
        return true
    }

    fun cancel() {
        job?.cancel()
    }

    /** Clears a finished result so the screen starts over. */
    fun dismiss() {
        if (_state.value !is ExportState.Running) _state.value = ExportState.Idle
    }

    private suspend fun export(plan: ExportPlan): ExportState {
        val rows = when (val s = plan.scope) {
            ExportScope.Everything -> dao.exportAll()
            is ExportScope.Albums -> if (s.ids.isEmpty()) emptyList() else dao.exportInAlbums(s.ids.toList())
        }
        if (rows.isEmpty()) return ExportState.Failed(ExportState.Why.NOTHING)
        val entries = rows.map { entryFor(it, plan.includeOriginals) }
        val volumes = split(entries, plan.splitBytes)
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date())
        val names = volumes.indices.map { "$prefix-Export-$stamp-%02d.zip".format(it + 1) }
        val index = indexFor(volumes, names)
        val total = entries.size
        var done = 0
        _state.value = ExportState.Running(0, total)
        val tree = DocumentsContract.buildDocumentUriUsingTree(
            plan.folder,
            DocumentsContract.getTreeDocumentId(plan.folder)
        )
        val created = mutableListOf<Uri>()
        var failure: ExportState? = null
        try {
            for ((number, volume) in volumes.withIndex()) {
                val out = openVolume(tree, names[number], created)
                failure = writeVolume(out, plan, volume, index) {
                    done++
                    _state.value = ExportState.Running(done, total)
                }
                if (failure != null) break
            }
        } finally {
            // Nothing half-written is left behind, whether it failed, was stopped or was cancelled.
            if (failure != null || done < total) {
                created.forEach { runCatching { DocumentsContract.deleteDocument(context.contentResolver, it) } }
            }
        }
        failure?.let { return it }
        logger.i(TAG, "Exported $total items in ${volumes.size} files")
        return ExportState.Done(total, volumes.size)
    }

    private fun openVolume(tree: Uri, name: String, created: MutableList<Uri>): OutputStream {
        val target = DocumentsContract.createDocument(
            context.contentResolver,
            tree,
            "application/zip",
            name.removeSuffix(".zip")
        ) ?: throw IOException("Couldn't create the file")
        created += target
        return context.contentResolver.openOutputStream(target) ?: throw IOException("Couldn't open the file")
    }

    /** Null once written; otherwise why it couldn't be. */
    private suspend fun writeVolume(
        out: OutputStream,
        plan: ExportPlan,
        volume: List<Entry>,
        index: String,
        onItem: () -> Unit
    ): ExportState? {
        ZipOutputStream(out.buffered(), plan.password).use { zip ->
            addBytes(zip, "albums.json", index.toByteArray(), System.currentTimeMillis())
            for (entry in volume) {
                currentCoroutineContext().ensureActive()
                val item = entry.item
                val id = ItemId(item.id)
                val media = files.presentMedia(id, item.mediaExt)
                    ?: (remote.fetch(id) as? Fetched.Ready)?.file
                    ?: return ExportState.Failed(ExportState.Why.DOWNLOAD)
                addFile(zip, entry.path, media, item.capturedAt ?: item.importedAt)
                entry.originalPath?.let { path ->
                    val original = files.originalFile(id, item.originalExt.orEmpty()).takeIf { it.exists() }
                    if (original != null) addFile(zip, path, original, item.capturedAt ?: item.importedAt)
                }
                onItem()
            }
        }
        return null
    }

    private fun params(name: String, size: Long, modified: Long) = ZipParameters().apply {
        compressionMethod = CompressionMethod.STORE
        isEncryptFiles = true
        encryptionMethod = EncryptionMethod.AES
        aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
        fileNameInZip = name
        entrySize = size
        lastModifiedFileTime = modified
    }

    private fun addFile(zip: ZipOutputStream, name: String, file: File, modified: Long) {
        zip.putNextEntry(params(name, file.length(), modified))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }

    private fun addBytes(zip: ZipOutputStream, name: String, bytes: ByteArray, modified: Long) {
        zip.putNextEntry(params(name, bytes.size.toLong(), modified))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun entryFor(item: ItemEntity, withOriginals: Boolean): Entry {
        val taken = item.capturedAt ?: item.importedAt
        val date = Date(taken)
        val folder = SimpleDateFormat("yyyy/MM", Locale.ROOT).format(date)
        val base = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(date) + "_" + item.id.take(SHORT_ID)
        val original = item.originalExt?.takeIf { withOriginals }?.let { "$folder/${base}_original.$it" }
        return Entry(item, "$folder/$base.${item.mediaExt}", original)
    }

    /** In order, a new file whenever the next item wouldn't fit. An item is never split. */
    private fun split(entries: List<Entry>, limit: Long): List<List<Entry>> {
        val volumes = mutableListOf<MutableList<Entry>>()
        var size = 0L
        for (entry in entries) {
            val unit =
                entry.item.mediaSizeBytes + if (entry.originalPath != null) entry.item.originalSizeBytes ?: 0 else 0
            if (volumes.isEmpty() || size + unit > limit) {
                volumes += mutableListOf<Entry>()
                size = 0
            }
            volumes.last() += entry
            size += unit
        }
        return volumes
    }

    private suspend fun indexFor(volumes: List<List<Entry>>, names: List<String>): String {
        val zipOf = HashMap<String, Pair<String, String>>()
        volumes.forEachIndexed { n, v -> v.forEach { zipOf[it.item.id] = it.path to names[n] } }
        val albums = dao.exportLinks().groupBy({ it.albumName }, { it.itemId }).map { (name, ids) ->
            AlbumList(name, ids.mapNotNull { zipOf[it] }.map { (path, zip) -> AlbumFile(path, zip) })
        }.filter { it.files.isNotEmpty() }
        return json.encodeToString(Index.serializer(), Index(prefix, Date().toString(), albums))
    }

    private val prefix get() = if (context.packageName.endsWith(".clone")) "NookClone" else "Nook"

    private companion object {
        const val TAG = "NookExport"
        const val SHORT_ID = 8
    }
}
