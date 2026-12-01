package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelapsePacerTest {

    @Test
    fun `inactive pacer captures nothing`() {
        val pacer = TimelapsePacer()
        pacer.configure(0, 30, false)

        assertTrue(!pacer.isActive())
        assertNull(pacer.next(1_000))
    }

    @Test
    fun `captures at the configured interval and emits a clip timeline`() {
        val pacer = TimelapsePacer()
        pacer.configure(2_000, 30, false)

        assertEquals(0L, pacer.next(1_000_000_000L))
        assertNull(pacer.next(1_500_000_000L))
        assertEquals(33_333_333L, pacer.next(3_000_000_000L))
        assertNull(pacer.next(4_900_000_000L))
        assertEquals(66_666_666L, pacer.next(5_000_000_000L))
    }

    @Test
    fun `ntsc uses the fractional frame duration`() {
        val pacer = TimelapsePacer()
        pacer.configure(1_000, 30, true)

        assertEquals(0L, pacer.next(0L))
        assertEquals(33_366_666L, pacer.next(1_000_000_000L))
    }

    @Test
    fun `reset restarts the clip timeline`() {
        val pacer = TimelapsePacer()
        pacer.configure(1_000, 30, false)
        pacer.next(1_000_000_000L)
        pacer.next(2_000_000_000L)

        pacer.reset()

        assertEquals(0L, pacer.next(3_000_000_000L))
    }
}
