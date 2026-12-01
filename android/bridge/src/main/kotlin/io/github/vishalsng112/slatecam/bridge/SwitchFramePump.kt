package io.github.vishalsng112.slatecam.bridge


internal class SwitchFramePump(
    val frameIntervalMs: Long,
    private val readyGraceMs: Long = 2 * frameIntervalMs,
    private val timeoutMs: Long = 2500L,
) {
    enum class Decision {
        REPEAT,

        HOLD,

        DONE,
    }

    private var active = false
    private var startedAtMs = 0L
    private var readyAtMs: Long? = null
    private var lastFrameCount = 0L

    val isActive: Boolean get() = active

    fun start(nowMs: Long, frameCount: Long) {
        active = true
        startedAtMs = nowMs
        readyAtMs = null
        lastFrameCount = frameCount
    }

    fun cancel() {
        active = false
        readyAtMs = null
    }

    fun tick(nowMs: Long, targetReady: Boolean, frameCount: Long): Decision {
        if (!active) return Decision.DONE
        if (nowMs - startedAtMs >= timeoutMs) {
            active = false
            return Decision.DONE
        }
        if (targetReady) {
            if (readyAtMs == null) readyAtMs = nowMs
            if (nowMs - readyAtMs!! >= readyGraceMs) {
                active = false
                return Decision.DONE
            }
        }
        if (frameCount != lastFrameCount) {
            lastFrameCount = frameCount
            return Decision.HOLD
        }
        return Decision.REPEAT
    }
}
