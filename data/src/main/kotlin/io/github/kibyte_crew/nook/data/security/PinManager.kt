package io.github.kibyte_crew.nook.data.security

import android.util.Base64
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.datastore.LockStateStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface PinCheck {
    data object Correct : PinCheck

    /** Wrong PIN; [lockoutMs] is the delay now imposed (0 while free attempts remain). */
    data class Wrong(val failedAttempts: Int, val lockoutMs: Long) : PinCheck

    data class LockedOut(val remainingMs: Long) : PinCheck

    /** Keystore key invalidated; only "Forgot PIN" can recover (06-security). */
    data object KeyUnavailable : PinCheck
}

/** Byte-array encoding seam so the manager is testable on the JVM without android.util.Base64. */
interface Base64Codec {
    fun encode(bytes: ByteArray): String

    fun decode(text: String): ByteArray
}

object AndroidBase64 : Base64Codec {
    override fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    override fun decode(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)
}

class PinManager(
    private val store: LockStateStore,
    private val hasher: PinHasher,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val base64: Base64Codec = AndroidBase64
) {
    private val mutex = Mutex()

    val isPinSet: Flow<Boolean> = store.state.map { it.isPinSet }.distinctUntilChanged()

    suspend fun setPin(pin: String) {
        val record = withContext(dispatchers.default) { hasher.create(pin) }
        mutex.withLock {
            store.update {
                it.copy(
                    pinSalt = base64.encode(record.salt),
                    pinIterations = record.iterations,
                    pinMac = base64.encode(record.mac),
                    failedAttempts = 0,
                    lockout = null
                )
            }
        }
    }

    suspend fun lockoutRemainingMs(): Long = LockoutPolicy.remainingMs(store.current().lockout, clock)

    suspend fun failedAttempts(): Int = store.current().failedAttempts

    suspend fun verify(pin: String): PinCheck = mutex.withLock {
        val state = store.current()
        check(state.isPinSet) { "No PIN set" }
        val remaining = LockoutPolicy.remainingMs(state.lockout, clock)
        if (remaining > 0) return@withLock PinCheck.LockedOut(remaining)

        val record = PinRecord(base64.decode(state.pinSalt!!), state.pinIterations, base64.decode(state.pinMac!!))
        val correct = try {
            withContext(dispatchers.default) { hasher.verify(pin, record) }
        } catch (_: PinKeyUnavailableException) {
            return@withLock PinCheck.KeyUnavailable
        }
        if (correct) {
            store.update { it.copy(failedAttempts = 0, lockout = null) }
            PinCheck.Correct
        } else {
            val failures = state.failedAttempts + 1
            val delay = LockoutPolicy.delayAfterFailures(failures)
            store.update {
                it.copy(
                    failedAttempts = failures,
                    lockout = if (delay > 0) LockoutPolicy.start(delay, clock) else null
                )
            }
            PinCheck.Wrong(failures, delay)
        }
    }
}
