# ADR 0062 — Gyro sidecar across pause

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 5 (advanced capture)
- **Depends on:** ADR 0050 (pause/resume take), ADR 0049 (A/V take origin)

## Context

ADR 0050 skipped the gyro sidecar for a paused take because the sidecar used raw
camera timestamps while the clip used compressed timestamps. A paused take
therefore lost motion metadata even though the clip itself was correct.

## Decision

1. **Record pause intervals.** `PauseTimeline` in `:core:common` stores the
   completed pause intervals plus the open one. `GyroRecorder` records pause and
   resume instants in it.
2. **Compress the sidecar frames exactly like the clip.** The renderer already
   subtracts `EncoderPauseOffset` when it computes the encoder PTS. The frame
   timestamps captured for gyro alignment now store that same compressed value:
   `frameTimestampNs - pauseOffset.offsetNs()`. A non-paused take is unchanged;
   a paused take uses the clip's own timeline, including boundary frames.
3. **Drop paused samples and shift later ones.** `PauseTimeline.compressSamples`
   removes gyro samples captured inside a pause and subtracts the completed
   pause duration from every later sample. The sidecar frame and sample
   timelines therefore agree.
4. **Use one pause instant.** The bridge captures `elapsedRealtimeNanos()` once
   per pause/resume and passes it to both the renderer and the gyro recorder.
   Without that, the first frames after resume could carry timestamps older
   than the gyro pause end and survive uncompressed.
5. **Close an open pause at the stop instant.** `GyroRecorder.stop(atNs)` closes
   the interval at the stop press, not after the encoder finalizes.
6. **Write the sidecar for every take with samples.** The paused-take skip is
   removed; `raw_samples` still counts captured samples.

## Consequences

- A paused take now has a frame-aligned sidecar instead of none.
- The sidecar frame times use the compressed clip timeline; non-paused takes
  keep the existing raw frame timestamps.
- The sidecar is still keyed by clip filename and deleted with the clip.
- Container embedding of the sidecar remains future work.

## Alternatives considered

- **Keep skipping the sidecar** — rejected: loses motion metadata for a valid
  take.
- **Record raw timestamps and let post-processing discover the pause** — rejected:
  the clip has no pause marker in the sidecar.
- **Compress only the gyro samples** — rejected: the frame timestamps would stay
  on the raw timeline and the two halves would not align.
