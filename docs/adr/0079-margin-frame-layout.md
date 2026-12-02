# ADR 0079 — Margin frame layout

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.1 (correctness and reliability) / 9 (product shell)
- **Depends on:** ADR 0008 (console UI), ADR 0032 (portrait UI)

## Context

The console previously overlaid every control on the image, and an experiment
with fixed-width side rails created empty columns and shrank the preview. The
operator needs a stable frame: the viewfinder in the centre and each control
category in a predictable margin, sized by the window rather than by one
device's pixel width.

## Decision

1. **Landscape uses two control margins plus the outer gap.** The viewfinder
   is inset by a left control rail and a right capture rail; the top and bottom
   are only the outer gap. The tool row collapses into a caret at the viewfinder
   top centre, and metadata is a top-right overlay. The outer gap is 1.8 % of
   the shortest side, clamped to 6–14 lp.
2. **Sizes are ratios with touch clamps.** Left 6 % of width (52–84 lp), right
   11 % (88–132 lp). Top and bottom margins are zero, so the viewfinder uses the
   full height between the outer gaps. The clamps keep buttons reachable; the
   ratios keep phones and tablets proportional.
3. **Each region owns one category.** The top-centre caret expands a menu with
   torch, guides, histogram, waveform, Vlog & profiles and settings. Left:
   controls and rotate. Right: metadata at the top, record, timer/pause, clips
   and camera switch. Viewfinder quality sits exactly in the viewfinder's
   top-right corner. The zoom rail keeps its right edge but starts below the VF
   button so the two never overlap.
4. **The viewfinder keeps its own overlays.** Exposure column (22 % of image
   width, 27 % compact, clamp 132–224 lp), zoom rail (10 %, clamp 68–112 lp),
   lens strip, guides, level, zebra, peaking, false colour, scopes, focus
   reticle and recording border stay inside the image.
5. **The solver maximizes the image first.** It starts from the minimum
   touch-safe left and right margins, fits the largest viewfinder for the current
   image aspect, then gives leftover side space to the rails up to their
   preferred sizes. Top and bottom stay at the outer gap. Margins never take
   space from the image to satisfy a ratio.
6. **Portrait drops the side rails.** It keeps the bottom capture bar and the
   same top-centre tool caret; metadata is the top-right overlay and the preview
   is full width.
7. **Metadata lives in the recorder margin, line by line.** In landscape it is
   the top item of the right rail, above record. In portrait it sits in the
   bottom bar immediately left of the record ring. Each value gets one line:
   format, frame rate, active lens and bit depth, prefixed by `REC`/`PAUSED`
   while recording. The narrow column keeps the frame visible and never touches
   the zoom rail.
8. **The record ring belongs to the right rail in landscape.** It is 56 % of the
   rail width, clamped 48–72 lp, with the timer below it and pause above it
   while recording.

## Ratios

| Element | Size |
|---|---|
| Outer gap | 1.8 % of shortest side, clamp 6–14 lp |
| Landscape top and bottom | 0 lp; only the outer gap |
| Tool caret | 36 lp at the viewfinder top centre |
| VF | 36 lp at the viewfinder top-right corner; zoom starts 48 lp down |
| Metadata column | 8.5 sp; right-rail top in landscape, bottom bar in portrait |
| Tool menu | 224 lp wide, 3 columns |
| Left rail | 6 % of width, clamp 52–84 lp |
| Right rail | 11 % of width, clamp 88–132 lp |
| Record ring | 56 % of right rail, clamp 48–72 lp |
| Exposure column | 22 % of image width (27 % compact), clamp 132–224 lp |
| Zoom rail | 10 % of image width, clamp 68–112 lp |
| Metadata column | 8.5 sp, 6×4 lp padding, line by line |

## Consequences

- The viewfinder is never covered by rail controls; the image overlays are
  only the tools that must sit on the frame, plus the condensed metadata chip.
- A phone and a tablet use the same structure at different proportions, with no
  device-name branch.
- The image is smaller than a full-bleed preview because the margins reserve
  space. That is the deliberate cost of a stable control frame.
- Portrait has no side rails, so it keeps the full width for the image.
- The visible frame has a consistent left and right rhythm on every landscape
  device, with the image reaching the top and bottom gaps.

## Alternatives considered

- **Overlay every category on the image** — rejected: controls cover the frame
  and move with the scene.
- **Fixed rails in pixels** — rejected: empty columns and image loss on tablets.
- **Side rails in portrait** — rejected: a phone has no spare width; the preview
  would become a strip.
