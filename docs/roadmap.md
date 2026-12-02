# Roadmap

This is the canonical phase plan. Update it whenever phase order, scope or
status changes. Shipped details live in [`CHANGELOG.md`](../CHANGELOG.md);
detailed remaining work lives in [`backlog.md`](backlog.md).

**Last updated:** 2026-12-02

## Implementation queue

Phases 0, 1 and 7 are closed. The remaining work is implemented in this order,
and a phase closes only when its exit criteria are met on the current bench:

```
Phase 4 → 5 → 5.5 → 8.1 → 8.2 → 9 → 10
```

Phase 6 (AI) is optional and may run in parallel once Phase 5 is closed.

## Status

| Phase | Theme | Status |
|---|---|---|
| 0 | Foundation | Done |
| 1 | Prober | Done (schema 1.15.0, prober 1.16.0) |
| 2 | Camera core + preview | Done; tone-map pin closed by ADR 0047 |
| 3 | Recording, frame rate and audio | Closed — recording core; deferrals tracked by phase |
| 4 | GPU, colour and monitoring | In progress — core shipped; log, LUT and monitor depth open |
| 5 | Advanced capture and focus | Partial — core shipped; focus workflow and gyro open |
| 5.5 | Shoot profiles / Lens set | Core complete; focus workflow and lens calibration follow-ups open |
| 6 | AI (optional) | Contract only |
| 7 | Device database | Done; matrix growth continues |
| 8.1 | Correctness and reliability | In progress |
| 8.2 | Media, storage and workflow | In progress |
| 9 | Release and product shell | In progress |
| 10 | Maintenance and pro depth | Not started |

**Current test bench:** POCO X6 Pro and Xiaomi Pad 6. The OnePlus Pad 3
evidence in [`evidence/test-devices.md`](evidence/test-devices.md) is retained
as historical evidence; the Pad 6 is the 8-bit-only degradation bench.

## Phase table

| Phase | Outcome |
|---|---|
| 0 | Name, licence, repository, module layout, test phones |
| 1 | Capability prober running on real devices; verified feature dictionary |
| 2 | Camera2 session, Pigeon bridge, texture preview, manual ISO/shutter/focus/WB, P/S/M |
| 3 | 8-bit and 10-bit HLG HEVC with audio, MediaStore, recording modes, thermal guard, complete frame-rate and audio lineup |
| 4 | Picture profiles, LUTs, shader scopes, colour management, monitoring depth, anamorphic support |
| 5 | RAW burst, shutter angle, gyro metadata/stabilisation, focus lock and pulls, timelapse |
| 5.5 | Per-camera capability modes, lens set common mode, switch while recording, per-camera exposure trim, focus workflow |
| 6 | LiteRT subject tracking and focus assist; optional local assistant |
| 7 | Opt-in reports, device table, quirks, calibration data |
| 8.1 | Correctness, gate honesty, recovery and stress on real devices |
| 8.2 | Media library, storage destinations, playback and export workflow |
| 9 | Settings shell, signed APKs, F-Droid, user docs, beta feedback |
| 10 | New Android APIs, device database growth, post-release pro depth |

## Feature ownership

A feature belongs to the phase that owns its concern. **Done** ships today,
**Partial** ships in part, **Planned** is not started, **Decision** is blocked
on a product choice recorded in [`backlog.md`](backlog.md), **Blocked** has no
platform control.

Detailed tasks, notes and priorities are in [`backlog.md`](backlog.md).

### Phase 2 — Camera core + preview

| Area | Status |
|---|---|
| Camera2 session, Pigeon bridge, texture preview | Done |
| Manual ISO, shutter, focus and white balance; P/S/M exposure | Done |
| Camera tone-map pinning (`TONEMAP_MODE_GAMMA_VALUE`) | Rejected (ADR 0047); HAL default is the colour baseline |

### Phase 3 — Recording, frame rate and audio

