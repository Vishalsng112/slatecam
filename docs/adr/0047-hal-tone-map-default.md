# ADR 0047 — HAL tone map and colour-correction mode stay at the default

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 2 (camera core and colour baseline)
- **Depends on:** ADR 0016 (colour architecture), ADR 0020 (picture profiles),
  ADR 0037 (automatic lens matching)
- **Supersedes in part:** ADR 0037 decision 5 (pin `COLOR_CORRECTION_MODE_FAST`
  and `TONEMAP_MODE_FAST` for SDR)

## Context

ADR 0016 rejected forcing a camera tone curve for an ISP bypass as not
portable, often ignored and risky with HLG10. ADR 0037 decision 5 then required
requesting `COLOR_CORRECTION_MODE_FAST` and `TONEMAP_MODE_FAST` for SDR to keep
lenses consistent. The implementation tried that and a device pass reversed it:
the ultra-wide rendered blue against the stock camera, while the main lens
looked correct.

The code therefore leaves both `COLOR_CORRECTION_MODE` and `TONEMAP_MODE` at the
HAL default. The Phase 2 backlog then proposed pinning
`TONEMAP_MODE_GAMMA_VALUE` with a fixed gamma instead.

The bench evidence does not support either forced mode:

- Pad 3 back and front cameras advertise `tone_map_modes` of
  `contrast_curve`, `fast` and `high_quality`. `gamma_value` is absent, so the
  proposed pin cannot be applied at all.
- The POCO X6 Pro's stream map and the colour pass showed the same class of
  behaviour; forcing a mode changed lens colour rather than stabilising it.
- HLG10 uses the default tone map because forcing a mode can break the 10-bit
  session on some HALs.

Per-lens colour consistency is already handled where it belongs: automatic lens
matching trims exposure from converged 3A metadata, each lens keeps its own
AWB, and optional maintainer calibration data stays in the device database.

## Decision

1. **Leave `TONEMAP_MODE` and `COLOR_CORRECTION_MODE` at the HAL default** on
   every lens, depth and transfer. Do not request FAST, HIGH_QUALITY,
   CONTRAST_CURVE or GAMMA_VALUE.
2. **Do not synthesise a fixed input transfer.** The scene-linear shader and
   picture profiles compose on the device's display-referred output; the app
   does not claim a known pre-shader transfer.
3. **Capability-gate any future revisit.** A device that advertises
   `TONEMAP_MODE_GAMMA_VALUE` may only be pinned after a recorded comparison
   proves stable colour on every exposed lens, and HLG stays excluded. That is
   a new ADR, not a flag in this one.
4. **Lens consistency comes from matching, not ISP forcing.** Exposure trim,
   per-lens AWB and maintainer calibration remain the colour tools (ADR 0037).

## Consequences

- The preview and recording keep the look the stock camera produces before the
  shader; profiles and LUTs are creative layers on top, not a transfer claim.
- A device may still differ between lenses; the app detects and trims exposure,
  and the operator can switch to the lens that matches.
- The Phase 2 "tone-map pinning" item is closed and listed in
  [`../dropped.md`](../dropped.md).
- `TONEMAP_AVAILABLE_TONE_MAP_MODES` remains probe data for the device
  database; it is not used to change the request.
