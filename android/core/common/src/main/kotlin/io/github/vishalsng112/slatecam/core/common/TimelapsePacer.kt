package io.github.vishalsng112.slatecam.core.common

class TimelapsePacer {
    private var intervalNs = 0L
    private var frameDurationNs = 0L
    private var lastCaptureNs = 0L
    private var frameIndex = 0L

    fun configure(intervalMs: Int, nominalFps: Int, ntsc: Boolean) {
        intervalNs = intervalMs.coerceAtLeast(0) * 1_000_000L
        val fps = nominalFps.coerceAtLeast(1)
        frameDurationNs = if (ntsc) {
            1_000_000_000L * 1001L / (fps * 1000L)
        } else {
            1_000_000_000L / fps
        }
        reset()
    }

    fun isActive(): Boolean = intervalNs > 0L

    fun reset() {
        lastCaptureNs = 0L
        frameIndex = 0L
    }

    fun next(frameTimestampNs: Long): Long? {
        if (intervalNs <= 0L) return null
        if (lastCaptureNs != 0L && frameTimestampNs - lastCaptureNs < intervalNs) {
            return null
        }
        lastCaptureNs = frameTimestampNs
        val timestampNs = frameIndex * frameDurationNs
        frameIndex++
        return timestampNs
    }
}
