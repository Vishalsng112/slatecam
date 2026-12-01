package io.github.vishalsng112.slatecam.core.camera

import io.github.vishalsng112.slatecam.core.common.VideoCodec
import io.github.vishalsng112.slatecam.core.common.VideoColorSpace
import io.github.vishalsng112.slatecam.core.common.VideoTransfer
import kotlin.math.roundToInt

enum class RecordingResolution(val label: String, val minHeight: Int) {
    UHD_8K("8K", 4320),
    UHD_4K("4K", 2160),
    QHD_1440("1440", 1440),
    FHD_1080("1080", 1080),
    HD_720("720", 720),
    ;

    companion object {
        fun forHeight(height: Int): RecordingResolution = when {
            height >= UHD_4K.minHeight -> UHD_4K
            height >= QHD_1440.minHeight -> QHD_1440
            height >= FHD_1080.minHeight -> FHD_1080
            else -> HD_720
        }
    }
}

enum class RecordingAspect(val label: String) {
    WIDE_16_9("16:9"),
    OPEN_4_3("4:3"),
    ;

    companion object {

        fun forSize(width: Int, height: Int): RecordingAspect =
            if (height > 0 && width.toDouble() / height >= 1.5) {
                WIDE_16_9
            } else {
                OPEN_4_3
            }
    }
}

enum class RecordingBitDepth(val bits: Int) {
    EIGHT(8),
    TEN(10),
}

enum class BitrateControl(val wireValue: String) {
    VBR("vbr"),

    CBR("cbr"),
    ;

    companion object {
        fun fromWire(value: String): BitrateControl =
            entries.firstOrNull { it.wireValue == value } ?: VBR
    }
}

object RecordingBitrate {

    val cbrPresets: List<Int> = listOf(20, 40, 60, 80, 100).map { it * 1_000_000 }

    fun forPixels(
        width: Int,
        height: Int,
        fps: Int,
        bitDepth: Int = 8,
        codec: VideoCodec = VideoCodec.HEVC,
    ): Int {
        val pixels = width.toLong() * height
        val base = when {
            pixels >= 7680L * 4320 -> 120_000_000
            pixels >= 3840L * 2160 -> 40_000_000
            pixels >= 2560L * 1440 -> 20_000_000
            pixels >= 1920L * 1080 -> 12_000_000
            else -> 9_000_000
        }
        val depthScale = if (bitDepth >= 10) 1.5f else 1f
        val codecScale = if (codec == VideoCodec.AVC) 1.15f else 1f
        val scaled = base * (fps.coerceAtLeast(1) / 30f) * depthScale * codecScale
        return scaled.roundToInt().coerceAtLeast(4_000_000)
    }

    fun cbrTarget(requestedBps: Int): Int =
        cbrPresets.firstOrNull { it == requestedBps } ?: cbrPresets.first()

    fun effectiveBps(control: BitrateControl, cbrBps: Int, modeBps: Int): Int =
        if (control == BitrateControl.CBR) cbrBps else modeBps
}


data class FrameRate(val nominal: Int, val ntsc: Boolean = false) {
    val label: String
        get() = if (!ntsc) {
            "$nominal"
        } else {
            when (nominal) {
                24 -> "23.976"
                30 -> "29.97"
                60 -> "59.94"
                else -> "$nominal"
            }
        }

    val value: Double get() = if (ntsc) nominal * 1000.0 / 1001.0 else nominal.toDouble()

    companion object {
        fun ntscSibling(nominal: Int): FrameRate? = when (nominal) {
            24, 30, 60 -> FrameRate(nominal, ntsc = true)
            else -> null
        }
    }
}


data class RecordingMode(
    val id: String,
    val resolution: RecordingResolution,
    val aspect: RecordingAspect,
    val fps: Int,
    val fpsLabel: String,
    val ntsc: Boolean,
    val bitrate: Int,
    val bitDepth: RecordingBitDepth,
    val codec: VideoCodec,
    val transfer: VideoTransfer,
    val colorSpace: VideoColorSpace,
    val width: Int,
    val height: Int,
    val enabled: Boolean,
    val reason: String,
) {
    val label: String
        get() = "$width×$height · ${fpsLabel}p · ${aspect.label} · " +
            "${bitDepth.bits}-bit ${transfer.label} ${colorSpace.label} · ${codec.label}"
}


object RecordingModeCatalog {

    private data class Canonical(
        val width: Int,
        val height: Int,
        val resolution: RecordingResolution,
        val aspect: RecordingAspect,
    )

