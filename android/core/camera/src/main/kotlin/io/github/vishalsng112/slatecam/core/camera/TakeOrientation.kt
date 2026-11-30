package io.github.vishalsng112.slatecam.core.camera

/**
 * Orientation captured at record start.
 *
 * The MP4 hint and the Flutter quarter turn are take-scoped: a lens switch may
 * change the stream's sensor, but not the orientation of the clip. The GL
 * rotation is normalized by the sensor delta so an incoming stream is still
 * presented upright relative to the locked take.
 */
data class TakeOrientation(
    val rotationDegrees: Int,
    val glRotationDegrees: Int,
    val recordingOrientationHint: Int,
    val previewQuarterTurns: Int,
    val sensorOrientation: Int,
) {
    fun forSensor(sensorOrientation: Int): TakeOrientation {
        val delta = ((sensorOrientation - this.sensorOrientation) % 360 + 360) % 360
        return copy(
            rotationDegrees = (rotationDegrees + delta) % 360,
            glRotationDegrees = (glRotationDegrees + delta) % 360,
        )
    }
}
