package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EncoderPauseOffsetTest {

    @Test
    fun `no pause means no offset`() {
        val offset = EncoderPauseOffset()
        assertEquals(0L, offset.offsetNs())
        assertFalse(offset.isPaused)
    }

    @Test
    fun `paused interval is removed once`() {
        val offset = EncoderPauseOffset()
        assertTrue(offset.pause(1_000_000_000L))
        assertTrue(offset.resume(4_000_000_000L))
        assertEquals(3_000_000_000L, offset.offsetNs())
        // A second resume does nothing.
        assertFalse(offset.resume(5_000_000_000L))
        assertEquals(3_000_000_000L, offset.offsetNs())
    }

    @Test
    fun `two pauses accumulate`() {
        val offset = EncoderPauseOffset()
        offset.pause(1_000L)
        offset.resume(2_000L)
        offset.pause(5_000L)
        offset.resume(8_000L)
        assertEquals(4_000L, offset.offsetNs())
    }

    @Test
    fun `reset clears the offset`() {
        val offset = EncoderPauseOffset()
        offset.pause(1_000L)
        offset.resume(3_000L)
        offset.reset()
        assertEquals(0L, offset.offsetNs())
        assertFalse(offset.isPaused)
    }
}
