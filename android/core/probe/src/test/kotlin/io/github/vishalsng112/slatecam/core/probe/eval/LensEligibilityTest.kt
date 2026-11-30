package io.github.vishalsng112.slatecam.core.probe.eval

import io.github.vishalsng112.slatecam.core.probe.model.CameraInfo
import io.github.vishalsng112.slatecam.core.probe.model.DynamicRangeInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LensEligibilityTest {

    private fun camera(
        id: String,
        role: String,
        exposed: Boolean,
        openable: Boolean?,
    ) = CameraInfo(
        id = id,
        facing = "back",
        hardwareLevel = "level_3",
        logicalMultiCamera = false,
        dynamicRange = DynamicRangeInfo(tenBitStreams = false),
        role = role,
        exposed = exposed,
        openable = openable,
    )

    @Test
    fun `exposed wide lens is always eligible`() {
        val wide = camera("0", "default", exposed = true, openable = null)
        assertTrue(LensEligibility.isShootLens(wide))
        assertTrue(LensEligibility.isZoomLens(wide))
    }

    @Test
    fun `hidden ultrawide is eligible when the probe opened it`() {
        val ultra = camera("2", "ultrawide", exposed = false, openable = true)
        assertTrue(LensEligibility.isShootLens(ultra))
        assertTrue(LensEligibility.isZoomLens(ultra))
    }

    @Test
    fun `hidden lens with no openability verdict stays discoverable`() {
        val unknown = camera("2", "ultrawide", exposed = false, openable = null)
        assertTrue(LensEligibility.isShootLens(unknown))
        assertTrue(LensEligibility.isZoomLens(unknown))
    }

    @Test
    fun `explicitly unopenable hidden lens is excluded`() {
        val closed = camera("2", "ultrawide", exposed = false, openable = false)
        assertFalse(LensEligibility.isShootLens(closed))
        assertFalse(LensEligibility.isZoomLens(closed))
    }

    @Test
    fun `macro is never a shoot or zoom lens`() {
        val macro = camera("3", "macro", exposed = false, openable = true)
        assertFalse(LensEligibility.isShootLens(macro))
        assertFalse(LensEligibility.isZoomLens(macro))
        val exposedMacro = camera("3", "macro", exposed = true, openable = null)
        assertFalse(LensEligibility.isShootLens(exposedMacro))
        assertFalse(LensEligibility.isZoomLens(exposedMacro))
    }
}