| Area | Status |
|---|---|
| HEVC 8-bit SDR and probe-gated 10-bit HLG | Done |
| 24–240 integer frame-rate ladder | Done |
| NTSC fractional rates (23.976 / 29.97 / 59.94) | Done — timing pack; 29.97 device-verified |
| 60 fps evidence on a device that advertises it | Moved to 8.1 |
| Resolution family exact-size preference | Done — nominal `1920×1080`; device-verified on the POCO |
| Recording pause / resume into one clip | Done — one muxer, paused time compressed |
| True 10-bit GL intermediate and encoder input | Moved to 4 |
| Per-(size, fps) 10-bit verification | Moved to 4 |
| HDR10 / recommended ten-bit dynamic-range profile | Moved to 4 |
| Declared transfer and colour-space menu | Moved to 4 |
| AVC probe verdict | Done — `avc_encode` at 1080p; High@4.0 on the POCO |
| Encoder bitrate clamp to `bitrateRange` | Done — selected encoder's range; presets use its endpoints |
| AAC audio, input selection, gain, limiter, stereo meter | Done |
| Video/audio take-start alignment | Done — first submitted frame is the shared origin |
| Headphone monitoring | Moved to 8.1 |
| 24-bit / 96 kHz audio capture | Moved to 10 |
| AGC/limiter mode, per-input trim, audio metadata in MP4 | Moved to 10 |
| Bluetooth SCO warning and USB/Bluetooth hot-plug | Moved to 8.1 |
| Thermal guard | Done |

### Phase 4 — GPU, colour and monitoring

| Area | Status |
|---|---|
| Scene-linear shader, picture profiles, FP16 intermediate, dither | Done |
| Recordable log / gamut delivery | Decision |
| Creative LUT picker and live preview | Done — SAF import, selection, reload |
| Preview-only monitoring LUT | Done — separate slot, preview path only |
| Creative vignette | Planned |
| 65³ LUT support | Done — tiled 585×520 atlas |
| Picture-profile detail controls | Planned |
| Continuous auto knee | Planned |
| Zebra threshold | Done — 70–100 IRE chips, persisted |
| Guide types (thirds, centre, safe area, crosshair) | Done |
| Level / horizon | Done — rotation-vector/accelerometer roll, preview-only |
| False-colour legend | Done — six shader bands with IRE labels |
| Monitor size / opacity | Done — 75–125% size, 30–100% opacity |
| Peaking temporal decay | Planned |
| Analysis payload off the UI thread | Done — 16-bit packed payload bounded to monitor repaints |
| GPU/EGL capability collection | Done — temporary probe context, GLES/EGL blocks |
| Per-(size, fps) 10-bit verification | Done — highest rate first, lower rates covered |
| Recommended ten-bit profile | Done — HLG10/SDR disclosure, never HDR10 |
| Declared transfer and colour-space menu | Done — SDR/BT.709 and HLG/BT.2020 with limited range |
| Anamorphic desqueeze preview and recording tag | Planned |
| Maintainer-captured colour matrices | Ongoing |

### Phase 5 — Advanced capture and focus

| Area | Status |
|---|---|
| Shutter angle, flicker floor, metering patterns, AE response | Done |
| CAF / AF / MF focus with tap-to-focus and peaking | Done |
| Focus area modes (Wide / Center / Zone / Spot) | Done — CAF regions, probe-gated per lens, ADR 0080 |
| Software AF engine | Removed — CAF is the default; a replacement needs a new design |
| Phase-detect / hybrid AF | Blocked (no Camera2 control) |
| RAW burst → DNG sequence | Planned |
| Timelapse / intervalometer | Done — accelerated video, 0.5–30 s, video-only |
| Gyro sidecar recording | Done |
| Gyro sidecar across pause | Done — paused samples dropped, frame timestamps compressed |
| Gyro metadata embedded in the container | Planned |
| Gyro stabilisation engine | Planned |
| Per-physical streams | Planned |

### Phase 5.5 — Shoot profiles and lens set

| Area | Status |
|---|---|
| Per-camera modes, common lens-set mode, validated switching | Done |
| Dual-session switch with `dualSessionSwitch` verdict | Done |
| Per-lens exposure trim and automatic lens matching | Done |
| Named shoot profiles (save/apply/rename/delete) | Done |
| Focus / AE lock | Done — independent, visible, capability-gated |
| Marked focus pull A→B (rack focus) | Done — marked dioptres, 0.5–5 s smoothstep |
| Hidden logical lens stability | Planned |
| Logical handoff FOV calibration | Planned |
| Lens-role heuristics for unusual phones | Done — wide-phone reference, relative macro, unknown retained |
| User calibration workflow | Rejected (ADR 0037) |

