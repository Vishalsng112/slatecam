# Probe coverage vs app requirements

The prober answers **"what can this device do?"**. Building and running the
camera also needs **"how do I operate it?"** — and that second set is only
partly covered. The sections below are the coverage map per phase; a ✅ row
means the prober reports the fact, ⬜ means nobody collects it, 🕒 means it is
only knowable while a session is open.

Status legend: ✅ covered · ⬜ missing · 🕒 only knowable at session time.

## Captured today

| Area | Fields |
|---|---|
| Identity | `device_key`, manufacturer, brand, model, device, product, board, hardware, fingerprint, build id, Android release, SDK, security patch, SoC, ABIs, emulator flag, low-RAM flag |
| System | thermal status, total RAM, free storage, native page size, gyro availability and max rate, GLES strings/limits/extensions, GPU summary flags, EGL version/vendor/extensions and 10-bit config |
| Display | active refresh, max refresh, wide gamut, HDR types, peak luminance |
| Camera identity | facing, hardware level, capabilities, logical multi-camera, physical IDs, concurrent IDs |
| Sensor | pixel/active array, physical size, orientation, colour filter, timestamp source, ISO range, exposure range, max frame duration, black/white level |
| Optics | focal lengths, apertures, min focus distance, hyperfocal, max digital zoom, lens pose, intrinsics |
| Lens identity | relative role (`default`/`ultrawide`/`tele`/`macro`/`unknown`), wide-phone reference fallback, relative macro cut, role basis/confidence, intrinsic zoom ratio, 35 mm-equivalent focal length, exposed/openable, OEM aux policy |
| RAW | output sizes |
| Controls | available AE / AF / AWB / OIS / video-stabilisation modes |
| Streams | output sizes for `PRIVATE` and `YUV_420_888` with min frame durations; high-speed sizes with max fps |
| Presets | per-preset verdicts with reason codes, basis and verification status |
| Encoders | mime, codec name, hardware/software/vendor, surface input, P010 input, HDR editing, profiles and levels, Main10 claim, bitrate range, per-size frame-rate ceilings, max instances |
| Encoders (verified) | real 10-bit Main10 SPS (profile + bit depth) obtained from the encoded `csd-0` |
| Audio (output path) | 48/44.1 kHz, stereo, 24-bit PCM acceptance, low-latency hint |
| Audio (input path) | input device classes, per-device sample rates and channel counts, unprocessed-source support |
| Tier | `cinema` / `cinema_claimed` / `standard` / `basic` / `unsupported` with reasons |
| Verdicts | `hevc_main10_encode`, `camera_hlg10_session`, `concurrent_camera_session`, `dualSessionSwitch_cA_cB`, `logicalZoomHandoff_cX`, `lensMatch_cA_cB`; wiring in [`generated/verdict-matrix.md`](generated/verdict-matrix.md) |

## Phase 2 — session and controls

| Requirement | Camera2 source | Why it matters |
|---|---|---|
| ✅ Exact frame-rate ranges (1.3.0) | `CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES` | Min frame duration says "30", not whether 24 or 25 is selectable with AE |
| ✅ Exposure compensation (1.3.0) | `CONTROL_AE_COMPENSATION_RANGE`, `_STEP` | EV wheel bounds and granularity |
| ✅ Lock availability (1.3.0) | `CONTROL_AE_LOCK_AVAILABLE`, `CONTROL_AWB_LOCK_AVAILABLE` | Whether a WB/exposure lock button is honest |
| ✅ Metering/focus regions (1.3.0) | `CONTROL_MAX_REGIONS_AE/AF/AWB` | Tap-to-focus needs a region count, not an assumption |
| ✅ Zoom ratio (1.3.0) | `CONTROL_ZOOM_RATIO_RANGE` | Digital zoom alone ignores logical multi-camera switching |
| ✅ AVC recorded verdict (1.13.0) | hardware H.264 encode at 1920×1080 + SPS | `avc_encode`; `encoders[].avc_verified` |
| ✅ Logical zoom stops (1.12.0) | physical IDs + intrinsic ratios + zoom range | Discovery and `logicalZoomHandoff` stream verdict (prober 1.11.0) |
| ✅ Dual-session switch (1.12.0) | concurrent exposed pair + joined stream boundary | `dualSessionSwitch_c<A>_c<B>` verdict; mode compatibility is checked at runtime |
| ✅ Focus calibration (1.3.0) | `LENS_INFO_FOCUS_DISTANCE_CALIBRATION` | Whether dioptre values map to real distances |
| ✅ Rotate and crop (1.3.0) | `SCALER_AVAILABLE_ROTATE_AND_CROP_MODES` | Stabilisation crop behaviour |
| ✅ Tone-map modes (1.11.0) | `TONEMAP_AVAILABLE_TONE_MAP_MODES` · `TONEMAP_MAX_CURVE_POINTS` | Whether a manual curve is offered; still verify the applied result |
| ✅ Colour-correction modes (1.11.0) | `COLOR_CORRECTION_AVAILABLE_MODES` | Whether a manual CCM/WB path is offered |
| ✅ Buffer stall durations (1.3.0) | `StreamConfigurationMap.getOutputStallDuration` | Sizing `ImageReader` and encoder queues |
| ✅ Recommended 10-bit profile (1.3.0) | `REQUEST_RECOMMENDED_TEN_BIT_DYNAMIC_RANGE_PROFILE` | We assume HLG10; the device may prefer HDR10 |
| ✅ Available dynamic range profiles | `REQUEST_AVAILABLE_DYNAMIC_RANGE_PROFILES` + `camera_hlg10_session` check | Whether HLG10 actually configures at a given size |
| 🕒 Concurrent session combos | `isConcurrentSessionConfigurationSupported` | Dual-camera feasibility per stream set |
| ⬜ Physical camera stream maps | per-physical `SCALER_STREAM_CONFIGURATION_MAP` | Lens switching changes available sizes |

