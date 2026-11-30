package io.github.vishalsng112.slatecam.core.camera

/**
 * A requested lens, independent of where the request came from.
 *
 * The lens card, header camera circles and zoom rail all produce this target;
 * they differ only in whether they also carry a logical zoom stop.
 */
data class LensTarget(
    val id: String,
    /** Requested logical stop, or null for a plain lens selection. */
    val stopRatio: Double? = null,
)

/**
 * One routable lens from the probe report. A hidden physical sensor can be
 * directly unreachable while an eligible logical camera exposes it at a stop.
 */
data class LensCandidate(
    val id: String,
    val physicalId: String,
    val logical: Boolean,
    val directReachable: Boolean,
    /** Set for logical candidates. */
    val stopRatio: Double? = null,
    /** Intrinsic zoom of a physical candidate, when measured. */
    val intrinsicZoomRatio: Double? = null,
)

sealed interface LensRoute {
    /** Open the camera directly; an optional zoom is applied after it opens. */
    data class Direct(
        val cameraId: String,
        val zoomRatio: Double? = null,
    ) : LensRoute

    /** Switch to (or stay on) a logical camera and drive its zoom ratio. */
    data class LogicalStop(
        val cameraId: String,
        val stopRatio: Double,
        val physicalCameraId: String,
    ) : LensRoute

    data class Unavailable(val reason: String) : LensRoute
}

/**
 * Pure lens routing. All UI entry points resolve to one [LensRoute], so a lens
 * cannot behave differently depending on whether it was tapped in the shoot
 * card, the header or the zoom rail.
 */
object LensPipeline {

    fun route(target: LensTarget, candidates: List<LensCandidate>): LensRoute {
        if (target.stopRatio != null) {
            val stop = candidates.firstOrNull {
                it.logical &&
                    it.id == target.id &&
                    it.stopRatio != null &&
                    kotlin.math.abs(it.stopRatio - target.stopRatio) < STOP_TOLERANCE
            } ?: return LensRoute.Unavailable("logical stop is not in the probe report")
            return LensRoute.LogicalStop(
                cameraId = stop.id,
                stopRatio = stop.stopRatio!!,
                physicalCameraId = stop.physicalId,
            )
        }

        val candidate = candidates.firstOrNull { it.id == target.id }
            ?: return LensRoute.Unavailable("lens ${target.id} is not in the probe report")
        if (candidate.logical) {
            return LensRoute.Unavailable("logical lens ${target.id} needs a zoom stop")
        }
        if (candidate.directReachable) {
            return LensRoute.Direct(candidate.id)
        }
        val covered = candidates.firstOrNull {
            it.logical &&
                it.stopRatio != null &&
                (it.physicalId == candidate.physicalId || it.physicalId == candidate.id)
        } ?: return LensRoute.Unavailable(
            "hidden lens ${target.id} is not reachable through a logical zoom stop",
        )
        return LensRoute.LogicalStop(
            cameraId = covered.id,
            stopRatio = covered.stopRatio!!,
            physicalCameraId = candidate.id,
        )
    }

    private const val STOP_TOLERANCE = 0.02
}
