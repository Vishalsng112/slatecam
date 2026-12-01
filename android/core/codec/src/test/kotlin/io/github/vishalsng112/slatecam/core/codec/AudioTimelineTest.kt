package io.github.vishalsng112.slatecam.core.codec

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioTimelineTest {

    @Test
    fun `audio before the video origin starts negative`() {
        val pts = AudioTimeline.ptsUs(
            audioOriginNs = 1_000_000_000L,
            videoOriginNs = 1_200_000_000L,
            framesRead = 0,
            sampleRate = 48_000,
        )
        assertEquals(-200_000L, pts)
    }

    @Test
    fun `audio reaches zero when the first video frame arrives`() {
        val pts = AudioTimeline.ptsUs(
            audioOriginNs = 1_000_000_000L,
            videoOriginNs = 1_200_000_000L,
            framesRead = 9_600, // 200 ms at 48 kHz
            sampleRate = 48_000,
        )
        assertEquals(0L, pts)
    }

    @Test
    fun `audio after the video origin preserves the gap`() {
        val pts = AudioTimeline.ptsUs(
            audioOriginNs = 1_000_000_000L,
            videoOriginNs = 900_000_000L,
            framesRead = 4_800, // 100 ms
            sampleRate = 48_000,
        )
        assertEquals(200_000L, pts)
    }

    @Test
    fun `frames before origin matches the gap`() {
        assertEquals(
            9_600L,
            AudioTimeline.framesBeforeOrigin(1_000_000_000L, 1_200_000_000L, 48_000),
        )
        assertEquals(
            0L,
            AudioTimeline.framesBeforeOrigin(1_200_000_000L, 1_000_000_000L, 48_000),
        )
    }

    @Test
    fun `sample rate change is reflected in the mapping`() {
        val at48 = AudioTimeline.ptsUs(0L, 0L, 44_100, 44_100)
        val at44 = AudioTimeline.ptsUs(0L, 0L, 48_000, 48_000)
        assertEquals(1_000_000L, at48)
        assertEquals(1_000_000L, at44)
        assertTrue(at48 > 0L)
    }
}
