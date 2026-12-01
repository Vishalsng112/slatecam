package io.github.vishalsng112.slatecam.core.camera

import android.graphics.Rect
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.MeteringRectangle
import kotlin.math.abs

/**
 * The single state machine for focus.
 *
 * All mode changes go through [selectMode], [selectManual] or
 * [selectScenario]. The controller owns:
 *
 * - the unified mode list and the HAL mode that implements it;
 * - the one-shot AF trigger flag for SINGLE mode;
 * - manual/SAF lens-distance ramping;
 * - the software contrast-AF engine.
 *
 * Invariants:
 * - `mode` is always one of [availableModes] after [bind];
 * - only SINGLE can request a one-shot AF trigger;
 * - MANUAL and SOFTWARE always write `LENS_FOCUS_DISTANCE`;
 * - the app never leaves `CONTROL_AF_TRIGGER_START` in a repeating request.
 */
class FocusController(private val onRampNeeded: () -> Unit = {}) {

    enum class PointFocus {
        /** The software engine restarted its search. */
        SOFTWARE,

        /** A HAL AF region should be applied by the caller. */
        HARDWARE,

        /** Manual focus has no depth information for a tapped point. */
        IGNORE,
    }

    var availableModes: List<String> = emptyList()
        private set

    private var availableHalModes: List<String> = emptyList()

    var mode: String = FocusMode.CONTINUOUS
        private set

    /** Last operator choice; restored on the next capable lens. */
    var preferredMode: String = FocusMode.CONTINUOUS
        private set

    private var preferredChosen = false

    var autoFocusSupported: Boolean = false
        private set

    val autoFocus: Boolean get() = FocusMode.isAutomatic(mode)

    val isContinuous: Boolean get() = FocusMode.isContinuous(mode)

    var shiftSensitivity: Float = 0.5f
        private set

    var transitionSpeed: Float = 0.5f
        private set

    var maxDiopters: Float = 0f
        private set

    var diopters: Float = 0f
        private set

    var targetDiopters: Float = 0f
        private set

    /** Current diopters-per-second ramp speed. */
    var shiftSpeed: Float = 2f
        private set

    var isRamping: Boolean = false
        private set

    var reportedDiopters: Float = 0f
        private set

    var isSearching: Boolean = false
        private set

    var settleUntilMs: Long = 0L
        private set

    private var triggerPending = false

    private val softwareFocus = SoftwareFocusEngine()
    private var softwareInitialized = false

    /**
     * Refreshes the lens capabilities and resolves the mode. The lens position
     * is reset on every bind because the new sensor has a different range.
     */
    fun bind(halModes: List<String>, minimumFocusDistance: Float) {
        availableHalModes = halModes
        maxDiopters = minimumFocusDistance.coerceAtLeast(0f)
        availableModes = FocusMode.options(halModes, hasSoftware = maxDiopters > 0f)
        autoFocusSupported = FocusMode.CONTINUOUS in availableModes ||
            FocusMode.SINGLE in availableModes
        resetLensPosition()
        mode = if (preferredChosen && preferredMode in availableModes) {
            preferredMode
        } else {
            FocusMode.defaultFor(availableModes).also {
                if (!preferredChosen) preferredMode = it
            }
        }
        if (mode == FocusMode.SOFTWARE) {
            shiftSpeed = transitionToSpeed(transitionSpeed)
            softwareInitialized = false
        }
    }

    fun restorePreferredMode(value: String) {
        val normalized = FocusMode.fromWire(value)
        if (normalized != null) {
            preferredMode = normalized
            preferredChosen = true
        }
    }

    fun resetLensPosition() {
        diopters = 0f
        targetDiopters = 0f
        reportedDiopters = 0f
        isRamping = false
        isSearching = false
        settleUntilMs = 0L
        softwareInitialized = false
        triggerPending = false
    }

