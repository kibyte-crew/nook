package io.github.kibyte_crew.nook.data.security

import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.datastore.StoredLockout

/**
 * Lockout schedule and timing.
 *
 * Remaining time is the *longer* of the monotonic and wall-clock measurements, so setting the
 * clock forward does not skip a delay (elapsedRealtime still counts) and setting it backward does
 * not extend it past the window. After a reboot elapsedRealtime is meaningless, which is detected
 * by the boot count, and only the wall clock is used. Never wipes data automatically.
 */
object LockoutPolicy {
    const val FREE_ATTEMPTS = 4

    /** Delay imposed after the [failedAttempts]-th consecutive wrong PIN. */
    fun delayAfterFailures(failedAttempts: Int): Long = when {
        failedAttempts <= FREE_ATTEMPTS -> 0L
        failedAttempts == 5 -> 30_000L
        failedAttempts == 6 -> 60_000L
        failedAttempts == 7 -> 5 * 60_000L
        failedAttempts == 8 -> 15 * 60_000L
        else -> 60 * 60_000L
    }

    fun start(durationMs: Long, clock: Clock): StoredLockout = StoredLockout(
        durationMs = durationMs,
        startedRealtime = clock.elapsedRealtime(),
        startedWallClock = clock.nowMillis(),
        bootCount = clock.bootCount()
    )

    fun remainingMs(lockout: StoredLockout?, clock: Clock): Long {
        if (lockout == null || lockout.durationMs <= 0) return 0
        val wallElapsed = clock.nowMillis() - lockout.startedWallClock
        val wallRemaining = lockout.durationMs - wallElapsed
        val sameBoot = lockout.bootCount == clock.bootCount() && clock.elapsedRealtime() >= lockout.startedRealtime
        val remaining = if (sameBoot) {
            val realtimeRemaining = lockout.durationMs - (clock.elapsedRealtime() - lockout.startedRealtime)
            maxOf(realtimeRemaining, wallRemaining)
        } else {
            wallRemaining
        }
        return remaining.coerceIn(0, lockout.durationMs)
    }
}
