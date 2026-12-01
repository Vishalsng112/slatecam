# ADR 0054 — Remove the software AF engine; CAF is the default

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 5 (advanced capture)
- **Supersedes in part:** ADR 0043 (SAF-C default), ADR 0044 (continuous SAF sweep)

## Context

SAF-C was the app's software contrast autofocus: a Laplacian-energy score from
the preview analysis frame drove a lens sweep under `CONTROL_AF_MODE_OFF`. It
went through several rewrites, including a CAF-assisted acquire and a full-range
sweep with an explicit phase machine, and each one produced a field failure:

1. The early search locked at the blurred starting position when the first
   score decline was not the peak.
2. A full-range sweep deadlocked because it used the HAL
   `LENS_FOCUS_DISTANCE` report to detect the range end while the report was
   stuck at a stale value.
3. The CAF-assisted variant acquired reliably but toggled `CONTROL_AF_MODE`
   between CAF and AF OFF on a live session; the operator saw a ghost/double
   image in the recording.
4. The rebuilt full-range state machine swept correctly and its debug strip
   made the phases visible, but the operator judged the resulting focus
   behaviour unreliable in normal shooting.

The hardware CAF path itself was not the problem: the Pad's camera advertises
`continuous_video` and `continuous_picture`, and CAF acquired and held in the
same sessions where SAF-C struggled.

## Decision

1. **Delete the software AF engine.** `SoftwareFocus.kt`, its algorithm
   interface, phases, snapshot, GPU sharpness score and focus ROI are removed,
   along with `FocusMode.SOFTWARE`, `PointFocus.SOFTWARE`, the SAF tuning
   settings and the SAF debug strip.
2. **CAF is the default.** `FocusMode.defaultFor` resolves CAF, then AF, then
   MF. A lens that supports continuous AF opens in CAF; a lens with only
   one-shot AF opens in AF; MF is the fixed-focus fallback.
3. **The mode catalog is the HAL catalog.** The UI offers `CAF`, `AF` and
   `MF`, gated by the modes the active lens reports. No app-side focus mode is
   offered.
4. **A persisted SAF-C choice becomes CAF.** `FocusMode.fromWire` maps
   `software`/`saf` to CAF so an existing install does not keep a mode that no
   longer exists.
5. **A replacement needs a design first.** A future software or hybrid AF
   algorithm must be specified in its own ADR with a known-good reference
   behaviour and a testable failure mode. ADR 0043 and ADR 0044 described
   search strategies that are no longer in the tree.

## Alternatives considered

- **Keep the rebuilt state machine and tune it** — rejected: repeated field
  attempts did not produce reliable focus, and the operator asked to remove it.
- **Keep the CAF-assisted hybrid** — rejected: the AF-mode handoff produced
  visible ghosting in the recording.
- **Keep SAF-C as a hidden or experimental mode** — rejected: a dead or
  unreliable focus mode in a camera app is worse than its absence, and the
  mode row would still imply support.

## Consequences

- Focus modes are exactly what the lens advertises; there is no software AF
  fallback on lenses that lack CAF/AF.
- The Focus card loses the tuning sliders and the debug strip; there are no
  dead controls after a mode switch.
- The preview analysis pass no longer computes a Laplacian focus score, so it
  does one less full-frame scan per analysis frame.
- The FocusController no longer reads sharpness samples, and `isSearching` and
  the SAF-only metering gate are gone.
- A future algorithm is a new ADR plus a new implementation, not a revival of
  the removed code.
