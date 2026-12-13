package io.github.kibyte_crew.nook.lend

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.repository.LendRepository
import io.github.kibyte_crew.nook.data.repository.LentState
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/** How long until copies still out are due, or null if none are or they are overdue. */
internal fun waitAgain(state: LentState?, now: Long): Long? =
    state?.let { it.expiresAtMillis - now }?.takeIf { it > 0 }

private const val FULL_BAR_MS = 600_000L
private const val REDRAW_MS = 30_000L
internal const val BAR_MAX = 1000

/** The bar drains over the last ten minutes; extended time holds it full until then. */
internal fun barLevel(left: Long): Int = (left * BAR_MAX / FULL_BAR_MS).toInt().coerceIn(0, BAR_MAX)

/** Wakes often enough to move the bar, and no later than the removal. */
internal fun nextWake(left: Long): Long = left.coerceIn(0, REDRAW_MS)

/** Takes lent copies back when their time is up, whether or not Nook is open. */
@HiltWorker
class LendRemovalWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val lending: LendRepository,
    private val settings: SettingsRepository,
    private val clock: Clock
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        lending.removeExpired()
        val state = lending.state.value ?: return Result.success()
        // Early by the wall clock, which can be moved: wait out the rest. Replaces this run.
        val wait = waitAgain(state, clock.nowMillis())
        if (wait != null) {
            val accent = settings.settings.first().accent
            LendNotification.show(applicationContext, state, accent, clock.nowMillis(), redrawOnly = true)
            schedule(applicationContext, wait)
        }
        // Past its time and still there means the phone wouldn't delete it just now.
        return if (wait == null) Result.retry() else Result.success()
    }

    companion object {
        private const val NAME = "lend-removal"

        fun schedule(context: Context, delayMs: Long) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                NAME,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<LendRemovalWorker>()
                    .setInitialDelay(nextWake(delayMs), TimeUnit.MILLISECONDS)
                    .build()
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }
    }
}
