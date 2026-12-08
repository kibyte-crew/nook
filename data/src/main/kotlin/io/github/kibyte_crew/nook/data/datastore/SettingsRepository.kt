package io.github.kibyte_crew.nook.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.model.ItemKind
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** The typeface. SYSTEM is the phone's; the rest ship with Nook. */
enum class AppFont { SYSTEM, NUNITO, FIGTREE, DM_SANS, MANROPE, PLUS_JAKARTA }

/** The colour of the launcher icon. [PLUM] is the original. */
enum class AppIcon { PLUM, SUNSET, MINT, OCEAN, GRAPHITE, ROSE, BLACK, WHITE }

/** The highlight colour. Each [AppTheme] offers its own set; NEBULA to MINT are gradients. */
enum class AccentColor { WHITE, BLUE, ORANGE, GREEN, PURPLE, PINK, GRAPHITE, NEBULA, OCEAN, SUNSET, MINT, EMBER, LIME }

/** The look of the app. The first of [accents] is its default. */
enum class AppTheme(val accents: List<AccentColor>) {
    DARK(
        listOf(
            AccentColor.WHITE,
            AccentColor.BLUE,
            AccentColor.ORANGE,
            AccentColor.GREEN,
            AccentColor.PURPLE,
            AccentColor.PINK
        )
    ),
    LIGHT(
        listOf(
            AccentColor.GRAPHITE,
            AccentColor.BLUE,
            AccentColor.ORANGE,
            AccentColor.GREEN,
            AccentColor.PURPLE,
            AccentColor.PINK
        )
    ),
    AURORA(
        listOf(
            AccentColor.NEBULA,
            AccentColor.OCEAN,
            AccentColor.SUNSET,
            AccentColor.MINT,
            AccentColor.EMBER,
            AccentColor.LIME
        )
    ),

    /** WHITE is dark glass and GRAPHITE light glass; [NookSettings.glassTint] adjusts any of them. */
    GLASS(
        listOf(
            AccentColor.WHITE,
            AccentColor.GRAPHITE,
            AccentColor.BLUE,
            AccentColor.ORANGE,
            AccentColor.NEBULA,
            AccentColor.SUNSET
        )
    )
}

/** How newly added photos are stored. */
enum class MediaQuality {
    /** Exactly as imported. */
    ORIGINAL,

    /** Converted to a smaller file; the imported one is not kept. */
    COMPRESSED
}

/** Order of the photo library, newest or largest first. */
enum class GallerySort { TAKEN, ADDED, SIZE }

enum class GalleryFilter(val kind: ItemKind?, val favorites: Boolean = false) {
    ALL(null),
    PHOTOS(ItemKind.PHOTO),
    VIDEOS(ItemKind.VIDEO),
    FAVOURITES(null, favorites = true)
}

data class GalleryView(val sort: GallerySort = GallerySort.TAKEN, val filter: GalleryFilter = GalleryFilter.ALL)

/** How long Nook can be out of sight before it locks. [millis] null means it doesn't. */
enum class AutoLockDelay(val millis: Long?) {
    IMMEDIATELY(0),
    SECONDS_30(30_000),
    MINUTE_1(60_000),
    MINUTES_5(300_000),
    NEVER(null)
}

/** When Drive is brought up to date: right after changes, or on a schedule. */
enum class BackupFrequency { AUTOMATIC, HOURLY, DAILY }

enum class DriveCheck { OK, NEEDS_SIGN_IN, DRIVE_OFF, OFFLINE, FAILED, DRIVE_FULL, OTHER_PHONE }

