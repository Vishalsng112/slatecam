package io.github.vishalsng112.slatecam.core.common

import kotlin.math.roundToInt

object ZebraLevel {
    const val MIN = 0.50f
    const val MAX = 1.0f

    fun clamp(value: Float): Float = value.coerceIn(MIN, MAX)

    fun percent(value: Float): Int = (clamp(value) * 100f).roundToInt()
}
