package io.github.kibyte_crew.nook.media.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kibyte_crew.nook.data.media.FaceEngine
import io.github.kibyte_crew.nook.data.media.MediaMetadataReader
import io.github.kibyte_crew.nook.data.media.PhotoProcessor
import io.github.kibyte_crew.nook.data.media.PictureJudge
import io.github.kibyte_crew.nook.data.media.ThumbnailGenerator
import io.github.kibyte_crew.nook.data.media.VideoProcessor
import io.github.kibyte_crew.nook.media.AndroidFaceEngine
import io.github.kibyte_crew.nook.media.AndroidMediaMetadataReader
import io.github.kibyte_crew.nook.media.AndroidPhotoProcessor
import io.github.kibyte_crew.nook.media.AndroidPictureJudge
import io.github.kibyte_crew.nook.media.AndroidThumbnailGenerator
import io.github.kibyte_crew.nook.media.AndroidVideoProcessor

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaModule {
    @Binds
    abstract fun metadataReader(impl: AndroidMediaMetadataReader): MediaMetadataReader

    @Binds
    abstract fun thumbnailGenerator(impl: AndroidThumbnailGenerator): ThumbnailGenerator

    @Binds
    abstract fun photoProcessor(impl: AndroidPhotoProcessor): PhotoProcessor

    @Binds
    abstract fun videoProcessor(impl: AndroidVideoProcessor): VideoProcessor

    @Binds
    abstract fun faceEngine(impl: AndroidFaceEngine): FaceEngine

    @Binds
    abstract fun pictureJudge(impl: AndroidPictureJudge): PictureJudge
}
