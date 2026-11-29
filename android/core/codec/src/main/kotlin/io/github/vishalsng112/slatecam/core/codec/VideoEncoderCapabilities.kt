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
            val video = encoder.video ?: continue
            val sizeOk = runCatching { video.isSizeSupported(width, height) }
                .getOrDefault(false)
            if (!sizeOk) continue
            val rateOk = runCatching {
                fps <= video.getSupportedFrameRatesFor(width, height).upper
            }.getOrDefault(true)
            if (rateOk) return null
        }
        val depth = if (tenBit) "10-bit " else ""
        return "encoder cannot record ${depth}${width}×${height} @ ${fps} fps " +
            "as ${codec.label}"
    }

    /**
     * Encoder bitrate range that accepts this mode, merged across matching
     * hardware encoders. Null when the mode itself is unsupported.
     */
    fun bitrateRangeFor(
        width: Int,
        height: Int,
        fps: Int,
        bitDepth: Int,
        codec: VideoCodec,
    ): IntRange? {
        if (bitDepth >= 10 && codec != VideoCodec.HEVC) return null
        val tenBit = bitDepth >= 10
        val main10 = MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10
        var low = Int.MAX_VALUE
        var high = Int.MIN_VALUE
        encodersByCodec[codec].orEmpty().forEach { encoder ->
            if (tenBit && main10 !in encoder.profiles) return@forEach
            val video = encoder.video ?: return@forEach
            if (!runCatching { video.isSizeSupported(width, height) }.getOrDefault(false)) {
                return@forEach
            }
            val rateOk = runCatching {
                fps <= video.getSupportedFrameRatesFor(width, height).upper
            }.getOrDefault(true)
            if (!rateOk) return@forEach
            val range = video.bitrateRange
            low = minOf(low, range.lower)
            high = maxOf(high, range.upper)
        }
        return if (low <= high) low..high else null
    }

    /** True when the device has any hardware HEVC encoder at all. */
    fun hasHardwareHevc(): Boolean = encodersByCodec[VideoCodec.HEVC].orEmpty().isNotEmpty()
}