### Phase 6 — AI (optional)

| Area | Status |
|---|---|
| `AiEngine`, `AiConfig`, `AiFrame`, `AiFrameGate` contracts | Done |
| LiteRT engine, model assets, thermal budget | Planned |
| Subject tracking overlay and focus assist | Planned |
| Local assistant | Planned |

### Phase 7 — Device database

| Area | Status |
|---|---|
| Database, quirks, overrides, opt-in reports and loader | Done |
| Maintainer-captured ColorChecker matrices | Ongoing |
| New quirk entries from real reports | Ongoing |

### Phase 8.1 — Correctness and reliability

| Area | Status |
|---|---|
| Gate reason shown next to every disabled control | Done — 10-bit/HLG/codec/rate/stabilization reasons surfaced |
| Storage-full and low-battery recovery | Done — storage budget/stop and 5% battery stop with clip saved |
| Incoming call / audio-focus interruption | Done — AUDIOFOCUS_GAIN, any loss stops with clip saved |
| Background and foreground recovery | Done — finalize-before-reopen, state restored, failure reason |
| Rotation during preview and recording | Done — all four orientations verified; take locks the activity (ADR 0077) |
| USB microphone and Bluetooth hot-plug | Planned |
| Crash/ANR soak and 20-minute thermal run | Planned |
| Visual colour/focus/stabilisation review | Planned |
| Third-device fragmentation matrix | Planned |

### Phase 8.2 — Media, storage and workflow

| Area | Status |
|---|---|
| Clip library, playback, share and single delete | Done |
| Batch select / delete, rename and album | Batch delete + rename done — multi-select, confirm, sidecar-aware rename |
| Frame-accurate scrubbing and frame step | Done — detected fps, frame readout, snapped seek |
| Proxy / transcode for sharing | Planned |
| Media query and thumbnails off the platform thread | Done — serial Pigeon background task queue, ADR 0076 |
| Playback scopes and LUT preview | Planned |
| SD card / USB-C SSD destination | Done — MediaStore volume selector, composite ids, destination-aware storage gates |
| Pre-record free-space guard | Done — shared storage budget refuses before the muxer |
| Embedded gyro and clip metadata | Planned |

### Phase 9 — Release and product shell

| Area | Status |
|---|---|
| Signed GitHub release and F-Droid metadata | Done |
| F-Droid merge request | MR !60080 open for 1.3.0; awaiting review |
| Settings, About, Help and gesture help | Done — settings route, storage, diagnostics, version, help, privacy |
| Localisation | Decided — English-only, no l10n |
| README, screenshots and docs match the shipped build | Done — README features/screenshot/version and limits refreshed |
| Published device matrix | Done — generated from registry, linked from README, link checked |

### Phase 10 — Maintenance and pro depth

| Area | Status |
|---|---|
| New Android API tracking | Planned |
| Device database growth | Ongoing |
| Quirk editor | Planned |
| Theme / accent choice | Planned |
| Post-release pro depth (new codecs, monitoring, workflow) | Planned |

## Dependencies

```
Phase 1 probe ──► Phase 3 verification (10-bit/HLG, per-fps depth)
Phase 3 recording ──► Phase 8.1 recovery and stress
Phase 4 colour ─┐
Phase 5 capture ─┼─► Phase 5.5 shoot profiles
Phase 7 DB ─────┘
Phase 3 + 5.5 ──► Phase 6 AI (advisory frames/results)
Phase 8.1 + 8.2 ──► Phase 9 release candidate
Phase 5.5 ──────► Phase 8.1 cross-device stress
```

## Exit criteria

### Phase 3 — core (met)

- 8-bit and 10-bit HLG HEVC with AAC, upright pixels, MediaStore, thermal guard.
- Audio and video start on the same origin; both tracks report `start_time = 0`
  and the audio timeline is sample-count based (ADR 0049).
- A recorded take pauses and resumes into one clip with continuous timestamps
  and no second muxer (ADR 0050).
- NTSC rates 23.976 / 29.97 / 59.94 are added; a 29.97 device take confirms
  the 1000/1001 cadence and no progressive drift.
- The 1080 family prefers the nominal `1920×1080` / `1440×1080` size and was
  device-verified on the POCO.
