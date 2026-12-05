package io.github.kibyte_crew.nook.media

import io.github.kibyte_crew.nook.data.media.CompressionLevel
import kotlin.math.max
import kotlin.math.min

/** Whether a video is worth compressing, and to what. Pure, so it can be reasoned about. */
internal data class VideoPlan(val scaleToShortSide: Int?, val videoBitrate: Int, val limitFrameRate: Boolean) {
    companion object {
        const val MAX_SHORT_SIDE = 1080
        const val MAX_FRAME_RATE = 60
        private const val HEVC_HIGH = 9_000_000
        private const val HEVC_MEDIUM = 5_000_000
        private const val H264_HIGH = 12_000_000
        private const val H264_MEDIUM = 7_000_000
        private const val MIN_BITRATE = 2_000_000
        private const val FULL_HD_PIXELS = 1920.0 * 1080
        private const val WELL_ABOVE = 1.5

        /** At 1080p or less, only a bitrate above this is worth compressing. */
        fun limit(width: Int, height: Int, hevc: Boolean, level: CompressionLevel): Int =
            (target(width, height, hevc, level) * WELL_ABOVE).toInt()

        private fun target(width: Int, height: Int, hevc: Boolean, level: CompressionLevel): Int {
            val scale = min(1.0, MAX_SHORT_SIDE.toDouble() / min(width, height))
            val pixels = width * scale * height * scale
            val high = level == CompressionLevel.HIGH
            val full = when {
                hevc -> if (high) HEVC_HIGH else HEVC_MEDIUM
                else -> if (high) H264_HIGH else H264_MEDIUM
            }
            return max(MIN_BITRATE, (full * min(1.0, pixels / FULL_HD_PIXELS)).toInt())
        }

        /** Null if the video is already at 1080p or less with a reasonable bitrate. */
        fun of(
            width: Int,
            height: Int,
            bitrate: Int,
            frameRate: Int,
            hevc: Boolean,
            level: CompressionLevel
        ): VideoPlan? {
            val shortSide = min(width, height)
            val target = target(width, height, hevc, level)
            if (shortSide <= MAX_SHORT_SIDE && bitrate <= limit(width, height, hevc, level)) return null
            return VideoPlan(
                scaleToShortSide = MAX_SHORT_SIDE.takeIf { shortSide > MAX_SHORT_SIDE },
                videoBitrate = if (bitrate > 0) min(target, bitrate) else target,
                limitFrameRate = frameRate > MAX_FRAME_RATE
            )
        }
    }
}
