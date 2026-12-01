package io.github.vishalsng112.slatecam.core.codec

import kotlin.math.exp
import kotlin.math.roundToInt


class AudioLimiter(
    private val thresholdDb: Float = -1f,
    private val releaseSeconds: Float = 0.15f,
    sampleRate: Int = AudioSpec.SAMPLE_RATE,
) {
    private val threshold = 32768f * 10f.pow(thresholdDb / 20f)
    private val releaseAlpha = 1f - exp(-1f / (releaseSeconds * sampleRate))
    private var gain = 1f

    fun process(pcm: ByteArray, length: Int, gainDb: Float): Boolean {
        val usable = (length / 2) * 2
        val linear = if (gainDb == 0f) 1f else 10f.pow(gainDb / 20f)
        var limited = false
        var index = 0
        while (index < usable) {
            val sample = readSample(pcm, index)
            var scaled = sample * linear
            val desired = if (kotlin.math.abs(scaled) > threshold) {
                threshold / kotlin.math.abs(scaled)
            } else {
                1f
            }
            gain = if (desired < gain) {
                limited = limited || desired < 0.999f
                desired
            } else {
                gain + (desired - gain) * releaseAlpha
            }
            scaled *= gain
            writeSample(pcm, index, scaled.roundToInt().coerceIn(-32768, 32767))
            index += 2
        }
        return limited
    }

    fun reset() {
        gain = 1f
    }

    private fun readSample(pcm: ByteArray, index: Int): Int {
        val value = (pcm[index].toInt() and 0xFF) or (pcm[index + 1].toInt() shl 8)
        return if (value >= 0x8000) value - 0x10000 else value
    }

    private fun writeSample(pcm: ByteArray, index: Int, sample: Int) {
        pcm[index] = (sample and 0xFF).toByte()
        pcm[index + 1] = ((sample shr 8) and 0xFF).toByte()
    }

    private fun Float.pow(exponent: Float): Float =
        Math.pow(toDouble(), exponent.toDouble()).toFloat()
}