    /**
     * The single mode switch. Returns false when the lens does not offer the
     * mode, so callers never silently land in an unsupported state.
     */
    fun selectMode(value: String, nowMs: Long): Boolean {
        val normalized = FocusMode.fromWire(value) ?: return false
        if (normalized !in availableModes) return false
        preferredMode = normalized
        preferredChosen = true
        mode = normalized
        isSearching = false
        triggerPending = false
        when (normalized) {
            FocusMode.MANUAL -> {
                targetDiopters = diopters
                isRamping = false
            }
            FocusMode.SOFTWARE -> {
                shiftSpeed = transitionToSpeed(transitionSpeed)
                softwareInitialized = false
                softwareFocus.reset(diopters)
                targetDiopters = diopters
                settleUntilMs = nowMs + SOFTWARE_SETTLE_MS
                isRamping = false
            }
            FocusMode.SINGLE -> {
                triggerPending = true
                isRamping = false
            }
            FocusMode.CONTINUOUS -> {
                isRamping = false
            }
        }
        return true
    }

    /** Manual focus is MANUAL plus a lens distance; moving the slider enters it. */
    fun selectManual(value: Float, nowMs: Long): Boolean {
        if (FocusMode.MANUAL !in availableModes) return false
        if (mode != FocusMode.MANUAL) {
            selectMode(FocusMode.MANUAL, nowMs)
        }
        preferredMode = FocusMode.MANUAL
        preferredChosen = true
        targetDiopters = value.coerceIn(0f, maxDiopters)
        isRamping = true
        triggerPending = false
        onRampNeeded()
        return true
    }

    /** Applies the persisted SAF tuning without changing the mode. */
    fun restoreFocusSettings(sensitivity: Float, speed: Float) {
        shiftSensitivity = sensitivity.coerceIn(0f, 1f)
        transitionSpeed = speed.coerceIn(0f, 1f)
        shiftSpeed = transitionToSpeed(transitionSpeed)
    }

    fun setShiftSensitivity(value: Float) {
        shiftSensitivity = value.coerceIn(0f, 1f)
    }

    fun setTransitionSpeed(value: Float) {
        transitionSpeed = value.coerceIn(0f, 1f)
        shiftSpeed = transitionToSpeed(transitionSpeed)
    }

    /** Consumes the one-shot trigger flag exactly once. */
    fun consumeTrigger(): Boolean {
        val pending = triggerPending
        triggerPending = false
        return pending
    }

    /** Consumes the HAL lens report for the active frame. */
    fun onCaptureResult(distance: Float, nowMs: Long) {
        reportedDiopters = distance
        when (mode) {
            FocusMode.SOFTWARE -> {
                if (!softwareInitialized) {
                    softwareInitialized = true
                    diopters = distance
                    targetDiopters = distance
                    softwareFocus.reset(distance)
                    settleUntilMs = nowMs + SOFTWARE_SETTLE_MS
                }
            }
            FocusMode.CONTINUOUS, FocusMode.SINGLE -> {
                diopters = distance
                targetDiopters = distance
            }
            FocusMode.MANUAL -> Unit
        }
    }

    /** Feeds one sharpness sample into the software engine. */
    fun onSharpness(score: Float, nowMs: Long): Boolean {
        if (mode != FocusMode.SOFTWARE) return false
        if (nowMs < settleUntilMs) return false
        val searching = isSearching
        if (!searching) {
            if (abs(targetDiopters - diopters) > SOFTWARE_SETTLED_DIOPTERS) return false
            val reportedClose =
                abs(targetDiopters - reportedDiopters) <= SOFTWARE_REPORTED_DIOPTERS
            if (!reportedClose && nowMs < settleUntilMs + SOFTWARE_REPORT_TIMEOUT_MS) {
                return false
            }
        }
        val update = softwareFocus.update(
            score = score,
            // A sweep is sampled while the lens is moving; use the position the
            // HAL reported for that frame so the peak is attributed correctly.
            currentDiopters = if (searching) reportedDiopters else diopters,
            settled = true,
            nowMs = nowMs,
            maxDiopters = maxDiopters,
            settings = SoftwareFocusSettings(shiftSensitivity, transitionSpeed),
        )
        isSearching = update.searching
        if (update.targetDiopters == targetDiopters) return false
        targetDiopters = update.targetDiopters
        shiftSpeed = transitionToSpeed(transitionSpeed)
        isRamping = true
        onRampNeeded()
        return true
    }

