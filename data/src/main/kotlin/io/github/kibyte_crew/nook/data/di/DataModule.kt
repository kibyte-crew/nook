package io.github.kibyte_crew.nook.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.kibyte_crew.nook.data.common.AndroidLogger
import io.github.kibyte_crew.nook.data.common.AndroidNetworkState
import io.github.kibyte_crew.nook.data.common.AppConfig
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.BatteryMonitor
import io.github.kibyte_crew.nook.data.common.Clock
import io.github.kibyte_crew.nook.data.common.DefaultAppDispatchers
import io.github.kibyte_crew.nook.data.common.Logger
import io.github.kibyte_crew.nook.data.common.NetworkState
import io.github.kibyte_crew.nook.data.common.PowerState
import io.github.kibyte_crew.nook.data.common.SystemClockSource
import io.github.kibyte_crew.nook.data.database.AlbumDao
import io.github.kibyte_crew.nook.data.database.BackupDao
import io.github.kibyte_crew.nook.data.database.FaceDao
import io.github.kibyte_crew.nook.data.database.ItemDao
import io.github.kibyte_crew.nook.data.database.NookDatabase
import io.github.kibyte_crew.nook.data.database.ThumbPackDao
import io.github.kibyte_crew.nook.data.database.UploadSessionDao
import io.github.kibyte_crew.nook.data.datastore.DataStoreDeviceInfoStore
import io.github.kibyte_crew.nook.data.datastore.DataStoreLockStateStore
import io.github.kibyte_crew.nook.data.datastore.DeviceInfoStore
import io.github.kibyte_crew.nook.data.datastore.LockStateStore
import io.github.kibyte_crew.nook.data.datastore.NookDataStores
import io.github.kibyte_crew.nook.data.datastore.PreferencesSettingsRepository
import io.github.kibyte_crew.nook.data.datastore.SettingsRepository
import io.github.kibyte_crew.nook.data.drive.DriveFiles
import io.github.kibyte_crew.nook.data.drive.SnapshotDrive
import io.github.kibyte_crew.nook.data.faces.ModelManifest
import io.github.kibyte_crew.nook.data.faces.ModelSet
import io.github.kibyte_crew.nook.data.faces.ModelStore
import io.github.kibyte_crew.nook.data.repository.AndroidSharedMedia
import io.github.kibyte_crew.nook.data.repository.ExifLendStamp
import io.github.kibyte_crew.nook.data.repository.ExportRepository
import io.github.kibyte_crew.nook.data.repository.LendRepository
import io.github.kibyte_crew.nook.data.security.AppLock
import io.github.kibyte_crew.nook.data.security.KeystoreMacProvider
import io.github.kibyte_crew.nook.data.security.PinHasher
import io.github.kibyte_crew.nook.data.security.PinManager
import io.github.kibyte_crew.nook.data.storage.VaultFiles
import io.github.kibyte_crew.nook.data.sync.RemoteFetch
import io.github.kibyte_crew.nook.data.sync.RemoteMedia
import java.io.File
import javax.inject.Singleton
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun dispatchers(): AppDispatchers = DefaultAppDispatchers

    @Provides
    @Singleton
    fun clock(@ApplicationContext context: Context): Clock = SystemClockSource(context.contentResolver)

    @Provides
    @Singleton
    fun logger(config: AppConfig): Logger = AndroidLogger(verbose = config.isDebug)

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): NookDatabase =
        Room.databaseBuilder(context, NookDatabase::class.java, NookDatabase.NAME)
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()

    @Provides
    fun itemDao(db: NookDatabase): ItemDao = db.itemDao()

    @Provides
    fun albumDao(db: NookDatabase): AlbumDao = db.albumDao()

    @Provides
    fun faceDao(db: NookDatabase): FaceDao = db.faceDao()

    @Provides
    fun modelSet(): ModelSet = ModelManifest.CURRENT

    @Provides
    @Singleton
    fun modelStore(
        @ApplicationContext context: Context,
        set: ModelSet,
        files: VaultFiles,
        dispatchers: AppDispatchers
    ): ModelStore = ModelStore(File(context.filesDir, "models"), set, OkHttpClient(), files, dispatchers)

    @Provides
    fun snapshotDrive(drive: DriveFiles): SnapshotDrive = drive

    @Provides
    fun powerState(battery: BatteryMonitor): PowerState = battery

    @Provides
    fun networkState(network: AndroidNetworkState): NetworkState = network

    @Provides
    fun remoteFetch(media: RemoteMedia): RemoteFetch = media

    @Provides
    fun backupDao(db: NookDatabase): BackupDao = db.backupDao()

    @Provides
    fun thumbPackDao(db: NookDatabase): ThumbPackDao = db.thumbPackDao()

    @Provides
    fun uploadSessionDao(db: NookDatabase): UploadSessionDao = db.uploadSessionDao()

    @Provides
    @Singleton
    fun vaultFiles(@ApplicationContext context: Context): VaultFiles = VaultFiles(context.filesDir, context.cacheDir)

    @Provides
    @Singleton
    fun lockStateStore(@ApplicationContext context: Context): LockStateStore =
        DataStoreLockStateStore(NookDataStores.lockState(context))

    @Provides
    @Singleton
    fun deviceInfoStore(@ApplicationContext context: Context): DeviceInfoStore =
        DataStoreDeviceInfoStore(NookDataStores.deviceInfo(context))

    @Provides
    @Singleton
    fun settingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(produceFile = { context.preferencesDataStoreFile("settings") })

    @Provides
    @Singleton
    fun settingsRepository(store: DataStore<Preferences>): SettingsRepository = PreferencesSettingsRepository(store)

    @Provides
    @Singleton
    fun keystoreMacProvider(): KeystoreMacProvider = KeystoreMacProvider()

    @Provides
    @Singleton
    fun pinManager(
        store: LockStateStore,
        mac: KeystoreMacProvider,
        clock: Clock,
        dispatchers: AppDispatchers
    ): PinManager = PinManager(store, PinHasher(mac), clock, dispatchers)

    @Provides
    @Singleton
    fun appLock(clock: Clock): AppLock = AppLock(clock)

    @Provides
    @Singleton
    fun lendRepository(
        @ApplicationContext context: Context,
        export: ExportRepository,
        clock: Clock,
        dispatchers: AppDispatchers
    ): LendRepository = LendRepository(
        export,
        AndroidSharedMedia(context),
        ExifLendStamp(clock),
        File(context.filesDir, "lent"),
        clock,
        dispatchers
    )
}
