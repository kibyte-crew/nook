package io.github.kibyte_crew.nook.data.repository

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import io.github.kibyte_crew.nook.data.model.ItemKind
import java.io.InputStream

/** One thing to import. Abstracted from content URIs so the pipeline is unit-testable. */
interface ImportSource {
    val displayName: String
    val mime: String?
    val sizeBytes: Long?
    val uriString: String?

    /** Whether Nook may later try to delete the phone original. */
    val sourceDeletable: Boolean

    fun open(): InputStream

    val kind: ItemKind?
        get() = when {
            mime?.startsWith("image/") == true -> ItemKind.PHOTO
            mime?.startsWith("video/") == true -> ItemKind.VIDEO
            else -> null
        }

    val extension: String
        get() {
            val fromName = displayName.substringAfterLast('.', "").lowercase()
            if (fromName.isNotEmpty() && fromName.length <= MAX_EXT && fromName.all { it.isLetterOrDigit() }) {
                return fromName
            }
            return mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
                ?: if (kind == ItemKind.VIDEO) "mp4" else "jpg"
        }

    private companion object {
        const val MAX_EXT = 5
    }
}

/** A content:// URI from the photo picker or a share intent. */
class ContentUriSource private constructor(
    private val resolver: ContentResolver,
    private val uri: Uri,
    override val displayName: String,
    override val mime: String?,
    override val sizeBytes: Long?,
    override val sourceDeletable: Boolean
) : ImportSource {
    override val uriString: String = uri.toString()

    override fun open(): InputStream =
        resolver.openInputStream(uri) ?: throw java.io.FileNotFoundException("Cannot open source")

    companion object {
        private const val MEDIA_AUTHORITY = "media"
        private const val MEDIA_DOCUMENTS_AUTHORITY = "com.android.providers.media.documents"

        fun from(context: Context, uri: Uri, takePersistablePermission: Boolean): ContentUriSource {
            val resolver = context.contentResolver
            if (takePersistablePermission) {
                // Keep access for the delete-originals flow when the picker allows it.
                runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            var name: String? = null
            var size: Long? = null
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { c ->
                        if (c.moveToFirst()) {
                            val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val s = c.getColumnIndex(OpenableColumns.SIZE)
                            if (n >= 0 && !c.isNull(n)) name = c.getString(n)
                            if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
                        }
                    }
            }
            return ContentUriSource(
                resolver = resolver,
                uri = uri,
                displayName = name ?: "item",
                mime = runCatching { resolver.getType(uri) }.getOrNull(),
                sizeBytes = size,
                sourceDeletable = isDeletable(context, uri)
            )
        }

        private fun isDeletable(context: Context, uri: Uri): Boolean = when {
            uri.scheme != ContentResolver.SCHEME_CONTENT -> false
            // MediaStore and photo-picker URIs (content://media/...). Picker URIs are resolved to
            // MediaStore URIs at delete time.
            uri.authority == MEDIA_AUTHORITY -> true
            uri.authority == MEDIA_DOCUMENTS_AUTHORITY -> true
            DocumentsContract.isDocumentUri(context, uri) ->
                runCatching { MediaStore.getMediaUri(context, uri) != null }.getOrDefault(false)
            // Third-party FileProviders (WhatsApp, download managers): never offer deletion.
            else -> false
        }
    }
}
