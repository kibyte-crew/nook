package io.github.kibyte_crew.nook.data.security

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Which vault is open (the real one, or the decoy the second PIN opens) and which locked albums
 * have been opened. Held in memory only; nothing here says a decoy exists.
 */
@Singleton
class VaultSpace @Inject constructor() {
    private val _decoy = MutableStateFlow(false)
    val decoy: StateFlow<Boolean> = _decoy.asStateFlow()

    private val _openAlbums = MutableStateFlow<Set<String>>(emptySet())
    val openAlbums: StateFlow<Set<String>> = _openAlbums.asStateFlow()

    /** Called with each unlock. */
    fun enter(decoy: Boolean) {
        closeAlbums()
        _decoy.value = decoy
    }

    fun openAlbum(id: String) = _openAlbums.update { it + id }

    fun closeAlbums() {
        _openAlbums.value = emptySet()
    }
}
