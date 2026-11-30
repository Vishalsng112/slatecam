package io.github.vishalsng112.slatecam.core.probe.eval

import io.github.vishalsng112.slatecam.core.probe.model.CameraInfo

/**
 * Dynamic lens eligibility from probe data, not from a device list.
 *
 * Hidden cameras are usable only when the probe could open them. A `null`
 * verdict means the probe/version has no openability result, so the lens stays
 * discoverable and the session switch decides at runtime. An explicit `false`
 * stays hidden; a macro is never offered as a recording lens.
 */
object LensEligibility {

    /** A lens that can appear in the zoom rail and shoot set. */
    fun isShootLens(camera: CameraInfo): Boolean =
        camera.role != "macro" && (camera.exposed || camera.openable != false)

    /** A lens the zoom rail may switch to directly. */
    fun isZoomLens(camera: CameraInfo): Boolean =
        isShootLens(camera)
}
