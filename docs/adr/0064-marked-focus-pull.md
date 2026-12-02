# ADR 0064 — Marked focus pull A→B

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 5.5 (focus workflow)
- **Depends on:** ADR 0055 (focus and AE lock), ADR 0054 (CAF default)

## Context

Manual focus already supports `setFocusDiopters`, and the focus slider ramps
toward a new target. An operator doing a scripted rack still needs two marked
distances and a timed move between them. A slider cannot repeat the same rack on
take two.

## Decision

1. **Mark from the live manual focus.** `setFocusPullPoint("a"|"b")` stores the
   current reported dioptre value. Points are session state and require MF.
2. **Timed smoothstep.** `startFocusPull(durationMs)` runs on the main handler
   at 16 ms, computes a smoothstep `t²(3-2t)` and sets the intermediate dioptre
   value on the camera. Duration is clamped to 200 ms–30 s.
3. **Immediate manual set, not the slider ramp.** `CameraController` gains
   `setFocusPullDiopters`, which calls `FocusController.setManualImmediate`.
   The pull owns its easing; stacking the existing focus ramp on top would
   change the requested timing.
4. **Progress is telemetry.** `focusPullRunning` and `focusPullProgress` ride
   `CameraTelemetry`, so the progress bar animates without rebuilding the full
   camera state. The A/B values live in `CameraState`.
5. **Cancel on a competing focus action.** Changing focus mode or manual focus,
   engaging AF lock, switching lens/camera or closing the camera cancels the
   pull. A pull may run while recording.
6. **The Focus card owns the workflow.** A/B chips display the stored dioptres,
   duration chips select 0.5/1/2/5 s, and Start/Cancel plus a progress bar sit
   below the MF slider.

## Consequences

- A rack can be repeated exactly from marked A and B points.
- The pull follows the requested duration independent of lens shift speed.
- A pull that is running when the lens changes stops rather than sending
  dioptres to the new lens.
- A/B points are not persisted across app restarts; they are a per-session
  marking.
- Photo-mode marking is out of scope because the app is video-only; automated
  focus transitions remain future work.

## Alternatives considered

- **Reuse the manual ramp** — rejected: the lens-shift speed would add its own
  delay and make the requested duration inaccurate.
- **Persist A/B in shoot profiles** — rejected: the marked distances belong to a
  scene, not a reusable look.
- **Use `setFocusPoint` (AF)** — rejected: a marked pull is manual and must not
  trigger an AF search.
- **Animate in Flutter only** — rejected: the camera must actually move; the
  progress bar only mirrors native state.
