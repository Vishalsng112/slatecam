# Backlog

Forward-looking work only. Shipped changes are in [`../CHANGELOG.md`](../CHANGELOG.md);
phase order and status are in [`roadmap.md`](roadmap.md). Design constraints are
recorded in [`adr/`](adr/) and summarised in [`codebase-map.md`](codebase-map.md).

**Priority:** **P0** blocks a credible 1.x release, **P1** is expected by the
pro-video audience, **P2** is post-release depth.

An item marked **decision** is blocked until the choice is recorded in
[Decisions required](#decisions-required) and, where it changes architecture,
in an ADR.

## Phase 2 — camera core + preview

None. The tone-map pin was closed by ADR 0047: the bench does not advertise
`TONEMAP_MODE_GAMMA_VALUE`, and the HAL default is the colour baseline.

## Phase 3 — recording, frame rate and audio

Recording core is closed. The deferred items now live under their owning
phases: depth and colour in Phase 4, gyro in Phase 5, device/audio reliability
in Phase 8.1, storage in Phase 8.2, and pro-audio depth in Phase 10.

## Phase 4 — GPU, colour and monitoring

| Item | Pri | Notes |
|---|---|---|
| True 10-bit GL intermediate | P1 | Encoded stream is Main10, but the encoder surface is RGBA8888 because the driver rejects 10-bit EGL swaps. Add a 10-bit FBO/surface path when the driver supports it |
| Recordable log / S-Log / S-Gamut | P2 | **decided 2026-12-01: look profiles only for 1.x.** A custom log or gamut cannot be tagged honestly in an HLG/Rec.709 container until a recordable-log delivery exists; revisit after release behind an ADR |
| 10-bit 4K 4:3 verification | P1 | `dci43_*` / `uhd43_*` / `qhd43_*` presets exist but current reports pre-date them; run the device report |
| Creative vignette | P2 | Shader effect, distinct from lens-shading correction (correction toggle is current) |
| Picture-profile detail controls | P2 | Level only is planned; V/H balance, B/W balance, limit, crispening and highlight detail need a spatial detail pass |
| Continuous auto knee | P2 | Current auto knee is a static max-point/sensitivity mapping; frame-driven tracking is not implemented |
| Peaking temporal decay | P2 | Needs a ping-pong mask buffer |
| Anamorphic desqueeze | P1 | Preview desqueeze plus an honest recording tag/ratio. ADR 0006 calls this a future aspect choice |
| Colour calibration data | P2 | Model, shader stage and loader exist; measured ColorChecker matrices are optional **maintainer** data, never a user workflow (ADR 0037) |
| Control-panel touch pass | P2 | Dropdowns did not respond to synthetic taps |

## Phase 5 — advanced capture and focus

| Item | Pri | Notes |
|---|---|---|
| Software / hybrid AF redesign | P1 | SAF-C was removed in ADR 0054 after repeated field failures. Study how mcpro24fps and similar apps implement acquisition and holding, then write an ADR with reference behaviour and testable failure modes before writing code |
| Phase-detect / hybrid AF | Blocked | Camera2 exposes no PDAF controls for a hybrid pass |
| Metering removal has no decision record | P2 | ADR 0011 is `Superseded in part`: the 2026-11-29 removal of the pattern selector and response-speed control is recorded only in `CHANGELOG.md` (build 2216). Write the superseding ADR |
| Photo mode | P1 | **decision.** Camera2 still capture is not implemented. In scope or a video-only app? Changes capture architecture |
| RAW burst → DNG sequence | P2 | Camera2 has no RAW video; expect low fps and large files |
| Gyro container embedding | P2 | Sidecar v2 is frame-aligned; embedding an MP4 metadata track remains |
| Gyro stabilisation engine | P1 | Interface (`gyro` mode) is reserved; algorithm, support verdict, sensor input, frame warp, rolling-shutter/lens correction and preview/encoder consistency are not implemented |
| Per-physical streams | P2 | Only worthwhile on devices that expose physical IDs; lens switching uses camera IDs |

## Phase 5.5 — shoot profiles / lens set

| Item | Pri | Notes |
|---|---|---|
| Hidden lens stability | P1 | Opening hidden macro `3` on the POCO invalidates the camera list for the process; hidden macro is excluded until a reopen/identity verdict exists |
| Logical handoff FOV calibration | P1 | The POCO HAL hands off ultra↔main at roughly 0.86×/1.37× with hysteresis; calibrate the actual thresholds per device |
| Per-lens CCM/WB measurement | P2 | Schema and lookup ship; measured ColorChecker data is optional maintainer input |
| Measured colour matrices | P2 | `ColorCalibration` solves a 3×3 matrix + trim; keep as maintainer-captured device data only |

## Phase 6 — AI (optional)

Contracts exist in `:core:ai` (`AiEngine`, `AiConfig`, `AiFrame`, `AiFrameGate`,
`NoOpAiEngine`). Still to implement: LiteRT engine, model assets, thermal budget,
GL frame handoff, opt-in UI, subject tracking overlay, focus assist and the
optional local assistant. All **P2**; this phase must not delay a stable release.

## Phase 7 — device database

The database, quirks, overrides, opt-in reports and loader are implemented.
Remaining: optional maintainer-captured ColorChecker matrices, and new quirk
entries from real device reports (including the pad's hidden-lens policy). See
[`device-database.md`](device-database.md). **P2**, ongoing.

## Phase 8.1 — correctness and reliability

| Item | Pri | Notes |
|---|---|---|
| 60 fps evidence | P0 | The ladder offers 60, but the bench did not advertise it at the selected size. Verify capture and cadence on a device that does |
| Headphone monitoring | P0 | `AudioTrack` playback has latency/echo risks; needs a routing and feedback policy |
| Bluetooth SCO warning | P1 | SCO input is low quality; surface a warning when it is the active input |
| Physical rotation during preview/recording | P0 | `fullSensor` ignores ADB rotation lock; verify real device rotation and upright pixels |
| 20-minute thermal run | P0 | 60 s at 1080p30 10-bit verified thermal 0; extend to 20 minutes |
| Crash / ANR soak | P0 | 30-minute take plus repeated open/close and mode switches |
| USB mic / Bluetooth audio | P1 | Plug/unplug and routing changes need hardware |
| Visual colour / focus / stabilisation review | P0 | Needs human eyes on the encoded file |
| Untested third device | P1 | Probe + short recording matrix for fragmentation |

## Phase 8.2 — media, storage and workflow

| Item | Pri | Notes |
|---|---|---|
| Proxy / transcode | P1 | For sharing and fast scrubbing |
| Worker-thread media query | P1 | Move MediaStore listing and thumbnail generation off the platform thread |
| Playback scopes / LUT preview | P2 | Reuse the analysis FBO path |
| Embedded gyro / metadata | P2 | The sidecar is removed on delete; embedding remains future |

## Phase 9 — release and product shell

| Item | Pri | Notes |
|---|---|---|
| Localisation | P1 | **decision.** No l10n today. Choose languages and whether release 1.x ships more than English |
| F-Droid merge request | P0 | Metadata, recipe, changelog 13000 and screenshots now target v1.3.0; submission is pending |

## Phase 10 — maintenance and pro depth

| Item | Pri | Notes |
|---|---|---|
| 24-bit / 96 kHz capture | P1 | PCM16 ships; 24-bit/PCM and 96 kHz depend on per-input capabilities |
| Limiter / AGC mode | P1 | Processing is deliberately off; a limiter/AGC mode must be explicit and visible |
| Per-input sensitivity calibration | P2 | Gain is a single trim; mics differ in sensitivity |
| Audio metadata in MP4 | P2 | Input, gain and source are in state, not embedded in the clip |
| Multi-channel metering | P2 | Capture negotiates mono/stereo; a 4-channel USB interface is still labelled stereo and only L/R are metered |
| New Android API tracking | P2 | API 34+ camera and media changes |
| Device database growth | P2 | New quirks and reports |
| Quirk editor | P2 | Database is reviewed JSON; a maintainer editor is optional |
| Theme / accent choice | P2 | Optional later |
| Post-release pro depth | P2 | New codecs, monitoring tools and workflow requests after 1.x feedback |

## Decisions recorded

| Decision | Choice | Date |
|---|---|---|
| Target audience | Phone filmmakers, pro rig/cinema and YouTube vloggers; current balance, log deferred | 2026-12-01 |
| NTSC rates | Add 23.976 / 29.97 / 59.94 with a timing pack | 2026-12-01 |
| Recordable log | Look profiles only for 1.x | 2026-12-01 |
| 1080 exact size | Prefer nominal `1920×1080` / `1440×1080` | 2026-12-01 |
| Camera tone map | Leave the HAL default; do not force a curve | 2026-12-01 |

## Decisions open

| Decision | Options | Default if unchanged | Blocks |
|---|---|---|---|
| Photo mode | Add stills or stay video-only | Video-only | Phase 5 photo item |
| Localisation | English-only or add languages at 1.x | English-only | Phase 9 localisation item |

## Rejected, with reasons

| Item | Reason |
|---|---|
| Antialiasing toggle | A full-screen quad sampling a camera texture gains nothing; real AA is in the ISP |
| Live audio noise suppression | Destroys ambience; process offline |
| RAW video via Camera2 | No such stream; still RAW only |
| HLG offered on unverified devices | The prober gates it; one false HDR claim already cost trust |
| Dual preview mode | Removed by decision; concurrency is verified by the probe, but dual preview is out of scope |