    private data class Encoding(
        val bitDepth: RecordingBitDepth,
        val codec: VideoCodec,
        val transfer: VideoTransfer,
    )


    private fun encodingsFor(nominalFps: Int): List<Encoding> = buildList {
        if (nominalFps in tenBitNominalRates) {
            add(Encoding(RecordingBitDepth.TEN, VideoCodec.HEVC, VideoTransfer.HLG))
            add(Encoding(RecordingBitDepth.TEN, VideoCodec.HEVC, VideoTransfer.SDR))
        }
        add(Encoding(RecordingBitDepth.EIGHT, VideoCodec.HEVC, VideoTransfer.SDR))
        add(Encoding(RecordingBitDepth.EIGHT, VideoCodec.AVC, VideoTransfer.SDR))
    }

    private fun canonical(width: Int, height: Int) = Canonical(
        width = width,
        height = height,
        resolution = RecordingResolution.forHeight(height),
        aspect = RecordingAspect.forSize(width, height),
    )


    private val canonicalSizes = listOf(
        7680 to 4320,
        4096 to 2160,
        3840 to 2160,
        4096 to 3072,
        3840 to 2880,
        2880 to 2160,
        2560 to 1440,
        1920 to 1080,
        1920 to 1440,
        1440 to 1080,
        1280 to 720,
    ).map { (width, height) -> canonical(width, height) }


    private val eightBitFrameRates = buildList {
        listOf(24, 25, 30, 48, 50, 60, 100, 120, 200, 240).forEach { nominal ->
            add(FrameRate(nominal))
            FrameRate.ntscSibling(nominal)?.let(::add)
        }
    }


    private val tenBitNominalRates = setOf(24, 25, 30)
    private val tenBitFrameRates = buildList {
        listOf(24, 25, 30).forEach { nominal ->
            add(FrameRate(nominal))
            FrameRate.ntscSibling(nominal)?.let(::add)
        }
    }

    private const val MIN_DYNAMIC_HEIGHT = 720

    typealias TenBitVerifier = (width: Int, height: Int, fps: Int) -> String?


    typealias EncoderVerifier =
        (width: Int, height: Int, fps: Int, bitDepth: Int, codec: VideoCodec) -> String?

    fun modesFor(
        capabilities: CameraCapabilities,
        tenBitVerifier: TenBitVerifier,
    ): List<RecordingMode> = modesFor(capabilities, tenBitVerifier) { _, _, _, _, _ -> null }

    fun modesFor(
        capabilities: CameraCapabilities,
        tenBitVerifier: TenBitVerifier,
        encoderVerifier: EncoderVerifier,
    ): List<RecordingMode> = evaluate(
        cameras = listOf(capabilities to tenBitVerifier),
        encoderVerifier = encoderVerifier,
    )

    fun commonModes(
        cameras: List<Pair<CameraCapabilities, TenBitVerifier>>,
    ): List<RecordingMode> = commonModes(cameras) { _, _, _, _, _ -> null }

    fun commonModes(
        cameras: List<Pair<CameraCapabilities, TenBitVerifier>>,
        encoderVerifier: EncoderVerifier,
    ): List<RecordingMode> {
        if (cameras.isEmpty()) return emptyList()
        return evaluate(cameras, encoderVerifier)
    }

    private fun evaluate(
        cameras: List<Pair<CameraCapabilities, TenBitVerifier>>,
        encoderVerifier: EncoderVerifier,
    ): List<RecordingMode> {
        val modes = mutableListOf<RecordingMode>()
        val sizes = candidateSizes(cameras)

        sizes.forEach { size ->
            val rates = frameRatesFor(size, cameras)
            rates.forEach { rate ->
                encodingsFor(rate.nominal).forEach { encoding ->
                    val reasons = cameras.mapNotNull { (caps, verifier) ->
                        reasonFor(
                            caps,
                            verifier,
                            encoderVerifier,
                            size,
                            rate,
                            encoding,
                        )?.let {
                            "${caps.cameraId}: $it"
                        }
                    }
                    val reason = when {
                        reasons.isEmpty() -> ""
                        cameras.size == 1 -> reasons.first().substringAfter(": ")
                        else -> reasons.joinToString("; ")
                    }
                    modes += RecordingMode(
                        id = id(
                            size.width,
                            size.height,
                            rate.label,
                            encoding.bitDepth,
                            encoding.codec,
                            encoding.transfer,
                        ),
                        resolution = size.resolution,
                        aspect = size.aspect,
                        fps = rate.nominal,
                        fpsLabel = rate.label,
                        ntsc = rate.ntsc,
                        bitrate = RecordingBitrate.forPixels(
                            size.width,
                            size.height,
                            rate.nominal,
                            encoding.bitDepth.bits,
                            encoding.codec,
                        ),
                        bitDepth = encoding.bitDepth,
                        codec = encoding.codec,
                        transfer = encoding.transfer,
                        colorSpace = VideoColorSpace.forTransfer(encoding.transfer),
                        width = size.width,
                        height = size.height,
                        enabled = reasons.isEmpty(),
                        reason = reason,
                    )
                }
            }
        }

        return modes.sortedWith(
            compareByDescending<RecordingMode> { it.enabled }
                .thenBy { familyRank(it.resolution) }
                .thenBy { if (isNominal1080(it)) 0 else 1 }
                .thenByDescending { it.width * it.height }
                .thenBy { if (it.ntsc) it.fps * 1000.0 / 1001.0 else it.fps.toDouble() }
                .thenByDescending { it.bitDepth.bits },
        )
    }

