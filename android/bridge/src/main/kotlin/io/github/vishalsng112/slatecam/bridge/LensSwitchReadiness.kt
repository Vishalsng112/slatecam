package io.github.vishalsng112.slatecam.bridge

/**
 * Decides when an incoming lens may replace the held frame.
 *
 * The camera ID alone is not enough: the session must be open, any requested
 * logical zoom must have settled, and at least two incoming frames must have
 * been consumed so the texture transform is stable. Transitional frames stay
 * out of the preview and the encoder until then.
 */
internal object LensSwitchReadiness {

    const val MIN_RECEIVED_FRAMES = 2L
    const val ZOOM_TOLERANCE = 0.08f

    fun isReady(
        activeCameraId: String?,
        targetId: String?,
        isOpen: Boolean,
        pendingZoom: Boolean,
        zoomRatio: Float,
        targetZoom: Float?,
        receivedFrames: Long,
        startReceivedFrames: Long,
    ): Boolean {
        if (targetId == null || activeCameraId != targetId || !isOpen) return false
        if (pendingZoom) return false
        if (targetZoom != null && kotlin.math.abs(zoomRatio - targetZoom) > ZOOM_TOLERANCE) {
            return false
        }
        return receivedFrames - startReceivedFrames >= MIN_RECEIVED_FRAMES
    }
}
