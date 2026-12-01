package io.github.vishalsng112.slatecam.core.probe.eval

import io.github.vishalsng112.slatecam.core.probe.model.CameraInfo


object LensEligibility {

    fun isShootLens(camera: CameraInfo): Boolean =
        camera.role != "macro" && (camera.exposed || camera.openable != false)

    fun isZoomLens(camera: CameraInfo): Boolean =
        isShootLens(camera)
}
