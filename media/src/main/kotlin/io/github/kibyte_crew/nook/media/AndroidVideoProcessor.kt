package io.github.kibyte_crew.nook.media

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.media.CompressionLevel
import io.github.kibyte_crew.nook.data.media.KeptDetail
import io.github.kibyte_crew.nook.data.media.KeptReason
import io.github.kibyte_crew.nook.data.media.ProcessingResult
import io.github.kibyte_crew.nook.data.media.VideoProcessor
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.math.min
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Compresses a video to at most 1080p and 60 fps, HEVC where the phone can encode it in hardware,
 * otherwise H.264. HDR is converted to standard range. Audio is copied as it is. The result is
 * only used if it is at least a quarter smaller.
 */
@OptIn(UnstableApi::class)
class AndroidVideoProcessor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: AppDispatchers
) : VideoProcessor {
    private data class Source(val width: Int, val height: Int, val bitrate: Int, val frameRate: Int)

    override suspend fun process(
        source: File,
        workDir: File,
        level: CompressionLevel,
        onProgress: (Int) -> Unit
    ): ProcessingResult {
        val info = withContext(dispatchers.io) { read(source) } ?: return ProcessingResult.Kept(KeptReason.UNREADABLE)
        val hevc = hasHardwareHevcEncoder()
        val plan = VideoPlan.of(info.width, info.height, info.bitrate, info.frameRate, hevc, level)
            ?: return ProcessingResult.Kept(
                KeptReason.NOT_NEEDED,
                KeptDetail(info.width, info.height, info.bitrate, VideoPlan.limit(info.width, info.height, hevc, level))
            )

        val output = File(workDir, "video.mp4")
        // The transformer has to be driven from one thread with a looper.
        val exported = withContext(dispatchers.main) { export(source, output, plan, hevc, onProgress) }
        return withContext(dispatchers.io) { judge(source, output.takeIf { exported }) }
    }

    private fun judge(source: File, output: File?): ProcessingResult {
        if (output != null && output.length() > source.length() * MAX_SIZE_PERCENT / 100) {
            return ProcessingResult.Kept(KeptReason.NOT_SMALLER, KeptDetail(resultBytes = output.length()))
        }
        val result = output?.let(::read)
        return if (result == null) {
            ProcessingResult.Kept(KeptReason.UNREADABLE)
        } else {
            ProcessingResult.Replaced(output, "mp4", result.width, result.height)
        }
    }

    private suspend fun export(
        source: File,
        output: File,
        plan: VideoPlan,
        hevc: Boolean,
        onProgress: (Int) -> Unit
    ): Boolean = coroutineScope {
        val effects = buildList {
            plan.scaleToShortSide?.let { add(Presentation.createForShortSide(it)) }
            if (plan.limitFrameRate) {
                add(FrameDropEffect.createDefaultFrameDropEffect(VideoPlan.MAX_FRAME_RATE.toFloat()))
            }
        }
        val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(source)))
            .setEffects(Effects(emptyList(), effects))
            .build()
        val composition = Composition.Builder(EditedMediaItemSequence.withAudioAndVideoFrom(listOf(item)))
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
            .build()
        val encoders = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(plan.videoBitrate).build())
            .setEnableFallback(true)
            .build()
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(if (hevc) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264)
            .setEncoderFactory(encoders)
            .build()
        val progress = launch {
            val holder = ProgressHolder()
            while (isActive) {
                delay(PROGRESS_MS)
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
            }
        }
        try {
            suspendCancellableCoroutine { continuation ->
                transformer.addListener(
                    object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) =
                            continuation.resume(true)

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) = continuation.resume(false)
                    }
                )
                transformer.start(composition, output.path)
            }
        } catch (e: CancellationException) {
            // Here rather than in invokeOnCancellation, which runs on the caller's thread: the
            // transformer may only be touched on the one that started it, and this resumes there.
            transformer.cancel()
            throw e
        } finally {
            progress.cancel()
        }
    }

    private fun read(file: File): Source? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            fun number(key: Int) = retriever.extractMetadata(key)?.toIntOrNull() ?: 0
            val rotation = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            var width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            var height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            if (rotation % HALF_TURN != 0) width = height.also { height = width }
            val bitrate = number(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            Source(width, height, bitrate, frameRate(file)).takeIf { min(width, height) > 0 }
        } catch (_: RuntimeException) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun frameRate(file: File): Int {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.path)
            (0 until extractor.trackCount)
                .map(extractor::getTrackFormat)
                .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }
                ?.takeIf { it.containsKey(MediaFormat.KEY_FRAME_RATE) }
                ?.getNumber(MediaFormat.KEY_FRAME_RATE)
                ?.toInt() ?: 0
        } catch (_: IOException) {
            0
        } finally {
            extractor.release()
        }
    }

    private fun hasHardwareHevcEncoder() = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { codec ->
        codec.isEncoder &&
            codec.isHardwareAccelerated &&
            codec.supportedTypes.any { it.equals(MimeTypes.VIDEO_H265, ignoreCase = true) }
    }

    private companion object {
        const val MAX_SIZE_PERCENT = 75
        const val PROGRESS_MS = 500L
        const val HALF_TURN = 180
    }
}
