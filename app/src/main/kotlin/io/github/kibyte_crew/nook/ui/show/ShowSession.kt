package io.github.kibyte_crew.nook.ui.show

import io.github.kibyte_crew.nook.data.model.ItemId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The photos being shown to someone, in order, and whether to ask Android to pin the screen. */
data class Showing(val ids: List<ItemId>, val pin: Boolean)

/** Held in memory only, so it can't outlive the process. The root ends it when Nook locks. */
@Singleton
class ShowSession @Inject constructor() {
    private val mutable = MutableStateFlow<Showing?>(null)
    val showing = mutable.asStateFlow()

    fun start(ids: List<ItemId>, pin: Boolean) {
        if (ids.isNotEmpty()) mutable.value = Showing(ids, pin)
    }

    fun end() {
        mutable.value = null
    }
}
