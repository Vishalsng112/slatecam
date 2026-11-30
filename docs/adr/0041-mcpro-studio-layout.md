# ADR 0041 — mcpro24fps-inspired studio layout

- **Status:** Accepted; extended 2026-11-30 by the full mcpro24fps rebuild
- **Date:** 2026-11-30
- **Phase:** 8
- **Reference:** <https://mcpro24fps.com/> (UI inspiration only; no assets or
  code copied). On-device study: [`../../mcpro_ui.md`](../../mcpro_ui.md).

## Context

The previous layout split shooting controls between a bottom dock in portrait
and a right rail in landscape, while quick tools and readouts lived in separate
corners. On the tablet bench (OnePlus Pad 3 / OPPO Pad 3) the operator had to
relearn hand positions after rotating, and the viewfinder lost space to a wide
bottom dock.

mcpro24fps uses a stable studio frame: quick access and status at the top,
exposure and information controls in a left column, record/zoom/actions in a
right column, and an unobstructed preview in the middle. That structure maps
well to a tablet and keeps the same anchors in both orientations.

## Decision

1. **Wide layout (>= 720 lp wide and >= 520 lp high): studio frame.**
   - Top row: quick access (flash placeholder, rotate, viewfinder quality) and
     the format/status pill centred.
   - Left column: `EXPOSURE` readout stack, AE/P/S/M mode, ISO, shutter, WB and
     focus.
   - Right column: record/stop with a standby/timer label, zoom, gallery,
     camera flip and Controls.
   - Preview fills the centre; the rails float over the letterbox.
2. **Narrow/short layout keeps the existing right control rail** so phones,
   including short landscape, remain usable; the studio frame is not forced
   into a phone width or height.
3. **Kotlin remains the source of truth.** The rails send the existing Pigeon
   commands (`setExposureMode`, `setIso`, `setShutterNs`,
   `setWhiteBalanceMode`, `setFocusMode`, `setZoom`, `setCameraId`, record).
   Flutter only renders state and computes the next step value.
4. **No false controls.** A visible control whose native path does not exist
   shows the exact message **“Not implemented”**. The flashlight quick button is
   the first such placeholder; it is intentionally visible for layout parity.

## Consequences

- The tablet UI has one consistent geometry: information left, capture right,
  status top, preview centre.
- The 16:9 preview stays centred in the tablet's 4:3 class viewport; the studio
  frame uses the resulting letterbox for controls.
- Decorative mcpro24fps parity can be added without inventing native features;
  unsupported actions carry the explicit message.
- Phones continue to use the right-rail layout until a separate narrow studio
  design is accepted.

## Update — 2026-11-30 full rebuild

The real mcpro24fps app was studied on both bench devices (`mcpro_ui.md`). The
follow-up rebuild replaces the blue Material glass with the actual reference
language and extends the studio frame to every viewport:

1. True-black canvas, flat square chrome, light pills on dark, one amber accent.
2. The frame is used on phones as a compact variant. The old right rail and the
   blue/glass card system are removed.
3. Exposure becomes direct: AE/P/S/M chips, ISO/shutter step pills, WB/focus
   cycle pills and an AUTO (AE) bar.
4. Zoom becomes named stops; the bottom bar carries clips, flip and Controls.
5. The Controls deck is a dark panel with amber section headers; the media
   library uses the `INTERNAL` chip and `VIDEOS` tab.

Kotlin ownership is unchanged. The acceptance criterion is visual parity with
the reference structure, not pixel copying, and no control may clip in portrait.
