package io.github.vishalsng112.slatecam.core.common

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/**
 * One camera's converged 3A reading, used to match lenses during a switch.
 *
 * Exposure and white-balance gains are exactly what the HAL reported for the
 * current scene. They are a relative hint, not a calibration: the same sensor
 * under different light produces different gains, so a trim is only valid for
 * the switch that measured it.
 */
data class LensSample(
    val exposureNs: Long,
    val iso: Int,
    val wbRed: Float = 1f,
    val wbGreen: Float = 1f,
    val wbBlue: Float = 1f,
) {
    val isValid: Boolean
        get() = exposureNs > 0L &&
            iso > 0 &&
            wbRed.isFinite() && wbRed > 0f &&
            wbGreen.isFinite() && wbGreen > 0f &&
            wbBlue.isFinite() && wbBlue > 0f
}

/**
 * Relative exposure correction applied to the incoming lens.
 *
 * White balance is deliberately absent: each lens's AWB is the only colour
 * authority. Cross-sensor WB matching produced visible casts.
 */
data class LensTrim(
    val exposureGain: Float = 1f,
) {
    val isIdentity: Boolean get() = abs(exposureGain - 1f) < 1e-4f

    fun combinedWith(other: LensTrim): LensTrim =
        LensTrim(exposureGain = exposureGain * other.exposureGain)

    companion object {
        val IDENTITY = LensTrim()

        fun lerp(from: LensTrim, to: LensTrim, t: Float): LensTrim {
            val amount = t.coerceIn(0f, 1f)
            return LensTrim(
                exposureGain = from.exposureGain +
                    (to.exposureGain - from.exposureGain) * amount,
            )
        }
    }
}

/**
 * Scene statistics from the shared analysis frame, used to refine a switch
 * after both lenses have rendered the same scene.
 */
data class SceneColor(
    val red: Float,
    val green: Float,
    val blue: Float,
) {
    val luma: Float
        get() = 0.2126f * red + 0.7152f * green + 0.0722f * blue

    val isValid: Boolean
        get() = red.isFinite() && green.isFinite() && blue.isFinite() &&
            red >= 0f && green >= 0f && blue >= 0f &&
            green > 0.01f && luma > 0.01f && luma < 0.98f
}

/**
 * Automatic lens matching from HAL 3A metadata.
 *
 * This is deliberately metadata-based rather than chart-based: the operator
 * never calibrates anything. The active and standby lenses are looking at the
 * same scene, so their converged exposure values and white-balance gains are a
 * usable relative hint. Corrections are clamped hard; a large difference is
 * more likely to be a different scene or a bad HAL reading than a real sensor
 * mismatch.
 */
object LensMatch {

    /** Never move more than one stop automatically. */
    private const val MAX_EXPOSURE_STOPS = 1f

    /** The post-switch scene pass is a residual, so it is much smaller. */
    private const val MAX_REFINE_STOPS = 0.18f

    /** Reject a residual when the two frames cannot be the same scene. */
    private const val MAX_REFINE_LUMA_RATIO = 2.0f

    fun trim(active: LensSample?, target: LensSample?): LensTrim {
        if (active == null || target == null ||
            !active.isValid || !target.isValid
        ) {
            return LensTrim.IDENTITY
        }

        // Exposure value is proportional to ISO × exposure time. If the
        // target lens converges to a higher EV, reduce it to the active EV.
        val activeEv = active.iso.toDouble() * active.exposureNs.toDouble()
        val targetEv = target.iso.toDouble() * target.exposureNs.toDouble()
        val gain = if (activeEv > 0.0 && targetEv > 0.0) {
            (activeEv / targetEv).toFloat()
                .coerceIn(
                    2f.pow(-MAX_EXPOSURE_STOPS),
                    2f.pow(MAX_EXPOSURE_STOPS),
                )
        } else {
            1f
        }

        // HAL AWB gains are sensor-relative, not a shared output white point.
        // Comparing them across sensors produced strong yellow/blue casts when
        // switching between the main and ultra-wide lenses, so WB matching is
        // left to the scene residual below. Exposure matching remains useful.
        return LensTrim(exposureGain = gain)
    }

    /**
     * Residual correction after the metadata trim: compare the outgoing and
     * incoming scene averages. This is intentionally tiny because the scene can
     * move during a switch and the analysis frame is display-referred.
     */
    fun refine(outgoing: SceneColor?, incoming: SceneColor?): LensTrim {
        if (outgoing == null || incoming == null ||
            !outgoing.isValid || !incoming.isValid
        ) {
            return LensTrim.IDENTITY
        }
        val lumaRatio = outgoing.luma / incoming.luma
        if (lumaRatio < 1f / MAX_REFINE_LUMA_RATIO ||
            lumaRatio > MAX_REFINE_LUMA_RATIO
        ) {
            // More than a stop apart: the scene moved or the switch is stale.
            return LensTrim.IDENTITY
        }
        // AWB owns colour: a scene residual applied while the incoming lens is
        // still converging was itself visible as a temporary colour shift.
        val exposureGain = lumaRatio.coerceIn(
            2f.pow(-MAX_REFINE_STOPS),
            2f.pow(MAX_REFINE_STOPS),
        )
        return LensTrim(exposureGain = exposureGain)
    }

    /** Diagnostics for the switch log; no UI surface. */
    fun describe(trim: LensTrim): String {
        val stops = if (trim.exposureGain > 0f) ln(trim.exposureGain.toDouble()) / ln(2.0) else 0.0
        return String.format(
            java.util.Locale.US,
            "exposure=%.2fx (%+.2f EV)",
            trim.exposureGain,
            stops,
        )
    }
}
