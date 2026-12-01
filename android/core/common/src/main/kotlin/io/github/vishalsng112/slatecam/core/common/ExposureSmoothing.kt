package io.github.vishalsng112.slatecam.core.common

import kotlin.math.exp
import kotlin.math.pow

/**
 * Temporal smoothing for camera exposure changes.
 *
 * The camera's exposure grid is discrete: HAL AE and the compensation steps
 * move in whole sensor or EV steps, which reads as a staircase on a slow
 * transition. This smoother follows the actual exposure in the log domain and
 * returns a gain that cancels the step, then lets the gain return to 1 as the
 * smoothed value catches up. The analysis pass keeps the raw frame; only the
 * displayed/encoded image is smoothed.
 *
 * Pure Kotlin so the step response is testable without a camera.
 */
class ExposureSmoothing(
    private val timeConstantSeconds: Float = 0.25f,
    private val maxGainEv: Float = 1.0f,
) {
    private var targetEv = 0f
    private var smoothedEv = 0f
    private var initialized = false

    /** Feed the exposure actually used for the next frame. */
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

    /** Advance the displayed exposure toward the target. */
    fun advance(seconds: Float) {
        if (!initialized || seconds <= 0f) return
        val alpha = 1f - exp(-seconds / timeConstantSeconds.coerceAtLeast(0.001f))
        smoothedEv += (targetEv - smoothedEv) * alpha
    }

    /**
     * Multiplier that cancels the current step and eases the image to the new
     * exposure. Bounded so a large request cannot create an extreme gain.
     */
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
