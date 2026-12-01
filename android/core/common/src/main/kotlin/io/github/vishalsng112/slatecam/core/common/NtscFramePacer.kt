package io.github.vishalsng112.slatecam.core.common


class NtscFramePacer {
    private enum class Cadence { UNKNOWN, INTEGER, FRACTIONAL }

    private var enabled = false
    private var nominalFps = 30
    private var lastTimestampNs = 0L
    private val intervals = ArrayDeque<Long>()
    private var cadence = Cadence.UNKNOWN
    private var dropCountdown = FIRST_DROP_FRAMES
    private var dropped = 0L

    val isNtsc: Boolean get() = enabled

    fun droppedFrames(): Long = dropped

    fun cadenceLabel(): String = cadence.name.lowercase()


    fun configure(nominalFps: Int, ntsc: Boolean) {
        this.nominalFps = nominalFps.coerceAtLeast(1)
        enabled = ntsc
        lastTimestampNs = 0L
        intervals.clear()
        cadence = Cadence.UNKNOWN
        dropCountdown = FIRST_DROP_FRAMES
        dropped = 0L
    }


    fun shouldEncode(timestampNs: Long): Boolean {
        if (!enabled) return true
        if (lastTimestampNs != 0L) {
            val interval = timestampNs - lastTimestampNs
            if (interval in 1L..MAX_INTERVAL_NS) {
                intervals.addLast(interval)
                while (intervals.size > WINDOW) intervals.removeFirst()
                if (cadence == Cadence.UNKNOWN && intervals.size >= WINDOW) {
                    cadence = classify()
                }
            }
        }
        lastTimestampNs = timestampNs

        when (cadence) {
            Cadence.UNKNOWN, Cadence.FRACTIONAL -> return true
            Cadence.INTEGER -> Unit
        }

        if (dropCountdown <= 1) {
            dropCountdown = DROP_PERIOD
            dropped++
            return false
        }
        dropCountdown--
        return true
    }

    private fun classify(): Cadence {
        val sorted = intervals.sorted()
        val median = sorted[sorted.size / 2]
        val integerNs = 1_000_000_000L / nominalFps
        val fractionalNs = 1_000_000_000L * 1001L / (nominalFps * 1000L)
        val integerDistance = kotlin.math.abs(median - integerNs)
        val fractionalDistance = kotlin.math.abs(median - fractionalNs)
        return if (fractionalDistance <= integerDistance) {
            Cadence.FRACTIONAL
        } else {
            Cadence.INTEGER
        }
    }

    private companion object {
        const val WINDOW = 24
        const val DROP_PERIOD = 1001
        const val FIRST_DROP_FRAMES = 100
        const val MAX_INTERVAL_NS = 1_000_000_000L
    }
}