    private fun familyRank(resolution: RecordingResolution): Int = when (resolution) {
        RecordingResolution.UHD_8K -> 0
        RecordingResolution.UHD_4K -> 1
        RecordingResolution.QHD_1440 -> 2
        RecordingResolution.FHD_1080 -> 3
        RecordingResolution.HD_720 -> 4
    }


    private fun isNominal1080(mode: RecordingMode): Boolean =
        mode.resolution == RecordingResolution.FHD_1080 &&
            when (mode.aspect) {
                RecordingAspect.WIDE_16_9 -> mode.width == 1920 && mode.height == 1080
                RecordingAspect.OPEN_4_3 -> mode.width == 1440 && mode.height == 1080
            }


    private fun candidateSizes(
        cameras: List<Pair<CameraCapabilities, TenBitVerifier>>,
    ): List<Canonical> {
        val dynamic = cameras.flatMap { (caps, _) ->
            caps.sizes.asSequence()
                .filter { it.height >= MIN_DYNAMIC_HEIGHT }
                .filter { isRecordingAspect(it.width, it.height) }
                .map { canonical(it.width, it.height) }
                .toList()
        }
        return (canonicalSizes + dynamic)
            .distinctBy { it.width to it.height }
            .sortedWith(
                compareByDescending<Canonical> { it.width.toLong() * it.height }
                    .thenByDescending { it.width },
            )
    }

    private fun isRecordingAspect(width: Int, height: Int): Boolean =
        width * 9 == height * 16 || width * 3 == height * 4


    private fun frameRatesFor(
        size: Canonical,
        cameras: List<Pair<CameraCapabilities, TenBitVerifier>>,
    ): List<FrameRate> {
        val supported = mutableSetOf<FrameRate>()
        val baseline = canonicalSizes.any {
            it.width == size.width && it.height == size.height
        }
        if (baseline) supported += tenBitFrameRates
        eightBitFrameRates.forEach { rate ->
            if (cameras.any { (caps, _) ->
                    caps.supportsFrameRate(size.width, size.height, rate.nominal)
                }
            ) {
                supported += rate
            }
        }
        return supported.sortedBy { it.value }
    }

    private fun reasonFor(
        caps: CameraCapabilities,
        verifier: TenBitVerifier,
        encoderVerifier: EncoderVerifier,
        size: Canonical,
        rate: FrameRate,
        encoding: Encoding,
    ): String? {
        if (!caps.supports(size.width, size.height)) {
            return "camera does not offer ${size.width}×${size.height}"
        }
        if (!caps.supportsFrameRate(size.width, size.height, rate.nominal)) {
            return "${rate.label} fps is not supported at ${size.width}×${size.height}"
        }
        if (encoding.bitDepth == RecordingBitDepth.TEN) {
            if (!caps.tenBitClaimed) return "camera does not advertise 10-bit"
            verifier(size.width, size.height, rate.nominal)?.let { return it }
        }
        encoderVerifier(
            size.width,
            size.height,
            rate.nominal,
            encoding.bitDepth.bits,
            encoding.codec,
        )?.let { return it }
        return null
    }

    fun id(
        width: Int,
        height: Int,
        fpsLabel: String,
        bitDepth: RecordingBitDepth,
        codec: VideoCodec,
        transfer: VideoTransfer,
    ): String = "${width}x${height}@${fpsLabel}/${bitDepth.bits}-" +
        "${transfer.wireValue}-${codec.wireValue}"
}
