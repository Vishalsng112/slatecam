# ADR 0073 — Frame-accurate scrubbing in the clip player

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.2 (media and workflow)
- **Depends on:** ADR 0026 (media library)

## Context

The player could scrub a clip with a millisecond slider, but the operator could
not step a frame or see which frame was on screen. The library did not know a
clip's frame rate, so a frame step had no duration to use.

## Decision

1. **Read the clip frame rate natively.** `MediaLibrary.frameRate` uses
   `MediaMetadataRetriever` (`CAPTURE_FRAMERATE`, then frame count / duration)
   and exposes it through `mediaClipFrameRate`. Unknown returns `0`.
2. **Frame step only when the rate is known.** The player loads the rate with
   the clip. Previous/Next frame are disabled when the rate is unknown rather
   than guessing 30 fps.
3. **Step on a frame boundary.** A step pauses playback, adds or subtracts
   `1 / fps` seconds, clamps to the clip duration and seeks. The slider release
   snaps to the nearest frame start for the same reason.
4. **Show the frame.** The left readout is `F <number> · <time>`; the right
   remains the clip duration. A frame rate of 0 falls back to time only.
5. **Keep the existing player.** `video_player`/Media3 remains the playback
   path; no second player or frame-extraction preview is added.

## Consequences

- Operators can inspect and share an exact frame without external tools.
- A clip without a frame-rate metadata tag still scrubs by time but does not
  offer frame steps.
- The seek is only as exact as the platform renderer; the readout and step
  arithmetic are tied to the detected rate.
- Listing clips stays fast: the retriever runs when a clip is opened, not for
  every grid tile.

## Alternatives considered

- **Assume 30 fps** — rejected: silent wrong steps on 24/25/60 fps clips.
- **Extract every frame as a bitmap for scrubbing** — rejected: memory and
  latency cost for a preview player.
- **A second native Media3 player** — rejected: the existing player already
  seeks; a second path would duplicate state.
- **Always enable step buttons** — rejected: a disabled control is more honest
  than a guessed duration.
