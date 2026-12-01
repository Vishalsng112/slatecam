package io.github.vishalsng112.slatecam.core.common


class TakeTimer {
    private var startMs = 0L
    private var pausedAtMs = 0L
    private var pausedTotalMs = 0L

    val isRunning: Boolean get() = startMs > 0L
    val isPaused: Boolean get() = pausedAtMs > 0L

    fun start(nowMs: Long) {
        startMs = nowMs
        pausedAtMs = 0L
        pausedTotalMs = 0L
    }

    fun pause(nowMs: Long): Boolean {
        if (startMs <= 0L || pausedAtMs > 0L) return false
        pausedAtMs = nowMs
        return true
    }

    fun resume(nowMs: Long): Boolean {
        if (pausedAtMs <= 0L) return false
        pausedTotalMs += (nowMs - pausedAtMs).coerceAtLeast(0L)
        pausedAtMs = 0L
        return true
    }

    fun elapsedSeconds(nowMs: Long): Int {
        if (startMs <= 0L) return 0
        val currentPause = if (pausedAtMs > 0L) {
            (nowMs - pausedAtMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val elapsed = nowMs - startMs - pausedTotalMs - currentPause
        return (elapsed.coerceAtLeast(0L) / 1_000L).toInt()
    }

    fun reset() {
        startMs = 0L
        pausedAtMs = 0L
        pausedTotalMs = 0L
    }
}
