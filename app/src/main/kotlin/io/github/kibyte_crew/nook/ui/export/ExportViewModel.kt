package io.github.kibyte_crew.nook.ui.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.export.ExportPlan
import io.github.kibyte_crew.nook.data.export.ExportRunner
import io.github.kibyte_crew.nook.data.export.ExportScope
import io.github.kibyte_crew.nook.data.model.AlbumSummary
import io.github.kibyte_crew.nook.data.repository.AlbumRepository
import io.github.kibyte_crew.nook.data.repository.ItemRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** What the user has chosen so far. Never saved: the password least of all. */
data class ExportForm(
    val everything: Boolean = true,
    val albums: Set<String> = emptySet(),
    val originals: Boolean = false,
    val splitGb: Int = DEFAULT_SPLIT_GB,
    val password: String = "",
    val confirm: String = "",
    val folder: Uri? = null
) {
    val passwordOk get() = password.length >= MIN_PASSWORD
    val matches get() = password == confirm
    val ready get() = folder != null && passwordOk && matches && (everything || albums.isNotEmpty())
}

const val DEFAULT_SPLIT_GB = 4
const val MIN_PASSWORD = 8
val SPLIT_CHOICES_GB = listOf(1, 2, 4, 8)

@HiltViewModel
class ExportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val runner: ExportRunner,
    albumRepository: AlbumRepository,
    itemRepository: ItemRepository
) : ViewModel() {
    val state = runner.state

    val albums: StateFlow<List<AlbumSummary>> = albumRepository.observeSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val itemCount = itemRepository.observeActiveCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _form = MutableStateFlow(ExportForm())
    val form = _form.asStateFlow()

    fun edit(change: (ExportForm) -> ExportForm) = _form.update(change)

    fun start() {
        val form = _form.value
        val folder = form.folder ?: return
        if (!form.ready) return
        val scope = if (form.everything) ExportScope.Everything else ExportScope.Albums(form.albums)
        val plan = ExportPlan(scope, form.originals, form.splitGb * BYTES_PER_GB, folder, form.password.toCharArray())
        if (runner.start(plan)) {
            ContextCompat.startForegroundService(context, Intent(context, ExportService::class.java))
            // The password is not kept once the export has it.
            _form.update { it.copy(password = "", confirm = "") }
        }
    }

    fun cancel() = runner.cancel()

    fun finish() = runner.dismiss()

    private companion object {
        const val BYTES_PER_GB = 1_000_000_000L
    }
}
