# ADR 0042 — Continuous manual shutter under a flicker-derived ghost floor

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 5 (exposure)
- **Depends on:** ADR 0019 (mains flicker periods), ADR 0034 (exposure modes)

## Context

ADR 0019 quantised the manual/S shutter to whole mains flicker periods so M and
S would not band after Camera2 stopped applying `CONTROL_AE_ANTIBANDING_MODE`.
Under 50 Hz that grid is 10 ms steps, and the ghost floor caps exposure at two
periods (20 ms). Inside that range only two grid values exist: 1/100 s and
1/50 s. The shutter slider, the angle presets and the viewfinder steppers
therefore collapse to those two speeds.

Operators need the faster shutter speeds for motion and bright scenes. The
ghost floor is the intentional slow limit; the whole-period grid was an extra
restriction that removed every fast speed.

## Decision

1. **Keep the ghost floor.** `ExposureLimits` still caps exposure at two mains
   flicker periods (1/50 s at 50 Hz, 1/60 s at 60 Hz) and tightens it to the
   capture frame period. This is the only slow limit.
2. **Continuous manual shutter.** `setShutterNs` and `setShutterAngle` clamp to
   the sensor range and the ghost floor. They no longer snap to a flicker grid,
   so every speed from the sensor minimum up to the floor is reachable.
3. **Remove the grid contract.** `FlickerGrid.snap` and
   `CameraState.shutterStepNs` are deleted; the Pigeon contract and the Flutter
   generated side drop the field. `FlickerGrid` now only supplies the mains
   period for the floor and the region-based anti-banding default.
4. **Logarithmic shutter slider.** The Exposure card maps the slider by stop so
   1/8000 s–1/50 s gives each stop equal travel instead of clustering every
   fast speed at one end.
5. **Third-stop steppers.** The viewfinder shutter pill steps by one third of a
   stop and clamps to `shutterMinNs`/`shutterMaxNs`.

## Consequences

- Manual and S exposure can reach the sensor's fastest shutter again. The
  slider no longer sticks at 1/50 and 1/100.
- Exposures faster than one mains period may band under LED or tube light. The
  card shows the active anti-banding mode next to the ghost floor so the
  operator can trade range for flicker-free capture (or use ND).
- The ghost floor still prevents the low-frame-rate ghosting the camera must
  avoid in every mode.
- No second pixel path, device branch or camera session is introduced.

## Alternatives considered

- **Keep the strict grid** — rejected: it leaves only two shutter speeds and
  contradicts the requirement that the lower bound be the only restriction.
- **Use a fixed list of photographic stops** — rejected: it still drops
  arbitrary sensor values and needs a second contract alongside the floor;
  a continuous range covers every stop.
- **Snap only at or below 1/100 s** — rejected: it keeps half the range
  inconsistent without preserving flicker safety for the hidden fast values.
