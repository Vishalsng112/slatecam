package io.github.vishalsng112.slatecam.core.camera


data class LensTarget(
    val id: String,
    val stopRatio: Double? = null,
)


data class LensCandidate(
    val id: String,
    val physicalId: String,
    val logical: Boolean,
    val directReachable: Boolean,
    val stopRatio: Double? = null,
    val intrinsicZoomRatio: Double? = null,
)

sealed interface LensRoute {
    data class Direct(
        val cameraId: String,
        val zoomRatio: Double? = null,
    ) : LensRoute

    data class LogicalStop(
        val cameraId: String,
        val stopRatio: Double,
        val physicalCameraId: String,
    ) : LensRoute

    data class Unavailable(val reason: String) : LensRoute
}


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
