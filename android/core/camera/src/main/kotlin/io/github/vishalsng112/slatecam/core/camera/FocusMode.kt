package io.github.vishalsng112.slatecam.core.camera

import android.hardware.camera2.CameraCharacteristics


object FocusMode {
    const val CONTINUOUS = "continuous"
    const val SINGLE = "single"
    const val MANUAL = "manual"

    private val order = listOf(CONTINUOUS, SINGLE, MANUAL)

    fun options(halModes: List<String>): List<String> {
        val reported = halModes.toSet()
        return buildList {
            if ("continuous_video" in reported || "continuous_picture" in reported) {
                add(CONTINUOUS)
            }
            if ("auto" in reported || "macro" in reported) add(SINGLE)
            if ("off" in reported) add(MANUAL)
        }
    }

    fun defaultFor(available: List<String>): String = when {
        CONTINUOUS in available -> CONTINUOUS
        SINGLE in available -> SINGLE
        MANUAL in available -> MANUAL
        else -> MANUAL
    }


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
        MANUAL -> CameraCharacteristics.CONTROL_AF_MODE_OFF
        else -> null
    }

    fun halName(value: Int): String? = when (value) {
        CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_VIDEO -> "continuous_video"
        CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_PICTURE -> "continuous_picture"
        CameraCharacteristics.CONTROL_AF_MODE_AUTO -> "auto"
        CameraCharacteristics.CONTROL_AF_MODE_MACRO -> "macro"
        CameraCharacteristics.CONTROL_AF_MODE_EDOF -> "edof"
        CameraCharacteristics.CONTROL_AF_MODE_OFF -> "off"
        else -> null
    }

    fun fromWire(value: String?): String? = when (value) {
        CONTINUOUS, "continuous_video", "continuous_picture", "caf", "caf-p" ->
            CONTINUOUS
        SINGLE, "auto", "macro", "edof", "af" -> SINGLE
        MANUAL, "off", "mf" -> MANUAL
        "software", "saf" -> CONTINUOUS
        else -> null
    }

    fun isAutomatic(mode: String): Boolean =
        mode == CONTINUOUS || mode == SINGLE

    fun isManual(mode: String): Boolean = mode == MANUAL

    fun isContinuous(mode: String): Boolean = mode == CONTINUOUS

    fun isKnown(mode: String): Boolean = mode in order
}
