package io.github.vishalsng112.slatecam.bridge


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
