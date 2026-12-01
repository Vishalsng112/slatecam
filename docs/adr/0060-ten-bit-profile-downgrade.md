# ADR 0060 — Recommended ten-bit profile as an honest downgrade

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 4 (colour/delivery)
- **Depends on:** ADR 0034 (exposure modes), ADR 0059 (per-rate verification)

## Context

Camera2 exposes `REQUEST_RECOMMENDED_TEN_BIT_DYNAMIC_RANGE_PROFILE`. The prober
records it as `cameras[].dynamic_range.recommended_profile` (`hlg10` or
`hdr10`), but the app ignored it. SlateCam records 10-bit SDR HEVC and
probe-gated HLG10; it has no HDR10 path (PQ output, mastering-display and
content-light metadata). Silently treating HLG10 as if it were the device's
recommendation would be dishonest.

## Decision

1. **Read the recommendation from the report.** `CapabilityGates` exposes the
   active camera's recommended profile after checking the report belongs to the
   running device. An unknown camera id returns no recommendation; it does not
   fall back to a different sensor.
2. **Carry it in state.** `CameraState.tenBitRecommendedProfile` is `hlg10`,
   `hdr10` or empty. It is static per camera, so it rides the state snapshot,
   not the telemetry stream.
3. **Never claim HDR10.** SlateCam 1.x delivers SDR and HLG10 only. When the
   device recommends HDR10, HLG10 remains the honest downgrade when verified;
   otherwise the recorded delivery is SDR.
4. **Make the downgrade visible.** The Video format card prints the
   recommendation and the actual delivery: “Device recommends HDR10 · SlateCam
   records HLG10 or SDR”. It never shows an HDR10 label because no HDR10 clip is
   produced.
5. **Keep the existing gate.** `setRecordingMode` and the mode catalog continue
   to gate 10-bit on the probe verdict; this change adds policy and disclosure,
   not a second recording path.

## Consequences

- Operators can see why the device recommends HDR10 and what will actually be
  recorded.
- No code path fabricates an HDR10 stream or tags an HLG/SDR clip as HDR10.
- Real HDR10 support remains a future item and needs PQ output plus container
  metadata, not just a profile read.
- The recommendation is per camera and updates when the active lens changes.

## Alternatives considered

- **Record HDR10** — rejected for 1.x: needs PQ, static metadata and a new
  transfer menu; cannot be tagged honestly with the current delivery path.
- **Hide the recommendation** — rejected: hides a real device preference and
  makes HLG look like the device's first choice.
- **Fall back to the back camera when the id is unknown** — rejected: a missing
  camera id must not report another sensor's recommendation.
- **Auto-switch to HLG when HDR10 is recommended** — rejected: changes the
  default recording mode; the operator keeps the existing mode choice.
