# ADR 0039 — Camera UI redesign for 1.0

- **Status:** Accepted
- **Date:** 2026-11-30
- **Phase:** 8
- **Depends on:** ADR 0008 (Control Console)

## Context

The 0.x cockpit docked a dense console beside the viewfinder. It worked as a
test bench but had three problems for a public release:

- The permanent panel took a third of a phone screen and hid the viewfinder.
- Controls were spread across a top header and a scrolling three-column console;
  the primary actions were not reachable with one thumb.
- Widgets had no stable automation keys, so UI tests and AI traversal had to
  match text or screen positions.

## Decision

1. **Full-bleed preview in both orientations.** The preview is never pushed
   aside by a permanent panel. The recorder frame is still letterboxed, never
   cropped.
2. **Bottom-heavy capture bar.** Gallery, record, camera flip, lens chips,
   shoot mode and the recording-mode carousel live in the bottom third. The bar
   is capped at 640 lp and centred on wide screens.
3. **One translucent Controls sheet.** All cards move into a modal bottom sheet
   at 68 % height in portrait and 74 % in landscape. It carries the same cards
   and commands as the old console, stays live while recording, and keeps the
   preview visible above and through it.
4. **Material 3 dark + Apple-style glass.** One cool accent, pill chips, 20–28 lp
   radii, a hairline border, translucent tint plus backdrop blur. Cards inside
   the sheet skip the blur to avoid stacked filters; the sheet carries the
   material.
5. **Deterministic structure.** Every action has a stable key from
   `lib/src/ui/ui_keys.dart` and a semantic label. Keys are part of the UI
   contract and documented in `docs/ui-design.md` §5.12.

## Consequences

- The old docked `ControlDeck` layout, the side console and its responsive
  column rules are removed; `ControlDeck` now renders inside the sheet.
- The record button appears in two places (capture bar and sheet header), both
  invoking the same host command. This is duplication of affordance, not of
  state: Kotlin remains the single owner.
- `_CameraStateNotifier` in `capture_screen.dart` gives the sheet a live state
  feed without rebuilding it on every telemetry tick; it publishes full state
  changes and recording-clock changes only.
- Backdrop blur over a platform `Texture` is best-effort: on devices where the
  texture is not part of the Flutter backdrop, the panel still shows the live
  image through its alpha, just without blur.
- Automation must be updated to the key schema; text labels are secondary.
- The Media library and Playback screen keep their own layout and inherit the
  new theme tokens.
