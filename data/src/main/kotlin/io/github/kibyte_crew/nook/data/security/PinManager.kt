package io.github.kibyte_crew.nook.data.security

import android.util.Base64
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.datastore.LockState
import io.github.kibyte_crew.nook.data.datastore.LockStateStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface PinCheck {
    data object Correct : PinCheck

    /** The second PIN, which opens the decoy vault. */
    data object Decoy : PinCheck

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

    val isDecoySet: Flow<Boolean> = store.state.map { it.isDecoySet }.distinctUntilChanged()

    /** False, and nothing changes, if it is the same as the second PIN. */
    suspend fun setPin(pin: String): Boolean {
        if (matches(pin, store.current().decoyRecord())) return false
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
        return true
    }

    /** The second PIN. False, and nothing changes, if it is the same as the first. */
    suspend fun setDecoyPin(pin: String): Boolean {
        if (matches(pin, store.current().pinRecord())) return false
        val record = withContext(dispatchers.default) { hasher.create(pin) }
        mutex.withLock {
            store.update {
                it.copy(
                    decoySalt = base64.encode(record.salt),
                    decoyIterations = record.iterations,
                    decoyMac = base64.encode(record.mac)
                )
            }
        }
        return true
    }

    suspend fun clearDecoyPin() {
        mutex.withLock { store.update { it.copy(decoySalt = null, decoyIterations = 0, decoyMac = null) } }
    }

    private fun LockState.pinRecord(): PinRecord? =
        if (isPinSet) PinRecord(base64.decode(pinSalt!!), pinIterations, base64.decode(pinMac!!)) else null

    private fun LockState.decoyRecord(): PinRecord? =
        if (isDecoySet) PinRecord(base64.decode(decoySalt!!), decoyIterations, base64.decode(decoyMac!!)) else null

    private suspend fun matches(pin: String, record: PinRecord?): Boolean = record != null &&
        withContext(dispatchers.default) {
            try {
                hasher.verify(pin, record)
            } catch (_: PinKeyUnavailableException) {
                false
            }
        }

    /** Removes the PIN along with its failed attempts. */
    suspend fun clearPin() = mutex.withLock { store.clear() }

    suspend fun lockoutRemainingMs(): Long = LockoutPolicy.remainingMs(store.current().lockout, clock)

    suspend fun failedAttempts(): Int = store.current().failedAttempts

    suspend fun verify(pin: String): PinCheck = mutex.withLock {
        val state = store.current()
        check(state.isPinSet) { "No PIN set" }
        val remaining = LockoutPolicy.remainingMs(state.lockout, clock)
        if (remaining > 0) return@withLock PinCheck.LockedOut(remaining)

        var decoy = false
        val correct = try {
            withContext(dispatchers.default) {
                val first = hasher.verify(pin, state.pinRecord()!!)
                // Checked either way, so both PINs take as long.
                decoy = state.decoyRecord()?.let { hasher.verify(pin, it) } == true
                first
            }
        } catch (_: PinKeyUnavailableException) {
            return@withLock PinCheck.KeyUnavailable
        }
        if (correct || decoy) {
            store.update { it.copy(failedAttempts = 0, lockout = null) }
            if (correct) PinCheck.Correct else PinCheck.Decoy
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
