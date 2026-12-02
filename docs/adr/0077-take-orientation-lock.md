# ADR 0077 — Take orientation locks the activity

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.1 (correctness and reliability)
- **Depends on:** ADR 0032 (portrait UI and orientation-tagged recording), ADR 0040 (take-scoped orientation)

## Context

ADR 0032 locks the take's GL rotation, preview quarter turns and recording hint
when recording starts, and defers a display-rotation refresh until the clip is
finalized. The activity itself still followed `fullSensor`, so the window, the
responsive layout and the viewfinder composition rotated with the phone while
the take orientation stayed fixed. The rotate-display control also remained
active and could request a new orientation mid-take. Rotating a phone during a
take changed the operator's viewfinder layout even though the recorded take did
not change.

## Decision

1. **Lock the activity to its current orientation after the recorder starts.**
   `MainActivity` stores the current `requestedOrientation` and sets
   `SCREEN_ORIENTATION_LOCKED`. The lock is applied only after
   `startRecorder` succeeds; a refused or failed start never locks the UI.
2. **Restore the previous orientation request when the take ends.**
   Finalisation and start failure restore the stored value, which is either
   `UNSPECIFIED` (the manifest's `fullSensor`) or the mode chosen with the
   rotate-display control.
3. **Disable rotate-display while recording.** The top tool is disabled with
   "Stop recording to rotate", and the bridge rejects `toggleOrientation` while
   a take is active.
4. **One lock owner.** The bridge decides when a take starts and ends; the
   activity only applies and restores the platform orientation request. The
   camera controller keeps owning the GL rotation, hint and preview quarter
   turns, as in ADR 0032.

## Consequences

- The viewfinder, chrome and touch layout stay in the orientation the take
  started with. Rotating the phone changes the scene in frame but not the UI.
- The recorded clip keeps the take's rotation hint and dimensions; a landscape
  take stays `1920×1080` with hint 0 even if the phone is later held in portrait.
- After the clip is finalized, the activity follows the current physical
  orientation (or the restored manual mode) and the preview refreshes.
- A paused take remains locked because the clip is still active.

## Alternatives considered

- **Freeze only the GL texture** — rejected: the window and controls would still
  rotate around a fixed image, and the composition would not match the clip.
- **Lock the manifest permanently** — rejected: the app must shoot both
  portrait and landscape; only the duration of a take needs a lock.
- **Ignore the rotate button without disabling it** — rejected: a dead control
  with no reason is worse than a disabled control that states why.
