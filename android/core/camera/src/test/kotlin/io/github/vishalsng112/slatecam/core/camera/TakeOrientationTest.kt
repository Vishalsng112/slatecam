package io.github.vishalsng112.slatecam.core.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class TakeOrientationTest {

    private val portraitBack = TakeOrientation(
        rotationDegrees = 90,
        glRotationDegrees = 90,
        recordingOrientationHint = 90,
        previewQuarterTurns = 1,
        sensorOrientation = 90,
    )

    @Test
    fun `same sensor keeps the locked take values`() {
        assertEquals(portraitBack, portraitBack.forSensor(90))
    }

    @Test
    fun `different sensor only adjusts the gl rotation`() {
        val front = portraitBack.forSensor(270)
        assertEquals(270, front.glRotationDegrees)
        assertEquals(270, front.rotationDegrees)
        assertEquals(90, front.recordingOrientationHint)
        assertEquals(1, front.previewQuarterTurns)
    }

    @Test
    fun `hint and quarter turn are immutable for the take`() {
        val rotated = portraitBack.forSensor(0)
        assertEquals(portraitBack.recordingOrientationHint, rotated.recordingOrientationHint)
        assertEquals(portraitBack.previewQuarterTurns, rotated.previewQuarterTurns)
    }
}
