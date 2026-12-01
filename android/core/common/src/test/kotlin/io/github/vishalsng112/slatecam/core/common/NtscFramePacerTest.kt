package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NtscFramePacerTest {

    private fun feed(
        pacer: NtscFramePacer,
        frames: Int,
        intervalNs: Long,
        startNs: Long = 1_000_000_000L,
    ): Pair<Int, Int> {
        var ts = startNs
        var encoded = 0
        var dropped = 0
        repeat(frames) {
            if (pacer.shouldEncode(ts)) encoded++ else dropped++
            ts += intervalNs
        }
        return encoded to dropped
    }

    @Test
    fun `integer 30 fps drops one frame per 1001`() {
        val pacer = NtscFramePacer()
        pacer.configure(30, ntsc = true)
        val (encoded, dropped) = feed(pacer, 1001, 33_333_333L)
        assertEquals(1000, encoded)
        assertEquals(1, dropped)
        assertEquals("integer", pacer.cadenceLabel())
    }

    @Test
    fun `integer cadence drops again in the next period`() {
        val pacer = NtscFramePacer()
        pacer.configure(30, ntsc = true)
        feed(pacer, 1001, 33_333_333L)
        val (encoded, dropped) = feed(pacer, 1001, 33_333_333L, 2_000_000_000L)
        assertEquals(1000, encoded)
        assertEquals(1, dropped)
        assertEquals(2, pacer.droppedFrames())
    }

    @Test
    fun `fractional 29_97 cadence never drops`() {
        val pacer = NtscFramePacer()
        pacer.configure(30, ntsc = true)
        val (encoded, dropped) = feed(pacer, 2000, 33_366_666L)
        assertEquals(2000, encoded)
        assertEquals(0, dropped)
        assertEquals("fractional", pacer.cadenceLabel())
    }

    @Test
    fun `integer 24 fps drops one frame per 1001`() {
        val pacer = NtscFramePacer()
        pacer.configure(24, ntsc = true)
        val (encoded, dropped) = feed(pacer, 1001, 41_666_666L)
        assertEquals(1000, encoded)
        assertEquals(1, dropped)
    }

    @Test
    fun `integer mode never drops`() {
        val pacer = NtscFramePacer()
        pacer.configure(30, ntsc = false)
        val (encoded, dropped) = feed(pacer, 2000, 33_333_333L)
        assertEquals(2000, encoded)
        assertEquals(0, dropped)
        assertFalse(pacer.isNtsc)
    }

    @Test
    fun `reconfigure resets cadence and drop count`() {
        val pacer = NtscFramePacer()
        pacer.configure(30, ntsc = true)
        feed(pacer, 1001, 33_333_333L)
        pacer.configure(30, ntsc = true)
        assertEquals(0, pacer.droppedFrames())
        assertEquals("unknown", pacer.cadenceLabel())
        val (encoded, dropped) = feed(pacer, 1001, 33_333_333L)
        assertEquals(1000, encoded)
        assertEquals(1, dropped)
    }

    @Test
    fun `irregular gap does not poison the cadence`() {
        val pacer = NtscFramePacer()
        pacer.configure(30, ntsc = true)
        // Warm up on the integer cadence.
        feed(pacer, 30, 33_333_333L)
        // A lens-switch style gap larger than 1 s is ignored.
        pacer.shouldEncode(5_000_000_000L)
        val (encoded, dropped) = feed(pacer, 1001, 33_333_333L, 5_033_333_333L)
        assertTrue(encoded > 990)
        assertEquals(1, dropped)
    }
}
