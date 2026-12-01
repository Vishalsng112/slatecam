package io.github.vishalsng112.slatecam.core.common

/**
 * Compresses paused intervals out of the encoder presentation timeline.
 *
 * The camera keeps running while a take is paused, so the first frame after a
 * resume has a timestamp that includes the pause. Subtracting the accumulated
 * pause keeps the next encoded frame adjacent to the last one, which is what
 * makes pause/resume one continuous clip instead of a gap.
 */
class EncoderPauseOffset {
    private var pausedAtNs = 0L
    private var totalNs = 0L

    val isPaused: Boolean get() = pausedAtNs > 0L

    fun pause(nowNs: Long): Boolean {
        if (pausedAtNs > 0L) return false
        pausedAtNs = nowNs
        return true
    }

    fun resume(nowNs: Long): Boolean {
        if (pausedAtNs <= 0L) return false
        totalNs += (nowNs - pausedAtNs).coerceAtLeast(0L)
        pausedAtNs = 0L
        return true
    }

    /** Total paused nanoseconds removed from encoder PTS since the last reset. */
    fun offsetNs(): Long = totalNs

    fun reset() {
        pausedAtNs = 0L
        totalNs = 0L
    }
}
