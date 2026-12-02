package io.github.vishalsng112.slatecam.core.camera

import android.view.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayRotationTest {

    @Test
    fun `natural portrait panel maps rotation to portrait and landscape`() {
        assertTrue(DisplayRotation.isPortrait(Surface.ROTATION_0, panelLandscape = false))
        assertFalse(DisplayRotation.isPortrait(Surface.ROTATION_90, panelLandscape = false))
        assertTrue(DisplayRotation.isPortrait(Surface.ROTATION_180, panelLandscape = false))
        assertFalse(DisplayRotation.isPortrait(Surface.ROTATION_270, panelLandscape = false))
    }

    @Test
    fun `natural landscape panel inverts the portrait mapping`() {
        assertFalse(DisplayRotation.isPortrait(Surface.ROTATION_0, panelLandscape = true))
        assertTrue(DisplayRotation.isPortrait(Surface.ROTATION_90, panelLandscape = true))
        assertFalse(DisplayRotation.isPortrait(Surface.ROTATION_180, panelLandscape = true))
        assertTrue(DisplayRotation.isPortrait(Surface.ROTATION_270, panelLandscape = true))
    }

    @Test
    fun `reverse landscape is rotation 270 on a portrait panel`() {
        assertFalse(DisplayRotation.isReverseLandscape(Surface.ROTATION_90, false))
        assertTrue(DisplayRotation.isReverseLandscape(Surface.ROTATION_270, false))
    }

    @Test
    fun `reverse landscape is rotation 180 on a landscape panel`() {
        assertFalse(DisplayRotation.isReverseLandscape(Surface.ROTATION_0, true))
        assertTrue(DisplayRotation.isReverseLandscape(Surface.ROTATION_180, true))
    }

    @Test
    fun `portrait panel keeps the sensor rotation in every portrait orientation`() {
        assertEquals(90, DisplayRotation.glRotation(90, Surface.ROTATION_0, false))
        assertEquals(90, DisplayRotation.glRotation(90, Surface.ROTATION_180, false))
        assertEquals(270, DisplayRotation.glRotation(270, Surface.ROTATION_0, false))
    }

    @Test
    fun `portrait panel flips reverse landscape by 180 degrees`() {
        assertEquals(90, DisplayRotation.glRotation(90, Surface.ROTATION_90, false))
        assertEquals(270, DisplayRotation.glRotation(90, Surface.ROTATION_270, false))
        assertEquals(0, DisplayRotation.glRotation(180, Surface.ROTATION_270, false))
    }

    @Test
    fun `landscape panel uses rotation 180 as the reverse landscape`() {
        assertEquals(90, DisplayRotation.glRotation(90, Surface.ROTATION_0, true))
        assertEquals(270, DisplayRotation.glRotation(90, Surface.ROTATION_180, true))
        assertEquals(90, DisplayRotation.glRotation(90, Surface.ROTATION_90, true))
    }
}
