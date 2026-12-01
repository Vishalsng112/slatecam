package io.github.vishalsng112.slatecam.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseTimelineTest {

    @Test
    fun `samples inside a pause are dropped and later samples shift`() {
        val timeline = PauseTimeline()
        timeline.pause(2_000)
        timeline.resume(5_000)

        assertTrue(timeline.isInsidePause(3_000))
        assertFalse(timeline.isInsidePause(6_000))
        assertEquals(3_000, timeline.offsetAt(6_000))

        val samples = listOf(
            GyroSample(1_000, 1f, 0f, 0f),
            GyroSample(3_000, 2f, 0f, 0f),
            GyroSample(4_500, 3f, 0f, 0f),
            GyroSample(6_000, 4f, 0f, 0f),
        )
        val compressed = timeline.compressSamples(samples)
        assertEquals(2, compressed.size)
        assertEquals(1_000, compressed[0].timestampNs)
        assertEquals(3_000, compressed[1].timestampNs)
        assertEquals(4f, compressed[1].x)
    }

    @Test
    fun `multiple pauses subtract cumulatively`() {
        val timeline = PauseTimeline()
        timeline.pause(2_000)
        timeline.resume(5_000)
        timeline.pause(7_000)
        timeline.resume(8_000)

        assertEquals(3_000, timeline.offsetAt(6_000))
        assertEquals(4_000, timeline.offsetAt(9_000))
    }

    @Test
    fun `closing an open pause at stop compresses the tail`() {
        val timeline = PauseTimeline()
        timeline.pause(2_000)
        assertTrue(timeline.close(5_000))
        assertFalse(timeline.isPaused)
        assertEquals(3_000, timeline.offsetAt(6_000))
    }

    @Test
    fun `a zero length pause is ignored`() {
        val timeline = PauseTimeline()
        timeline.pause(5_000)
        timeline.resume(5_000)

        assertEquals(0, timeline.offsetAt(6_000))
    }
}
