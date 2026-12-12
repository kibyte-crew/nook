package io.github.kibyte_crew.nook.processing

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import kotlin.test.assertEquals
import org.junit.Test

class FaceScanPolicyTest {
    private fun running() = WorkInfo.State.RUNNING to 0
    private fun queued() = WorkInfo.State.BLOCKED to 0
    private fun retrying() = WorkInfo.State.ENQUEUED to 2

    @Test fun `starts when nothing is there`() =
        assertEquals(ExistingWorkPolicy.APPEND_OR_REPLACE, faceScanPolicy(emptyList()))

    @Test fun `one more may follow a running one`() =
        assertEquals(ExistingWorkPolicy.APPEND_OR_REPLACE, faceScanPolicy(listOf(running())))

    @Test fun `but not a second one`() = assertEquals(null, faceScanPolicy(listOf(running(), queued())))

    @Test fun `a run waiting to retry is replaced`() =
        assertEquals(ExistingWorkPolicy.REPLACE, faceScanPolicy(listOf(retrying())))
}
