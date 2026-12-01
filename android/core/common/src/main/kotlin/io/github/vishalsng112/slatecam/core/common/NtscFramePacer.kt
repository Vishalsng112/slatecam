package io.github.vishalsng112.slatecam.core.common

/**
 * Puts the encoder timeline on the 1000/1001 NTSC grid when the sensor runs at
 * its integer nominal cadence.
 *
 * Camera2 only exposes integer target frame rates, so a phone that clocks its
 * "30 fps" mode at exactly 30.000 cannot be asked for 29.97 directly. The
 * preview keeps every frame; the encoder drops one frame per 1001 so the clip
 * averages the fractional rate while staying in real time, which keeps the
 * separately recorded audio in sync. The gap is one frame roughly every 33 s
 * at 30 fps.
 *
 * If the sensor already delivers the fractional cadence (many devices clock
 * 30 as 29.97), the pacer detects it from the camera timestamps and encodes
 * every frame, so the rate is never dropped twice.
 *
 * The pacer is deliberately pure Kotlin and timestamp-driven: the renderer feeds
 * it the camera frame timestamp and only skips the encoder draw, never the
 * preview or analysis.
 */
class NtscFramePacer {
    private enum class Cadence { UNKNOWN, INTEGER, FRACTIONAL }

    private var enabled = false
    private var nominalFps = 30
    private var lastTimestampNs = 0L
    private val intervals = ArrayDeque<Long>()
    private var cadence = Cadence.UNKNOWN
    private var dropCountdown = FIRST_DROP_FRAMES
    private var dropped = 0L

    /** True when the take is an NTSC mode. */
    val isNtsc: Boolean get() = enabled

    /** Frames skipped since [configure]. */
    fun droppedFrames(): Long = dropped

    /** Classified cadence: `integer`, `fractional` or `unknown`. */
    fun cadenceLabel(): String = cadence.name.lowercase()

    /**
     * Starts a new take. Call before the first encoded frame; the measurement
     * window and drop phase reset so a new clip does not inherit the previous
     * cadence.
     */
    fun configure(nominalFps: Int, ntsc: Boolean) {
        this.nominalFps = nominalFps.coerceAtLeast(1)
        enabled = ntsc
        lastTimestampNs = 0L
        intervals.clear()
        cadence = Cadence.UNKNOWN
        dropCountdown = FIRST_DROP_FRAMES
        dropped = 0L
    }

    /**
     * Returns false when this camera frame must not reach the encoder. The
     * caller still renders preview and analysis.
     */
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
        // Ties go to fractional: a missed drop is invisible, a double drop is
        // a 1000/1001 error on a stream that was already correct.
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
