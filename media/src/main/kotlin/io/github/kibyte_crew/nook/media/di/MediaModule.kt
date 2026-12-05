package io.github.kibyte_crew.nook.media.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kibyte_crew.nook.data.media.MediaMetadataReader
import io.github.kibyte_crew.nook.data.media.ThumbnailGenerator
import io.github.kibyte_crew.nook.media.AndroidMediaMetadataReader
import io.github.kibyte_crew.nook.media.AndroidThumbnailGenerator

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaModule {
    @Binds
    abstract fun metadataReader(impl: AndroidMediaMetadataReader): MediaMetadataReader

    @Binds
    abstract fun thumbnailGenerator(impl: AndroidThumbnailGenerator): ThumbnailGenerator
}
