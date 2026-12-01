package io.github.vishalsng112.slatecam.core.camera

import android.hardware.camera2.CameraCharacteristics

/**
 * Unified focus modes.
 *
 * Camera2 exposes several AF variants (continuous video/picture, auto, macro,
 * EDOF). They are not independent operator choices: video continuous AF always
 * prefers `CONTINUOUS_VIDEO`, and a one-shot acquisition is `SINGLE`. The UI
 * therefore sees four modes only:
 *
 * - [CONTINUOUS] — HAL continuous AF (video or picture variant).
 * - [SINGLE] — one-shot HAL AF, triggered by a mode change or a tap.
 * - [MANUAL] — AF off, lens distance driven by the UI.
 * - [SOFTWARE] — app contrast AF (SAF).
 */
object FocusMode {
    const val CONTINUOUS = "continuous"
    const val SINGLE = "single"
    const val MANUAL = "manual"
    const val SOFTWARE = "software"

    private val order = listOf(CONTINUOUS, SINGLE, MANUAL, SOFTWARE)

    /**
     * Modes this lens can actually run. SAF needs a focus-distance range and
     * AF OFF; a fixed-focus lens gets no manual or software entry.
     */
    fun options(halModes: List<String>, hasSoftware: Boolean): List<String> {
        val reported = halModes.toSet()
        return buildList {
            if ("continuous_video" in reported || "continuous_picture" in reported) {
                add(CONTINUOUS)
            }
            if ("auto" in reported || "macro" in reported) add(SINGLE)
            if ("off" in reported) add(MANUAL)
            if (hasSoftware && "off" in reported) add(SOFTWARE)
        }
    }

    /** SAF is the default where the lens can run it; CAF stays one tap away. */
    fun defaultFor(available: List<String>): String = when {
        SOFTWARE in available -> SOFTWARE
        CONTINUOUS in available -> CONTINUOUS
        SINGLE in available -> SINGLE
        MANUAL in available -> MANUAL
        else -> MANUAL
    }

    /**
     * Camera2 AF mode for a unified mode. `CONTINUOUS` prefers the video
     * variant, `SINGLE` prefers plain AUTO; both fall back within their family.
     */
    fun toHal(mode: String, halModes: List<String>): Int? = when (mode) {
        CONTINUOUS -> when {
            "continuous_video" in halModes ->
                CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_VIDEO
            "continuous_picture" in halModes ->
                CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            else -> null
        }
        SINGLE -> when {
            "auto" in halModes -> CameraCharacteristics.CONTROL_AF_MODE_AUTO
            "macro" in halModes -> CameraCharacteristics.CONTROL_AF_MODE_MACRO
            else -> null
        }
        MANUAL, SOFTWARE -> CameraCharacteristics.CONTROL_AF_MODE_OFF
        else -> null
    }

    /** Camera2 mode name used only to build the capability list at bind time. */
    fun halName(value: Int): String? = when (value) {
        CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_VIDEO -> "continuous_video"
        CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_PICTURE -> "continuous_picture"
        CameraCharacteristics.CONTROL_AF_MODE_AUTO -> "auto"
        CameraCharacteristics.CONTROL_AF_MODE_MACRO -> "macro"
        CameraCharacteristics.CONTROL_AF_MODE_EDOF -> "edof"
        CameraCharacteristics.CONTROL_AF_MODE_OFF -> "off"
        else -> null
    }

    /** Map persisted/legacy wire values to a unified mode. */
    fun fromWire(value: String?): String? = when (value) {
        CONTINUOUS, "continuous_video", "continuous_picture", "caf", "caf-p" ->
            CONTINUOUS
        SINGLE, "auto", "macro", "edof", "af" -> SINGLE
        MANUAL, "off", "mf" -> MANUAL
        SOFTWARE, "saf" -> SOFTWARE
        else -> null
    }

    fun isAutomatic(mode: String): Boolean =
        mode == CONTINUOUS || mode == SINGLE

    fun isSoftware(mode: String): Boolean = mode == SOFTWARE

    fun isManual(mode: String): Boolean = mode == MANUAL

    fun isContinuous(mode: String): Boolean = mode == CONTINUOUS

    fun isKnown(mode: String): Boolean = mode in order
}
