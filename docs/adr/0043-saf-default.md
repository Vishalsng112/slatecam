# ADR 0043 — SAF default and a noise-tolerant focus search

- **Status:** Superseded in part
- **Superseded in part by:** ADR 0054 (software AF removed, CAF default)
- **Date:** 2026-12-01
- **Phase:** 5 (advanced capture)
- **Supersedes in part:** ADR 0031 (CAF default)

## Context

ADR 0031 made Camera2 CAF the default autofocus and kept SAF as an explicit
choice. On a still scene the HAL can stay in `PASSIVE_SCAN` and rack the lens
in and out; Camera2 gives the app no control over CAF hysteresis, shift
sensitivity or transition speed. The operator therefore saw continuous,
fast picking/releasing in the default mode, while the controls designed to
stabilise it (shift sensitivity and transition speed) only affect SAF and were
live-looking but dead in CAF.

The SAF search also reversed direction on a single noisy sharpness sample. Only
the "improved" branch had a noise margin, so a one-frame dip could halve the
step and rack the lens the other way, and the lock score could come from a
mid-search peak rather than the settled position.

## Decision

1. **SAF is the default when the lens reports a real focus range.** Fixed-focus
   lenses and lenses without AF OFF keep their HAL fallback. CAF and AF remain
   one tap away in the mode row. The UI labels this mode **SAF-C** (software
   continuous contrast autofocus); the wire value stays `software`. This
   reverses ADR 0031's CAF default. A stored CAF value from the old default is
   ignored once, so existing installs get the new default; explicit AF/MF/SAF
   choices are kept.
2. **SAF-only controls are disabled outside SAF.** Shift sensitivity and
   transition speed stay visible but are only editable while SAF is active;
   the card explains why.
3. **The repeating request no longer writes `CONTROL_AF_TRIGGER_IDLE`.** Only
   the one-shot path sends `START` (then `IDLE`), so a HAL cannot treat every
   re-applied request as a new AF cancel/scan.
4. **The search tolerates noise.** A sample within 1% of the previous score is
   flat, not a fall: it holds the position instead of reversing, and two flat
   samples lock at the best position. Only a real drop reverses and halves the
   step.
5. **The lock score is re-baselined after settling.** Once locked, the engine
   waits out the cooldown plus a 500 ms verify window, then records the score
   measured at the chosen position before evaluating a shift trigger. A
   mid-search peak can no longer make it re-search immediately.
6. **Tap-to-focus keeps its AF region until the next tap.** The reticle is
   transient, but the region is deliberate and is not cleared on a timer.

## Consequences

- Lenses with a focus range now open in the app-controlled engine, so the
  sensitivity and transition controls have an immediate effect and CAF's
  uncontrolled racking is no longer the default.
- SAF is contrast-based and slower than HAL CAF; it can still settle in a
  local peak. That is inherent without phase detection.
- Fixed-focus lenses behave as before; CAF/AF/MF remain available on every
  lens that reports them.
- The focus card no longer offers editable controls that silently do nothing.
- No device-specific branch and no second camera or pixel path are added.

## Alternatives considered

- **Keep CAF as default and only hide the SAF controls** — rejected: it makes
  the interface honest but leaves the reported racking unfixed.
- **Tune CAF through Camera2** — impossible; only AF mode and AF regions exist.
- **Auto-switch to SAF when a slider moves** — rejected: an implicit mode
  change is harder to predict than a clear SAF default.
- **Clear the AF region after the reticle** — rejected by the operator; the
  tapped region is intentional until the next tap.
