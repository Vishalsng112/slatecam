package io.github.vishalsng112.slatecam.core.codec

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import io.github.vishalsng112.slatecam.core.common.VideoCodec

/**
 * Hardware video encoder limits, read once from MediaCodec.
 *
 * Camera streams and encoders do not share a size list: a sensor can expose
 * 4096×3072 while the encoder stops at 3840 or requires 96-pixel alignment.
 * Enabling such a mode lets the operator pick a take that cannot start, so the
 * recording-mode catalog asks this object before advertising a mode.
 */
object VideoEncoderCapabilities {

    private data class Encoder(
        val name: String,
        val video: MediaCodecInfo.VideoCapabilities?,
        val profiles: Set<Int>,
    )

    /**
     * The encoder that will be configured for the take. Its [bitrateRange] is
     * the authority for CBR, not the union of every hardware encoder: the
     * first accepted encoder may be much narrower than a second one.
     */
    data class Selection(
        val name: String,
        val bitrateRange: IntRange,
    )

    /**
     * Standard video sizes a hardware encoder accepts even when
     * `isSizeSupported` rejects them for alignment. MediaCodec's alignment
     * rule is stricter than the encoder: the MTK HEVC encoder accepts
     * 1920×1080 in a real take but reports `isSizeSupported(1920,1080) = false`
     * because 1080 is not a multiple of its 16-line alignment. The probe
     * encode proves the stream; a size is only relaxed when it is a standard
     * recording size inside the advertised width/height ranges.
     */
    private val standardSizes = setOf(
        7680 to 4320,
        4096 to 3072,
        4096 to 2160,
        3840 to 2880,
        3840 to 2160,
        2880 to 2160,
        2560 to 1440,
        1920 to 1440,
        1920 to 1080,
        1440 to 1080,
        1280 to 720,
        960 to 720,
    )

    /**
     * Encoder accepts this size and rate. Alignment is the primary gate;
     * a standard size inside the advertised ranges falls back to the range
     * check because the take itself is the final verification.
     */
    private fun accepts(
        video: MediaCodecInfo.VideoCapabilities?,
        width: Int,
        height: Int,
        fps: Int,
    ): Boolean {
        video ?: return false
        val aligned = runCatching { video.isSizeSupported(width, height) }
            .getOrDefault(false)
        val standard = (width to height) in standardSizes &&
            width in video.supportedWidths &&
            height in video.supportedHeights
        if (!aligned && !standard) return false
        val rateOk = runCatching {
            fps <= video.getSupportedFrameRatesFor(width, height).upper
        }.getOrDefault(fps <= video.supportedFrameRates.upper)
        return rateOk
    }

    private val encodersByCodec: Map<VideoCodec, List<Encoder>> by lazy {
        VideoCodec.entries.associateWith { codec ->
            runCatching {
                MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
                    .filter {
                        it.isEncoder &&
                            codec.mimeType in it.supportedTypes &&
                            it.isHardwareAccelerated
                    }
                    .mapNotNull { info ->
                        runCatching {
                            val capabilities = info.getCapabilitiesForType(codec.mimeType)
                            Encoder(
                                name = info.name,
                                video = capabilities.videoCapabilities,
                                profiles = capabilities.profileLevels
                                    .map { it.profile }
                                    .toSet(),
                            )
                        }.getOrNull()
                    }
            }.getOrDefault(emptyList())
        }
    }

    /**
     * Null when at least one hardware encoder for [codec] accepts the mode;
     * otherwise the plain-language reason to show next to the disabled mode.
     */
    fun reasonFor(
        width: Int,
        height: Int,
        fps: Int,
        bitDepth: Int,
        codec: VideoCodec,
    ): String? {
        if (bitDepth >= 10 && codec != VideoCodec.HEVC) {
            return "10-bit recording requires H.265"
        }
        val tenBit = bitDepth >= 10
        val encoders = encodersByCodec[codec].orEmpty()
        if (encoders.isEmpty()) {
            return "no hardware ${codec.label} encoder"
        }
        val main10 = MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10
        for (encoder in encoders) {
            if (tenBit && main10 !in encoder.profiles) continue
            if (accepts(encoder.video, width, height, fps)) return null
        }
        val depth = if (tenBit) "10-bit " else ""
        return "encoder cannot record ${depth}${width}×${height} @ ${fps} fps " +
            "as ${codec.label}"
    }

    /**
     * First hardware encoder that accepts the mode, with its own bitrate
     * range. The recorder configures this exact codec name so the clamp and
     * the take cannot disagree about which encoder is in use.
     */
    fun select(
        width: Int,
        height: Int,
        fps: Int,
        bitDepth: Int,
        codec: VideoCodec,
    ): Selection? {
        if (bitDepth >= 10 && codec != VideoCodec.HEVC) return null
        val tenBit = bitDepth >= 10
        val main10 = MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10
        for (encoder in encodersByCodec[codec].orEmpty()) {
            if (tenBit && main10 !in encoder.profiles) continue
            val video = encoder.video ?: continue
            if (accepts(video, width, height, fps)) {
                val range = video.bitrateRange
                return Selection(encoder.name, range.lower..range.upper)
            }
        }
        return null
    }

    /** Bitrate range of the encoder [select] would configure. */
    fun bitrateRangeFor(
        width: Int,
        height: Int,
        fps: Int,
        bitDepth: Int,
        codec: VideoCodec,
    ): IntRange? = select(width, height, fps, bitDepth, codec)?.bitrateRange

    /** True when the device has any hardware HEVC encoder at all. */
    fun hasHardwareHevc(): Boolean = encodersByCodec[VideoCodec.HEVC].orEmpty().isNotEmpty()
}
