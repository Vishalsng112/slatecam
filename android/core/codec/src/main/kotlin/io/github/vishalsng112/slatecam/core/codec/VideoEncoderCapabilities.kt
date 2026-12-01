package io.github.vishalsng112.slatecam.core.codec

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import io.github.vishalsng112.slatecam.core.common.VideoCodec


object VideoEncoderCapabilities {

    private data class Encoder(
        val name: String,
        val video: MediaCodecInfo.VideoCapabilities?,
        val profiles: Set<Int>,
    )


    data class Selection(
        val name: String,
        val bitrateRange: IntRange,
    )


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

    fun bitrateRangeFor(
        width: Int,
        height: Int,
        fps: Int,
        bitDepth: Int,
        codec: VideoCodec,
    ): IntRange? = select(width, height, fps, bitDepth, codec)?.bitrateRange

    fun hasHardwareHevc(): Boolean = encodersByCodec[VideoCodec.HEVC].orEmpty().isNotEmpty()
}
