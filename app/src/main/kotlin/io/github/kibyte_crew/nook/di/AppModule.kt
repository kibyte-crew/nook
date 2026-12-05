package io.github.kibyte_crew.nook.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kibyte_crew.nook.BuildConfig
import io.github.kibyte_crew.nook.data.common.AppConfig
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** Flavor and build-type values reach `:data` only through here. */
    @Provides
    @Singleton
    fun appConfig(): AppConfig = AppConfig(
        versionName = BuildConfig.VERSION_NAME,
        isDebug = BuildConfig.DEBUG,
        googleWebClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID,
        githubRepo = BuildConfig.GITHUB_REPO
    )
}
