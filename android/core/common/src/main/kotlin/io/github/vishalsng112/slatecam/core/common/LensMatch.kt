package io.github.vishalsng112.slatecam.core.common

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow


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


object LensMatch {

    private const val MAX_EXPOSURE_STOPS = 1f

    private const val MAX_REFINE_STOPS = 0.18f

    private const val MAX_REFINE_LUMA_RATIO = 2.0f

    fun trim(active: LensSample?, target: LensSample?): LensTrim {
        if (active == null || target == null ||
            !active.isValid || !target.isValid
        ) {
            return LensTrim.IDENTITY
        }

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

        return LensTrim(exposureGain = gain)
    }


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
            return LensTrim.IDENTITY
        }
        val exposureGain = lumaRatio.coerceIn(
            2f.pow(-MAX_REFINE_STOPS),
            2f.pow(MAX_REFINE_STOPS),
        )
        return LensTrim(exposureGain = exposureGain)
    }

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
