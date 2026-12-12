package io.github.kibyte_crew.nook.data.stats

import kotlin.test.assertEquals
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PacedTest {
    @Test fun `a burst of changes is worked out once at the start and once at the end`() = runTest {
        val burst = flow {
            for (n in 1..20) {
                emit(n)
                delay(10)
            }
        }
        assertEquals(listOf(1, 20), burst.paced(1_000).toList())
    }
}
