package io.github.kibyte_crew.nook.data.repository

import io.github.kibyte_crew.nook.data.datastore.GalleryView
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * How the Photos page is sorted and filtered, shared with the viewer. The default comes from
 * Settings; a choice made on the page lasts until Nook's process ends.
 */
@Singleton
class GalleryViewRepository @Inject constructor(settings: SettingsRepository) {
    private val chosen = MutableStateFlow<GalleryView?>(null)

    val defaultView: Flow<GalleryView> = settings.settings.map { GalleryView(sort = it.defaultSort) }
        .distinctUntilChanged()

    val view: Flow<GalleryView> = combine(chosen, defaultView) { choice, default -> choice ?: default }
        .distinctUntilChanged()

    fun choose(view: GalleryView) {
        chosen.value = view
    }

    fun reset() {
        chosen.value = null
    }
}
