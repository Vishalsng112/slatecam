package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExposureSmoothingTest {

    @Test
    fun `identity until the first exposure sample`() {
        val smoothing = ExposureSmoothing()
        assertEquals(1f, smoothing.gain(), 1e-5f)
        smoothing.advance(1f)
        assertEquals(1f, smoothing.gain(), 1e-5f)
    }

    @Test
    fun `a positive step is cancelled then eased in`() {
        val smoothing = ExposureSmoothing(timeConstantSeconds = 0.1f)
        smoothing.setTargetEv(0f)
        smoothing.advance(1f)

        smoothing.setTargetEv(0.333f)
        // The first frame cancels the step instead of showing it.
        assertTrue(smoothing.gain() < 0.85f)
        val first = smoothing.gain()

        smoothing.advance(0.1f)
        val second = smoothing.gain()
        assertTrue("gain should rise toward 1: $first -> $second", second > first)

        repeat(50) { smoothing.advance(0.1f) }
        assertEquals(1f, smoothing.gain(), 1e-3f)
    }

    @Test
    fun `a negative step is cancelled with a brighter gain`() {
        val smoothing = ExposureSmoothing(timeConstantSeconds = 0.1f)
        smoothing.setTargetEv(1f)
        smoothing.advance(1f)

        smoothing.setTargetEv(0.667f)
        assertTrue(smoothing.gain() > 1.15f)
        repeat(50) { smoothing.advance(0.1f) }
        assertEquals(1f, smoothing.gain(), 1e-3f)
    }

    @Test
    fun `gain is bounded for a very large jump`() {
        val smoothing = ExposureSmoothing(timeConstantSeconds = 0.1f, maxGainEv = 1f)
        smoothing.setTargetEv(0f)
        smoothing.advance(1f)
        smoothing.setTargetEv(5f)
        assertEquals(0.5f, smoothing.gain(), 1e-4f)
    }

    @Test
    fun `reset makes the next sample the new reference`() {
        val smoothing = ExposureSmoothing()
        smoothing.setTargetEv(2f)
        smoothing.advance(1f)
        smoothing.reset()
        smoothing.setTargetEv(4f)
        assertEquals(1f, smoothing.gain(), 1e-5f)
    }
}
