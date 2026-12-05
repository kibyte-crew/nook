package io.github.kibyte_crew.nook.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.model.ItemKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The highlight colour. The background is always black. */
enum class AccentColor { WHITE, BLUE, ORANGE, GREEN, PURPLE, PINK, YELLOW }

/** How newly added photos are stored. */
enum class MediaQuality {
    /** Exactly as imported. */
    ORIGINAL,

    /** Converted to a smaller file; the imported one is not kept. */
    COMPRESSED
}

/** Order of the photo library, newest or largest first. */
enum class GallerySort { TAKEN, ADDED, SIZE }

enum class GalleryFilter(val kind: ItemKind?) { ALL(null), PHOTOS(ItemKind.PHOTO), VIDEOS(ItemKind.VIDEO) }

data class GalleryView(val sort: GallerySort = GallerySort.TAKEN, val filter: GalleryFilter = GalleryFilter.ALL)

/** How long Nook can be out of sight before it locks. [millis] null means it doesn't. */
enum class AutoLockDelay(val millis: Long?) {
    IMMEDIATELY(0),
    SECONDS_30(30_000),
    MINUTE_1(60_000),
    MINUTES_5(300_000),
    NEVER(null)
}

data class NookSettings(
    val defaultSort: GallerySort = GallerySort.TAKEN,
    /** Counted from leaving Nook or the screen turning off. A new process always starts locked. */
    val autoLockDelay: AutoLockDelay = AutoLockDelay.IMMEDIATELY,
    val allowScreenshots: Boolean = false,
    val compressionLevel: CompressionLevel = CompressionLevel.HIGH,
    /** Items in Trash longer than this are deleted for good; 0 keeps them. */
    val trashDays: Int = DEFAULT_TRASH_DAYS,
    val defaultQuality: MediaQuality = MediaQuality.COMPRESSED,
    /** Compression waits until the battery has at least this much, in percent. */
    val compressMinBattery: Int = DEFAULT_COMPRESS_MIN_BATTERY,
    val compressOnlyWhileCharging: Boolean = false,
    val remoteCacheMaxBytes: Long = DEFAULT_REMOTE_CACHE_BYTES,
    val updateCheckEnabled: Boolean = true,
    val lastUpdateCheckAt: Long = 0,
    val gridColumns: Int = DEFAULT_GRID_COLUMNS,
    /** Debug builds only; ignored in release. */
    val debugSkipPin: Boolean = false,
    val accent: AccentColor = AccentColor.WHITE
) {
    companion object {
        const val DEFAULT_REMOTE_CACHE_BYTES = 2_000_000_000L
        const val DEFAULT_GRID_COLUMNS = 4
        const val DEFAULT_COMPRESS_MIN_BATTERY = 15
        val COMPRESS_MIN_BATTERY_CHOICES = listOf(0, 15, 30, 50)
        val GRID_COLUMN_RANGE = 3..8
        const val DEFAULT_TRASH_DAYS = 30
        val TRASH_DAY_CHOICES = listOf(7, 30, 60, 0)
    }
}

interface SettingsRepository {
    val settings: Flow<NookSettings>

    suspend fun setDefaultQuality(value: MediaQuality)

    suspend fun setCompressMinBattery(percent: Int)

    suspend fun setCompressOnlyWhileCharging(value: Boolean)

    suspend fun setUpdateCheckEnabled(value: Boolean)

    suspend fun setGridColumns(value: Int)

    suspend fun setDefaultSort(value: GallerySort)

    suspend fun setAutoLockDelay(value: AutoLockDelay)

    suspend fun setAllowScreenshots(value: Boolean)

    suspend fun setCompressionLevel(value: CompressionLevel)

    suspend fun setTrashDays(days: Int)

    suspend fun setDebugSkipPin(value: Boolean)

    suspend fun setAccent(value: AccentColor)

    suspend fun clear()
}

internal class PreferencesSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {
    private object Keys {
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val COMPRESS_MIN_BATTERY = intPreferencesKey("compress_min_battery")
        val COMPRESS_ON_CHARGING = booleanPreferencesKey("compress_on_charging")
        val REMOTE_CACHE_MAX_BYTES = longPreferencesKey("remote_cache_max_bytes")
        val UPDATE_CHECK_ENABLED = booleanPreferencesKey("update_check_enabled")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val ALLOW_SCREENSHOTS = booleanPreferencesKey("allow_screenshots")
        val AUTO_LOCK_DELAY = stringPreferencesKey("auto_lock_delay")
        val COMPRESSION_LEVEL = stringPreferencesKey("compression_level")
        val TRASH_DAYS = intPreferencesKey("trash_days")
        val DEBUG_SKIP_PIN = booleanPreferencesKey("debug_skip_pin")
        val ACCENT = stringPreferencesKey("accent")
        val GALLERY_SORT = stringPreferencesKey("gallery_sort")
        val AUTO_LOCK = booleanPreferencesKey("auto_lock")
    }

