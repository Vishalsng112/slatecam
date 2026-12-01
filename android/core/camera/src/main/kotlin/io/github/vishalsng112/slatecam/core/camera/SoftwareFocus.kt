package io.github.vishalsng112.slatecam.core.camera

/** Normalized live settings for the software focus engine. */
data class SoftwareFocusSettings(
    val shiftSensitivity: Float,
    val transitionSpeed: Float,
) {
    val sensitivity: Float get() = shiftSensitivity.coerceIn(0f, 1f)
    val speed: Float get() = transitionSpeed.coerceIn(0f, 1f)
}

/**
 * Contrast-detect autofocus over the lens focus-distance range.
 *
 * The camera is in AF OFF and the controller ramps
 * [android.hardware.camera2.CaptureRequest.LENS_FOCUS_DISTANCE] in diopters.
 * The engine consumes a sharpness score measured on the GPU luma frame:
 *
 * - while locked it watches for a scene change; shift sensitivity sets both the
 *   score drop that counts and how long it must persist;
 * - while searching it drives the lens continuously toward one end of the
 *   range, tracks the sharpest sample along the sweep, and eases back to that
 *   position when the score falls;
 * - transition speed is the lens ramp rate in the controller.
 *
 * The search is deliberately a continuous sweep, not a sequence of settled
 * steps: a step search shows as a staircase because the lens stops at every
 * target while a score is measured. Sampling during the sweep keeps the rack
 * smooth and still finds the contrast peak.
 *
 * Pure Kotlin and time-driven so the search can be tested with a synthetic
 * focus curve.
 */
class SoftwareFocusEngine {
    data class Update(
        val targetDiopters: Float,
        val searching: Boolean,
        val locked: Boolean,
    )

    private var locked = true
    private var searching = false
    private var targetDiopters = 0f
    private var lockedDiopters = 0f
    private var lockedScore = 0f
    private var bestScore = 0f
    private var bestDiopters = 0f
    private var lastScore = 0f
    private var direction = 1
    private var belowSinceMs = -1L
    private var smoothedScore = 0f
    private var hasSmoothedScore = false
    private var lockedAtMs = -1L
    private var lastUpdateMs = 0L
    private var lockVerifyPending = false
    private var lockVerifyAtMs = -1L
    private var declineSamples = 0
    private var flatSamples = 0

    /** Start a fresh acquisition at the current lens position. */
    fun reset(diopters: Float) {
        locked = true
        searching = false
        targetDiopters = diopters.coerceAtLeast(0f)
        lockedDiopters = targetDiopters
        lockedScore = 0f
        bestScore = 0f
        bestDiopters = targetDiopters
        lastScore = 0f
        direction = 1
        belowSinceMs = -1L
        smoothedScore = 0f
        hasSmoothedScore = false
        lockedAtMs = -1L
        lastUpdateMs = 0L
        lockVerifyPending = false
        lockVerifyAtMs = -1L
        declineSamples = 0
        flatSamples = 0
    }

