package io.github.vishalsng112.slatecam.core.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusControllerTest {

    @Test
    fun `software is the default when the lens has a focus range`() {
        val focus = FocusController()
        focus.bind(
            halModes = listOf("off", "auto", "continuous_picture", "continuous_video"),
            minimumFocusDistance = 5f,
        )

        assertEquals(FocusMode.SOFTWARE, focus.mode)
        assertEquals(FocusMode.SOFTWARE, focus.preferredMode)
        assertFalse(focus.autoFocus)
    }

    @Test
    fun `a restored operator choice overrides the SAF default`() {
        val focus = FocusController()
        focus.restorePreferredMode(FocusMode.CONTINUOUS)
        focus.bind(listOf("off", "continuous_video"), 5f)

        assertEquals(FocusMode.CONTINUOUS, focus.mode)
        assertEquals(FocusMode.CONTINUOUS, focus.preferredMode)
    }

    @Test
    fun `software is offered last and only when a range exists`() {
        val focus = FocusController()
        focus.bind(listOf("continuous_video", "off"), 4.5f)

        assertEquals(
            listOf(FocusMode.CONTINUOUS, FocusMode.MANUAL, FocusMode.SOFTWARE),
            focus.availableModes,
        )
        assertEquals(FocusMode.SOFTWARE, focus.mode)
    }

    @Test
    fun `a lens without a focus range hides software and manual is gated by off`() {
        val focus = FocusController()
        focus.bind(listOf("off", "auto"), 0f)

        assertFalse(FocusMode.SOFTWARE in focus.availableModes)
        assertTrue(FocusMode.MANUAL in focus.availableModes)
        assertEquals(FocusMode.SINGLE, focus.mode)

        focus.bind(listOf("auto"), 0f)
        assertFalse(FocusMode.MANUAL in focus.availableModes)
        assertEquals(FocusMode.SINGLE, focus.mode)
    }

    @Test
    fun `preferred mode follows the operator across lenses`() {
        val focus = FocusController()
        focus.bind(listOf("off", "continuous_video"), 5f)
        assertTrue(focus.selectMode(FocusMode.CONTINUOUS, 0L))

        focus.bind(listOf("off"), 0f)
        assertEquals(FocusMode.MANUAL, focus.mode)
        assertEquals(FocusMode.CONTINUOUS, focus.preferredMode)

        focus.bind(listOf("off", "continuous_video"), 5f)
        assertEquals(FocusMode.CONTINUOUS, focus.mode)
    }

    @Test
    fun `manual selects manual mode and ramps to the target`() {
        val focus = FocusController()
        focus.bind(listOf("off", "continuous_video"), 5f)

        assertTrue(focus.selectManual(4f, 0L))
        assertEquals(FocusMode.MANUAL, focus.mode)
        assertEquals(FocusMode.MANUAL, focus.preferredMode)
        assertEquals(4f, focus.targetDiopters, 0.001f)
        assertTrue(focus.isRamping)

        var now = 0L
        while (focus.advanceRamp(0.033f, now)) now += 33L
        assertEquals(4f, focus.diopters, 0.001f)
    }

    @Test
    fun `restored SAF tuning does not change the active mode`() {
        val focus = FocusController()
        focus.bind(listOf("off", "continuous_video"), 5f)
        assertTrue(focus.selectMode(FocusMode.CONTINUOUS, 0L))

        focus.restoreFocusSettings(sensitivity = 0.2f, speed = 0.15f)

        assertEquals(FocusMode.CONTINUOUS, focus.mode)
        assertEquals(0.2f, focus.shiftSensitivity, 0.001f)
        assertEquals(0.15f, focus.transitionSpeed, 0.001f)
    }

    @Test
    fun `tapped focus routes by mode and only single triggers`() {
        val focus = FocusController()
        focus.bind(listOf("off", "auto", "continuous_video"), 5f)
        assertTrue(focus.selectMode(FocusMode.CONTINUOUS, 0L))

        assertEquals(FocusController.PointFocus.HARDWARE, focus.onPointFocus(0L))
        assertFalse(focus.consumeTrigger())

        assertTrue(focus.selectMode(FocusMode.SINGLE, 0L))
        assertTrue(focus.consumeTrigger())
        assertFalse(focus.consumeTrigger())
        assertEquals(FocusController.PointFocus.HARDWARE, focus.onPointFocus(1L))
        assertTrue(focus.consumeTrigger())

        assertTrue(focus.selectMode(FocusMode.SOFTWARE, 0L))
        assertEquals(FocusController.PointFocus.SOFTWARE, focus.onPointFocus(2L))

        assertTrue(focus.selectMode(FocusMode.MANUAL, 0L))
        assertEquals(FocusController.PointFocus.IGNORE, focus.onPointFocus(3L))
    }

    @Test
    fun `unsupported mode switches are rejected`() {
        val focus = FocusController()
        focus.bind(listOf("off"), 0f)

        assertFalse(focus.selectMode(FocusMode.CONTINUOUS, 0L))
        assertEquals(FocusMode.MANUAL, focus.mode)
    }
}
