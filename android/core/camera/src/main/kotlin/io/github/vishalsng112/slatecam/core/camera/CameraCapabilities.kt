package io.github.vishalsng112.slatecam.core.camera

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager


data class CameraSize(val width: Int, val height: Int)

data class CameraCapabilities(
    val cameraId: String,
    val facing: String,
    val hardwareLevel: String,
    val sizes: List<CameraSize>,
    val exactFrameRates: Set<Int>,
    val tenBitClaimed: Boolean,
    val afModes: List<String>,
    val zoomRange: ClosedFloatingPointRange<Float>?,

    val maxFrameRateBySize: Map<CameraSize, Int> = emptyMap(),
    val aeFrameRateRanges: List<IntRange> = emptyList(),
) {
    val autoFocusSupported: Boolean
        get() = afModes.any { it == "auto" || it == "continuous_video" }

    fun supports(width: Int, height: Int): Boolean =
        sizes.any { it.width == width && it.height == height }

    fun supportsExactFrameRate(fps: Int): Boolean = fps in exactFrameRates


    fun maxFrameRateAt(width: Int, height: Int): Int? {
        val streamLimit = maxFrameRateBySize[CameraSize(width, height)]
        val aeLimit = aeFrameRateRanges.maxOfOrNull { it.last }
        return listOfNotNull(streamLimit, aeLimit).minOrNull()
    }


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
