package io.github.kibyte_crew.nook.data.security

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which vault is open: the real one, or the decoy the second PIN opens. Held in memory only;
 * nothing here says a decoy exists.
 */
@Singleton
class VaultSpace @Inject constructor() {
    private val _decoy = MutableStateFlow(false)
    val decoy: StateFlow<Boolean> = _decoy.asStateFlow()

    /** Called with each unlock. */
    fun enter(decoy: Boolean) {
        _decoy.value = decoy
    }
}
