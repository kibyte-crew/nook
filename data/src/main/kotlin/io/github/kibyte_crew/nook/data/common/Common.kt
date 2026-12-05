package io.github.kibyte_crew.nook.data.common

import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

interface AppDispatchers {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}

object DefaultAppDispatchers : AppDispatchers {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
    override val main: CoroutineDispatcher = Dispatchers.Main
}

/** Testable time source. */
interface Clock {
    /** Wall clock, epoch milliseconds. */
    fun nowMillis(): Long

    /** Monotonic time since boot, milliseconds. Resets on reboot. */
    fun elapsedRealtime(): Long

    /** Changes on every reboot, so stored [elapsedRealtime] values can be recognised as stale. */
    fun bootCount(): Int
}

class SystemClockSource(private val contentResolver: android.content.ContentResolver) : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()

    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()

    override fun bootCount(): Int = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)
}

/**
 * Logging facade. Never pass file names, paths, locations, tokens or item metadata.
 * Debug and info logs are dropped unless [verbose] is set (debug builds only), and R8 strips
 * android.util.Log.d/i calls from release builds as a second line of defence.
 */
interface Logger {
    fun d(tag: String, message: String)

    fun i(tag: String, message: String)

    fun w(tag: String, message: String, throwable: Throwable? = null)

    fun e(tag: String, message: String, throwable: Throwable? = null)
}

class AndroidLogger(private val verbose: Boolean) : Logger {
    override fun d(tag: String, message: String) {
        if (verbose) Log.d(tag, message)
    }

    override fun i(tag: String, message: String) {
        if (verbose) Log.i(tag, message)
    }

    // Only the exception class is logged: messages can contain paths.
    override fun w(tag: String, message: String, throwable: Throwable?) {
        Log.w(tag, throwable?.let { "$message (${it.javaClass.simpleName})" } ?: message)
    }

    override fun e(tag: String, message: String, throwable: Throwable?) {
        Log.e(tag, throwable?.let { "$message (${it.javaClass.simpleName})" } ?: message)
    }
}

/** Build-time configuration supplied by :app (flavor-specific values flow through here). */
data class AppConfig(
    val versionName: String,
    val isDebug: Boolean,
    val googleWebClientId: String,
    val githubRepo: String
)

/** Typed success/error result (02-architecture.md "Error Model"). */
sealed interface Outcome<out T, out E> {
    data class Success<T>(val value: T) : Outcome<T, Nothing>

    data class Failure<E>(val error: E) : Outcome<Nothing, E>
}
