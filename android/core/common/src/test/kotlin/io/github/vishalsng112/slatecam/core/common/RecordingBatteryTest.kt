package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingBatteryTest {

    @Test
    fun `low level unplugged stops`() {
        assertTrue(RecordingBattery.shouldStop(5, false))
        assertTrue(RecordingBattery.shouldStop(2, false))
    }

    @Test
    fun `charging or healthy level does not stop`() {
        assertFalse(RecordingBattery.shouldStop(5, true))
        assertFalse(RecordingBattery.shouldStop(6, false))
        assertFalse(RecordingBattery.shouldStop(100, false))
    }

    @Test
    fun `unknown level does not stop`() {
        assertFalse(RecordingBattery.shouldStop(null, false))
    }
}
