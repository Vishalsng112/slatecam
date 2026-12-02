# ADR 0080 — Continuous AF focus area modes

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 5 (advanced capture and focus)
- **Depends on:** ADR 0031 (focus modes), ADR 0043 (CAF default), ADR 0054 (SAF removal)

## Context

Continuous autofocus used one 20 % metering rectangle around the last tap, or
the full frame when no point had been set. A mirrorless camera exposes an
explicit focus-area mode: the operator chooses how large the tracking area is
and whether it is fixed or movable. The HAL exposes the number of AF regions per
lens, so the UI must gate modes that a lens cannot honour.

## Decision

1. **Four CAF area modes.** `Wide`, `Center`, `Zone` and `Spot`.
   - `Wide` is a centred rectangle covering 80 % of the short side of the
     active crop, so CAF tracks most of the frame without using the very edge
     pixels. When the lens reports no AF regions, it falls back to a zero-weight
     `MeteringRectangle(0, 0, 0, 0, 0)`.
   - `Center` is a fixed rectangle at 18 % of the short side of the active crop.
   - `Zone` is a movable 30 % rectangle.
   - `Spot` is a movable 10 % rectangle.
   The 8 % floor is enforced after clamping so the HAL cannot hunt on a
   tiny region.
2. **CAF stays continuous.** `CONTROL_AF_MODE` remains
   `CONTROL_AF_MODE_CONTINUOUS_VIDEO` (or `_PICTURE`). A mode or point change
   updates `CONTROL_AF_REGIONS` on the repeating request; it never sends
   `CONTROL_AF_TRIGGER_START`. The trigger stays reserved for `SINGLE` and the
   locked-relock path.
3. **One mapping owner.** The viewfinder point goes through
   `GlPreviewRenderer.viewfinderToBuffer` (sensor orientation and the texture
   matrix), then `CameraController` maps it through the preview aspect crop,
   the active `SCALER_CROP_REGION` implied by zoom, and
   `SENSOR_INFO_ACTIVE_ARRAY_SIZE`. The rectangle is clamped so its full size
   fits inside the crop.
4. **Probe-gated per lens.** `CONTROL_MAX_REGIONS_AF` decides whether `Center`,
   `Zone` and `Spot` are offered. A lens with no regions offers only `Wide` and
   states the reason. A lens switch re-validates the maximum and falls back to
   `Wide` when the active mode is no longer supported.
5. **The viewfinder draws the area.** `Center`, `Zone` and `Spot` draw a square
   inside the image at the configured size and position. `Zone` and `Spot`
   follow a tap and a one-finger drag. The border reflects
   `CONTROL_AF_STATE`: scanning/inactive accent, focused green, failed red.
   `Wide` keeps the short-lived tap cue but no persistent box.
6. **The selector lives in the Focus card.** The four chips appear only for
   `CAF`; unsupported modes are disabled with the probe reason.

## Consequences

- The operator can choose a stable centre area, a movable medium area, a small
  spot, or whole-frame CAF without leaving continuous focus.
- The region follows zoom changes because it is recomputed on every repeating
  request from the current crop.
- A lens without AF regions degrades to `Wide` with a visible reason instead of
  silently ignoring the selection.
- The AF state border adds no second camera path and no additional capture
  stream.

## Alternatives considered

- **Zero-weight full-frame region for Wide** — rejected by the operator: 80 %
  gives a usable wide area without including the frame edges.
- **Fixed 20 % rectangle for every mode** — rejected: it cannot express a
  mirrorless-style area choice and ignores the lens region count.
- **Trigger AF on every area change** — rejected: it breaks continuous tracking
  and adds a lock/re-lock cycle.
- **Map the area in Flutter and send sensor pixels** — rejected: the renderer
  and controller already own orientation, crop and zoom.
