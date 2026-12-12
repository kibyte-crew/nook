package io.github.kibyte_crew.nook.ui.settings

import io.github.kibyte_crew.nook.data.faces.ScanOutcome
import kotlin.test.assertEquals
import org.junit.Test

class FaceStatusTest {
    private fun status(
        enabled: Boolean = true,
        installed: Boolean = true,
        download: Float? = null,
        failed: Boolean = false,
        scanned: Int = 3,
        total: Int = 10,
        outcome: ScanOutcome? = null
    ) = faceStatus(enabled, installed, download, failed, scanned, total, outcome)

    @Test fun off() = assertEquals(FaceStatus.Off, status(enabled = false))

    @Test fun downloading() = assertEquals(FaceStatus.Downloading(45), status(installed = false, download = 0.45f))

    @Test fun `waiting to download`() = assertEquals(FaceStatus.Downloading(0), status(installed = false))

    @Test fun `download failed`() = assertEquals(FaceStatus.DownloadFailed, status(installed = false, failed = true))

    @Test fun scanning() = assertEquals(FaceStatus.Scanning(3, 10), status())

    @Test fun paused() = assertEquals(FaceStatus.Paused, status(outcome = ScanOutcome.PAUSED))

    @Test fun `waiting for Wi-Fi`() = assertEquals(FaceStatus.Waiting(7), status(outcome = ScanOutcome.WAITING))

    @Test fun ready() = assertEquals(FaceStatus.Ready(10), status(scanned = 10))

    @Test fun `finished stays finished`() =
        assertEquals(FaceStatus.Ready(10), status(scanned = 10, outcome = ScanOutcome.PAUSED))
}
