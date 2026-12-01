# ADR 0070 — Background and foreground recovery

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.1 (correctness and reliability)
- **Depends on:** ADR 0067 (storage), ADR 0068 (battery), ADR 0069 (audio focus)

## Context

When the activity backgrounded, the bridge stopped recording and closed the
camera immediately. A fast return could reopen the camera while the encoder was
still finalizing, and a failed reopen left the preview blank with no reason.
Mode and lens state already lived in the controller, but recovery was untested.

## Decision

1. **Stop before closing.** A backgrounded recording stops through the shared
   `stopRecordingInternal("app backgrounded · clip saved")` path, so the take
   finalizes with a visible reason.
2. **Defer resume until finalize completes.** `recordingFinalizing` is true from
   the stop request until the finalize thread commits. If `resume()` arrives in
   that window, it sets `resumePending`; the finalize handler reopens once the
   camera resources are free.
3. **Reopen the existing pipeline.** `reopenCamera` reuses the renderer surface
   and controller state, preserving the active lens, recording mode, exposure,
   focus and white-balance fields. It requests a new camera session; it does not
   create a second texture or renderer.
4. **Report a failed reopen.** A missing renderer surface or immediate open
   error sets `camera resume failed: …`, leaves `resumeOnReturn` enabled for a
   later retry, and pushes the reason to state.
5. **One resume.** `resumePending` is cleared when a resume actually reopens, so
   a deferred finalize and a user resume cannot both open the camera.

## Consequences

- A fast Home/return during recording no longer races finalization.
- Returning restores the previous lens, mode and camera settings.
- A failed reopen is visible instead of showing a stale frame.
- Backgrounding without recording keeps the existing close/reopen path.
- The preview texture id is unchanged; Flutter does not need a new open call.

## Alternatives considered

- **Keep the camera open while backgrounded** — rejected: Android and the device
  may reclaim it, and privacy expectations favor closing.
- **Block the main thread until finalize** — rejected: risks an ANR.
- **Recreate the renderer on resume** — rejected: the texture id and GL state
  would change for no benefit.
- **Ignore a failed reopen** — rejected: a blank preview with no reason.