data class NookSettings(
    val defaultSort: GallerySort = GallerySort.TAKEN,
    /** Counted from leaving Nook or the screen turning off. A new process always starts locked. */
    val autoLockDelay: AutoLockDelay = AutoLockDelay.IMMEDIATELY,
    val allowScreenshots: Boolean = false,
    val censorThumbnails: Boolean = false,
    /** Wrong PINs and fingerprints since the person last saw the count. */
    val failedUnlocks: Int = 0,
    val lastFailedUnlockAt: Long = 0,
    /** The Google account connected for backup, if any. */
    val backupAccount: String? = null,
    /** The last try at reaching Drive, and the last made while Nook was closed. */
    val driveCheck: DriveCheck? = null,
    val driveCheckAt: Long = 0,
    val closedDriveCheck: DriveCheck? = null,
    val closedDriveCheckAt: Long = 0,
    val backupEnabled: Boolean = false,
    val backupOverMobileData: Boolean = false,
    val backupFrequency: BackupFrequency = BackupFrequency.DAILY,
    /** Whose Drive the "backed up" marks refer to; kept after disconnecting. */
    val appIcon: AppIcon = AppIcon.PLUM,
    val backedUpAccount: String? = null,
    /** This install has held the claim on the connected Drive's backup. */
    val ownsBackup: Boolean = false,
    /** Another install has since taken that backup over, so this one is finished. */
    val phoneReplaced: Boolean = false,
    /** Why uploading has stopped, until a run gets further. */
    val backupProblem: DriveCheck? = null,
    /** When the library database was last copied to Drive. */
    val libraryCopyAt: Long = 0,
    val compressionLevel: CompressionLevel = CompressionLevel.HIGH,
    /** Items in Trash longer than this are deleted for good; 0 keeps them. */
    val trashDays: Int = DEFAULT_TRASH_DAYS,
    val defaultQuality: MediaQuality = MediaQuality.COMPRESSED,
    /** Compression waits until the battery has at least this much, in percent. */
    val compressMinBattery: Int = DEFAULT_COMPRESS_MIN_BATTERY,
    val compressOnlyWhileCharging: Boolean = false,
    val remoteCacheMaxBytes: Long = DEFAULT_REMOTE_CACHE_BYTES,
    /** Off until the user turns it on: Nook asks GitHub for a new version in the background only then. */
    val updateCheckEnabled: Boolean = false,
    /** The version the user was last told about, so it is announced once. */
    val notifiedUpdate: String = "",
    val lastUpdateCheckAt: Long = 0,
    val gridColumns: Int = DEFAULT_GRID_COLUMNS,
    /** The welcome screens have been finished. */
    val onboarded: Boolean = false,
    /** Ask for the fingerprint or screen lock to open Nook. The PIN is separate. */
    val deviceAuthLock: Boolean = false,
    val theme: AppTheme = AppTheme.DARK,
    /** The accent chosen for [theme]. */
    val accent: AccentColor = AccentColor.WHITE,
    /** For the glass theme: 0 is clear glass, 1 is fully tinted. */
    val glassTint: Float = DEFAULT_GLASS_TINT,
    val font: AppFont = AppFont.SYSTEM
) {
    companion object {
        const val DEFAULT_REMOTE_CACHE_BYTES = 2_000_000_000L
        const val DEFAULT_GRID_COLUMNS = 4
        const val DEFAULT_GLASS_TINT = 0.4f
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

    suspend fun setNotifiedUpdate(version: String)

    suspend fun setGridColumns(value: Int)

    suspend fun setDefaultSort(value: GallerySort)

    suspend fun setAutoLockDelay(value: AutoLockDelay)

    suspend fun setAllowScreenshots(value: Boolean)

    suspend fun setCensorThumbnails(value: Boolean)

    suspend fun recordFailedUnlock(atMs: Long)

    suspend fun clearFailedUnlocks()

    /** Null disconnects. Either way earlier checks are forgotten. */
    suspend fun setBackupAccount(email: String?)

    suspend fun recordDriveCheck(result: DriveCheck, atMs: Long, closed: Boolean)

    suspend fun setBackupEnabled(value: Boolean)

    suspend fun setBackupOverMobileData(value: Boolean)

    suspend fun setBackupFrequency(value: BackupFrequency)

    suspend fun setRemoteCacheMaxBytes(value: Long)

    suspend fun setAppIcon(value: AppIcon)

    suspend fun setBackedUpAccount(email: String)

    suspend fun setOwnsBackup(value: Boolean)

    suspend fun setPhoneReplaced(value: Boolean)

    suspend fun setBackupProblem(problem: DriveCheck?)

    /** This install's id in Drive, made the first time it's asked for. */
    suspend fun deviceId(): String

    /** The fingerprint of the database copy now in Drive, if any. */
    suspend fun libraryCopy(): String?

    suspend fun setLibraryCopy(fingerprint: String, atMs: Long)

    suspend fun forgetLibraryCopy()

    suspend fun setCompressionLevel(value: CompressionLevel)

    suspend fun setTrashDays(days: Int)

    suspend fun setDeviceAuthLock(value: Boolean)

    /** Ends onboarding. A fresh install starts with auto-lock off unless a lock was chosen. */
    suspend fun completeOnboarding(autoLockDelay: AutoLockDelay)

    /**
     * For an install from before onboarding was recorded: it had a PIN and always asked for the
     * fingerprint first. Does nothing once onboarded. True if the PIN was being skipped, in which
     * case the caller removes it, as its owner may not remember it.
     */
    suspend fun adoptExistingInstall(): Boolean

    /** Remembered for the current theme only. */
    suspend fun setAccent(value: AccentColor)

    suspend fun setTheme(value: AppTheme)

    suspend fun setGlassTint(value: Float)

    suspend fun setFont(value: AppFont)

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
        val NOTIFIED_UPDATE = stringPreferencesKey("notified_update")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val ALLOW_SCREENSHOTS = booleanPreferencesKey("allow_screenshots")
        val CENSOR_THUMBNAILS = booleanPreferencesKey("censor_thumbnails")
        val FAILED_UNLOCKS = intPreferencesKey("failed_unlocks")
        val LAST_FAILED_UNLOCK = longPreferencesKey("last_failed_unlock_at")
        val BACKUP_ACCOUNT = stringPreferencesKey("backup_account")
        val DRIVE_CHECK = stringPreferencesKey("drive_check")
        val DRIVE_CHECK_AT = longPreferencesKey("drive_check_at")
        val CLOSED_DRIVE_CHECK = stringPreferencesKey("closed_drive_check")
        val CLOSED_DRIVE_CHECK_AT = longPreferencesKey("closed_drive_check_at")
        val BACKUP_ENABLED = booleanPreferencesKey("backup_enabled")
        val BACKUP_MOBILE = booleanPreferencesKey("backup_mobile_data")
        val BACKUP_FREQUENCY = stringPreferencesKey("backup_frequency")
        val APP_ICON = stringPreferencesKey("app_icon")
        val OWNS_BACKUP = booleanPreferencesKey("owns_backup")
        val PHONE_REPLACED = booleanPreferencesKey("phone_replaced")
        val BACKED_UP_ACCOUNT = stringPreferencesKey("backed_up_account")
        val BACKUP_PROBLEM = stringPreferencesKey("backup_problem")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val LIBRARY_COPY = stringPreferencesKey("library_copy")
        val LIBRARY_COPY_AT = longPreferencesKey("library_copy_at")
        val AUTO_LOCK_DELAY = stringPreferencesKey("auto_lock_delay")
        val COMPRESSION_LEVEL = stringPreferencesKey("compression_level")
        val TRASH_DAYS = intPreferencesKey("trash_days")
        val DEBUG_SKIP_PIN = booleanPreferencesKey("debug_skip_pin")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val DEVICE_AUTH_LOCK = booleanPreferencesKey("device_auth_lock")
        val THEME = stringPreferencesKey("theme")
        val ACCENT = stringPreferencesKey("accent")
        val ACCENT_LIGHT = stringPreferencesKey("accent_light")
        val ACCENT_AURORA = stringPreferencesKey("accent_aurora")
        val ACCENT_GLASS = stringPreferencesKey("accent_glass")
        val GLASS_TINT = floatPreferencesKey("glass_tint")
        val FONT = stringPreferencesKey("font")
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
            censorThumbnails = p[Keys.CENSOR_THUMBNAILS] ?: false,
            failedUnlocks = p[Keys.FAILED_UNLOCKS] ?: 0,
            lastFailedUnlockAt = p[Keys.LAST_FAILED_UNLOCK] ?: 0,
            backupAccount = p[Keys.BACKUP_ACCOUNT],
            driveCheck = DriveCheck.entries.firstOrNull { it.name == p[Keys.DRIVE_CHECK] },
            driveCheckAt = p[Keys.DRIVE_CHECK_AT] ?: 0,
            closedDriveCheck = DriveCheck.entries.firstOrNull { it.name == p[Keys.CLOSED_DRIVE_CHECK] },
            closedDriveCheckAt = p[Keys.CLOSED_DRIVE_CHECK_AT] ?: 0,
            backupEnabled = p[Keys.BACKUP_ENABLED] ?: false,
            backupOverMobileData = p[Keys.BACKUP_MOBILE] ?: false,
            backupFrequency = BackupFrequency.entries.firstOrNull { it.name == p[Keys.BACKUP_FREQUENCY] }
                ?: BackupFrequency.DAILY,
            backedUpAccount = p[Keys.BACKED_UP_ACCOUNT],
            appIcon = AppIcon.entries.firstOrNull { it.name == p[Keys.APP_ICON] } ?: AppIcon.PLUM,
            ownsBackup = p[Keys.OWNS_BACKUP] ?: false,
            phoneReplaced = p[Keys.PHONE_REPLACED] ?: false,
            backupProblem = DriveCheck.entries.firstOrNull { it.name == p[Keys.BACKUP_PROBLEM] },
            libraryCopyAt = p[Keys.LIBRARY_COPY_AT] ?: 0,
            compressionLevel = CompressionLevel.entries.firstOrNull { it.name == p[Keys.COMPRESSION_LEVEL] }
                ?: CompressionLevel.HIGH,
            trashDays = p[Keys.TRASH_DAYS] ?: NookSettings.DEFAULT_TRASH_DAYS,
            defaultQuality = MediaQuality.entries.firstOrNull { it.name == p[Keys.DEFAULT_QUALITY] }
                ?: MediaQuality.COMPRESSED,
            compressMinBattery = p[Keys.COMPRESS_MIN_BATTERY] ?: NookSettings.DEFAULT_COMPRESS_MIN_BATTERY,
            compressOnlyWhileCharging = p[Keys.COMPRESS_ON_CHARGING] ?: false,
            remoteCacheMaxBytes = p[Keys.REMOTE_CACHE_MAX_BYTES] ?: NookSettings.DEFAULT_REMOTE_CACHE_BYTES,
            updateCheckEnabled = p[Keys.UPDATE_CHECK_ENABLED] ?: false,
            notifiedUpdate = p[Keys.NOTIFIED_UPDATE] ?: "",
            lastUpdateCheckAt = p[Keys.LAST_UPDATE_CHECK_AT] ?: 0,
            gridColumns = (p[Keys.GRID_COLUMNS] ?: NookSettings.DEFAULT_GRID_COLUMNS)
                .coerceIn(NookSettings.GRID_COLUMN_RANGE),
            onboarded = p[Keys.ONBOARDED] ?: false,
            deviceAuthLock = p[Keys.DEVICE_AUTH_LOCK] ?: false,
            theme = theme(p),
            accent = theme(p).let { theme ->
                theme.accents.firstOrNull { it.name == p[accentKey(theme)] } ?: theme.accents.first()
            },
            glassTint = p[Keys.GLASS_TINT] ?: NookSettings.DEFAULT_GLASS_TINT,
            font = AppFont.entries.firstOrNull { it.name == p[Keys.FONT] } ?: AppFont.SYSTEM
        )
    }.distinctUntilChanged()

    override suspend fun setDefaultQuality(value: MediaQuality) = set(Keys.DEFAULT_QUALITY, value.name)

    override suspend fun setCompressMinBattery(percent: Int) = set(Keys.COMPRESS_MIN_BATTERY, percent.coerceIn(0, 100))

    override suspend fun setCompressOnlyWhileCharging(value: Boolean) = set(Keys.COMPRESS_ON_CHARGING, value)

    override suspend fun setUpdateCheckEnabled(value: Boolean) = set(Keys.UPDATE_CHECK_ENABLED, value)

    override suspend fun setNotifiedUpdate(version: String) = set(Keys.NOTIFIED_UPDATE, version)

    override suspend fun setGridColumns(value: Int) =
        set(Keys.GRID_COLUMNS, value.coerceIn(NookSettings.GRID_COLUMN_RANGE))

    override suspend fun setAllowScreenshots(value: Boolean) = set(Keys.ALLOW_SCREENSHOTS, value)

    override suspend fun setCensorThumbnails(value: Boolean) = set(Keys.CENSOR_THUMBNAILS, value)

    override suspend fun recordFailedUnlock(atMs: Long) {
        store.edit {
            it[Keys.FAILED_UNLOCKS] = (it[Keys.FAILED_UNLOCKS] ?: 0) + 1
            it[Keys.LAST_FAILED_UNLOCK] = atMs
        }
    }

    override suspend fun setBackupAccount(email: String?) {
        store.edit {
            if (email == null) it.remove(Keys.BACKUP_ACCOUNT) else it[Keys.BACKUP_ACCOUNT] = email
            it.remove(Keys.DRIVE_CHECK)
            it.remove(Keys.CLOSED_DRIVE_CHECK)
            it.remove(Keys.BACKUP_PROBLEM)
            it.remove(Keys.OWNS_BACKUP)
            it.remove(Keys.PHONE_REPLACED)
            // Uploading is agreed to anew for each connection.
            it.remove(Keys.BACKUP_ENABLED)
        }
    }

    override suspend fun deviceId(): String {
        var id = ""
        store.edit { id = it[Keys.DEVICE_ID] ?: UUID.randomUUID().toString().also { new -> it[Keys.DEVICE_ID] = new } }
        return id
    }

    override suspend fun libraryCopy(): String? = store.data.first()[Keys.LIBRARY_COPY]

    override suspend fun setLibraryCopy(fingerprint: String, atMs: Long) {
        store.edit {
            it[Keys.LIBRARY_COPY] = fingerprint
            it[Keys.LIBRARY_COPY_AT] = atMs
        }
    }

    override suspend fun forgetLibraryCopy() {
        store.edit {
            it.remove(Keys.LIBRARY_COPY)
            it.remove(Keys.LIBRARY_COPY_AT)
        }
    }

    override suspend fun setBackupFrequency(value: BackupFrequency) = set(Keys.BACKUP_FREQUENCY, value.name)

    override suspend fun setRemoteCacheMaxBytes(value: Long) = set(Keys.REMOTE_CACHE_MAX_BYTES, value)

    override suspend fun setBackupEnabled(value: Boolean) = set(Keys.BACKUP_ENABLED, value)

    override suspend fun setBackupOverMobileData(value: Boolean) = set(Keys.BACKUP_MOBILE, value)

    override suspend fun setBackedUpAccount(email: String) = set(Keys.BACKED_UP_ACCOUNT, email)

    override suspend fun setAppIcon(value: AppIcon) = set(Keys.APP_ICON, value.name)

    override suspend fun setOwnsBackup(value: Boolean) = set(Keys.OWNS_BACKUP, value)

    override suspend fun setPhoneReplaced(value: Boolean) = set(Keys.PHONE_REPLACED, value)

    override suspend fun setBackupProblem(problem: DriveCheck?) {
        store.edit {
            if (problem == null) it.remove(Keys.BACKUP_PROBLEM) else it[Keys.BACKUP_PROBLEM] = problem.name
        }
    }

    override suspend fun recordDriveCheck(result: DriveCheck, atMs: Long, closed: Boolean) {
        store.edit {
            it[if (closed) Keys.CLOSED_DRIVE_CHECK else Keys.DRIVE_CHECK] = result.name
            it[if (closed) Keys.CLOSED_DRIVE_CHECK_AT else Keys.DRIVE_CHECK_AT] = atMs
        }
    }

    override suspend fun clearFailedUnlocks() {
        store.edit { it.remove(Keys.FAILED_UNLOCKS) }
    }

    override suspend fun setCompressionLevel(value: CompressionLevel) = set(Keys.COMPRESSION_LEVEL, value.name)

    override suspend fun setTrashDays(days: Int) = set(Keys.TRASH_DAYS, days.coerceAtLeast(0))

    override suspend fun setDeviceAuthLock(value: Boolean) = set(Keys.DEVICE_AUTH_LOCK, value)

    override suspend fun completeOnboarding(autoLockDelay: AutoLockDelay) {
        store.edit {
            it[Keys.ONBOARDED] = true
            it[Keys.AUTO_LOCK_DELAY] = autoLockDelay.name
        }
    }

    override suspend fun adoptExistingInstall(): Boolean {
        var skipped = false
        store.edit {
            if (it[Keys.ONBOARDED] == true) return@edit
            it[Keys.ONBOARDED] = true
            it[Keys.DEVICE_AUTH_LOCK] = true
            skipped = it[Keys.DEBUG_SKIP_PIN] == true
            it.remove(Keys.DEBUG_SKIP_PIN)
        }
        return skipped
    }

    override suspend fun setAccent(value: AccentColor) {
        store.edit { it[accentKey(theme(it))] = value.name }
    }

    override suspend fun setTheme(value: AppTheme) = set(Keys.THEME, value.name)

    override suspend fun setGlassTint(value: Float) = set(Keys.GLASS_TINT, value.coerceIn(0f, 1f))

    override suspend fun setFont(value: AppFont) = set(Keys.FONT, value.name)

    private fun theme(p: Preferences) = AppTheme.entries.firstOrNull { it.name == p[Keys.THEME] } ?: AppTheme.DARK

    private fun accentKey(theme: AppTheme) = when (theme) {
        AppTheme.DARK -> Keys.ACCENT
        AppTheme.LIGHT -> Keys.ACCENT_LIGHT
        AppTheme.AURORA -> Keys.ACCENT_AURORA
        AppTheme.GLASS -> Keys.ACCENT_GLASS
    }

    override suspend fun setDefaultSort(value: GallerySort) = set(Keys.GALLERY_SORT, value.name)

    override suspend fun setAutoLockDelay(value: AutoLockDelay) = set(Keys.AUTO_LOCK_DELAY, value.name)

    override suspend fun clear() {
        store.edit { it.clear() }
    }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }
}
