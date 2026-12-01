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
| Per-(size, fps) 10-bit verification | P1 | Current probe evidence is per size, so 24/25/30 share one verdict. Verify per (size, fps) before offering 10-bit at 60 |
| Recommended ten-bit profile | P1 | Read `REQUEST_RECOMMENDED_TEN_BIT_DYNAMIC_RANGE_PROFILE` and support HDR10 or an honest downgrade |
| Declared transfer / colour-space menu | P1 | Signal and metadata must change together; never offer what the probe did not verify |
| Recordable log / S-Log / S-Gamut | P2 | **decided 2026-12-01: look profiles only for 1.x.** A custom log or gamut cannot be tagged honestly in an HLG/Rec.709 container until a recordable-log delivery exists; revisit after release behind an ADR |
| Preview-only monitoring LUT | P1 | Creative LUT is baked into both outputs; a monitor-only LUT must not reach the encoder |
| 10-bit 4K 4:3 verification | P1 | `dci43_*` / `uhd43_*` / `qhd43_*` presets exist but current reports pre-date them; run the device report |
| Creative vignette | P2 | Shader effect, distinct from lens-shading correction (correction toggle is current) |
| Picture-profile detail controls | P2 | Level only is planned; V/H balance, B/W balance, limit, crispening and highlight detail need a spatial detail pass |
| Continuous auto knee | P2 | Current auto knee is a static max-point/sensitivity mapping; frame-driven tracking is not implemented |
| Peaking temporal decay | P2 | Needs a ping-pong mask buffer |
| Analysis-overlay payload | P1 | Histogram/waveform cross Pigeon as int lists at 2 Hz; move to a compact binary payload or decode off the UI thread |
| GPU/EGL capability collection | P1 | `probe-schema.md` reserves `system.gles`, `gpu_capabilities` and `egl_capabilities`; collect them so a 10-bit/HLG surface decision can cite a verdict |
| Anamorphic desqueeze | P1 | Preview desqueeze plus an honest recording tag/ratio. ADR 0006 calls this a future aspect choice |
| Colour calibration data | P2 | Model, shader stage and loader exist; measured ColorChecker matrices are optional **maintainer** data, never a user workflow (ADR 0037) |
| Control-panel touch pass | P2 | Dropdowns did not respond to synthetic taps |

## Phase 5 — advanced capture and focus

| Item | Pri | Notes |
|---|---|---|
| Gyro sidecar across pause | P1 | Pausing compresses video and audio timestamps but the sidecar stores raw camera timestamps. Compress both timelines (or drop paused gyro samples) before writing a sidecar for a paused take. The recorder currently skips the sidecar |
| Phase-detect / hybrid AF | Blocked | Software contrast AF ships; Camera2 exposes no PDAF controls for a hybrid pass |
| Hybrid contrast-detect AF | P2 | Laplacian variance from the analysis FBO + HAL coarse acquisition; fall back to HAL AF |
| Metering removal has no decision record | P2 | ADR 0011 is `Superseded in part`: the 2026-11-29 removal of the pattern selector and response-speed control is recorded only in `CHANGELOG.md` (build 2216). Write the superseding ADR |
| Photo mode | P1 | **decision.** Camera2 still capture is not implemented. In scope or a video-only app? Changes capture architecture |
| Timelapse / intervalometer | P1 | Frame-triggered stills or accelerated video; needs a thermal and storage budget |
| RAW burst → DNG sequence | P2 | Camera2 has no RAW video; expect low fps and large files |
| Gyro container embedding | P2 | Sidecar v2 is frame-aligned; embedding an MP4 metadata track remains |
| Gyro stabilisation engine | P1 | Interface (`gyro` mode) is reserved; algorithm, support verdict, sensor input, frame warp, rolling-shutter/lens correction and preview/encoder consistency are not implemented |
| Per-physical streams | P2 | Only worthwhile on devices that expose physical IDs; lens switching uses camera IDs |

## Phase 5.5 — shoot profiles / lens set

| Item | Pri | Notes |
|---|---|---|
| Focus / AE lock | P0 | AE holds after convergence, but there is no explicit lock control; focus lock is not implemented. Operators need both independent of each other |
| Marked focus pull A→B | P1 | SAF-C racks smoothly; a marked pull needs two stored dioptre targets and a timed/eased move |
| Lens-role heuristics | P1 | FOV thresholds and the 2.5 MP macro cut are phone-shaped. Devices whose main lens is ≥100° H FOV have no reference lens, and cameras without `SENSOR_INFO_PHYSICAL_SIZE` fall to `unknown` and disappear from the lens UI |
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
| Surface gate reasons in the UI | P0 | `FeatureGate.reason` reaches state as `hlgReason`/`recordingError`; every other disabled control omits its reason. Show the reason next to the refused control instead of a silent omission |
| Storage-full recovery | P0 | Refuse or stop a take with a reason; never leave a corrupt clip |
| Low-battery stop | P0 | Stop cleanly before the system kills the process |
| Audio interruption | P0 | Incoming call / audio-focus loss must not corrupt the clip or the muxer |
| Background / foreground recovery | P0 | Returning to the app must restore a usable preview and the previous mode |
| Physical rotation during preview/recording | P0 | `fullSensor` ignores ADB rotation lock; verify real device rotation and upright pixels |
| 20-minute thermal run | P0 | 60 s at 1080p30 10-bit verified thermal 0; extend to 20 minutes |
| Crash / ANR soak | P0 | 30-minute take plus repeated open/close and mode switches |
| USB mic / Bluetooth audio | P1 | Plug/unplug and routing changes need hardware |
| Visual colour / focus / stabilisation review | P0 | Needs human eyes on the encoded file |
| Untested third device | P1 | Probe + short recording matrix for fragmentation |

## Phase 8.2 — media, storage and workflow

| Item | Pri | Notes |
|---|---|---|
| Batch select / delete | P0 | Single-clip delete is current |
| Rename / album | P0 | MediaStore `DISPLAY_NAME` update and a SlateCam album |
| Frame-accurate scrubbing | P0 | Native Media3 view or frame-step handling; show the exact frame |
| Proxy / transcode | P1 | For sharing and fast scrubbing |
| Worker-thread media query | P1 | Move MediaStore listing and thumbnail generation off the platform thread |
| Playback scopes / LUT preview | P2 | Reuse the analysis FBO path |
| SD / USB-C SSD destination | P0 | MediaStore external volumes and SAF; the destination must survive restarts |
| Pre-record free-space guard | P0 | Free space is shown in the library header; enforce a refusal threshold before a take |
| Embedded gyro / metadata | P2 | The sidecar is removed on delete; embedding remains future |

## Phase 9 — release and product shell

| Item | Pri | Notes |
|---|---|---|
| Settings, About, Help | P0 | Settings surface is reserved; theme, help, diagnostics, privacy, storage and defaults belong here |
| Localisation | P1 | **decision.** No l10n today. Choose languages and whether release 1.x ships more than English |
| README and screenshot refresh | P0 | README still says 24/25/30 and 1.0.0; it must match the shipped ladder and version |
| F-Droid merge request | P0 | Metadata is ready; submission is pending |
| Published device matrix | P1 | Render from probe evidence, not hand-written claims |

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
