package io.github.kibyte_crew.nook.ui.settings

sealed interface UpdateState {
    data object Idle : UpdateState

    data object Checking : UpdateState

    data object UpToDate : UpdateState

    data object Failed : UpdateState

    data class Available(val version: String, val page: String) : UpdateState
}