    fun update(
        score: Float,
        currentDiopters: Float,
        settled: Boolean,
        nowMs: Long,
        maxDiopters: Float,
        settings: SoftwareFocusSettings,
    ): Update {
        if (maxDiopters <= 0f) {
            return Update(targetDiopters, searching = false, locked = true)
        }
        if (!settled) {
            return Update(targetDiopters, searching, locked)
        }
        lastUpdateMs = nowMs
        val rawScore = score.coerceAtLeast(0f)
        // EMA removes frame-to-frame sharpness noise; the raw score still gates
        // the contrast floor so a flat scene locks immediately.
        smoothedScore = if (hasSmoothedScore) {
            smoothedScore * 0.5f + rawScore * 0.5f
        } else {
            rawScore
        }
        hasSmoothedScore = true
        val measured = smoothedScore

        if (rawScore < CONTRAST_FLOOR) {
            // A flat/no-texture scene cannot be focused by contrast. Hold or
            // stop at the best position instead of hunting through noise.
            return if (locked) {
                Update(targetDiopters, searching = false, locked = true)
            } else {
                lockBest()
            }
        }

        if (locked) {
            if (lockedScore <= 0f) {
                beginSearch(measured, currentDiopters, maxDiopters)
                return Update(targetDiopters, searching = true, locked = false)
            }

            // Do not immediately re-search after a lock; let the lens and the
            // score settle. This is what stops visible hunting at the peak.
            if (lockedAtMs >= 0L && nowMs - lockedAtMs < LOCK_COOLDOWN_MS) {
                return Update(targetDiopters, searching = false, locked = true)
            }

            // The lock score came from a sample seen during the sweep. Once the
            // lens has settled at the chosen position, re-baseline from the
            // score actually measured there so a lagging peak cannot make the
            // engine re-search the moment the cooldown ends.
            if (lockVerifyPending) {
                if (lockVerifyAtMs < 0L) lockVerifyAtMs = nowMs
                if (nowMs - lockVerifyAtMs < LOCK_VERIFY_MS) {
                    return Update(targetDiopters, searching = false, locked = true)
                }
                lockedScore = measured
                lockedDiopters = currentDiopters
                targetDiopters = currentDiopters
                lockVerifyPending = false
                lockVerifyAtMs = -1L
                belowSinceMs = -1L
                return Update(targetDiopters, searching = false, locked = true)
            }

            val triggerDrop = TRIGGER_MAX - (TRIGGER_MAX - TRIGGER_MIN) *
                settings.sensitivity
            val below = measured < lockedScore * (1f - triggerDrop)
            if (!below) {
                belowSinceMs = -1L
                // Only accept a meaningfully higher score as the new lock;
                // noise must not raise the bar and cause a later false trigger.
                if (measured > lockedScore * 1.01f) {
                    lockedScore = measured
                    lockedDiopters = currentDiopters
                    targetDiopters = currentDiopters
                }
                return Update(targetDiopters, searching = false, locked = true)
            }

            if (belowSinceMs < 0L) belowSinceMs = nowMs
            val holdMs = HOLD_MAX_MS - (HOLD_MAX_MS - HOLD_MIN_MS) * settings.sensitivity
            if (nowMs - belowSinceMs < holdMs) {
                return Update(targetDiopters, searching = false, locked = true)
            }
            beginSearch(measured, currentDiopters, maxDiopters)
            return Update(targetDiopters, searching = true, locked = false)
        }

        // Searching. The lens is sweeping continuously, so this score describes
        // a position along the current move rather than a settled target.
        if (measured > bestScore) {
            bestScore = measured
            bestDiopters = currentDiopters
        }

        // Reaching the end of the range in the current direction means there is
        // no further travel to explore; settle on the best sample seen.
        if ((direction > 0 && currentDiopters >= maxDiopters - END_EPSILON) ||
            (direction < 0 && currentDiopters <= END_EPSILON)
        ) {
            return lockBest()
        }

        if (measured >= lastScore * SCORE_NOISE) {
            declineSamples = 0
            flatSamples = 0
            lastScore = measured
            // Keep the target at the range end so the lens never stops between
            // samples; the controller ramps at the transition speed.
            targetDiopters = rangeEnd(maxDiopters)
            return Update(targetDiopters, searching = true, locked = false)
        }

        if (measured < lastScore * (1f - SEARCH_FALL)) {
            declineSamples++
            flatSamples = 0
            if (declineSamples >= DECLINE_SAMPLES) return lockBest()
            targetDiopters = rangeEnd(maxDiopters)
            return Update(targetDiopters, searching = true, locked = false)
        }

        // A score that is merely flat is noise, not a fall. A plateau means the
        // sweep has reached the broad peak; stop at the best sample.
        declineSamples = 0
        flatSamples++
        if (flatSamples >= FLAT_SAMPLES) return lockBest()
        targetDiopters = rangeEnd(maxDiopters)
        return Update(targetDiopters, searching = true, locked = false)
    }

    private fun beginSearch(
        score: Float,
        currentDiopters: Float,
        maxDiopters: Float,
    ) {
        locked = false
        searching = true
        bestScore = score
        bestDiopters = currentDiopters
        lastScore = score
        belowSinceMs = -1L
        declineSamples = 0
        flatSamples = 0
        lockVerifyPending = false
        lockVerifyAtMs = -1L
        // Sweep toward the far side of the range; the score trend decides where
        // the peak is and the controller eases back once it is found.
        direction = if (currentDiopters < maxDiopters / 2f) 1 else -1
        targetDiopters = rangeEnd(maxDiopters)
    }

    private fun rangeEnd(maxDiopters: Float): Float =
        if (direction > 0) maxDiopters else 0f

    private fun lockBest(): Update {
        locked = true
        searching = false
        lockedAtMs = lastUpdateMs
        targetDiopters = bestDiopters.coerceAtLeast(0f)
        lockedDiopters = targetDiopters
        lockedScore = bestScore
        belowSinceMs = -1L
        declineSamples = 0
        flatSamples = 0
        lockVerifyPending = true
        lockVerifyAtMs = -1L
        return Update(targetDiopters, searching = false, locked = true)
    }

    private companion object {
        const val CONTRAST_FLOOR = 0.0025f
        const val TRIGGER_MIN = 0.08f
        const val TRIGGER_MAX = 0.40f
        const val HOLD_MIN_MS = 700L
        const val HOLD_MAX_MS = 3_000L
        const val LOCK_COOLDOWN_MS = 800L
        const val LOCK_VERIFY_MS = 500L
        const val SCORE_NOISE = 1.005f
        const val SEARCH_FALL = 0.015f
        const val DECLINE_SAMPLES = 2
        const val FLAT_SAMPLES = 3
        const val END_EPSILON = 0.01f
    }
}
