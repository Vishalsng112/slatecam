package io.github.vishalsng112.slatecam.core.probe.eval

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.tan


object CameraRoles {

    private const val FULL_FRAME_DIAGONAL_MM = 43.266

    private const val DEFAULT_FOV_TARGET = 70.0
    private const val TELE_MAX_FOV = 50.0
    private const val ULTRAWIDE_MIN_FOV = 100.0
    private const val ULTRAWIDE_RATIO = 0.85
    private const val TELE_RATIO = 1.25
    private const val WIDE_MAIN_MIN_RATIO = 0.6
    private const val MACRO_MAX_PIXEL_RATIO = 0.25

    data class Candidate(
        val id: String,
        val facing: String,
        val hfovDeg: Double?,
        val score: Int = 0,
        val exposed: Boolean = true,
        val fixedFocus: Boolean = false,
        val pixelCount: Long = 0,
    )

    data class Role(
        val role: String,
        val basis: String,
        val confidence: String,
        val intrinsicZoomRatio: Double?,
    )

    fun classify(candidates: List<Candidate>): Map<String, Role> {
        val result = LinkedHashMap<String, Role>()
        candidates.groupBy { it.facing }.forEach { (_, group) ->
            result.putAll(classifyFacing(group))
        }
        return result
    }

    fun focalLength35mmEquivalent(
        focalLengthMm: Double?,
        sensorWidthMm: Double?,
        sensorHeightMm: Double?,
    ): Double? {
        if (focalLengthMm == null || focalLengthMm <= 0.0) return null
        val width = sensorWidthMm ?: return null
        val height = sensorHeightMm ?: return null
        if (width <= 0.0 || height <= 0.0) return null
        return focalLengthMm * FULL_FRAME_DIAGONAL_MM / hypot(width, height)
    }

    fun horizontalFovDegrees(focalLengthMm: Double?, sensorWidthMm: Double?): Double? {
        if (focalLengthMm == null || focalLengthMm <= 0.0) return null
        if (sensorWidthMm == null || sensorWidthMm <= 0.0) return null
        return 2.0 * atan((sensorWidthMm / 2.0) / focalLengthMm) * 180.0 / PI
    }

    private fun classifyFacing(group: List<Candidate>): Map<String, Role> {
        val result = LinkedHashMap<String, Role>()

        if (group.size == 1) {
            result[group.first().id] = Role(
                role = "default",
                basis = "only_camera",
                confidence = "low",
                intrinsicZoomRatio = 1.0,
            )
            return result
        }

        val valid = group.filter { it.hfovDeg != null && it.hfovDeg in 5.0..170.0 }
        group.filter { it !in valid }.forEach {
            result[it.id] = Role("unknown", "no_optical_data", "low", null)
        }
        if (valid.isEmpty()) return result
        if (valid.size == 1) {
            result[valid.first().id] = Role("default", "only_camera", "low", 1.0)
            return result
        }

        val reference = valid
            .filter { it.hfovDeg!! > TELE_MAX_FOV && it.hfovDeg < ULTRAWIDE_MIN_FOV }
            .minWithOrNull(
                compareByDescending<Candidate> { it.exposed }
                    .thenByDescending { it.score }
                    .thenBy { abs(it.hfovDeg!! - DEFAULT_FOV_TARGET) }
                    .thenBy { it.id },
            )
            ?: wideMainReference(valid)

        val refFov = reference?.hfovDeg
            ?: valid.map { it.hfovDeg!! }.sorted()[valid.size / 2]

        val roles = valid.associate { candidate ->
            val fov = candidate.hfovDeg!!
            val ratio = if (candidate === reference || fov == refFov) {
                1.0
            } else {
                tan(Math.toRadians(refFov / 2.0)) / tan(Math.toRadians(fov / 2.0))
            }
            val role = when {
                reference === candidate -> "default"
                fov >= ULTRAWIDE_MIN_FOV -> "ultrawide"
                fov <= TELE_MAX_FOV && ratio >= TELE_RATIO -> "tele"
                reference != null && ratio <= ULTRAWIDE_RATIO -> "ultrawide"
                reference != null && ratio >= TELE_RATIO -> "tele"
                reference == null ->
                    if (fov >= ULTRAWIDE_MIN_FOV) "ultrawide"
                    else if (fov <= TELE_MAX_FOV) "tele"
                    else "default"
                else -> "default"
            }
            candidate to Role(
                role = role,
                basis = if (reference != null) "fov_ratio" else "absolute_fov",
                confidence = "high",
                intrinsicZoomRatio = round(ratio),
            )
        }

        val defaults = roles.count { it.value.role == "default" }
        val anyDecisive = roles.any { it.value.role != "default" }
        val largestDefault = roles
            .filter { it.value.role == "default" }
            .maxByOrNull { it.key.pixelCount }
            ?.key
        roles.forEach { (candidate, role) ->
            val isMacro = role.role == "default" &&
                candidate.fixedFocus &&
                candidate.pixelCount > 0 &&
                largestDefault != null &&
                candidate.pixelCount <=
                largestDefault.pixelCount * MACRO_MAX_PIXEL_RATIO
            result[candidate.id] = if (isMacro) {
                role.copy(
                    role = "macro",
                    basis = "fixed_focus_small_sensor",
                    confidence = "medium",
                )
            } else {
                role.copy(
                    confidence = when {
                        role.role == "default" && (defaults > 1 || !anyDecisive) -> "medium"
                        else -> role.confidence
                    },
                )
            }
        }
        return result
    }

    private fun wideMainReference(valid: List<Candidate>): Candidate? {
        val wide = valid
            .filter { it.hfovDeg!! >= ULTRAWIDE_MIN_FOV }
            .sortedBy { it.hfovDeg!! }
        if (wide.size < 2) return null
        val main = wide.first()
        val widest = wide.last()
        val ratio = tan(Math.toRadians(main.hfovDeg!! / 2.0)) /
            tan(Math.toRadians(widest.hfovDeg!! / 2.0))
        return if (ratio >= WIDE_MAIN_MIN_RATIO) main else null
    }

    private fun round(value: Double): Double = Math.round(value * 1000.0) / 1000.0
}
