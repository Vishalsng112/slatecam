package io.github.vishalsng112.slatecam.core.codec

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioLimiterTest {

    private fun pcm(vararg samples: Int): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        samples.forEachIndexed { index, value ->
            bytes[index * 2] = (value and 0xFF).toByte()
            bytes[index * 2 + 1] = ((value shr 8) and 0xFF).toByte()
        }
        return bytes
    }

    private fun sampleAt(pcm: ByteArray, index: Int): Int {
        val value = (pcm[index * 2].toInt() and 0xFF) or
            (pcm[index * 2 + 1].toInt() shl 8)
        return if (value >= 0x8000) value - 0x10000 else value
    }

    @Test
    fun `limiter keeps a hot input below full scale`() {
        val limiter = AudioLimiter()
        val data = pcm(32000, -32000, 32767, -32768)
        limiter.process(data, data.size, gainDb = 12f)

        for (index in 0 until 4) {
            assertTrue(kotlin.math.abs(sampleAt(data, index)) < 32768)
        }
    }

    @Test
    fun `quiet input passes through with gain`() {
        val limiter = AudioLimiter()
        val data = pcm(1000, -1000)
        limiter.process(data, data.size, gainDb = 0f)
        assertEquals(1000, sampleAt(data, 0))
        assertEquals(-1000, sampleAt(data, 1))
    }

    @Test
    fun `reset restores unity gain`() {
        val limiter = AudioLimiter()
        val hot = pcm(32767)
        limiter.process(hot, hot.size, gainDb = 24f)
        limiter.reset()
        val quiet = pcm(1000)
        limiter.process(quiet, quiet.size, gainDb = 0f)
        assertEquals(1000, sampleAt(quiet, 0))
    }
}
