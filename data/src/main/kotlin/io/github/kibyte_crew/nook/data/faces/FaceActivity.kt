package io.github.kibyte_crew.nook.data.faces

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What face recognition is doing in this process; nothing here is kept. */
data class FaceWork(
    /** 0 to 1 while the models are coming down. */
    val download: Float? = null,
    val downloadFailure: DownloadResult? = null,
    /** How the last scan ended. */
    val outcome: ScanOutcome? = null
)

@Singleton
class FaceActivity @Inject constructor() {
    private val _work = MutableStateFlow(FaceWork())
    val work: StateFlow<FaceWork> = _work.asStateFlow()

    fun downloading(progress: Float) = _work.update { it.copy(download = progress, downloadFailure = null) }

    fun downloaded(result: DownloadResult) =
        _work.update { it.copy(download = null, downloadFailure = result.takeIf { r -> r != DownloadResult.OK }) }

    fun scanned(outcome: ScanOutcome?) = _work.update { it.copy(outcome = outcome) }

    fun reset() {
        _work.value = FaceWork()
    }
}