- Recording modes are probe-gated per camera.
- 60-second run with no dropped frames and thermal status 0.
- **Pad 3:** met.
- **POCO:** met — 4K/4:3/1080p 8-bit, 60 s at 1859 frames, 10-bit withheld by
  quirk and the SPS Main/8-bit verdict.

### Phase 3 — deferred (closed)

Recording core is complete. The remaining items are re-homed, not dropped:

| Item | New phase | Reason |
|---|---|---|
| 60 fps evidence | 8.1 | Needs a device that advertises 60 at the selected size |
| True 10-bit GL/encoder input | 4 | Driver-dependent colour/depth work |
| Per-(size, fps) 10-bit verdict | 4 | Probe extension before 10-bit at 60 |
| HDR10 / recommended profile | 4 | Colour-format work |
| Declared transfer/colour-space menu | 4 | Ships with the depth work |
| Headphone monitoring | 8.1 | Routing/feedback policy and hardware |
| 24-bit / 96 kHz | 10 | Per-input capability; PCM16 ships |
| AGC/limiter, per-input trim, audio metadata, multi-channel metering | 10 | Pro-audio depth |
| Bluetooth SCO warning, USB/BT hot-plug | 8.1 | Reliability and recovery |
| SD / USB-C SSD destination | 8.2 | Media workflow |
| Gyro sidecar across pause | 5 | Gyro timeline work |

### Phase 5.5 — core (met)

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

### Phase 5.5 — remaining (open)

- A marked A→B focus pull runs in the requested time without overshoot.
- A hidden logical lens survives a front→back→front round trip, or is kept
  excluded with a verdict.
- Logical handoff thresholds are calibrated per device.
- Lens-role heuristics classify wide phones and cameras without physical size.

### Phase 8.1 — correctness and reliability (open)

- Every disabled control states its gate reason next to the control.
- A storage-full take stops cleanly with a reason and leaves no corrupt clip.
- A low-battery take stops cleanly before the system kills the process.
- An incoming call or audio-focus loss does not corrupt the clip.
- Backgrounding and returning restores a usable preview.
- Rotation during preview and recording produces upright pixels.
- USB microphone and Bluetooth headset plug/unplug recover without restart.
- A 20-minute 1080p30 10-bit run keeps thermal status 0 and drops no frames.
- A 30-minute soak produces no ANR, FATAL or Flutter error.
- Visual colour/focus/stabilisation review is signed off by a human.
- A third device completes the probe and a short recording matrix.

### Phase 8.2 — media, storage and workflow (open)

- Batch select/delete, rename and album work on a real clip set.
- Scrubbing shows the exact frame; frame step moves one frame at a time.
- A proxy is produced for sharing without touching the original.
- Media listing and thumbnails run off the platform thread with no jank.
- An SD card or USB-C SSD is selectable, records, and indexes in the library.
- A take below the free-space threshold is refused with a reason.
- Embedded gyro/metadata survives share and export.

### Phase 9 — release (open)

- Settings, About, Help and gesture help are complete.
- The UI ships English-only as the recorded decision.
- README, screenshots and docs match the shipped rates, version and UI.
- F-Droid listing is live.
- The device matrix is published from evidence.

## Decisions recorded

| Decision | Choice | Date |
|---|---|---|
| Target audience | Phone filmmakers, pro rig/cinema and YouTube vloggers; keep the current balance, log deferred | 2026-12-01 |
| NTSC rates | Add 23.976 / 29.97 / 59.94 with a timing pack (ADR 0048) | 2026-12-01 |
| Recordable log | Look profiles only for 1.x; revisit after release | 2026-12-01 |
| 1080 exact size | Prefer nominal `1920×1080` (and `1440×1080` open gate) | 2026-12-01 |
| Camera tone map | Leave `COLOR_CORRECTION_MODE` and `TONEMAP_MODE` at the HAL default | 2026-12-01 |
| Photo mode | Permanently out of scope; SlateCam is video-only | 2026-12-02 |
| Localisation | English-only; no l10n | 2026-12-02 |

## Decisions open

None.

## Change policy

- Phase order/scope/status changes: edit **this file** and note the change in
  `CHANGELOG.md` under “Changed”.
- Shipped work: add to `CHANGELOG.md`; do not duplicate it in `backlog.md`.
- Work not yet shipped: add to `backlog.md` under the owning phase.
