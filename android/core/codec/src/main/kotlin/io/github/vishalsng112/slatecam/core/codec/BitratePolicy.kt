package io.github.vishalsng112.slatecam.core.codec

/**
 * Keeps a requested bitrate inside the encoder that will actually run the
 * take. The selected encoder is not necessarily the widest one on the device,
 * so a preset that looks valid on a marketing sheet can still be capped by the
 * codec in use.
 */
object BitratePolicy {
    /** Clamp to [range], or keep the request when the encoder has no range. */
    fun clamp(desired: Int, range: IntRange?): Int {
        if (range == null) return desired.coerceAtLeast(1)
        return desired.coerceIn(range.first, range.last)
    }

    /**
     * Visible CBR presets for an encoder. When none of the global presets fit a
     * narrow encoder, its own endpoints are the only honest choices.
     */
    fun presetsWithin(presets: List<Int>, range: IntRange?): List<Int> {
        if (range == null) return presets
        val inside = presets.filter { it in range }
        return inside.ifEmpty {
            listOf(range.first, range.last).distinct().sorted()
        }
    }
}
