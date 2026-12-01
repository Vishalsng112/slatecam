package io.github.vishalsng112.slatecam.core.camera

import io.github.vishalsng112.slatecam.core.common.VideoCodec
import io.github.vishalsng112.slatecam.core.common.VideoTransfer
import kotlin.math.roundToInt

/** Resolution family offered by the recording-mode catalog. */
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

/** Sensor aspect family; portrait presentation is a UI concern. */
enum class RecordingAspect(val label: String) {
    WIDE_16_9("16:9"),
    OPEN_4_3("4:3"),
    ;

    companion object {
        /**
         * Wide formats (16:9 and DCI's 17:9) share the widescreen control and
         * keep their exact size in the mode label. Everything squarer is the
         * open-gate family.
         */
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

/** How the encoder spends the bitrate target. */
enum class BitrateControl(val wireValue: String) {
    /** System variable bitrate: quality scales with the scene, target as a guide. */
    VBR("vbr"),

    /** Constant bitrate: fixed target, predictable file size for takes. */
    CBR("cbr"),
    ;

    companion object {
        fun fromWire(value: String): BitrateControl =
            entries.firstOrNull { it.wireValue == value } ?: VBR
    }
}

/** Bitrate policy in one place so every consumer sees the same number. */
object RecordingBitrate {
    /**
     * Fixed CBR targets for vlog and movie takes. 20–40 Mbps covers 1080p
     * vlogging, 60–100 Mbps covers 4K movie work with headroom for grain.
     */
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

    /** Snap a request to a supported preset; unknown values fall back to 20 Mbps. */
    fun cbrTarget(requestedBps: Int): Int =
        cbrPresets.firstOrNull { it == requestedBps } ?: cbrPresets.first()

    /** Target handed to the encoder for the next take. */
    fun effectiveBps(control: BitrateControl, cbrBps: Int, modeBps: Int): Int =
        if (control == BitrateControl.CBR) cbrBps else modeBps
}

/**
 * The single recording-mode model.
 *
 * The operator-facing elements are [resolution], [aspect], [fps], [bitrate],
 * [bitDepth], [codec] and [transfer]. [width]/[height] are the concrete Camera2
 * stream size derived from the resolution and aspect; they stay for the session
 * and encoder but no caller needs to infer the family or the aspect from them.
 *
 * Codec and transfer are part of the mode rather than separate settings, so a
 * lens switch or profile cannot pair an incompatible depth/codec/range.
 */
data class RecordingMode(
    val id: String,
    val resolution: RecordingResolution,
    val aspect: RecordingAspect,
    val fps: Int,
    val bitrate: Int,
    val bitDepth: RecordingBitDepth,
    val codec: VideoCodec,
    val transfer: VideoTransfer,
    val width: Int,
    val height: Int,
    val enabled: Boolean,
    val reason: String,
) {
    val label: String
        get() = "$width×$height · ${fps}p · ${aspect.label} · " +
            "${bitDepth.bits}-bit ${transfer.label} · ${codec.label}"
}

/**
 * Builds recording modes from live camera capabilities and probe verification.
 *
 * Two callers matter:
 * - single-camera mode: modes of the active camera, full capability surface;
 * - movie/vlog mode: the intersection across a set of cameras, so one recording
 *   configuration can survive a lens switch.
 */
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

    /**
     * Every depth/codec/range combination the app can write. 10-bit is HEVC
     * only; 8-bit offers both H.264 and H.265. HLG is the ten-bit HDR path.
     */
    private fun encodingsFor(fps: Int): List<Encoding> = buildList {
        if (fps in tenBitFrameRates) {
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

    /**
     * Baseline modes every camera is evaluated against, so the UI can explain
     * why a familiar size is unavailable. Device-specific sizes are appended
     * from the live stream map; this list must never be the whole catalogue.
     */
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

    /**
     * Rates the encoder path can use. A higher rate is only offered where the
     * per-size stream map proves it; 120/240 remain 8-bit high-speed streams.
     */
    private val eightBitFrameRates = listOf(24, 25, 30, 48, 50, 60, 100, 120, 200, 240)

    /**
     * The probe verifies 10-bit per size, not per frame rate, so 10-bit stays
     * on the cinema rates until that evidence is fps-aware.
     */
    private val tenBitFrameRates = listOf(24, 25, 30)

    /** Ignore thumbnail/analysis sizes that are not real recording modes. */
    private const val MIN_DYNAMIC_HEIGHT = 720

    /** Null when 10-bit is verified for this size/rate; otherwise the reason. */
    typealias TenBitVerifier = (width: Int, height: Int, fps: Int) -> String?

    /**
     * Null when the encoder accepts this size/rate/depth/codec; otherwise the
     * reason. Keeps camera stream sizes that the selected encoder cannot
     * actually encode out of the selectable list.
     */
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

    /** Only modes enabled for every camera in the set. */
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
            rates.forEach { fps ->
                encodingsFor(fps).forEach { encoding ->
                    val reasons = cameras.mapNotNull { (caps, verifier) ->
                        reasonFor(
                            caps,
                            verifier,
                            encoderVerifier,
                            size,
                            fps,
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
                            fps,
                            encoding.bitDepth,
                            encoding.codec,
                            encoding.transfer,
                        ),
                        resolution = size.resolution,
                        aspect = size.aspect,
                        fps = fps,
                        bitrate = RecordingBitrate.forPixels(
                            size.width,
                            size.height,
                            fps,
                            encoding.bitDepth.bits,
                            encoding.codec,
                        ),
                        bitDepth = encoding.bitDepth,
                        codec = encoding.codec,
                        transfer = encoding.transfer,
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
                .thenByDescending { it.width * it.height }
                .thenBy { it.fps }
                .thenByDescending { it.bitDepth.bits },
        )
    }

    /**
     * Baseline sizes plus every live stream size that is a real 16:9 or 4:3
     * recording format. Vendors expose extra sizes (2.7K, 1440p, 8K, ...) that
     * a fixed test-device list would hide.
     */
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

    /**
     * Frame rates worth listing for a size. Baseline sizes always list the
     * cinema rates so an unavailable mode can explain itself; every other rate
     * appears only when a camera's per-size stream map proves it.
     */
    private fun frameRatesFor(
        size: Canonical,
        cameras: List<Pair<CameraCapabilities, TenBitVerifier>>,
    ): List<Int> {
        val supported = mutableSetOf<Int>()
        val baseline = canonicalSizes.any {
            it.width == size.width && it.height == size.height
        }
        if (baseline) supported += tenBitFrameRates
        eightBitFrameRates.forEach { fps ->
            if (cameras.any { (caps, _) ->
                    caps.supportsFrameRate(size.width, size.height, fps)
                }
            ) {
                supported += fps
            }
        }
        return supported.sorted()
    }

    private fun reasonFor(
        caps: CameraCapabilities,
        verifier: TenBitVerifier,
        encoderVerifier: EncoderVerifier,
        size: Canonical,
        fps: Int,
        encoding: Encoding,
    ): String? {
        if (!caps.supports(size.width, size.height)) {
            return "camera does not offer ${size.width}×${size.height}"
        }
        if (!caps.supportsFrameRate(size.width, size.height, fps)) {
            return "$fps fps is not supported at ${size.width}×${size.height}"
        }
        if (encoding.bitDepth == RecordingBitDepth.TEN) {
            if (!caps.tenBitClaimed) return "camera does not advertise 10-bit"
            // The same per-size Main10 evidence gates SDR and HLG. HLG also
            // needs the camera HLG10 session, which the probe includes in that
            // verdict; SDR only reuses the encoder half.
            verifier(size.width, size.height, fps)?.let { return it }
        }
        encoderVerifier(
            size.width,
            size.height,
            fps,
            encoding.bitDepth.bits,
            encoding.codec,
        )?.let { return it }
        return null
    }

    fun id(
        width: Int,
        height: Int,
        fps: Int,
        bitDepth: RecordingBitDepth,
        codec: VideoCodec,
        transfer: VideoTransfer,
    ): String = "${width}x${height}@${fps}/${bitDepth.bits}-" +
        "${transfer.wireValue}-${codec.wireValue}"
}
