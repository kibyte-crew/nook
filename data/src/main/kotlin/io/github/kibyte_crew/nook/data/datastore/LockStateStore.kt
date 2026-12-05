package io.github.kibyte_crew.nook.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.dataStoreFile
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

/**
 * PIN verifier data and lockout counters. Never backed up.
 * Byte arrays are Base64 strings so the JSON stays readable in tests.
 */
@Serializable
data class LockState(
    val pinSalt: String? = null,
    val pinIterations: Int = 0,
    val pinMac: String? = null,
    val failedAttempts: Int = 0,
    val lockout: StoredLockout? = null,
    val decoySalt: String? = null,
    val decoyIterations: Int = 0,
    val decoyMac: String? = null
) {
    val isPinSet: Boolean get() = pinSalt != null && pinMac != null && pinIterations > 0

    val isDecoySet: Boolean get() = decoySalt != null && decoyMac != null && decoyIterations > 0
}

/** One lockout window, measured on both clocks. */
@Serializable
data class StoredLockout(
    val durationMs: Long,
    val startedRealtime: Long,
    val startedWallClock: Long,
    val bootCount: Int
)

@Serializable
data class DeviceInfo(val deviceId: String? = null)

interface LockStateStore {
    val state: Flow<LockState>

    suspend fun current(): LockState = state.first()

    suspend fun update(transform: (LockState) -> LockState): LockState

    suspend fun clear()
}

interface DeviceInfoStore {
    /** Random per-install id, created on first access, never backed up. */
    suspend fun deviceId(): String
}

internal class DataStoreLockStateStore(private val store: DataStore<LockState>) : LockStateStore {
    override val state: Flow<LockState> = store.data

    override suspend fun update(transform: (LockState) -> LockState): LockState = store.updateData(transform)

    override suspend fun clear() {
        store.updateData { LockState() }
    }
}

internal class DataStoreDeviceInfoStore(private val store: DataStore<DeviceInfo>) : DeviceInfoStore {
    override suspend fun deviceId(): String = store.updateData { info ->
        if (info.deviceId != null) info else info.copy(deviceId = UUID.randomUUID().toString())
    }.deviceId!!
}

internal object NookDataStores {
    fun lockState(context: Context): DataStore<LockState> = DataStoreFactory.create(
        serializer = JsonSerializer(LockState.serializer(), LockState()),
        produceFile = { context.dataStoreFile("lock_state.json") }
    )

    fun deviceInfo(context: Context): DataStore<DeviceInfo> = DataStoreFactory.create(
        serializer = JsonSerializer(DeviceInfo.serializer(), DeviceInfo()),
        produceFile = { context.dataStoreFile("device_info.json") }
    )
}
