package io.github.kibyte_crew.nook.data.repository

import io.github.kibyte_crew.nook.data.datastore.AlbumSort
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.model.AlbumId
import io.github.kibyte_crew.nook.data.security.VaultSpace
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The order chosen for each album. A decoy album's is only held in memory: nothing stored may reveal it. */
@Singleton
class AlbumSortRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val space: VaultSpace
) {
    private val decoyChoices = MutableStateFlow<Map<String, AlbumSort>>(emptyMap())

    fun observe(id: AlbumId): Flow<AlbumSort> = if (space.decoy.value) {
        decoyChoices.map { it[id.value] ?: AlbumSort.NEWEST }.distinctUntilChanged()
    } else {
        settings.albumSort(id.value)
    }

    suspend fun set(id: AlbumId, sort: AlbumSort) {
        if (space.decoy.value) {
            decoyChoices.update { it + (id.value to sort) }
        } else {
            settings.setAlbumSort(id.value, sort)
        }
    }
}
