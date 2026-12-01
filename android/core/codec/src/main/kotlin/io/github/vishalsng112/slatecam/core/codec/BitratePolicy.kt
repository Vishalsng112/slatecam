package io.github.vishalsng112.slatecam.core.codec


object BitratePolicy {
    fun clamp(desired: Int, range: IntRange?): Int {
        if (range == null) return desired.coerceAtLeast(1)
        return desired.coerceIn(range.first, range.last)
    }


    fun presetsWithin(presets: List<Int>, range: IntRange?): List<Int> {
        if (range == null) return presets
        val inside = presets.filter { it in range }
        return inside.ifEmpty {
            listOf(range.first, range.last).distinct().sorted()
        }
    }
}
