package io.github.vishalsng112.slatecam.core.common

import kotlin.math.exp
import kotlin.math.pow


class ExposureSmoothing(
    private val timeConstantSeconds: Float = 0.25f,
    private val maxGainEv: Float = 1.0f,
) {
    private var targetEv = 0f
    private var smoothedEv = 0f
    private var initialized = false

    fun setTargetEv(ev: Float) {
        if (!ev.isFinite()) return
        if (!initialized) {
            targetEv = ev
            smoothedEv = ev
            initialized = true
        } else {
            targetEv = ev
        }
    }

    fun advance(seconds: Float) {
        if (!initialized || seconds <= 0f) return
        val alpha = 1f - exp(-seconds / timeConstantSeconds.coerceAtLeast(0.001f))
        smoothedEv += (targetEv - smoothedEv) * alpha
    }


    fun gain(): Float {
        if (!initialized) return 1f
        val ev = (smoothedEv - targetEv).coerceIn(-maxGainEv, maxGainEv)
        return 2f.pow(ev)
    }

    fun reset() {
        targetEv = 0f
        smoothedEv = 0f
        initialized = false
    }
}
