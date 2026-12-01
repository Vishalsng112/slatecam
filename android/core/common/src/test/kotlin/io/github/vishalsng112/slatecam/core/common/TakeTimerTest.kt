package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TakeTimerTest {

    @Test
    fun `elapsed time advances while running`() {
        val timer = TakeTimer()
        timer.start(1_000L)
        assertEquals(0, timer.elapsedSeconds(1_500L))
        assertEquals(3, timer.elapsedSeconds(4_000L))
    }

    @Test
    fun `pause freezes the clock`() {
        val timer = TakeTimer()
        timer.start(1_000L)
        assertTrue(timer.pause(4_000L))
        assertEquals(3, timer.elapsedSeconds(4_000L))
        assertEquals(3, timer.elapsedSeconds(9_000L))
        assertTrue(timer.isPaused)
    }

    @Test
    fun `resume removes the paused interval`() {
        val timer = TakeTimer()
        timer.start(1_000L)
        timer.pause(4_000L)
        assertTrue(timer.resume(9_000L))
        assertEquals(3, timer.elapsedSeconds(9_500L))
        assertEquals(7, timer.elapsedSeconds(13_000L))
        assertFalse(timer.isPaused)
    }

    @Test
    fun `pause and resume are idempotent`() {
        val timer = TakeTimer()
        timer.start(1_000L)
        assertTrue(timer.pause(2_000L))
        assertFalse(timer.pause(3_000L))
        assertTrue(timer.resume(4_000L))
        assertFalse(timer.resume(5_000L))
    }

    @Test
    fun `reset clears the take`() {
        val timer = TakeTimer()
        timer.start(1_000L)
        timer.pause(2_000L)
        timer.reset()
        assertFalse(timer.isRunning)
        assertEquals(0, timer.elapsedSeconds(10_000L))
    }
}
