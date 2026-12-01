package io.github.vishalsng112.slatecam.core.common

class PauseTimeline {
    private data class Interval(val startNs: Long, val endNs: Long)

    private val intervals = mutableListOf<Interval>()
    private var openStartNs = -1L

    val isPaused: Boolean get() = openStartNs >= 0L

    fun pause(nowNs: Long): Boolean {
        if (isPaused) return false
        openStartNs = nowNs
        return true
    }

    fun resume(nowNs: Long): Boolean {
        if (!isPaused) return false
        closeOpen(nowNs)
        return true
    }

    fun close(nowNs: Long): Boolean {
        if (!isPaused) return false
        closeOpen(nowNs)
        return true
    }

    fun reset() {
        intervals.clear()
        openStartNs = -1L
    }

    fun isInsidePause(timestampNs: Long): Boolean {
        if (isPaused && timestampNs >= openStartNs) return true
        return intervals.any { timestampNs >= it.startNs && timestampNs < it.endNs }
    }

    fun offsetAt(timestampNs: Long): Long {
        var offset = 0L
        for (interval in intervals) {
            if (timestampNs >= interval.endNs) {
                offset += interval.endNs - interval.startNs
            }
        }
        return offset
    }

    fun compressSamples(samples: List<GyroSample>): List<GyroSample> =
        samples.asSequence()
            .filterNot { isInsidePause(it.timestampNs) }
            .map { sample ->
                sample.copy(timestampNs = sample.timestampNs - offsetAt(sample.timestampNs))
            }
            .toList()

    private fun closeOpen(nowNs: Long) {
        if (nowNs > openStartNs) {
            intervals += Interval(openStartNs, nowNs)
        }
        openStartNs = -1L
    }
}
