# ADR 0045 — Temporal exposure smoothing

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 5 (exposure)
- **Depends on:** ADR 0011 (metering), ADR 0034 (exposure modes)

## Context

AE, P and S all eventually move the image through discrete exposure values:
HAL AE applies sensor steps, P applies integer AE-compensation steps, and S
changes integer ISO. The exposure loops are deliberately slow to stop pumping,
but a slow sequence of discrete steps reads as a staircase to the eye.

Camera2 exposes no continuous exposure control: the request accepts integer ISO,
integer EV compensation and a sensor exposure time. The app cannot make the
sensor itself continuous in every mode.

## Decision

1. **Smooth the visible/encoded image, not the metering input.** `:core:common`
   owns a pure `ExposureSmoothing` that follows the actual exposure in the log
   domain and returns a bounded gain cancelling the current step. The gain eases
   back to 1 as the smoothed value catches up.
2. **Feed it the actual frame exposure.** `CameraController` reports the
   `SENSOR_SENSITIVITY` and `SENSOR_EXPOSURE_TIME` from each capture result to
   the renderer. This works for AE, P, S and manual mode without changing the
   camera request.
3. **Preview and encoder are smoothed.** The GL shader multiplies scene-linear
   colour by `uInputExposure * uExposureSmoother`. The analysis pass forces the
   smoother to 1 so metering and focus still see the true sensor frame.
4. **Bound the gain.** The smoother is capped at ±1 EV and uses a 250 ms
   time constant, so a large mode change cannot create an extreme flash.
5. **Reset on open.** A new camera session starts with an identity smoother so
   the first frame is not darkened by a stale exposure.

## Consequences

- Slow AE/P/S transitions look continuous even though the sensor/ISO/EV values
  still move in their hardware steps.
- The recorded clip gets the same smoothing as the preview; analysis, metering
  and focus stay raw.
- A very large single jump is clamped to ±1 EV of visual correction; the
  remaining change arrives as the smoother catches up.
- No second camera path, no new session and no device branch are introduced.

## Alternatives considered

- **Make P software AE** — rejected for this pass: it would not smooth AE or S,
  and it changes P away from HAL AE. The temporal smoother covers all modes.
- **Tune the HAL step size** — not exposed by Camera2.
- **Only lower the update rate** — rejected: fewer, larger steps are more
  visible, not less.
