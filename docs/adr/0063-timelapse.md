# ADR 0063 — Accelerated video timelapse

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 5 (advanced capture)
- **Depends on:** ADR 0050 (pause/resume), ADR 0062 (gyro timeline)

## Context

The Phase 5 backlog lists a timelapse/intervalometer. Photo mode is permanently
out of scope and the app is video-only, so still-frame capture is not available. The existing
recording path already has one encoder, a frame pacer and a pause-aware
timeline; a timelapse can reuse it without adding a second pixel path.

## Decision

1. **Accelerated video, not stills.** The recorder captures one frame per
   interval and places it on a normal clip timeline at the selected mode's
   frame rate. Five 1-second interval frames become a five-frame clip, not a
   five-second clip. No Camera2 still path is added.
2. **Renderer-owned pacing.** `TimelapsePacer` in `:core:common` decides when a
   camera frame is due and emits the clip PTS (`frameIndex × frameDuration`).
   The renderer bypasses the normal NTSC pacer only while the interval is
   active.
3. **Intervals are persisted.** The Video format card offers Off, 0.5 s, 1 s,
   2 s, 5 s, 10 s and 30 s. `timelapseIntervalMs` is persisted like the other
   shoot settings and cannot change mid-take.
4. **Timelapse is video-only.** Audio is disabled for a timelapse take so a
   real-time audio track cannot desync from the compressed video timeline.
5. **Gyro sidecar is off.** Motion metadata is not recorded for a timelapse;
   there is no meaningful continuous gyro timeline for sparse frames.
6. **Budget before the take.** A timelapse refuses to start with less than
   512 MB free on the app volume or at `THERMAL_STATUS_SEVERE`. The existing
   thermal guard still stops a running take at severe status.
7. **One recorder path.** The same `ClipRecorder`, muxer and encoder are used;
   only frame submission and audio preparation change.

## Consequences

- A 10-minute real interval run at 1 s produces roughly 600 frames, a 20 s
  clip at 30 fps.
- The preview stays live and normal exposure/focus controls remain available.
- The capture badge shows real elapsed time; the saved clip is short because it
  contains only the captured frames.
- Paused timelapse takes use the existing pause compression; sparse captures
  inside a pause are skipped by the renderer.
- Still-frame timelapse is permanently out of scope with photo mode.

## Alternatives considered

- **Record at 1 fps and play back at 1 fps** — rejected: that is slow motion,
  not timelapse.
- **Still-frame sequence** — rejected: the app is video-only and photo mode is
  permanently out of scope.
- **Duplicate the last frame to fill the encoder rate** — rejected: produces a
  long clip with no new information.
- **Keep audio** — rejected: real-time audio cannot align to a sparse frame
  timeline.
