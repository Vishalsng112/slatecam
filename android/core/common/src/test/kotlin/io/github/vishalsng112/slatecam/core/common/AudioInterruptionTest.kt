package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioInterruptionTest {

    @Test
    fun `gain does not stop`() {
        assertFalse(AudioInterruption.shouldStop(1))
    }

    @Test
    fun `any loss stops`() {
        assertTrue(AudioInterruption.shouldStop(-1))
        assertTrue(AudioInterruption.shouldStop(-2))
        assertTrue(AudioInterruption.shouldStop(-3))
    }
}
