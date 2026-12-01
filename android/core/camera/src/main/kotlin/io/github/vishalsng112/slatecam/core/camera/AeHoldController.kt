package io.github.vishalsng112.slatecam.core.camera

import kotlin.math.abs
import kotlin.math.log2


class AeHoldController(
    private val lockAfterFrames: Int = 4,
    private val unlockEv: Float = 0.60f,
    private val unlockFrames: Int = 20,
) {

    var operatorLocked: Boolean = false
        private set

    private var autoLocked = false

    val lockRequested: Boolean
        get() = operatorLocked || autoLocked

    private var convergedFrames = 0
    private var deviationFrames = 0
    private var referenceLuma: Float? = null
    private var currentLuma: Float? = null

    fun onLuma(luma: Float) {
        if (!luma.isFinite() || luma <= 0f) return
        currentLuma = luma
        if (operatorLocked) return
        if (!autoLocked) {
            referenceLuma = luma
            deviationFrames = 0
            return
        }
        val reference = referenceLuma ?: luma.also { referenceLuma = it }
        val ev = log2(luma / reference.coerceAtLeast(MIN_LUMA))
        if (abs(ev) > unlockEv) {
            deviationFrames++
            if (deviationFrames >= unlockFrames) {
                autoLocked = false
                convergedFrames = 0
                deviationFrames = 0
                referenceLuma = luma
            }
        } else {
            deviationFrames = 0
        }
    }


    fun onFrame(converged: Boolean, locked: Boolean) {
        if (operatorLocked || autoLocked) return
        if (converged) {
            convergedFrames++
            if (convergedFrames >= lockAfterFrames) {
                autoLocked = true
                referenceLuma = currentLuma
                deviationFrames = 0
            }
        } else if (!locked) {
            convergedFrames = 0
        }
    }


    fun setOperatorLock(locked: Boolean) {
        operatorLocked = locked
        autoLocked = false
        convergedFrames = 0
        deviationFrames = 0
        referenceLuma = currentLuma
    }

    fun reset() {
        operatorLocked = false
        autoLocked = false
        convergedFrames = 0
        deviationFrames = 0
        referenceLuma = null
        currentLuma = null
    }

    private companion object {
        const val MIN_LUMA = 1e-4f
    }
}