    override val settings: Flow<NookSettings> = store.data.map { p ->
        NookSettings(
            defaultSort = GallerySort.entries.firstOrNull { it.name == p[Keys.GALLERY_SORT] } ?: GallerySort.TAKEN,
            autoLockDelay = AutoLockDelay.entries.firstOrNull { it.name == p[Keys.AUTO_LOCK_DELAY] }
                // Carries over the earlier on/off switch.
                ?: if (p[Keys.AUTO_LOCK] == false) AutoLockDelay.NEVER else AutoLockDelay.IMMEDIATELY,
            allowScreenshots = p[Keys.ALLOW_SCREENSHOTS] ?: false,
            compressionLevel = CompressionLevel.entries.firstOrNull { it.name == p[Keys.COMPRESSION_LEVEL] }
                ?: CompressionLevel.HIGH,
            trashDays = p[Keys.TRASH_DAYS] ?: NookSettings.DEFAULT_TRASH_DAYS,
            defaultQuality = MediaQuality.entries.firstOrNull { it.name == p[Keys.DEFAULT_QUALITY] }
                ?: MediaQuality.COMPRESSED,
            compressMinBattery = p[Keys.COMPRESS_MIN_BATTERY] ?: NookSettings.DEFAULT_COMPRESS_MIN_BATTERY,
            compressOnlyWhileCharging = p[Keys.COMPRESS_ON_CHARGING] ?: false,
            remoteCacheMaxBytes = p[Keys.REMOTE_CACHE_MAX_BYTES] ?: NookSettings.DEFAULT_REMOTE_CACHE_BYTES,
            updateCheckEnabled = p[Keys.UPDATE_CHECK_ENABLED] ?: true,
            lastUpdateCheckAt = p[Keys.LAST_UPDATE_CHECK_AT] ?: 0,
            gridColumns = (p[Keys.GRID_COLUMNS] ?: NookSettings.DEFAULT_GRID_COLUMNS)
                .coerceIn(NookSettings.GRID_COLUMN_RANGE),
            debugSkipPin = p[Keys.DEBUG_SKIP_PIN] ?: false,
            accent = AccentColor.entries.firstOrNull { it.name == p[Keys.ACCENT] } ?: AccentColor.WHITE
        )
    }.distinctUntilChanged()

    override suspend fun setDefaultQuality(value: MediaQuality) = set(Keys.DEFAULT_QUALITY, value.name)

    override suspend fun setCompressMinBattery(percent: Int) = set(Keys.COMPRESS_MIN_BATTERY, percent.coerceIn(0, 100))

    override suspend fun setCompressOnlyWhileCharging(value: Boolean) = set(Keys.COMPRESS_ON_CHARGING, value)

    override suspend fun setUpdateCheckEnabled(value: Boolean) = set(Keys.UPDATE_CHECK_ENABLED, value)

    override suspend fun setGridColumns(value: Int) =
        set(Keys.GRID_COLUMNS, value.coerceIn(NookSettings.GRID_COLUMN_RANGE))

    override suspend fun setAllowScreenshots(value: Boolean) = set(Keys.ALLOW_SCREENSHOTS, value)

    override suspend fun setCompressionLevel(value: CompressionLevel) = set(Keys.COMPRESSION_LEVEL, value.name)

    override suspend fun setTrashDays(days: Int) = set(Keys.TRASH_DAYS, days.coerceAtLeast(0))

    override suspend fun setDebugSkipPin(value: Boolean) = set(Keys.DEBUG_SKIP_PIN, value)

    override suspend fun setAccent(value: AccentColor) = set(Keys.ACCENT, value.name)

    override suspend fun setDefaultSort(value: GallerySort) = set(Keys.GALLERY_SORT, value.name)

    override suspend fun setAutoLockDelay(value: AutoLockDelay) = set(Keys.AUTO_LOCK_DELAY, value.name)

    override suspend fun clear() {
        store.edit { it.clear() }
    }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }
}
