package io.github.kibyte_crew.nook.ui.viewer

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.model.ItemId
import io.github.kibyte_crew.nook.data.security.VaultSpace
import javax.inject.Inject
import javax.inject.Singleton

/** Where each video was left. The other vault's are kept in memory only, so nothing stored reveals it. */
@Singleton
class ResumePositions @Inject constructor(@ApplicationContext context: Context, private val space: VaultSpace) {
    private val stored = context.getSharedPreferences("resume", Context.MODE_PRIVATE)
    private val unstored = mutableMapOf<String, Long>()

    fun get(id: ItemId): Long = if (space.decoy.value) unstored[id.value] ?: 0L else stored.getLong(id.value, 0L)

    fun save(id: ItemId, position: Long, duration: Long) {
        // Nothing known yet about a video that never got going.
        if (duration <= 0) return
        val keep = resumeAt(position, duration)
        when {
            space.decoy.value -> unstored[id.value] = keep
            keep == 0L -> stored.edit().remove(id.value).apply()
            else -> {
                val edit = stored.edit()
                if (stored.all.size >= MOST) edit.clear()
                edit.putLong(id.value, keep).apply()
            }
        }
    }

    private companion object {
        const val MOST = 200
    }
}

/** Where to start next time: from the beginning if it had barely begun or was about done. */
internal fun resumeAt(position: Long, duration: Long): Long =
    if (position < EDGE_MS || position > duration - EDGE_MS) 0L else position

private const val EDGE_MS = 5_000L
