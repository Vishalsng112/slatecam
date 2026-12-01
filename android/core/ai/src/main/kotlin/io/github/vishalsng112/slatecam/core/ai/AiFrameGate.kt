package io.github.vishalsng112.slatecam.core.ai


class AiFrameGate(maxFramesPerSecond: Int) {

    private val intervalNs: Long
    private var lastAcceptedNs: Long = NO_FRAME

    init {
        require(maxFramesPerSecond > 0) { "maxFramesPerSecond must be positive" }
        intervalNs = 1_000_000_000L / maxFramesPerSecond
    }

    fun accept(timestampNs: Long): Boolean {
        if (lastAcceptedNs != NO_FRAME) {
            if (timestampNs <= lastAcceptedNs) return false
            if (timestampNs - lastAcceptedNs < intervalNs) return false
        }
        lastAcceptedNs = timestampNs
        return true
    }

    fun reset() {
        lastAcceptedNs = NO_FRAME
    }

    private companion object {
        const val NO_FRAME = Long.MIN_VALUE
    }
}
