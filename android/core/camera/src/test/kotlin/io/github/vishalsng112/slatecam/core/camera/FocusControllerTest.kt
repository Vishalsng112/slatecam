package io.github.vishalsng112.slatecam.core.camera

import android.hardware.camera2.CameraCharacteristics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusControllerTest {

    @Test
    fun `continuous is the default when the lens supports it`() {
        val focus = FocusController()
        focus.bind(
            halModes = listOf("off", "auto", "continuous_picture", "continuous_video"),
            minimumFocusDistance = 5f,
        )

        assertEquals(FocusMode.CONTINUOUS, focus.mode)
        assertEquals(FocusMode.CONTINUOUS, focus.preferredMode)
        assertTrue(focus.autoFocus)
    }

    @Test
    fun `single is the default when the lens has no continuous AF`() {
        val focus = FocusController()
        focus.bind(listOf("off", "auto"), 5f)

        assertEquals(FocusMode.SINGLE, focus.mode)
        assertEquals(FocusMode.SINGLE, focus.preferredMode)
    }

    @Test
    fun `manual is the default when the lens only offers AF off`() {
        val focus = FocusController()
        focus.bind(listOf("off"), 10f)

        assertEquals(FocusMode.MANUAL, focus.mode)
        assertFalse(focus.autoFocus)
    }

    @Test
    fun `a restored operator choice overrides the default`() {
        val focus = FocusController()
        focus.restorePreferredMode(FocusMode.MANUAL)
        focus.bind(listOf("off", "continuous_video"), 5f)

        assertEquals(FocusMode.MANUAL, focus.mode)
        assertEquals(FocusMode.MANUAL, focus.preferredMode)
    }

    @Test
    fun `a persisted SAF-C choice restores as CAF`() {
        val focus = FocusController()
        focus.restorePreferredMode("software")
        focus.bind(listOf("off", "continuous_video"), 5f)

        assertEquals(FocusMode.CONTINUOUS, focus.mode)
        assertEquals(FocusMode.CONTINUOUS, focus.preferredMode)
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
    fun `capture results update the HAL report in every mode`() {
        val focus = FocusController()
        focus.bind(listOf("off", "continuous_video"), 5f)

        focus.onCaptureResult(2f, 1L)
        assertEquals(2f, focus.diopters, 0.001f)
        assertEquals(2f, focus.reportedDiopters, 0.001f)

        focus.selectManual(4f, 2L)
        focus.onCaptureResult(1.5f, 3L)
        assertEquals(1.5f, focus.reportedDiopters, 0.001f)
        assertEquals(4f, focus.targetDiopters, 0.001f)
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

        assertTrue(focus.selectMode(FocusMode.MANUAL, 0L))
        assertEquals(FocusController.PointFocus.IGNORE, focus.onPointFocus(3L))
    }

    @Test
    fun `lock freezes the reported lens distance until released`() {
        val focus = FocusController()
        focus.bind(listOf("off", "continuous_video"), 10f)
        focus.onCaptureResult(3.5f, 1L)

        assertTrue(focus.lockAvailable)
        assertTrue(focus.setLensLock(true))
        assertTrue(focus.lensLocked)
        assertEquals(3.5f, focus.lockDiopters, 0.001f)
        assertEquals(FocusMode.CONTINUOUS, focus.mode)

        focus.onCaptureResult(1.2f, 2L)
        assertEquals(3.5f, focus.diopters, 0.001f)
        assertEquals(3.5f, focus.targetDiopters, 0.001f)

        assertEquals(FocusController.PointFocus.HARDWARE, focus.onPointFocus(3L))
        assertFalse(focus.lensLocked)
        assertTrue(focus.isRelocking)
        assertTrue(focus.consumeTrigger())
        assertEquals(3.5f, focus.diopters, 0.001f)

        focus.onCaptureResult(4.4f, 4L, CameraCharacteristics.CONTROL_AF_STATE_ACTIVE_SCAN)
        assertTrue(focus.isRelocking)
        assertEquals(4.4f, focus.diopters, 0.001f)
        focus.onCaptureResult(4.6f, 5L, CameraCharacteristics.CONTROL_AF_STATE_FOCUSED_LOCKED)
        assertTrue(focus.lensLocked)
        assertEquals(4.6f, focus.lockDiopters, 0.001f)
        assertEquals(4.6f, focus.diopters, 0.001f)

        assertTrue(focus.setLensLock(false))
        assertFalse(focus.lensLocked)
    }

    @Test
    fun `tap relock freezes without an AF-state report after the timeout`() {
        val focus = FocusController()
        focus.bind(listOf("off", "continuous_video"), 10f)
        focus.onCaptureResult(2f, 1L)
        assertTrue(focus.setLensLock(true))

        assertEquals(FocusController.PointFocus.HARDWARE, focus.onPointFocus(100L))
        focus.onCaptureResult(3.2f, 1_000L)
        assertFalse(focus.lensLocked)
        focus.onCaptureResult(3.4f, 1_350L)
        assertTrue(focus.lensLocked)
        assertEquals(3.4f, focus.lockDiopters, 0.001f)
    }

    @Test
    fun `a tap in manual focus stays ignored while locked`() {
        val focus = FocusController()
        focus.bind(listOf("off", "continuous_video"), 10f)
        focus.onCaptureResult(3f, 1L)
        assertTrue(focus.setLensLock(true))
        assertTrue(focus.selectMode(FocusMode.MANUAL, 2L))
        assertTrue(focus.setLensLock(true))

        assertEquals(FocusController.PointFocus.IGNORE, focus.onPointFocus(3L))
        assertTrue(focus.lensLocked)
    }

    @Test
    fun `lock refuses a lens without a focus range or a report`() {
        val fixed = FocusController()
        fixed.bind(listOf("off", "continuous_video"), 0f)
        fixed.onCaptureResult(0f, 1L)
        assertFalse(fixed.lockAvailable)
        assertFalse(fixed.setLensLock(true))

        val lens = FocusController()
        lens.bind(listOf("off", "continuous_video"), 10f)
        assertTrue(lens.lockAvailable)
        assertFalse(lens.setLensLock(true))
    }

    @Test
    fun `unlocking a one-shot lens re-arms the trigger`() {
        val focus = FocusController()
        focus.bind(listOf("off", "auto"), 10f)
        focus.onCaptureResult(2f, 1L)
        assertTrue(focus.selectMode(FocusMode.SINGLE, 2L))
        assertTrue(focus.consumeTrigger())

        assertTrue(focus.setLensLock(true))
        assertFalse(focus.consumeTrigger())
        assertTrue(focus.setLensLock(false))
        assertTrue(focus.consumeTrigger())
    }

    @Test
    fun `selecting a mode releases the lock`() {
        val focus = FocusController()
        focus.bind(listOf("off", "continuous_video"), 10f)
        focus.onCaptureResult(4f, 1L)
        assertTrue(focus.setLensLock(true))

        assertTrue(focus.selectMode(FocusMode.MANUAL, 2L))
        assertFalse(focus.lensLocked)
    }

    @Test
    fun `unsupported mode switches are rejected`() {
        val focus = FocusController()
        focus.bind(listOf("off"), 0f)

        assertFalse(focus.selectMode(FocusMode.CONTINUOUS, 0L))
        assertEquals(FocusMode.MANUAL, focus.mode)
    }

    @Test
    fun `focus area defaults to wide`() {
        val focus = FocusController()
        assertEquals(FocusAreaMode.WIDE, focus.areaMode)
    }

    @Test
    fun `focus area modes need an AF region`() {
        val focus = FocusController()
        assertFalse(focus.setAreaMode("zone", 0))
        assertTrue(focus.setAreaMode("center", 1))
        assertEquals(FocusAreaMode.CENTER, focus.areaMode)
        assertFalse(focus.setAreaMode("spot", 0))
        assertTrue(focus.setAreaMode("spot", 1))
        assertEquals(FocusAreaMode.SPOT, focus.areaMode)
    }

    @Test
    fun `only movable areas accept a point`() {
        val focus = FocusController()
        assertTrue(focus.setAreaMode("wide", 1))
        assertFalse(focus.setAreaPoint(0.2f, 0.7f, 1))
        assertTrue(focus.setAreaMode("zone", 1))
        assertTrue(focus.setAreaPoint(0.2f, 0.7f, 1))
        assertEquals(0.2f, focus.areaX)
        assertEquals(0.7f, focus.areaY)
        assertTrue(focus.setAreaPoint(2f, -1f, 1))
        assertEquals(1f, focus.areaX)
        assertEquals(0f, focus.areaY)
    }

    @Test
    fun `a lens without AF regions falls back to wide`() {
        val focus = FocusController()
        assertTrue(focus.setAreaMode("spot", 1))
        assertTrue(focus.ensureAreaMode(0))
        assertEquals(FocusAreaMode.WIDE, focus.areaMode)
        assertFalse(focus.ensureAreaMode(1))
    }

    @Test
    fun `AF state changes are reported once`() {
        val focus = FocusController()
        assertTrue(
            focus.onAfState(CameraCharacteristics.CONTROL_AF_STATE_PASSIVE_SCAN),
        )
        assertEquals("scanning", focus.afState)
        assertFalse(
            focus.onAfState(CameraCharacteristics.CONTROL_AF_STATE_PASSIVE_SCAN),
        )
        assertTrue(
            focus.onAfState(CameraCharacteristics.CONTROL_AF_STATE_PASSIVE_FOCUSED),
        )
        assertEquals("focused", focus.afState)
        assertTrue(
            focus.onAfState(CameraCharacteristics.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED),
        )
        assertEquals("failed", focus.afState)
    }
}
