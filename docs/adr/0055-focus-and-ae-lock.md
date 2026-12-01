# ADR 0055 — Operator focus and AE lock

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 5.5 (shoot profiles and lens set)
- **Depends on:** ADR 0031 (one focus interface), ADR 0054 (software AF removed, CAF default)

## Context

CAF is now the default and the app has no software AF engine. Continuous AF
re-acquires on its own, and the automatic AE hold releases when the metered luma
moves. Operators still had no way to say “freeze this frame”: locking focus and
exposure are standard cinema-camera controls and were listed as an open P0.

Camera2 provides the primitives without a software focus engine:

- `CONTROL_AF_MODE_OFF` plus `LENS_FOCUS_DISTANCE` holds the lens at a fixed
  dioptre value.
- `CONTROL_AE_LOCK` holds the HAL exposure; in P the app's bias loop also has to
  stop, or the compensation keeps moving under a “locked” badge.

A lock must not revive SAF-C, change the operator-visible focus mode, or move
the lens while a take is running.

## Decision

1. **Focus lock freezes the last reported distance.** `FocusController` keeps a
   `lensLocked` flag and the frozen `lockDiopters`. While locked, the capture
   request writes AF OFF plus that distance regardless of the UI mode. The mode
   stays CAF/AF, so the operator sees a lock, not a mode change. The frozen
   value is the HAL-reported lens position, which is where the lens actually is;
   it is not the commanded target.
2. **Unlock returns to the active mode.** CAF resumes immediately. SINGLE
   re-arms its one-shot trigger, because the frozen distance may no longer be
   the subject. Selecting another mode, using the MF slider, or binding a new
   lens releases the lock.
3. **A tap while locked refocuses and re-locks.** The tap releases the
   freeze, applies the new AF region and sends one AF trigger. The next settled
   HAL state (`FOCUSED_LOCKED` or `PASSIVE_FOCUSED`) re-freezes at the new
   reported distance. A 1.2 s acquisition window is the fallback: if the HAL
   reports `NOT_FOCUSED_LOCKED` or no AF state, the lens freezes wherever it is
   rather than dropping out of the lock. Manual focus stays tap-ignored because
   a tapped point has no manual dioptre value.
4. **Focus lock is gated by capability.** It requires a real focus range
   (`LENS_INFO_MINIMUM_FOCUS_DISTANCE > 0`), `CONTROL_AF_MODE_OFF` in the
   advertised modes, and at least one capture result. A fixed-focus or AF-only
   lens reports `focusLockAvailable = false` and the control shows that reason.
5. **AE lock is an operator override of the automatic hold.**
   `AeHoldController.operatorLocked` wins over the convergence/scene-change
   hysteresis and is released only by the operator. It is offered in AE and P:
   AE locks the HAL, P locks the HAL and freezes the software bias loop. S and
   M already hold exposure manually, so AE lock is unavailable there.
6. **Lock state is first-class state.** `focusLocked`, `focusLockAvailable`,
   `aeLocked` and `aeLockAvailable` travel in `CameraState`; `setFocusLock` and
   `setAeLock` are the only entry points. State changes push a full snapshot,
   not telemetry.
7. **The locks are visible in two places.** The exposure column gains `AE-L`
   and `AF-L` pills next to the focus readout, and the Exposure and Focus cards
   carry the same toggles with the disabled reason in their tooltip.

## Alternatives considered

- **Lock focus by switching the UI to MF at the current distance** — rejected:
  it changes the operator's mode and would leave MF selected after unlock.
- **Rely on the HAL's AF locked state** — rejected: CAF does not expose a
  guaranteed hold, and the lock would vary by driver.
- **Reuse `AeHoldController` without an operator flag** — rejected: the
  automatic hold deliberately releases on sustained scene change, which is
  exactly what an operator lock must not do.
- **Offer AE lock in S/M** — rejected: those modes already hold exposure; a
  lock there would be a dead control.

## Consequences

- Operators can hold focus and exposure independently, visible on the device.
- Focus lock is a request-level AF OFF, so the same one camera-to-GPU-to-output
  path is used; nothing changes in preview or encoding. A tap moves the lock
  to a new subject after a 1.2 s acquisition window, then the badge returns.
- A lens lock survives mode-independent UI rebuilds but not a lens switch or a
  mode change, which is the safe default.
- A future software AF engine must respect `lensLocked` and never move the lens
  while it is held.
