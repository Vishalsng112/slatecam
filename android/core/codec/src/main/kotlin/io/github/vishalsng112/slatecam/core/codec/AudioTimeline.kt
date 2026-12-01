package io.github.vishalsng112.slatecam.core.codec


object AudioTimeline {
    fun ptsUs(
        audioOriginNs: Long,
        videoOriginNs: Long,
        framesRead: Long,
        sampleRate: Int,
    ): Long {
        if (sampleRate <= 0) return 0L
        val baseUs = (audioOriginNs - videoOriginNs) / 1_000L
        return baseUs + (framesRead * 1_000_000L) / sampleRate
    }

    fun framesBeforeOrigin(
        audioOriginNs: Long,
        videoOriginNs: Long,
        sampleRate: Int,
    ): Long {
        if (sampleRate <= 0 || videoOriginNs <= audioOriginNs) return 0L
        val gapNs = videoOriginNs - audioOriginNs
        return (gapNs * sampleRate) / 1_000_000_000L
    }
}
