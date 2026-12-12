package io.github.kibyte_crew.nook.ui.settings

import io.github.kibyte_crew.nook.data.faces.ScanOutcome
import kotlin.math.roundToInt

/** What the line under the face recognition switch says. */
sealed interface FaceStatus {
    data object Off : FaceStatus

    data class Downloading(val percent: Int) : FaceStatus

    data object DownloadFailed : FaceStatus

    data class Scanning(val done: Int, val total: Int) : FaceStatus

    data object Paused : FaceStatus

    data class Waiting(val left: Int) : FaceStatus

    data class Ready(val total: Int) : FaceStatus
}

private const val PERCENT = 100

fun faceStatus(
    enabled: Boolean,
    installed: Boolean,
    download: Float?,
    failed: Boolean,
    scanned: Int,
    total: Int,
    outcome: ScanOutcome?
): FaceStatus = when {
    !enabled -> FaceStatus.Off
    download != null -> FaceStatus.Downloading((download * PERCENT).roundToInt())
    failed -> FaceStatus.DownloadFailed
    !installed -> FaceStatus.Downloading(0)
    scanned >= total -> FaceStatus.Ready(total)
    outcome == ScanOutcome.PAUSED -> FaceStatus.Paused
    outcome == ScanOutcome.WAITING -> FaceStatus.Waiting(total - scanned)
    else -> FaceStatus.Scanning(scanned, total)
}
