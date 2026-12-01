# ADR 0044 — Remove focus scenarios and sweep SAF continuously

- **Status:** Superseded in part
- **Superseded in part by:** ADR 0054 (software AF removed)
- **Date:** 2026-12-01
- **Phase:** 5 (advanced capture)
- **Supersedes in part:** ADR 0012 (scenario presets), ADR 0043 (scenario entry)

## Context

SAF shipped with four shooting-scenario chips (Interview, Vlogging, Wedding,
Cinematic) that overwrote shift sensitivity and transition speed. The chips hid
two straightforward sliders behind another layer, and the same two values are
already the complete tuning surface. The operator asked to remove the scenarios.

The SAF search also moved in settled steps: it set a target, waited for the lens
to arrive, measured one score, then set the next target. Each step stopped the
lens to sample, so a rack between two subjects looked like a staircase instead
of a continuous focus pull.

## Decision

1. **Remove the scenario concept.** `FocusScenario`, `setFocusScenario`,
   `focusScenario`/`focusScenarios`, their prefs and UI chips are deleted. Shift
   sensitivity and transition speed are the only SAF controls; they persist.
2. **Sweep continuously.** On a scene change the engine points the lens at the
   far end of the current direction and samples sharpness while the lens moves.
   It tracks the best score/diopter pair along the sweep and locks when the
   score declines for two samples, stays flat for three samples, or reaches the
   range end. The controller then eases back to the best position.
3. **Sample the reported lens position.** While searching, the controller feeds
   `LENS_FOCUS_DISTANCE` from the capture result rather than the commanded
   target, so a sample is attributed to where the lens actually was.
4. **Ease the ramp.** `advanceRamp` uses an exponential ease-out under the
   transition-speed velocity cap. A long rack moves at the chosen speed and
   decelerates into the target instead of arriving in equal steps.
5. **Keep the SAF-only gating.** Sensitivity and transition speed remain
   disabled while CAF, AF or MF is active.

## Consequences

- One fewer control layer; the two sliders are the complete focus behaviour.
- Subject-to-subject racks are continuous sweeps, not a staircase of settle
  steps. The lens can overshoot the peak by the distance covered during the
  decline confirmation, then eases back.
- Contrast AF still samples at the analysis rate, so a very fast transition can
  sample sparsely; the transition-speed control is the trade-off.
- No device branch, camera session or pixel path is added.

## Alternatives considered

- **Keep scenarios as presets for the sliders** — rejected: two sliders already
  cover the same space and the operator asked for their removal.
- **Keep stepped search but ease each step** — rejected: the pause between
  steps remains visible as a staircase.
- **Full-range sweep and return** — rejected: slower and less natural than
  stopping when the score starts falling.
