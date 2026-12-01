package io.github.vishalsng112.slatecam.core.camera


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
