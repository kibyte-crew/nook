package io.github.kibyte_crew.nook.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The quality level picked for particular items, kept until they have been compressed. On disk,
 * because compression replaces the file for good: a restart must not fall back to another level.
 */
@Singleton
class RequestedLevels @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.getSharedPreferences("compression_levels", Context.MODE_PRIVATE)

    /** Writes before returning; call off the main thread. */
    fun put(ids: List<String>, level: CompressionLevel) {
        val editor = store.edit()
        ids.forEach { editor.putString(it, level.name) }
        editor.commit()
    }

    fun get(id: String): CompressionLevel? =
        store.getString(id, null)?.let { name -> CompressionLevel.entries.firstOrNull { it.name == name } }

    fun remove(id: String) = store.edit().remove(id).apply()
}
