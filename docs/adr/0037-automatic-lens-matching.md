# ADR 0037 — Automatic lens matching, not user calibration

- **Status:** Superseded in part
- **Date:** 2026-11-26
- **Superseded in part by:** ADR 0047 (HAL tone map and colour-correction mode stay default)
- **Phase:** 5.5 (shoot profiles / lens set)
- **Depends on:** ADR 0033 (recording-mode model), ADR 0030 (dual-session switch)
- **Supersedes:** the "measured ColorChecker matrices" exit criterion as a
  user-facing requirement

## Context

The Phase 5.5 plan expected per-lens measured colour matrices, captured with a
24-patch ColorChecker, to make a Lens set colour-consistent. That does not fit
the product:

- Operators will not carry a chart, light it consistently and calibrate every
  lens on every phone.
- The stream is already processed by the HAL: 3A, tone mapping, colour
  correction, edge and noise reduction have all run. Camera2's
  `SENSOR_COLOR_TRANSFORM*` / `SENSOR_CALIBRATION_TRANSFORM*` matrices are
  RAW/DNG metadata, not a matching API for this output.
- `InputProfile` is applied in scene-linear working space. A 3×3 fitted from
  display-referred samples can clip, shift hue and amplify shadow noise on
  tone-mapped 8/10-bit video.
- The HAL does expose useful dynamic signals (`SENSOR_EXPOSURE_TIME`,
  `SENSOR_SENSITIVITY`, `COLOR_CORRECTION_GAINS`) and consistent mode controls
  (`COLOR_CORRECTION_MODE`, `TONEMAP_MODE`, `CONTROL_AWB_MODE`).

What differs most visibly between lenses is exposure, white balance and tone,
not a subtle matrix error. Those are exactly the things the HAL reports per
frame.

## Decision

1. **Drop the user-facing calibration workflow.** `ColorCalibration` remains a
   maintainer tool for optional per-device, per-lens profiles in the device
   database. It is not exposed in the capture UI and users are never asked to
   shoot a chart.
2. **Match automatically at switch time.** When two same-facing lenses are
   looking at the same scene (standby warm or sequential switch), compare their
   converged `LensSample` values:
   - exposure value = ISO × exposure time.
   HAL AWB gains are sensor-relative and are **not** compared across sensors:
   that produced yellow main / blue ultra casts. WB is left entirely to each
   lens's own AWB, with no lock and no cross-lens trim. `LensMatch` clamps
   exposure to ±1 EV and the post-switch exposure residual to ±0.18 EV.
   Front/back switches are deliberately excluded: they frame different scenes
   and each camera's own AE/AWB is the correct answer there.
3. **Compose, do not replace, the device profile.** The trim multiplies the
   `InputProfile` exposure and WB offsets for the incoming camera. The base
   profile stays camera-specific.
4. **Reset the trim when the operator changes exposure or white balance.**
   The trim was measured for one scene; a manual change invalidates it.
5. **Pin the HAL modes across lenses.** `COLOR_CORRECTION_MODE_FAST` and
   `TONEMAP_MODE_FAST` are requested explicitly for SDR when advertised. HLG
   keeps its default tone map because forcing a mode can break the 10-bit
   session on some HALs.
6. **Do not add a 3×3 matrix in scene-linear just to match lenses.** Optional
   device profiles stay bounded and maintainer-captured. Matching gains in the
   existing linear stage is safe; a full CCM is not.
7. **Measure before adding more correction.** The prober records exposure, WB
   and luma statistics per exposed same-facing lens pair, so the device database
   can carry optional trims and the automatic path can be regression-tested. It
   is a measurement, not a user calibration gate, and it does not open hidden
   lenses that would destabilise the camera list.

## Consequences

- A lens switch is matched automatically on real devices, with no chart and no
  user action.
- The match is best-effort: exposure is matched from HAL metadata, then a
  same-facing scene pass refines the exposure residual with a bounded, ramped
  trim. Colour is owned entirely by each lens's freely running AWB.
- The trim is only valid for the scene where it was measured. It is cleared on
  exposure/WB changes and recomputed on the next switch.
- Perfect cross-device colour matching is an explicit non-goal. The promise is
  "consistent within this device's lenses, best effort across devices".
- The device database still accepts measured matrices for maintainers, but the
  app no longer advertises a calibration workflow.

## Alternatives considered

- **Ship a ColorChecker calibration screen** — rejected: high user effort, poor
  repeatability, and the linear-space fit can add artifacts.
- **Use `SENSOR_COLOR_TRANSFORM*` on the processed stream** — rejected: those
  matrices describe sensor-to-XYZ for RAW and double-correct after the HAL.
- **Apply a per-lens 3×3 matrix in scene-linear** — rejected: clipping, gamut
  and shadow-noise risk on already tone-mapped footage.
- **Do nothing** — rejected: exposure and WB pops on a lens switch are the most
  visible defect of the Lens set feature and HAL metadata is available.
