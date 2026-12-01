package io.github.vishalsng112.slatecam.core.camera

import io.github.vishalsng112.slatecam.core.common.FlickerGrid
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/** Exposure modes exposed by the capture engine. */
enum class ExposureMode(val wireValue: String, val label: String) {
    AE("AE", "AE"),
    PROGRAM("P", "P"),
    SHUTTER_PRIORITY("S", "S"),
    MANUAL("M", "M"),
    ;

    companion object {
        val wireValues: List<String> = entries.map { it.wireValue }

        fun fromWire(value: String): ExposureMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: AE
    }
}

/** Conversion from a metered [MeterSample] to an exposure correction. */
class ExposureController(
    private val deadBandEv: Float = 0.06f,
) {
    fun correctionEv(
        sample: MeterSample,
        elapsedSeconds: Float,
        speed: Float,
    ): Float {
        val measured = sample.measuredLuma.coerceAtLeast(MIN_LUMA)
        val target = sample.targetLuma.coerceIn(MIN_LUMA, 1f)
        val errorEv = log2(target / measured)
        if (abs(errorEv) < deadBandEv) return 0f

        val normalized = speed.coerceIn(0f, 1f)
        val gain = GAIN_SLOW + (GAIN_FAST - GAIN_SLOW) * normalized
        val maxEvPerSecond = EV_PER_SECOND_SLOW +
            (EV_PER_SECOND_FAST - EV_PER_SECOND_SLOW) * normalized
        val maxStep = maxEvPerSecond *
            elapsedSeconds.coerceIn(MIN_STEP_SECONDS, MAX_STEP_SECONDS)
        return (errorEv * gain).coerceIn(-maxStep, maxStep)
    }

    fun nextIso(
        sample: MeterSample,
        currentIso: Int,
        isoMin: Int,
        isoMax: Int,
        elapsedSeconds: Float,
        speed: Float,
    ): Int {
        if (isoMin <= 0 || isoMax <= isoMin) return currentIso
        val correctionEv = correctionEv(sample, elapsedSeconds, speed)
        if (correctionEv == 0f) return currentIso
        val next = currentIso * 2f.pow(correctionEv)
        return next.roundToInt().coerceIn(isoMin, isoMax)
    }

    private companion object {
        const val MIN_STEP_SECONDS = 0.05f
        const val MAX_STEP_SECONDS = 0.5f
        const val MIN_LUMA = 1e-4f
        const val GAIN_SLOW = 0.2f
        const val GAIN_FAST = 1.0f
        const val EV_PER_SECOND_SLOW = 0.4f
        const val EV_PER_SECOND_FAST = 4.0f
    }
}

/**
 * Recording-safe shutter limits.
 *
 * The floor is two mains flicker periods:
 * - 50 Hz → 20 ms (1/50 s)
 * - 60 Hz → 16.67 ms (1/60 s)
 *
 * That avoids the low-frame-rate ghosting this camera must avoid. Faster
 * shutters stay available across the sensor's whole range. The active capture
 * frame rate can tighten the floor further, but never loosen it.
 */
object ExposureLimits {
    const val MIN_FPS_50_HZ = 50
    const val MIN_FPS_60_HZ = 60

    /** Flicker-derived ghost floor for the active anti-banding mode. */
    fun maxExposureNs(
        antibanding: String,
        region: String? = Locale.getDefault().country,
    ): Long {
        val step = FlickerGrid.stepNs(antibanding, region)
            ?: return 1_000_000_000L / MIN_FPS_50_HZ
        return step * 2L
    }

    /**
     * Clamp to the flicker ceiling, then to the capture frame period so a take
     * can never ask for a frame longer than the stream can deliver.
     */
    fun clampExposure(
        ns: Long,
        antibanding: String,
        frameRate: Int,
        region: String? = Locale.getDefault().country,
    ): Long {
        val flickerCeiling = maxExposureNs(antibanding, region)
        val frameCeiling = 1_000_000_000L / frameRate.coerceAtLeast(1)
        return ns.coerceAtMost(minOf(flickerCeiling, frameCeiling))
    }
}
