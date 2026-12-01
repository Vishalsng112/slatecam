package io.github.vishalsng112.slatecam.core.camera

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow


object ManualWhiteBalance {

    const val WIRE_VALUE = "manual"

    const val MIN_KELVIN = 2000
    const val MAX_KELVIN = 10000
    const val DEFAULT_KELVIN = 5600

    const val MIN_TINT = -100
    const val MAX_TINT = 100
    const val DEFAULT_TINT = 0

    private const val MIN_GAIN = 0.25f
    private const val MAX_GAIN = 4f

    private val PRESETS = listOf(
        WhiteBalancePreset("incandescent", 2856),
        WhiteBalancePreset("warm_fluorescent", 3000),
        WhiteBalancePreset("fluorescent", 4230),
        WhiteBalancePreset("twilight", 4500),
        WhiteBalancePreset("daylight", 5500),
        WhiteBalancePreset("cloudy", 6500),
        WhiteBalancePreset("shade", 7500),
    )

    fun clampKelvin(kelvin: Int): Int = kelvin.coerceIn(MIN_KELVIN, MAX_KELVIN)

    fun clampTint(tint: Int): Int = tint.coerceIn(MIN_TINT, MAX_TINT)


    fun presetFor(kelvin: Int, awbModes: List<String>): WhiteBalancePreset? {
        val target = clampKelvin(kelvin)
        return PRESETS
            .filter { it.mode in awbModes }
            .minByOrNull { abs(it.cct - target) }
    }

    fun presetForMode(mode: String): WhiteBalancePreset? =
        PRESETS.firstOrNull { it.mode == mode }


    fun restoreMode(
        current: String,
        awbModes: List<String>,
        manualSupported: Boolean,
    ): String = when {
        current == WIRE_VALUE && manualSupported -> WIRE_VALUE
        current == "off" && manualSupported -> WIRE_VALUE
        current in awbModes && current != WIRE_VALUE -> current
        "auto" in awbModes -> "auto"
        else -> awbModes.firstOrNull() ?: "auto"
    }


    fun residualGains(kelvin: Int, tint: Int, baseCct: Int): WhiteBalanceGains {
        val target = illuminantRgb(kelvin)
        val base = illuminantRgb(baseCct)
        val greenRatio = base[1] / target[1].coerceAtLeast(1e-4f)
        val tintScale = 1f + (clampTint(tint) / 100f) * 0.5f
        val red = (base[0] / target[0].coerceAtLeast(1e-4f)) / greenRatio * tintScale
        val blue = (base[2] / target[2].coerceAtLeast(1e-4f)) / greenRatio * tintScale
        return WhiteBalanceGains(
            red = red.coerceIn(MIN_GAIN, MAX_GAIN),
            green = 1f,
            blue = blue.coerceIn(MIN_GAIN, MAX_GAIN),
        )
    }

    fun illuminantRgb(kelvin: Int): FloatArray {
        val t = clampKelvin(kelvin) / 100f
        val red = if (t <= 66.0) {
            255.0
        } else {
            329.698727446 * (t - 60.0).pow(-0.1332047592)
        }
        val green = if (t <= 66.0) {
            99.4708025861 * ln(t) - 161.1195681661
        } else {
            288.1221695283 * (t - 60.0).pow(-0.0755148492)
        }
        val blue = when {
            t >= 66.0 -> 255.0
            t <= 19.0 -> 0.0
            else -> 138.5177312231 * ln(t - 10.0) - 305.0447927307
        }
        return floatArrayOf(
            (red / 255.0).toFloat().coerceIn(0f, 1f),
            (green / 255.0).toFloat().coerceIn(0f, 1f),
            (blue / 255.0).toFloat().coerceIn(0f, 1f),
        )
    }
}

data class WhiteBalancePreset(val mode: String, val cct: Int)

data class WhiteBalanceGains(
    val red: Float,
    val green: Float,
    val blue: Float,
)
