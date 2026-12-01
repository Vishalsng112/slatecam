package io.github.vishalsng112.slatecam.core.camera

import kotlin.math.abs
import kotlin.math.exp


class SmoothZoom(
    private val smoothingSeconds: Float = DEFAULT_SMOOTHING_SECONDS,
    private val maxLogRatePerSecond: Float = DEFAULT_MAX_LOG_RATE,
) {

    var value: Float = 1f
        private set

    var target: Float = 1f
        private set

    private var lowerBound = 1f
    private var upperBound = 1f

    val isAnimating: Boolean
        get() = abs(target - value) > SETTLE_EPSILON

    fun setBounds(lower: Float, upper: Float) {
        lowerBound = lower.coerceAtLeast(MIN_RATIO)
        upperBound = upper.coerceAtLeast(lowerBound)
        value = value.coerceIn(lowerBound, upperBound)
        target = target.coerceIn(lowerBound, upperBound)
    }

    fun snapTo(ratio: Float) {
        value = ratio.coerceIn(lowerBound, upperBound)
        target = value
    }


    fun retarget(ratio: Float): Boolean {
        target = ratio.coerceIn(lowerBound, upperBound)
        if (!isAnimating) {
            value = target
            return false
        }
        return true
    }

    fun stop() {
        target = value
    }


    fun advance(dtSeconds: Float): Boolean {
        if (!isAnimating) {
            value = target
            return false
        }
        if (dtSeconds <= 0f) return true
        val dt = dtSeconds.coerceAtMost(MAX_STEP_SECONDS)
        val diff = target - value
        val desired = if (smoothingSeconds <= 0f) {
            diff
        } else {
            diff * (1f - exp(-dt / smoothingSeconds))
        }
        val maxStep = value * (exp(maxLogRatePerSecond * dt) - 1f)
        value += desired.coerceIn(-maxStep, maxStep)
        if (!isAnimating) {
            value = target
            return false
        }
        return true
    }

    private companion object {
        const val DEFAULT_SMOOTHING_SECONDS = 0.09f

        const val DEFAULT_MAX_LOG_RATE = 6f

        const val SETTLE_EPSILON = 0.001f
        const val MAX_STEP_SECONDS = 0.064f
        const val MIN_RATIO = 0.01f
    }
}
