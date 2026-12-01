# ADR 0050 — Pause/resume a take without a second file

- **Status:** Superseded in part
- **Superseded in part by:** ADR 0062 (gyro sidecar)
- **Date:** 2026-12-01
- **Phase:** 3 (recording correctness)
- **Depends on:** ADR 0028 (audio), ADR 0049 (A/V take origin)

## Context

A long take sometimes needs a break: changing a lens, moving a light, waiting
for a person to clear the frame. Stopping and starting again produces two
files, and the operator has to join them. The recorder must support pause and
resume while keeping one muxer, one clip and continuous timestamps.

The camera keeps running while the take is paused. If paused frames were simply
skipped, the next camera timestamp after resume would include the pause and the
clip would contain a gap. Audio recorded during the pause must not extend the
clip either.

## Decision

1. **One recorder, one muxer, one file.** `ClipRecorder.pause()` sets a paused
   flag; it does not signal EOS, stop the encoders or touch the muxer.
   `resume()` clears it. `stop()` still finalizes normally from either state.
2. **The renderer stops encoder submissions, not preview.** While paused,
   `drawFrame` still updates the preview and analysis, but does not call
   `renderEncoder`. The video encoder receives no frames during the pause.
3. **Paused time is removed from the encoder timeline.** `EncoderPauseOffset`
   accumulates the paused interval. The next encoded frame uses
   `cameraTimestamp - firstFrame - pausedTotal`, so it follows the last encoded
   frame without a gap. This is shared, unit-tested Kotlin in `:core:common`.
4. **Audio discards paused reads.** The audio loop keeps draining `AudioRecord`
   so the input does not overflow, but does not queue samples or advance
   `audioFramesRead` while paused. The next resumed sample continues from the
   last queued frame, matching the compressed video timeline.
5. **The clip timer freezes.** `TakeTimer` freezes on pause and subtracts the
   paused interval on resume. The capture badge shows `PAUSED` instead of a
   frozen-looking clock.
6. **The pause control is part of the record action, not the deck.** A
   pause/resume button appears beside the record ring while recording; the
   record ring still stops the take. Tests use `capture.pause`.
7. **Gyro sidecar is skipped for a paused take (superseded by ADR 0062).** The
   original decision stored raw camera timestamps and could not compress them
   without corrupting alignment. ADR 0062 now compresses both timelines.

## Alternatives considered

- **Stop and start a second clip** — rejected: two files, two muxers, manual
  join.
- **Let the muxer rewrite timestamps at stop** — rejected: video arrives as an
  encoder surface, so the PTS is already fixed when the sample is written.
- **Stop and recreate the video encoder on resume** — rejected: new codec
  config, keyframe boundary and muxer track churn; the clip would not be
  seamless.
- **Keep the camera running and let the gap through** — rejected: the clip
  would freeze for the pause duration and audio would drift.
- **Keep recording audio during pause** — rejected: the clip would contain
  sound that is deliberately not part of the take.

## Consequences

- A 2 s + 2 s take with a 5 s pause measured 116 video frames / 3.869 s and
  3.819 s of audio — the pause is compressed, not recorded.
- Audio and video stay on the same timeline because both omit the paused
  interval.
- The preview keeps running, so composition and exposure can be checked during
  the pause.
- A paused take has a gyro sidecar aligned to the compressed timeline since
  ADR 0062; it was omitted before that follow-up.
