package io.github.vishalsng112.slatecam.core.camera

import kotlin.math.abs
import kotlin.math.log2

/**
 * Keeps auto-exposure from pumping on small scene changes.
 *
 * The HAL is allowed to converge normally. Once it reports `CONVERGED` for
 * several frames, the controller asks the request builder to lock AE. The lock
 * is released only when the metered luma has moved by more than [unlockEv] for
 * [unlockFrames] consecutive samples. At the analysis rate that is roughly two
 * seconds of sustained change, which filters out a hand crossing the frame, a
 * single highlight flicker or a focus hunt. After the scene has changed the HAL
 * re-converges and the controller locks again.
 *
 * This is deliberately pure Kotlin so the hysteresis is testable without a
 * device.
 */
class AeHoldController(
    private val lockAfterFrames: Int = 4,
    private val unlockEv: Float = 0.60f,
    private val unlockFrames: Int = 20,
) {

    /** True when the camera request should set CONTROL_AE_LOCK. */
    var lockRequested: Boolean = false
        private set

    private var convergedFrames = 0
    private var deviationFrames = 0
    private var referenceLuma: Float? = null
    private var currentLuma: Float? = null

    /** Latest metered luma, supplied by the analysis pass. */
    fun onLuma(luma: Float) {
        if (!luma.isFinite() || luma <= 0f) return
        currentLuma = luma
        if (!lockRequested) {
            // While unlocked the reference follows the scene; it is captured
            // only when the lock is actually taken.
            referenceLuma = luma
            deviationFrames = 0
            return
        }
        val reference = referenceLuma ?: luma.also { referenceLuma = it }
        val ev = log2(luma / reference.coerceAtLeast(MIN_LUMA))
        if (abs(ev) > unlockEv) {
            deviationFrames++
            if (deviationFrames >= unlockFrames) {
                // The scene really changed: release AE so it can converge.
                lockRequested = false
                convergedFrames = 0
                deviationFrames = 0
                referenceLuma = luma
            }
        } else {
            deviationFrames = 0
        }
    }

    /**
     * Called for every capture result.
     *
     * [converged] is true for CONTROL_AE_STATE_CONVERGED. [locked] is true for
     * CONTROL_AE_STATE_LOCKED. While a lock is requested the state is expected
     * to be LOCKED; that does not release it.
     */
    fun onFrame(converged: Boolean, locked: Boolean) {
        if (lockRequested) return
        if (converged) {
            convergedFrames++
            if (convergedFrames >= lockAfterFrames) {
                lockRequested = true
                referenceLuma = currentLuma
                deviationFrames = 0
            }
        } else if (!locked) {
            convergedFrames = 0
        }
    }

    fun reset() {
        lockRequested = false
        convergedFrames = 0
        deviationFrames = 0
        referenceLuma = null
        currentLuma = null
    }

    private companion object {
        const val MIN_LUMA = 1e-4f
    }
}