## Phase 3 — recording

| Requirement | Source | Why it matters |
|---|---|---|
| ✅ Encoder size/fps/bitrate limits (1.8.0) | `VideoCapabilities` | Knowing a codec exists is not knowing it does 4K60 at 100 Mbps |
| ✅ Per-rate 10-bit verification (1.15.0) | highest advertised Main10 encode rate per size; lower rates covered | A 30 fps pass must not enable 10-bit 60 |
| ✅ HDR encode feature (1.8.0) | `FEATURE_HdrEditing` / codec features | Main10 support is necessary, not sufficient |
| ✅ P010 buffer input (1.8.0) | `CodecCapabilities.colorFormats` | Surface input is covered; buffer input is not |
| ✅ Input audio devices (1.8.0) | `AudioManager.getDevices(INPUTS)` | USB mics and headsets are the point of a cinema app |
| ✅ Per-device audio rates/channels (1.8.0) | `AudioDeviceInfo` | A mic that only does 44.1 kHz mono changes the UI |
| ⬜ Storage throughput | `StorageManager`, write benchmark | Bitrate planning and drop detection |
| ⬜ Sustained performance mode | `Window` | Requires the app, not the prober |
| 🕒 Thermal throttling curve | timed encode run | A snapshot says nothing about a 20-minute take |

## Phase 4 — GPU, colour and monitoring

| Requirement | Source | Why it matters |
|---|---|---|
| ✅ GLES and EGL capabilities (1.14.0) | temporary pbuffer context, `glGetString`, `GL_MAX_*`, `eglQueryString`, `eglChooseConfig` | 10-bit/HLG surface decisions can cite measured renderer, float-target, colour-space and config support |
| 🕒 Live renderer config | chosen `EGLConfig` during preview | The probe measures the process default display, not the renderer's live surface |

## Phase 5 — advanced capture

| Requirement | Source |
|---|---|
| ✅ RAW output sizes (1.8.0) | `getOutputSizes(ImageFormat.RAW_SENSOR)` |
| ✅ Max frame duration (1.8.0) | `SENSOR_INFO_MAX_FRAME_DURATION` |
| ✅ Gyro availability and rate (1.8.0) | `SensorManager`, `Sensor.getMinDelay` |
| ✅ Lens pose and intrinsics (1.8.0) | `LENS_POSE_*`, `LENS_INTRINSIC_CALIBRATION` |

## Verdict

- **Capability gating is complete.** The probe can decide every preset, the
  tier, and every "is this feature available" question.
- **The Phase 2 control surface is covered as of 1.3.0.** FPS ranges, EV
  compensation, lock flags, focus/meter regions, zoom ratios, focus
  calibration, rotate-and-crop and stall durations are all reported.
- **Phase 3 operational data is covered as of 1.8.0, except sustained
  measurement.** Encoder size/fps/bitrate limits, HDR editing, P010 input,
  audio inputs and per-device audio formats are reported. Storage throughput is
  a benchmark and thermal behaviour is a time series; neither belongs in a
  single-shot prober.
- **Phase 4 GPU facts are covered as of 1.14.0.** The prober reports GLES
  strings/limits, float-target support, EGL colour-space extensions and whether
  a 10-bit config exists, using a temporary context on the process display.
- **Phase 5 metadata inputs are covered as of 1.8.0.** RAW sizes, max frame
  duration, gyro rate, lens pose and intrinsics are reported.
- **Some facts are only knowable by opening a session.** HLG10 configuration is
  proven per size by the `camera_hlg10_session` checks. Concurrent stream
  combinations and long-take thermal behaviour still are not.

Each phase adds its section above to the probe, and the `verification` block is
where session-time results belong.

## Why unknown device data cannot break the schema

Devices cannot inject fields into the JSON: the prober emits only modelled
fields. Unknown Android constants are already mapped to fallbacks
(`mode_$n`, `profile_$n`, `type_$n`), so a new vendor value becomes a readable
unknown string rather than a crash.

The real risks are version skew, and each has a rule:

1. **Newer report, older reader** — the reader must ignore unknown fields.
   `ProbeRunner.json` sets `ignoreUnknownKeys = true`; a test enforces it.
2. **Older report, newer reader** — every added field must be optional with a
   default. Never add a required field inside a major version.
3. **Unknown value in a string enum** — consumers must treat it as `unknown`
   and never use it to gate a feature. Never remove or repurpose a value.
4. **Unknown device** — it simply produces capabilities we did not expect,
   which the preset evaluator already turns into reason codes.

A free-form extension bag is deliberately **not** part of the schema. Raw
vendor data belongs in `full` reports, and device quirks belong in the device
table, where they are reviewable. If a genuinely vendor-specific typed field is
ever needed, it arrives as an optional namespaced object in a minor version,
and nothing gates on it.