    /**
     * Advances the manual/SAF ramp. Returns true while it is still moving.
     *
     * The step is an exponential ease-out under a velocity cap: a long rack
     * moves at the transition speed and decelerates into the target instead of
     * arriving on a staircase of equal steps.
     */
    fun advanceRamp(seconds: Float, nowMs: Long): Boolean {
        if (!isRamping) return false
        val delta = targetDiopters - diopters
        val maxStep = shiftSpeed * seconds
        val eased = delta * (1f - kotlin.math.exp(-seconds / RAMP_EASE_SECONDS))
        val step = eased.coerceIn(-maxStep, maxStep)
        if (abs(step) >= abs(delta) - 0.0001f) {
            diopters = targetDiopters
            isRamping = false
            settleUntilMs = nowMs + RAMP_SETTLE_MS
            return false
        }
        diopters += step
        return true
    }

    /** Handles a viewfinder tap. HAL region work stays with the caller. */
    fun onPointFocus(nowMs: Long): PointFocus = when (mode) {
        FocusMode.SOFTWARE -> {
            softwareInitialized = true
            softwareFocus.reset(diopters)
            targetDiopters = diopters
            isSearching = false
            settleUntilMs = nowMs + SOFTWARE_SETTLE_MS
            PointFocus.SOFTWARE
        }
        FocusMode.MANUAL -> PointFocus.IGNORE
        FocusMode.SINGLE -> {
            triggerPending = true
            PointFocus.HARDWARE
        }
        FocusMode.CONTINUOUS -> PointFocus.HARDWARE
        else -> PointFocus.HARDWARE
    }

    /** Writes the AF / lens fields owned by this controller. */
    fun applyTo(
        request: CaptureRequest.Builder,
        afRegion: Rect?,
        maxAfRegions: Int,
    ) {
        val hal = FocusMode.toHal(mode, availableHalModes)
        if (hal != null && mode != FocusMode.MANUAL && mode != FocusMode.SOFTWARE) {
            request.set(CaptureRequest.CONTROL_AF_MODE, hal)
            if (afRegion != null && maxAfRegions > 0) {
                request.set(
                    CaptureRequest.CONTROL_AF_REGIONS,
                    arrayOf(MeteringRectangle(afRegion, AF_REGION_WEIGHT)),
                )
            }
            // START is only ever sent by the one-shot capture path. Leaving
            // TRIGGER out of the repeating request keeps the HAL from
            // restarting its AF scan when the request is re-applied.
        } else {
            request.set(CaptureRequest.CONTROL_AF_MODE, android.hardware.camera2.CameraCharacteristics.CONTROL_AF_MODE_OFF)
            request.set(CaptureRequest.LENS_FOCUS_DISTANCE, diopters)
        }
    }

    private fun transitionToSpeed(value: Float): Float =
        0.5f + 11.5f * value.coerceIn(0f, 1f)

    private companion object {
        const val AF_REGION_WEIGHT = 1000
        const val SOFTWARE_SETTLE_MS = 150L
        const val RAMP_SETTLE_MS = 120L
        const val SOFTWARE_REPORT_TIMEOUT_MS = 350L
        const val SOFTWARE_SETTLED_DIOPTERS = 0.02f
        const val SOFTWARE_REPORTED_DIOPTERS = 0.08f
        const val RAMP_EASE_SECONDS = 0.12f
    }
}
