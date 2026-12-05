package io.github.kibyte_crew.nook.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The highlight colour. The background is always black. */
enum class AccentColor { WHITE, BLUE, ORANGE, GREEN, PURPLE, PINK, YELLOW }

data class NookSettings(
    val keepOriginals: Boolean = false,
    val compressOnlyWhileCharging: Boolean = false,
    val remoteCacheMaxBytes: Long = DEFAULT_REMOTE_CACHE_BYTES,
    val updateCheckEnabled: Boolean = true,
    val lastUpdateCheckAt: Long = 0,
    val gridColumns: Int = DEFAULT_GRID_COLUMNS,
    /** Debug builds only; ignored in release. */
    val debugAllowScreenshots: Boolean = false,
    /** Debug builds only; ignored in release. */
    val debugSkipPin: Boolean = false,
    val accent: AccentColor = AccentColor.WHITE
) {
    companion object {
        const val DEFAULT_REMOTE_CACHE_BYTES = 2_000_000_000L
        const val DEFAULT_GRID_COLUMNS = 4
        val GRID_COLUMN_RANGE = 3..8
    }
}

interface SettingsRepository {
    val settings: Flow<NookSettings>

    suspend fun setKeepOriginals(value: Boolean)

    suspend fun setCompressOnlyWhileCharging(value: Boolean)

    suspend fun setUpdateCheckEnabled(value: Boolean)

    suspend fun setGridColumns(value: Int)

    suspend fun setDebugAllowScreenshots(value: Boolean)

    suspend fun setDebugSkipPin(value: Boolean)

    suspend fun setAccent(value: AccentColor)

    suspend fun clear()
}

internal class PreferencesSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {
    private object Keys {
        val KEEP_ORIGINALS = booleanPreferencesKey("keep_originals")
        val COMPRESS_ON_CHARGING = booleanPreferencesKey("compress_on_charging")
        val REMOTE_CACHE_MAX_BYTES = longPreferencesKey("remote_cache_max_bytes")
        val UPDATE_CHECK_ENABLED = booleanPreferencesKey("update_check_enabled")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val DEBUG_ALLOW_SCREENSHOTS = booleanPreferencesKey("debug_allow_screenshots")
        val DEBUG_SKIP_PIN = booleanPreferencesKey("debug_skip_pin")
        val ACCENT = stringPreferencesKey("accent")
    }

    override val settings: Flow<NookSettings> = store.data.map { p ->
        NookSettings(
            keepOriginals = p[Keys.KEEP_ORIGINALS] ?: false,
            compressOnlyWhileCharging = p[Keys.COMPRESS_ON_CHARGING] ?: false,
            remoteCacheMaxBytes = p[Keys.REMOTE_CACHE_MAX_BYTES] ?: NookSettings.DEFAULT_REMOTE_CACHE_BYTES,
            updateCheckEnabled = p[Keys.UPDATE_CHECK_ENABLED] ?: true,
            lastUpdateCheckAt = p[Keys.LAST_UPDATE_CHECK_AT] ?: 0,
            gridColumns = (p[Keys.GRID_COLUMNS] ?: NookSettings.DEFAULT_GRID_COLUMNS)
                .coerceIn(NookSettings.GRID_COLUMN_RANGE),
            debugAllowScreenshots = p[Keys.DEBUG_ALLOW_SCREENSHOTS] ?: false,
            debugSkipPin = p[Keys.DEBUG_SKIP_PIN] ?: false,
            accent = AccentColor.entries.firstOrNull { it.name == p[Keys.ACCENT] } ?: AccentColor.WHITE
        )
    }.distinctUntilChanged()

    override suspend fun setKeepOriginals(value: Boolean) = set(Keys.KEEP_ORIGINALS, value)

    override suspend fun setCompressOnlyWhileCharging(value: Boolean) = set(Keys.COMPRESS_ON_CHARGING, value)

    override suspend fun setUpdateCheckEnabled(value: Boolean) = set(Keys.UPDATE_CHECK_ENABLED, value)

    override suspend fun setGridColumns(value: Int) =
        set(Keys.GRID_COLUMNS, value.coerceIn(NookSettings.GRID_COLUMN_RANGE))

    override suspend fun setDebugAllowScreenshots(value: Boolean) = set(Keys.DEBUG_ALLOW_SCREENSHOTS, value)

    override suspend fun setDebugSkipPin(value: Boolean) = set(Keys.DEBUG_SKIP_PIN, value)

    override suspend fun setAccent(value: AccentColor) = set(Keys.ACCENT, value.name)

    override suspend fun clear() {
        store.edit { it.clear() }
    }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }
}
