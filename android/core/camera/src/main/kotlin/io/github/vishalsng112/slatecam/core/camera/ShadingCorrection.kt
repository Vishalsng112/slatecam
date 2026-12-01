package io.github.vishalsng112.slatecam.core.camera


object ShadingCorrection {

    const val OFF = "off"
    const val FAST = "fast"
    const val HIGH_QUALITY = "high_quality"

    fun isSupported(available: List<String>): Boolean =
        FAST in available || HIGH_QUALITY in available


    fun requestedMode(available: List<String>, enabled: Boolean): String? {
        if (enabled && isSupported(available)) {
            return when {
                HIGH_QUALITY in available -> HIGH_QUALITY
                FAST in available -> FAST
                else -> OFF
            }
        }
        return if (OFF in available) OFF else null
    }
}
