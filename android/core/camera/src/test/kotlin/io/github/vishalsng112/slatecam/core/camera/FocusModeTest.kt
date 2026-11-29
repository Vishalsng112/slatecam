package io.github.vishalsng112.slatecam.core.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusModeTest {

    @Test
    fun `continuous prefers video then picture`() {
        val modes = listOf("off", "auto", "continuous_picture", "continuous_video")
        assertEquals(FocusMode.CONTINUOUS, FocusMode.defaultFor(FocusMode.options(modes, false)))
        assertEquals(
            android.hardware.camera2.CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_VIDEO,
            FocusMode.toHal(FocusMode.CONTINUOUS, modes),
        )
        assertEquals(
            android.hardware.camera2.CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_PICTURE,
            FocusMode.toHal(FocusMode.CONTINUOUS, listOf("continuous_picture")),
        )
    }

    @Test
    fun `single maps to auto then macro`() {
        assertEquals(
            android.hardware.camera2.CameraCharacteristics.CONTROL_AF_MODE_AUTO,
            FocusMode.toHal(FocusMode.SINGLE, listOf("auto", "macro")),
        )
        assertEquals(
            android.hardware.camera2.CameraCharacteristics.CONTROL_AF_MODE_MACRO,
            FocusMode.toHal(FocusMode.SINGLE, listOf("macro")),
        )
    }

    @Test
    fun `options are unified and capability-gated`() {
        assertEquals(
            listOf(
                FocusMode.CONTINUOUS,
                FocusMode.SINGLE,
                FocusMode.MANUAL,
                FocusMode.SOFTWARE,
            ),
            FocusMode.options(
                listOf(
                    "continuous_video",
                    "continuous_picture",
                    "auto",
                    "macro",
                    "edof",
                    "off",
                ),
                hasSoftware = true,
            ),
        )
        assertEquals(
            listOf(FocusMode.CONTINUOUS, FocusMode.MANUAL),
            FocusMode.options(listOf("continuous_video", "off"), hasSoftware = false),
        )
    }

    @Test
    fun `manual and software both use AF off`() {
        assertEquals(
            android.hardware.camera2.CameraCharacteristics.CONTROL_AF_MODE_OFF,
            FocusMode.toHal(FocusMode.MANUAL, listOf("off")),
        )
        assertEquals(
            android.hardware.camera2.CameraCharacteristics.CONTROL_AF_MODE_OFF,
            FocusMode.toHal(FocusMode.SOFTWARE, listOf("off")),
        )
    }

    @Test
    fun `legacy persisted values map to unified modes`() {
        assertEquals(FocusMode.CONTINUOUS, FocusMode.fromWire("continuous_video"))
        assertEquals(FocusMode.SINGLE, FocusMode.fromWire("auto"))
        assertEquals(FocusMode.MANUAL, FocusMode.fromWire("off"))
        assertEquals(FocusMode.SOFTWARE, FocusMode.fromWire("software"))
        assertNull(FocusMode.fromWire("unknown"))
    }

    @Test
    fun `mode predicates are exclusive`() {
        assertTrue(FocusMode.isContinuous(FocusMode.CONTINUOUS))
        assertTrue(FocusMode.isAutomatic(FocusMode.SINGLE))
        assertFalse(FocusMode.isAutomatic(FocusMode.SOFTWARE))
        assertTrue(FocusMode.isManual(FocusMode.MANUAL))
        assertTrue(FocusMode.isSoftware(FocusMode.SOFTWARE))
    }
}
