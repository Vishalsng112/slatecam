# Roadmap

This is the canonical phase plan. Update it whenever phase order, scope or
status changes. Shipped details live in [`CHANGELOG.md`](../CHANGELOG.md);
detailed remaining work lives in [`backlog.md`](backlog.md).

**Last updated:** 2026-11-30

## Status

| Phase | Theme | Status |
|---|---|---|
| 0 | Foundation | Done |
| 1 | Prober | Done (schema 1.12.0, prober 1.13.0) |
| 2 | Camera core + preview | Done |
| 3 | Recording | Done on Pad 3 and POCO X6 Pro; audio input selection, pre-roll metering and gain ship (ADR 0028) |
| 4 | GPU + profiles | Done; scene-linear shader, picture profiles, FP16 encoder intermediate and dither shipped |
| 5 | Advanced capture | Mostly done: shutter angle, gyro, focus shift, concurrent verification, metering patterns, AE response speed, software focus with scenarios and manual white balance. Phase-detect/hybrid AF has no Camera2 control |
| **5.5** | **Shoot profiles / Lens set** | **Complete: exposure-only lens trim; each lens keeps independent AWB (ADR 0037)** |
| 6 | AI (optional) | Contract only |
| 7 | Device database | Done |
| 8 | Quality | In progress — automated POCO pass done; 1.0 UI redesign and the mcpro24fps studio rebuild landed (ADR 0039, ADR 0041) |
| 9 | Release | In progress: signed GitHub release published, user docs and F-Droid metadata ready; F-Droid merge request pending |
| 10 | Maintenance | Not started |

**Current test bench:** Xiaomi Pad 6 + POCO X6 Pro. The Phase 3/5.5 evidence
originally captured on the OnePlus Pad 3 is retained in
[`evidence/test-devices.md`](evidence/test-devices.md) as historical evidence; the Xiaomi Pad 6 is
8-bit-only and re-verifies the tablet layout and honest degradation path.

## Phase table

| Phase | Outcome |
|---|---|
| 0 | Name, licence, repository, module layout, test phones |
| 1 | Capability prober running on real devices; verified feature dictionary |
| 2 | Camera2 session, Pigeon bridge, texture preview, manual ISO/shutter/focus/WB, P/S/M |
| 3 | 8-bit and 10-bit HLG HEVC with audio, MediaStore, recording modes, thermal guard |
| 4 | picture profiles, LUTs, shader histogram/zebra/false colour/waveform/peaking/guides |
| 5 | RAW burst, shutter angle, gyro metadata/alignment, focus shift, metering/AE response, software contrast AF with scenarios |
| 5.5 | Per-camera capability modes, Lens set common mode, switch while recording, per-camera exposure trim |
| 6 | LiteRT subject tracking and focus assist; optional local assistant |
| 7 | Opt-in reports, device table, quirks, calibration data |
| 8 | Real-device stress tests, profiling, multi-version checks, startup stability |
| 9 | Signed APKs, F-Droid, user docs, beta feedback |
| 10 | New Android APIs, device database growth |

## Dependencies

```
Phase 1 probe ──► Phase 3 verification (10-bit/HLG, movie profile evidence)
Phase 4 colour ─┐
Phase 5 capture ─┼─► Phase 5.5 shoot profiles
Phase 7 DB ─────┘
Phase 3 + 5.5 ──► Phase 6 AI (advisory frames/results)
Phase 5.5 ──────► Phase 8 quality (cross-device stress)
```

## Phase 3 exit criteria

- 8-bit and 10-bit HLG HEVC with AAC, upright pixels, MediaStore, thermal guard.
- Recording modes are probe-gated per camera.
- 60-second run with no dropped frames and thermal status 0.
- **Pad 3:** met.
- **POCO:** met — 4K/4:3/1080p 8-bit, 60 s at 1859 frames, 10-bit withheld by quirk
  and the SPS Main/8-bit verdict.

## Phase 5.5 exit criteria

- Modes are read per camera; no global mode list.
- Invalid size/fps/bit-depth/AF configurations cannot reach Camera2.
- Lens set exposes only the common mode across the selected lenses.
- A lens switch while recording never tears down the recorder, and is rejected
  when the target cannot match the active mode.
- One continuous clip across a lens switch on a real multi-lens device.
- Per-camera colour path applied on switch; calibration data tracked separately.
- Pad back↔front and POCO main→ultra-wide→front verified; macro correctly
  rejected mid-recording.
- Per-lens 10-bit/4:3 verification is complete: Pad back verifies 4K/FHD/4:3,
  Pad front verifies FHD/4:3, so 10-bit HLG movie mode is enabled across both.
- Shoot-set editor: include/exclude lenses; selection persists.
- Named shoot profiles: save/apply/rename/delete, per-device persistence,
  case-insensitive name updates, last-profile guard; unit-tested.
- Control Console: single surface, fixed record/camera/mode/shoot-mode bar,
  direct chips for all primary choices; no tab or menu needed to switch a lens.
- Seamless switch: the encoder keeps receiving repeated frames while the new
  session starts; Pad back→front measured 5,969 frames with one 122 ms pause.
- Colour: automatic lens matching derives a clamped exposure trim from the
  two same-facing lenses' converged HAL 3A metadata on switch, then a same-facing
  central scene pass refines the exposure residual with a bounded ramp
  (ADR 0037). White balance is never matched across sensors: each lens's own
  AWB is the only colour authority.
  Front/back switches are excluded. Measured ColorChecker matrices remain
  optional maintainer data for the device database; there is no user calibration
  workflow. The probe's `LensMatchVerifier` measures exposed same-facing pairs.
- Logical zoom handoff: discovery, controller and `logicalZoomHandoff` verdict
  ship; hidden macro stability remains a backlog item.
- Dual-session switch: implemented and gated on a per-pair `dualSessionSwitch`
  verdict (ADR 0030); Pad 3 front↔back verified.

## Next phase

Phase 5.5 is complete for the current feature set. Phase 8 is in progress using
[`quality-checklist.md`](quality-checklist.md): regression matrix, thermal and
startup stability. Phase 9 release follows: signed APK and F-Droid packaging.
Phase 5's hybrid AF has no Camera2 control and Phase 6 AI is optional; neither
should delay shipping a stable build.

## Change policy

- Phase order/scope/status changes: edit **this file** and note the change in
  `CHANGELOG.md` under “Changed”.
- Shipped work: add to `CHANGELOG.md`; do not duplicate it in `backlog.md`.
- Work not yet shipped: add to `backlog.md` under the owning phase.
