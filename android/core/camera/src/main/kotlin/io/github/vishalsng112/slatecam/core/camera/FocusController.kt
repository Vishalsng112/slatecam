package io.github.vishalsng112.slatecam.core.camera

import android.graphics.Rect
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.MeteringRectangle
import kotlin.math.abs

enum class FocusAreaMode(val wire: String, val fraction: Float) {
    WIDE("wide", 0f),
    CENTER("center", 0.18f),
    ZONE("zone", 0.30f),
    SPOT("spot", 0.10f),
    ;

    companion object {
        fun fromWire(value: String): FocusAreaMode? =
            entries.firstOrNull { it.wire == value }

        val wireValues: List<String> = entries.map { it.wire }
    }
}


class FocusController(private val onRampNeeded: () -> Unit = {}) {

    enum class PointFocus {
        HARDWARE,

        IGNORE,
    }

    var availableModes: List<String> = emptyList()
        private set

    private var availableHalModes: List<String> = emptyList()

    var mode: String = FocusMode.CONTINUOUS
        private set

    var preferredMode: String = FocusMode.CONTINUOUS
        private set

    private var preferredChosen = false

    var autoFocusSupported: Boolean = false
        private set

    val autoFocus: Boolean get() = FocusMode.isAutomatic(mode)

    val isContinuous: Boolean get() = FocusMode.isContinuous(mode)

    var maxDiopters: Float = 0f
        private set

    var diopters: Float = 0f
        private set

    var targetDiopters: Float = 0f
        private set

    var shiftSpeed: Float = MANUAL_RAMP_SPEED
        private set

    var isRamping: Boolean = false
        private set

    var reportedDiopters: Float = 0f
        private set

    var lensLocked: Boolean = false
        private set

    var lockDiopters: Float = 0f
        private set

    var areaMode: FocusAreaMode = FocusAreaMode.WIDE
        private set

    var areaX: Float = 0.5f
        private set

    var areaY: Float = 0.5f
        private set

    var afState: String = "inactive"
        private set


    val lockAvailable: Boolean
        get() = maxDiopters > 0f && FocusMode.MANUAL in availableModes

    private var hasReport = false

    private var triggerPending = false

    val isRelocking: Boolean
        get() = relockPending

    private var relockPending = false

    private var relockSawScan = false

    private var relockSinceMs = 0L


    fun bind(halModes: List<String>, minimumFocusDistance: Float) {
        availableHalModes = halModes
        maxDiopters = minimumFocusDistance.coerceAtLeast(0f)
        availableModes = FocusMode.options(halModes)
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
        lensLocked = false
        lockDiopters = 0f
        relockPending = false
        relockSawScan = false
        hasReport = false
        isRamping = false
        triggerPending = false
    }


