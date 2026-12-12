package io.github.kibyte_crew.nook.data.drive

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** A file in Nook's folder. */
@Serializable
data class DriveFile(val id: String, val md5Checksum: String? = null, val name: String = "", val size: String? = null)

@Serializable
private data class DriveFileList(val files: List<DriveFile> = emptyList(), val nextPageToken: String? = null)

/** How far an upload has got. */
sealed interface UploadProgress {
    data class Partial(val received: Long) : UploadProgress

    data class Complete(val file: DriveFile) : UploadProgress
}

/** Why Drive refused. Not being able to reach it at all is a plain [IOException]. */
class DriveRefusal(val reason: Reason, val code: Int) : Exception("Drive answered $code") {
    enum class Reason { UNAUTHORIZED, FULL, FORBIDDEN, BUSY, SESSION_GONE, REJECTED }
}

/** Finding, uploading and deleting files, with resumable uploads. Session addresses are never logged. */
@Singleton
class DriveFiles @Inject constructor(private val dispatchers: AppDispatchers) : SnapshotDrive {
    private val http = OkHttpClient.Builder()
        // 308 means "send more" here, not "look elsewhere".
        .followRedirects(false)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    /** Unlike uploads, a download may be sent elsewhere to be fetched. */
    private val downloads = http.newBuilder().followRedirects(true).build()

    /** [name] is one Nook made up from an id, so it needs no escaping. */
    suspend fun find(token: String, name: String): DriveFile? {
        val url = FILES.toHttpUrl().newBuilder()
            .addQueryParameter("spaces", DriveLayout.SPACE)
            .addQueryParameter("q", "name = '$name' and trashed = false")
            .addQueryParameter("fields", "files(id,md5Checksum)")
            .build()
        return call(token, Request.Builder().url(url)) { response ->
            json.decodeFromString<DriveFileList>(response.body.string()).files.firstOrNull()
        }
    }

    /**
     * The database copies, newest first. Found by their own tag: Drive's "name contains" matches the
     * start of any word, which a random id can satisfy. The name is checked as well, because what
     * this returns may be deleted.
     */
    override suspend fun snapshots(token: String): List<DriveFile> {
        val tag = "key='${DriveLayout.Props.ROLE}' and value='${DriveLayout.ROLE_SNAPSHOT}'"
        val url = FILES.toHttpUrl().newBuilder()
            .addQueryParameter("spaces", DriveLayout.SPACE)
            .addQueryParameter("q", "appProperties has { $tag } and trashed = false")
            .addQueryParameter("orderBy", "name desc")
            .addQueryParameter("pageSize", PAGE_SIZE)
            .addQueryParameter("fields", "files(id,name)")
            .build()
        return call(token, Request.Builder().url(url)) { response ->
            json.decodeFromString<DriveFileList>(response.body.string()).files
                .filter { it.name.startsWith(DriveLayout.SNAPSHOT_PREFIX) }
        }
    }

    /** Everything in Nook's folder. */
    suspend fun listAll(token: String): List<DriveFile> {
        val all = mutableListOf<DriveFile>()
        var page: String? = null
        do {
            val url = FILES.toHttpUrl().newBuilder()
                .addQueryParameter("spaces", DriveLayout.SPACE)
                .addQueryParameter("q", "trashed = false")
                .addQueryParameter("pageSize", ALL_PAGE_SIZE)
                .addQueryParameter("fields", "nextPageToken,files(id,name,md5Checksum,size)")
            page?.let { url.addQueryParameter("pageToken", it) }
            val found = call(token, Request.Builder().url(url.build())) {
                json.decodeFromString<DriveFileList>(it.body.string())
            }
            all += found.files
            page = found.nextPageToken
        } while (page != null)
        return all
    }

