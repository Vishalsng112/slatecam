package io.github.vishalsng112.slatecam.core.common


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

    fun offsetNs(): Long = totalNs

    fun reset() {
        pausedAtNs = 0L
        totalNs = 0L
    }
}
