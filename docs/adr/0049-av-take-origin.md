# ADR 0049 — Audio and video share the first submitted frame as the take origin

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 3 (recording correctness)
- **Depends on:** ADR 0028 (audio capture), ADR 0048 (NTSC timing)

## Context

Audio presentation times were taken from the wall clock when an `AudioRecord`
buffer was read. The first read returns only after the input buffer fills, so
the audio track began about 200–270 ms after the video track on every take,
integer and NTSC alike:

- 30 fps POCO take: audio `start_time` 0.268 s, video 0.000 s.
- 29.97 POCO take: audio 0.221 s, video 0.000 s.

That is a constant lip-sync error, not drift. The camera and audio also had
different origins: video PTS was normalised to the first camera frame while
audio PTS was normalised to the recorder start plus read latency.

## Decision

1. **Audio PTS comes from captured sample count.** The first sample of the
   take is frame 0; each buffer is stamped
   `(audioOrigin − videoOrigin) + frames / sampleRate`. The read wall clock is
   no longer part of the audio timeline.
2. **Both tracks share one origin: the first encoder submission.** The bridge
   records the take clock (`elapsedRealtimeNanos` for REALTIME camera
   timestamps, `nanoTime` for MONOTONIC) when the first frame is submitted to
   the encoder. The recorder uses the same instant as the video origin.
3. **The pre-roll is dropped, not shifted.** Audio capture starts before the
   first video frame. Reads are held as copies until the video origin is known;
   samples before it are skipped, and the first at-or-after sample is stamped
   at 0. The preview, encoder and audio capture all still start immediately, so
   no audio after the first frame is lost.
4. **The buffer is bounded.** The pending pre-roll is capped at 384,000 bytes
   (2 s at 48 kHz stereo PCM16). If no video frame arrives within 3 s, the
   audio origin becomes the fallback so an audio-only failure cannot grow the
   buffer forever.
5. **The camera clock follows the sensor source.** Camera timestamps are
   `elapsedRealtimeNanos` when `SENSOR_INFO_TIMESTAMP_SOURCE` is REALTIME and
   `nanoTime` otherwise; the recorder selects the same clock for the audio
   origin. No brand or model branch is involved.

## Alternatives considered

- **Keep wall-clock read timestamps** — rejected: 200 ms of fixed lip-sync
  error, and a variable error with buffer size.
- **Start audio only after the first video frame** — rejected: the audio HAL
  takes ~100 ms to start, so the first 100 ms of sound is missing and the
  offset simply moves from late to a gap.
- **Re-time the audio track in the muxer** — rejected: requires an audio
  resample/re-encode and changes pitch.
- **Use the camera sensor timestamp as the shared origin** — rejected: the
  first frame is submitted ~100 ms after its exposure timestamp, so the audio
  would still begin late relative to the presented frame.

## Consequences

- The first audio and video samples both report `start_time = 0` on the bench.
- The pre-roll before the first frame is not in the clip; sound from the first
  presented frame onward is.
- The audio track duration ends with the encoder tail, not a stretched
  timeline; measured 9.707 s audio against 9.766 s video on a 10 s take.
- The NTSC pacer is unaffected: it drops video frames on the encoder timeline,
  while audio stays in real time.
