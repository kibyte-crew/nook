package io.github.kibyte_crew.nook.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Keyed MAC whose key never leaves secure hardware in production. */
fun interface MacProvider {
    fun mac(data: ByteArray): ByteArray
}

/** Raised when the Keystore key is gone or invalidated; the PIN can then only be reset. */
class PinKeyUnavailableException(cause: Throwable) : Exception("PIN key unavailable", cause)

data class PinRecord(val salt: ByteArray, val iterations: Int, val mac: ByteArray) {
    override fun equals(other: Any?): Boolean = other is PinRecord &&
        salt.contentEquals(other.salt) &&
        iterations == other.iterations &&
        mac.contentEquals(other.mac)

    override fun hashCode(): Int = (salt.contentHashCode() * 31 + iterations) * 31 + mac.contentHashCode()
}

/**
 * PIN verifier: PBKDF2-HMAC-SHA256 (16-byte salt,
 * iterations calibrated to ~250 ms, 100k–500k), then HMAC-SHA256 with a Keystore key, compared in
 * constant time. Only salt, iteration count and the final MAC are stored.
 */
class PinHasher(
    private val macProvider: MacProvider,
    private val random: SecureRandom = SecureRandom(),
    private val nanoTime: () -> Long = System::nanoTime,
    private val minIterations: Int = MIN_ITERATIONS,
    private val maxIterations: Int = MAX_ITERATIONS
) {
    fun create(pin: String): PinRecord {
        requireValidPin(pin)
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iterations = calibrateIterations()
        return PinRecord(salt, iterations, macOf(pin, salt, iterations))
    }

    fun verify(pin: String, record: PinRecord): Boolean {
        if (!isValidPin(pin)) return false
        val attempt = macOf(pin, record.salt, record.iterations)
        return MessageDigest.isEqual(attempt, record.mac)
    }

    /** Measures a probe run and scales to [TARGET_MS], clamped to [minIterations]..[maxIterations]. */
    fun calibrateIterations(): Int {
        val probeIterations = minIterations.coerceAtMost(PROBE_ITERATIONS)
        val probeSalt = ByteArray(SALT_BYTES)
        val start = nanoTime()
        pbkdf2("000000".toCharArray(), probeSalt, probeIterations)
        val elapsedNs = (nanoTime() - start).coerceAtLeast(1)
        val perIterationNs = elapsedNs.toDouble() / probeIterations
        val target = (TARGET_MS * 1_000_000.0 / perIterationNs).toLong()
        return target.coerceIn(minIterations.toLong(), maxIterations.toLong()).toInt()
    }

    private fun macOf(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = pin.toCharArray()
        val derived = pbkdf2(chars, salt, iterations)
        chars.fill('\u0000')
        return try {
            macProvider.mac(derived)
        } finally {
            derived.fill(0)
        }
    }

    companion object {
        const val PIN_LENGTH = 6
        const val SALT_BYTES = 16
        const val MIN_ITERATIONS = 100_000
        const val MAX_ITERATIONS = 500_000
        private const val PROBE_ITERATIONS = 20_000
        private const val TARGET_MS = 250
        private const val KEY_BITS = 256

        fun isValidPin(pin: String): Boolean = pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }

        fun requireValidPin(pin: String) = require(isValidPin(pin)) { "PIN must be exactly $PIN_LENGTH digits" }

        fun pbkdf2(pin: CharArray, salt: ByteArray, iterations: Int): ByteArray {
            val spec = PBEKeySpec(pin, salt, iterations, KEY_BITS)
            return try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }
    }
}
