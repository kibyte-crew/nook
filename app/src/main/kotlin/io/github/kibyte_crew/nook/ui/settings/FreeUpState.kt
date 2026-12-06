package io.github.kibyte_crew.nook.ui.settings

import io.github.kibyte_crew.nook.data.sync.Freed

sealed interface FreeUpState {
    data object Idle : FreeUpState

    data object Working : FreeUpState

    data class Done(val bytes: Long) : FreeUpState

    data class Failed(val why: Freed.Why) : FreeUpState
}