    /** Writes a file's content to [target]. [onBytes] is told how much has arrived. */
    suspend fun download(token: String, id: String, target: File, onBytes: (Long) -> Unit = {}) {
        val url = FILES.toHttpUrl().newBuilder().addPathSegment(id).addQueryParameter("alt", "media").build()
        val context = currentCoroutineContext()
        call(token, Request.Builder().url(url), client = downloads) { response ->
            response.body.byteStream().use { input ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    var total = 0L
                    var read = input.read(buffer)
                    while (read >= 0) {
                        context.ensureActive()
                        out.write(buffer, 0, read)
                        total += read
                        onBytes(total)
                        read = input.read(buffer)
                    }
                }
            }
        }
    }

    /** For small files only: the whole content is held in memory. */
    suspend fun read(token: String, id: String): String {
        val url = FILES.toHttpUrl().newBuilder().addPathSegment(id).addQueryParameter("alt", "media").build()
        return call(token, Request.Builder().url(url)) { it.body.string() }
    }

    /**
     * Uploads a small file in one go, starting over if interrupted, and checks it against [md5].
     * Returns its id.
     */
    override suspend fun upload(
        token: String,
        name: String,
        mime: String,
        file: File,
        md5: String,
        props: Map<String, String>
    ): String {
        val total = file.length()
        val session = startUpload(token, name, mime, total, props)
        var progress: UploadProgress = UploadProgress.Partial(0)
        while (progress is UploadProgress.Partial) progress = send(token, session, file, progress.received, total)
        val uploaded = (progress as UploadProgress.Complete).file
        if (!uploaded.md5Checksum.equals(md5, ignoreCase = true)) {
            delete(token, uploaded.id)
            throw DriveRefusal(DriveRefusal.Reason.REJECTED, 0)
        }
        return uploaded.id
    }

    /** Returns the address the file's bytes are then sent to. */
    suspend fun startUpload(token: String, name: String, mime: String, size: Long, props: Map<String, String>): String {
        val url = UPLOAD.toHttpUrl().newBuilder()
            .addQueryParameter("uploadType", "resumable")
            .addQueryParameter("fields", "id,md5Checksum")
            .build()
        val metadata = JsonObject(
            mapOf(
                "name" to JsonPrimitive(name),
                "parents" to JsonArray(listOf(JsonPrimitive(DriveLayout.SPACE))),
                "appProperties" to JsonObject(props.mapValues { JsonPrimitive(it.value) })
            )
        )
        val request = Request.Builder()
            .url(url)
            .header("X-Upload-Content-Type", mime)
            .header("X-Upload-Content-Length", size.toString())
            .post(metadata.toString().toRequestBody(JSON_TYPE.toMediaType()))
        return call(token, request) {
            it.header("Location") ?: throw DriveRefusal(DriveRefusal.Reason.REJECTED, it.code)
        }
    }

    /** Asks how much of an upload arrived. */
    suspend fun progress(token: String, session: String, total: Long): UploadProgress {
        val request = Request.Builder()
            .url(session)
            .header("Content-Range", "bytes */$total")
            .put(ByteArray(0).toRequestBody(null))
        return call(token, request, resumable = true, read = ::progressOf)
    }

    /** Sends the next piece of [file], starting at [from]. */
    suspend fun send(token: String, session: String, file: File, from: Long, total: Long): UploadProgress {
        val piece = withContext(dispatchers.io) {
            RandomAccessFile(file, "r").use { source ->
                val bytes = ByteArray(minOf(CHUNK_BYTES, total - from).toInt())
                source.seek(from)
                source.readFully(bytes)
                bytes
            }
        }
        val request = Request.Builder()
            .url(session)
            .header("Content-Range", "bytes $from-${from + piece.size - 1}/$total")
            .put(piece.toRequestBody(null))
        return call(token, request, resumable = true, read = ::progressOf)
    }

    override suspend fun delete(token: String, id: String) {
        val url: HttpUrl = FILES.toHttpUrl().newBuilder().addPathSegment(id).build()
        call(token, Request.Builder().url(url).delete(), gone = true) {}
    }

    private fun progressOf(response: Response): UploadProgress = if (response.code == RESUME) {
        // "bytes=0-N"; no header means nothing has arrived.
        val last = response.header("Range")?.substringAfterLast('-')?.toLongOrNull()
        UploadProgress.Partial(if (last == null) 0 else last + 1)
    } else {
        UploadProgress.Complete(json.decodeFromString<DriveFile>(response.body.string()))
    }

    /** [resumable] accepts 308 and treats a missing session as such; [gone] accepts an absent file. */
    private suspend fun <T> call(
        token: String,
        request: Request.Builder,
        resumable: Boolean = false,
        gone: Boolean = false,
        client: OkHttpClient = http,
        read: (Response) -> T
    ): T = withContext(dispatchers.io) {
        client.newCall(request.header("Authorization", "Bearer $token").build()).execute().use { response ->
            val accepted = response.isSuccessful ||
                (resumable && response.code == RESUME) ||
                (gone && response.code == NOT_FOUND)
            if (!accepted) throw refusal(response, resumable)
            read(response)
        }
    }

    private fun refusal(response: Response, resumable: Boolean): DriveRefusal {
        val code = response.code
        val detail = response.body.string()
        val reason = when {
            code == UNAUTHORIZED -> DriveRefusal.Reason.UNAUTHORIZED
            code == FORBIDDEN && "storageQuotaExceeded" in detail -> DriveRefusal.Reason.FULL
            code == FORBIDDEN && "ateLimitExceeded" in detail -> DriveRefusal.Reason.BUSY
            code == FORBIDDEN -> DriveRefusal.Reason.FORBIDDEN
            code == TOO_MANY || code >= SERVER_ERROR -> DriveRefusal.Reason.BUSY
            resumable && (code == NOT_FOUND || code == EXPIRED) -> DriveRefusal.Reason.SESSION_GONE
            else -> DriveRefusal.Reason.REJECTED
        }
        return DriveRefusal(reason, code)
    }

    private companion object {
        const val FILES = "https://www.googleapis.com/drive/v3/files"
        const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
        const val JSON_TYPE = "application/json; charset=UTF-8"

        /** A multiple of 256 KB, as Drive requires. */
        const val CHUNK_BYTES = 8L * 1024 * 1024
        const val TIMEOUT_SECONDS = 60L
        const val RESUME = 308
        const val ALL_PAGE_SIZE = "1000"
        const val BUFFER_BYTES = 64 * 1024
        const val PAGE_SIZE = "100"
        const val UNAUTHORIZED = 401
        const val FORBIDDEN = 403
        const val NOT_FOUND = 404
        const val EXPIRED = 410
        const val TOO_MANY = 429
        const val SERVER_ERROR = 500
    }
}
