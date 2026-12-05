package io.github.kibyte_crew.nook.data

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.datastore.LockState
import io.github.kibyte_crew.nook.data.datastore.LockStateStore
import io.github.kibyte_crew.nook.data.security.Base64Codec
import io.github.kibyte_crew.nook.data.security.MacProvider
import io.github.kibyte_crew.nook.data.security.PinHasher
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow

class FakeClock(var wall: Long = 1_700_000_000_000, var realtime: Long = 1_000_000, var boot: Int = 1) : Clock {
    override fun nowMillis() = wall

    override fun elapsedRealtime() = realtime

    override fun bootCount() = boot

    fun advance(ms: Long) {
        wall += ms
        realtime += ms
    }

    fun reboot() {
        boot++
        realtime = 0
    }
}

object TestDispatchers : AppDispatchers {
    override val io: CoroutineDispatcher = Dispatchers.Unconfined
    override val default: CoroutineDispatcher = Dispatchers.Unconfined
    override val main: CoroutineDispatcher = Dispatchers.Unconfined
}

object SilentLogger : Logger {
    override fun d(tag: String, message: String) = Unit

    override fun i(tag: String, message: String) = Unit

    override fun w(tag: String, message: String, throwable: Throwable?) = Unit

    override fun e(tag: String, message: String, throwable: Throwable?) = Unit
}

class FakeLockStateStore : LockStateStore {
    override val state = MutableStateFlow(LockState())

    override suspend fun update(transform: (LockState) -> LockState): LockState =
        transform(state.value).also { state.value = it }

    override suspend fun clear() {
        state.value = LockState()
    }
}

object JvmBase64 : Base64Codec {
    override fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    override fun decode(text: String): ByteArray = Base64.getDecoder().decode(text)
}

/** Software stand-in for the Keystore HMAC key. */
fun softwareMac(key: String = "test-key") = MacProvider { data ->
    Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key.toByteArray(), "HmacSHA256")) }.doFinal(data)
}

/** Low iteration counts keep tests fast; production bounds are asserted separately. */
fun testHasher(mac: MacProvider = softwareMac()) = PinHasher(mac, minIterations = 1_000, maxIterations = 1_000)
