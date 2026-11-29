package io.github.vishalsng112.slatecam.core.camera

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager

/**
 * Capabilities read from one camera, in a form the mode engine can compare across
 * devices and lenses.
 *
 * Android exposes different sizes, frame rates, autofocus support and dynamic
 * ranges per camera. Nothing here assumes that the main, ultra-wide, tele or
 * front camera share a configuration.
 */
data class CameraSize(val width: Int, val height: Int)

data class CameraCapabilities(
    val cameraId: String,
    val facing: String,
    val hardwareLevel: String,
    val sizes: List<CameraSize>,
    /** Exact AE frame-rate ranges, i.e. fps the camera can frame-lock. */
    val exactFrameRates: Set<Int>,
    val tenBitClaimed: Boolean,
    val afModes: List<String>,
    val zoomRange: ClosedFloatingPointRange<Float>?,
    /**
     * Highest frame rate the stream map reports for each output size.
     *
     * `CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES` is camera-wide; it cannot tell
     * an app that 4K is limited to 30 while 1080p reaches 60. The stream map's
     * per-size `minFrameDuration` can. Empty when the vendor does not report it.
     */
    val maxFrameRateBySize: Map<CameraSize, Int> = emptyMap(),
    /** All advertised AE target ranges, used as an upper bound when the map is absent. */
    val aeFrameRateRanges: List<IntRange> = emptyList(),
) {
    val autoFocusSupported: Boolean
        get() = afModes.any { it == "auto" || it == "continuous_video" }

    fun supports(width: Int, height: Int): Boolean =
        sizes.any { it.width == width && it.height == height }

    fun supportsExactFrameRate(fps: Int): Boolean = fps in exactFrameRates

    /**
     * Highest frame rate this exact size can produce, or null when the device
     * does not publish enough information. Both the per-size stream limit and
     * the camera-wide AE ceiling must allow the rate, so the lower wins.
     */
    fun maxFrameRateAt(width: Int, height: Int): Int? {
        val streamLimit = maxFrameRateBySize[CameraSize(width, height)]
        val aeLimit = aeFrameRateRanges.maxOfOrNull { it.last }
        return listOfNotNull(streamLimit, aeLimit).minOrNull()
    }

    /**
     * Whether [fps] can be requested at this size.
     *
     * Per-size stream data is authoritative when present. Otherwise fall back
     * to the exact AE ranges, preserving the older, conservative behaviour.
     */
    fun supportsFrameRate(width: Int, height: Int, fps: Int): Boolean {
        val limit = maxFrameRateAt(width, height)
        return if (limit != null) fps <= limit else supportsExactFrameRate(fps)
    }
}

object CameraCapabilitiesReader {

    fun read(context: Context, cameraId: String): CameraCapabilities? {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val c = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()
            ?: return null

        val streamMap = runCatching {
            c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        }.getOrNull()
        val outputSizes = runCatching {
            streamMap?.getOutputSizes(android.graphics.SurfaceTexture::class.java)
                ?.distinct()
                ?.sortedByDescending { it.width.toLong() * it.height }
                ?: emptyList()
        }.getOrDefault(emptyList())
        val sizes = outputSizes.map { CameraSize(it.width, it.height) }
        val maxFrameRateBySize = outputSizes.mapNotNull { size ->
            runCatching {
                streamMap?.getOutputMinFrameDuration(
                    android.graphics.SurfaceTexture::class.java,
                    size,
                )
            }.getOrNull()?.takeIf { it > 0L }?.let { durationNs ->
                CameraSize(size.width, size.height) to
                    (1_000_000_000L / durationNs).toInt()
            }
        }.toMap()

        val aeRanges = runCatching {
            c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
                ?.map { it.lower..it.upper }
                ?: emptyList()
        }.getOrDefault(emptyList())
        val exactRates = aeRanges
            .filter { it.first == it.last }
            .map { it.first }
            .toSet()

        val capabilities = runCatching {
            c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toList()
                ?: emptyList()
        }.getOrDefault(emptyList())

        val afModes = runCatching {
            c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
                ?.map(::afModeName)
                ?: emptyList()
        }.getOrDefault(emptyList())

        return CameraCapabilities(
            cameraId = cameraId,
            facing = facingName(c.get(CameraCharacteristics.LENS_FACING)),
            hardwareLevel = hardwareLevelName(
                c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL),
            ),
            sizes = sizes,
            exactFrameRates = exactRates,
            tenBitClaimed = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DYNAMIC_RANGE_TEN_BIT
                in capabilities,
            afModes = afModes,
            zoomRange = runCatching {
                c.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.let {
                    it.lower..it.upper
                }
            }.getOrNull(),
            maxFrameRateBySize = maxFrameRateBySize,
            aeFrameRateRanges = aeRanges,
        )
    }

    private fun facingName(facing: Int?): String = when (facing) {
        CameraCharacteristics.LENS_FACING_FRONT -> "front"
        CameraCharacteristics.LENS_FACING_BACK -> "back"
        CameraCharacteristics.LENS_FACING_EXTERNAL -> "external"
        else -> "unknown"
    }

    private fun hardwareLevelName(level: Int?): String = when (level) {
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "legacy"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "limited"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "full"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "level_3"
        else -> "unknown"
    }

    private fun afModeName(mode: Int): String = when (mode) {
        CameraCharacteristics.CONTROL_AF_MODE_OFF -> "off"
        CameraCharacteristics.CONTROL_AF_MODE_AUTO -> "auto"
        CameraCharacteristics.CONTROL_AF_MODE_MACRO -> "macro"
        CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_VIDEO -> "continuous_video"
        CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_PICTURE -> "continuous_picture"
        CameraCharacteristics.CONTROL_AF_MODE_EDOF -> "edof"
        else -> "mode_$mode"
    }
}