    fun selectMode(value: String, nowMs: Long): Boolean {
        val normalized = FocusMode.fromWire(value) ?: return false
        if (normalized !in availableModes) return false
        preferredMode = normalized
        preferredChosen = true
        mode = normalized
        lensLocked = false
        relockPending = false
        triggerPending = false
        when (normalized) {
            FocusMode.MANUAL -> {
                targetDiopters = diopters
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

    fun selectManual(value: Float, nowMs: Long): Boolean {
        if (FocusMode.MANUAL !in availableModes) return false
        if (mode != FocusMode.MANUAL) {
            selectMode(FocusMode.MANUAL, nowMs)
        }
        preferredMode = FocusMode.MANUAL
        preferredChosen = true
        lensLocked = false
        relockPending = false
        targetDiopters = value.coerceIn(0f, maxDiopters)
        isRamping = true
        triggerPending = false
        onRampNeeded()
        return true
    }

    fun setManualImmediate(value: Float, nowMs: Long): Boolean {
        if (FocusMode.MANUAL !in availableModes) return false
        if (mode != FocusMode.MANUAL) {
            selectMode(FocusMode.MANUAL, nowMs)
        }
        preferredMode = FocusMode.MANUAL
        preferredChosen = true
        lensLocked = false
        relockPending = false
        targetDiopters = value.coerceIn(0f, maxDiopters)
        diopters = targetDiopters
        isRamping = false
        triggerPending = false
        return true
    }


    fun setLensLock(locked: Boolean): Boolean {
        if (!locked) {
            if (!lensLocked) return true
            lensLocked = false
            if (mode == FocusMode.SINGLE) triggerPending = true
            return true
        }
        if (lensLocked) return true
        if (!lockAvailable || !hasReport) return false
        relockPending = false
        engageLock(reportedDiopters)
        return true
    }


    private fun beginRelock(nowMs: Long) {
        lensLocked = false
        relockPending = true
        relockSawScan = false
        relockSinceMs = nowMs
        triggerPending = true
    }

    private fun engageLock(distance: Float) {
        lensLocked = true
        lockDiopters = distance.coerceIn(0f, maxDiopters)
        diopters = lockDiopters
        targetDiopters = lockDiopters
        isRamping = false
        triggerPending = false
        relockPending = false
        relockSawScan = false
    }

    fun consumeTrigger(): Boolean {
        val pending = triggerPending
        triggerPending = false
        return pending
    }

    fun onCaptureResult(distance: Float, nowMs: Long, afState: Int? = null) {
        if (!distance.isFinite()) return
        reportedDiopters = distance
        hasReport = true
        if (relockPending) {
            when (afState) {
                CameraCharacteristics.CONTROL_AF_STATE_ACTIVE_SCAN,
                CameraCharacteristics.CONTROL_AF_STATE_PASSIVE_SCAN,
                CameraCharacteristics.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED,
                -> relockSawScan = true

                CameraCharacteristics.CONTROL_AF_STATE_FOCUSED_LOCKED,
                CameraCharacteristics.CONTROL_AF_STATE_PASSIVE_FOCUSED,
                -> if (relockSawScan) engageLock(distance)
            }
            if (relockPending && nowMs - relockSinceMs >= RELOCK_TIMEOUT_MS) {
                engageLock(distance)
            }
        }
        if (lensLocked) {
            diopters = lockDiopters
            targetDiopters = lockDiopters
            return
        }
        when (mode) {
            FocusMode.CONTINUOUS, FocusMode.SINGLE -> {
                diopters = distance
                targetDiopters = distance
            }
            FocusMode.MANUAL -> Unit
        }
    }


    fun advanceRamp(seconds: Float, nowMs: Long): Boolean {
        if (!isRamping || lensLocked) return false
        val delta = targetDiopters - diopters
        val maxStep = shiftSpeed * seconds
        val eased = delta * (1f - kotlin.math.exp(-seconds / RAMP_EASE_SECONDS))
        val step = eased.coerceIn(-maxStep, maxStep)
        if (abs(step) >= abs(delta) - 0.0001f) {
            diopters = targetDiopters
            isRamping = false
            return false
        }
        diopters += step
        return true
    }

    fun onPointFocus(nowMs: Long): PointFocus = when {
        lensLocked && mode == FocusMode.MANUAL -> PointFocus.IGNORE
        lensLocked -> {
            beginRelock(nowMs)
            PointFocus.HARDWARE
        }
        mode == FocusMode.MANUAL -> PointFocus.IGNORE
        mode == FocusMode.SINGLE -> {
            triggerPending = true
            PointFocus.HARDWARE
        }
        else -> PointFocus.HARDWARE
    }

    fun ensureAreaMode(maxRegions: Int): Boolean {
        if (maxRegions > 0 || areaMode == FocusAreaMode.WIDE) return false
        areaMode = FocusAreaMode.WIDE
        areaX = 0.5f
        areaY = 0.5f
        return true
    }

    fun setAreaMode(value: String, maxRegions: Int): Boolean {
        val normalized = FocusAreaMode.fromWire(value) ?: return false
        if (normalized != FocusAreaMode.WIDE && maxRegions <= 0) return false
        areaMode = normalized
        return true
    }

    fun setAreaPoint(x: Float, y: Float, maxRegions: Int): Boolean {
        if (maxRegions <= 0) return false
        if (areaMode != FocusAreaMode.ZONE && areaMode != FocusAreaMode.SPOT) {
            return false
        }
        areaX = x.coerceIn(0f, 1f)
        areaY = y.coerceIn(0f, 1f)
        return true
    }

    fun onAfState(value: Int?): Boolean {
        val next = when (value) {
            CameraCharacteristics.CONTROL_AF_STATE_ACTIVE_SCAN,
            CameraCharacteristics.CONTROL_AF_STATE_PASSIVE_SCAN,
            -> "scanning"

            CameraCharacteristics.CONTROL_AF_STATE_FOCUSED_LOCKED,
            CameraCharacteristics.CONTROL_AF_STATE_PASSIVE_FOCUSED,
            -> "focused"

            CameraCharacteristics.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED -> "failed"

            else -> "inactive"
        }
        if (next == afState) return false
        afState = next
        return true
    }

    fun applyTo(
        request: CaptureRequest.Builder,
        afRegion: Rect?,
        maxAfRegions: Int,
    ) {
        if (lensLocked) {
            request.set(
                CaptureRequest.CONTROL_AF_MODE,
                android.hardware.camera2.CameraCharacteristics.CONTROL_AF_MODE_OFF,
            )
            request.set(CaptureRequest.LENS_FOCUS_DISTANCE, lockDiopters)
            return
        }
        val hal = FocusMode.toHal(mode, availableHalModes)
        if (hal != null && mode != FocusMode.MANUAL) {
            request.set(CaptureRequest.CONTROL_AF_MODE, hal)
            if (maxAfRegions > 0) {
                request.set(
                    CaptureRequest.CONTROL_AF_REGIONS,
                    arrayOf(
                        if (afRegion != null) {
                            MeteringRectangle(afRegion, AF_REGION_WEIGHT)
                        } else {
                            MeteringRectangle(0, 0, 0, 0, 0)
                        },
                    ),
                )
            }
        } else {
            request.set(
                CaptureRequest.CONTROL_AF_MODE,
                android.hardware.camera2.CameraCharacteristics.CONTROL_AF_MODE_OFF,
            )
            request.set(CaptureRequest.LENS_FOCUS_DISTANCE, diopters)
        }
    }

    private companion object {
        const val AF_REGION_WEIGHT = 1000
        const val RAMP_EASE_SECONDS = 0.12f
        const val MANUAL_RAMP_SPEED = 6f

        const val RELOCK_TIMEOUT_MS = 1_200L
    }
}
