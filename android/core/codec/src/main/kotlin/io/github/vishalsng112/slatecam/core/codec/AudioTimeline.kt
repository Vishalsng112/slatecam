package io.github.vishalsng112.slatecam.core.codec

/**
 * Maps captured audio samples onto the video timeline.
 *
 * Audio is timestamped from the number of frames actually captured, not from
 * the wall clock at the moment a buffer is read. That removes the AudioRecord
 * buffer-fill latency (about 200 ms on the bench) from the first sample. The
 * audio origin is the instant capture started; the video origin is the first
 * encoded camera frame. Samples captured before that frame get a negative
 * presentation time and are dropped, so both tracks start together.
 */
object AudioTimeline {
    /** Presentation time of [framesRead] captured audio frames, in microseconds. */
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

    /** Frames fully before the video origin, so the caller can skip the pre-roll. */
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
