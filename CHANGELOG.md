# Changelog

All notable changes to SlateCam are recorded here. Shipped work belongs in this
file; forward-looking work belongs in [`docs/backlog.md`](docs/backlog.md), and
phase order/status belongs in [`docs/roadmap.md`](docs/roadmap.md).

Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Build numbers
are the APK `versionCode` used during device tests.

## [Unreleased]

### Changed — margin frame layout

- Landscape now uses four margins: tools on top, controls and rotate on the
  left, viewfinder quality, record, clips and camera switch on the right, and a
  metadata bar along the bottom. The viewfinder is inset in the centre and keeps
  its exposure, zoom and lens overlays.
- Portrait uses top and bottom margins only, with a full-width preview.
- Margin sizes are computed by a solver: start from touch-safe minimums, fit the
  largest viewfinder for the current image aspect, then give leftover space to
  the non-limiting margins up to their preferred ratios. Sizes and notation are
  recorded in ADR 0079.
- The lens strip is anchored to the bottom centre of the viewfinder on every
  form factor; the old short-landscape offset is gone.
- Metadata moved from the bottom margin to a condensed top-right viewfinder
  chip: format, active lens and bit depth, with `REC`/`PAUSED` while recording.
  The bottom margin is now only the outer gap, so the image is taller.
- The top margin is removed. Torch, guides, histogram, waveform, Vlog &
  profiles and settings live under a 36 lp caret at the viewfinder top centre;
  the menu opens on tap and closes on tap-out.
- Viewfinder quality sits exactly in the viewfinder top-right corner. Metadata
  is a line-by-line column in the recorder margin: top of the right rail in
  landscape, beside the record ring in portrait. Zoom stays on its designed
  right-edge rail, starting below the VF button.
- Portrait bottom bar now includes rotate alongside controls, clips and camera
  switch.
- Tap-to-focus now shows a 72 lp square at the tapped point instead of the small
  circular reticle; it is clamped inside the frame.
- Continuous AF gained focus-area modes: `Wide`, `Center`, `Zone` and `Spot`.
  `Wide` covers 80 % of the active crop; `Center` is 18 %, `Zone` 30 % and
  `Spot` 10 %. The area is probe-gated per lens, updates `CONTROL_AF_REGIONS`
  on the repeating request without an AF trigger, follows zoom and aspect crop,
  and draws the area box — red when focused, green otherwise. `Zone` and `Spot` move by tap or one-finger
  drag.

### Changed — immersive full screen

- The app hides the status and navigation bars in a sticky immersive layout and
  extends into the display cutout. A swipe reveals the bars temporarily; they
  re-hide after returning from the background or a dialog.

### Fixed — reverse-landscape preview

- Reverse landscape now rotates the GL frame by 180° on portrait-native panels
  (and the equivalent rotation on landscape-native panels), so the viewfinder
  is upright in all four physical orientations.

### Changed — take orientation lock

- Starting a take locks the activity to its current orientation; rotating the
  phone while recording changes the scene but not the viewfinder or chrome.
  The rotate-display control is disabled during a take and the previous
  orientation request is restored when the clip is finalized.

### Changed — product scope decisions

- Photo mode is permanently out of scope: SlateCam is a video-only app and still
  capture will not be added.
- The UI is English-only; no localisation work is planned for 1.x.

### Changed — media queries on a worker queue

- Library listing, storage info, thumbnail, frame-rate, delete and rename calls
  run on a Pigeon serial background task queue, so MediaStore queries and
  thumbnail decoding no longer block the platform thread. Share stays on the
  platform thread because it starts an activity.

## [1.3.0] - 2026-12-02

### Changed — published device matrix

- README now links the generated device matrix instead of maintaining a
  hand-written device table. The matrix adds dual-session and logical-zoom
  columns from the registry, and `docs_check` fails if README stops linking the
  published matrix.

### Changed — F-Droid metadata for 1.3.0

- The F-Droid recipe, `docs/fdroid.md`, merge-request description, changelog
  `13000.txt` and phone screenshots now target `v1.3.0` / versionCode `13000`
  and the current feature set. The merge request is
  [fdroiddata!60080](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/60080).

### Changed — README and screenshot

- README now reflects the shipped 23.976–240 ladder, timelapse, storage
  destination, frame-step library, focus pulls, monitoring LUT and
  settings/about/help; the landscape screenshot was refreshed with the current
  studio chrome and settings gear. Stale microphone and recording limits were
  corrected.

### Added — settings, about and help

- A gear in the top tool cluster opens a full-screen Settings route with the
  storage destination selector, diagnostics (device key, camera, database,
  report date, quirks, Scan/Export/Reload), About with the installed version
  from a new `appVersion` host method, the gesture/recording Help and the
  local-only Privacy statement. The route refuses while recording; no hollow
  theme toggle is offered. ADR 0075.

### Added — external storage destinations

- Recording can target any mounted MediaStore external volume (SD card or USB-C
  SSD) from the Video format card. The destination persists, falls back to
  primary when removed, and the storage budget/monitor use the selected volume.
- Clip ids now include the volume (`<volume>:<id>`); the library lists
  `Movies/SlateCam` across all external volumes, and delete, rename, share,
  thumbnail and frame-rate lookups stay volume-aware. ADR 0074.

### Added — frame-accurate scrubbing

- The player reads the clip frame rate from MediaMetadataRetriever and shows
  `F <n> · time`. Previous/Next frame pause and seek by one frame; slider
  release snaps to the nearest frame. The step controls stay disabled when the
  clip has no frame-rate metadata. ADR 0073.

### Added — clip rename

- The player can rename a clip. Names are sanitised in Kotlin (extension,
  invalid characters, 100-character cap), the MediaStore `DISPLAY_NAME` is
  updated in place and the gyro sidecar moves to the new base name; the clip
  stays in `Movies/SlateCam`. ADR 0072.

### Added — batch clip selection and delete

- The clip library supports Select clips / long-press selection with check
  badges, `N selected`, Select all, Delete selected and Cancel. The batch asks
  once with the count, loops the existing per-clip delete (MediaStore row +
  gyro sidecar), reports partial failures, and reloads the grid. ADR 0071.

### Fixed — background and foreground recovery

- A backgrounded recording stops with `app backgrounded · clip saved`; the
  camera reopen is deferred until finalization completes, so a fast return
  cannot open while the recorder is still closing. Resume reuses the existing
  renderer/controller state to restore lens, mode, exposure, focus and WB, and a
  failed reopen surfaces `camera resume failed: …`. ADR 0070.

### Fixed — audio interruption stops the take cleanly

- Recording requests audio focus and stops with
  `audio interrupted · clip saved` on permanent or transient focus loss; the
  valid partial clip is finalized. Paused takes ignore focus changes and resume
  re-requests it; timelapse is video-only and unaffected. ADR 0069.

### Fixed — low-battery stop

- Recording refuses to start at 5% or below while unplugged, and a running take
  stops cleanly with `battery low: N% · clip saved`. The sticky battery receiver
  tracks level and plugged state; charging never triggers the stop. The valid
  partial clip is kept through the existing finalize path. ADR 0068.

### Fixed — storage-full recovery

- A take now refuses to start unless the destination volume has 60 seconds of
  payload at the active bitrate plus a 256 MB reserve. During a take, the
  one-second tick stops cleanly below a 128 MB reserve with a visible reason.
- `ClipRecorder` exposes fatal muxer start/write/stop and stalled-drain errors;
  the bridge abandons the pending URI/file instead of publishing a corrupt clip.
  Audio failure remains non-fatal. ADR 0067.

### Fixed — gate reasons are visible next to disabled controls

- Bit depth, codec and dynamic-range options that exist in the catalog stay in
  the Video format card when disabled, with the actual mode reason in the
  tooltip. 10-bit and HLG also print an inline `… unavailable · reason` line,
  preferring the probe's `hlgReason`. Frame-rate tooltips use the real mode
  reason, and unavailable OIS/EIS chips stay visible with their lens reason.
  ADR 0066.

### Fixed — lens roles on wide phones and relative macros

- A facing with no lens in the 50°–100° band now picks its narrowest wide lens
  as the reference when the wide lenses are within 0.6 FOV of each other, so a
  wide-phone main lens becomes the default and the ultrawide stays relative.
  The reference is always `default`, even above 100°.
- Macro detection is relative to the largest default sensor (≤25% of its pixel
  count) instead of a fixed 2.5 MP cut.
- `unknown` lenses are accepted by the lens list instead of disappearing.
  ADR 0065.

### Added — marked focus pull A→B

- The Focus card now stores A and B dioptre marks from the live MF position and
  runs a timed smoothstep rack (0.5/1/2/5 s) with Start/Cancel and a progress
  bar. The pull uses immediate manual focus steps, cancels on focus-mode, lens,
  AF-lock or manual-slider changes, and works during a take. ADR 0064.

### Added — timelapse / intervalometer

- The Video format card offers Off, 0.5 s, 1 s, 2 s, 5 s, 10 s and 30 s
  timelapse intervals. A timelapse records one frame per interval onto a normal
  clip timeline, so the saved clip is accelerated video; audio is off and no
  gyro sidecar is written. The start is refused below 512 MB free or at
  `THERMAL_STATUS_SEVERE`. ADR 0063.

### Fixed — gyro sidecar across pause

- A paused take now writes a frame-aligned gyro sidecar instead of skipping it.
  Paused samples are dropped, later samples are shifted by the completed pause
  duration, and the captured frame timestamps use the same compressed timeline
  as the encoder. The bridge shares one pause instant with the renderer and the
  gyro recorder so boundary frames cannot stay on the raw clock. ADR 0062.

### Added — declared transfer and colour space

- Every recording mode now declares its colour space: SDR is BT.709 and HLG is
  BT.2020, both limited range. The transfer chips read `SDR · BT.709` and
  `HLG · BT.2020`, and the Video format card shows the active colour space and
  range. The mapping stays tied to the probe-gated mode catalog; there is no
  independent colour-space override. ADR 0061.

### Added — recommended ten-bit profile disclosure

- The Video format card now reads the device's recommended ten-bit profile from
  the probe report and shows it as `Device recommends HLG10` or `Device
  recommends HDR10 · SlateCam records HLG10 or SDR`. HLG10 remains the honest
  downgrade when verified; the app never labels a clip HDR10. ADR 0060.

### Fixed — 10-bit verification follows the frame rate

- The probe no longer hard-codes 30 fps for the Main10 encode check. It tries
  the highest advertised 10-bit rate for each size first and falls back to a
  lower rate only when that encode fails. A 30 fps pass can no longer promote
  `uhd60_10bit`; a 60 fps pass covers the lower rates at the same size.
- `verification.checks[].fps` records the rate. Schema 1.15.0, prober 1.16.0.
  ADR 0059.
- The encoder verifier now releases the probe thread instead of terminating the
  process EGL display, matching the GPU collector and protecting a live renderer.

### Added — GPU/EGL capability collection

- The prober now creates a temporary ES2 pbuffer context and reports
  `system.gles`, `system.gpu_capabilities` and `system.egl_capabilities`:
  renderer strings, GLES limits and extensions, float-target support,
  BT.2020 linear/PQ/HLG colour spaces and whether a 10-bit window config exists.
- The probe never terminates the process EGL display, so a live renderer
  context is not torn down. Failed collection omits the blocks and adds a
  warning. Probe schema 1.14.0, prober 1.15.0. ADR 0058.

### Changed — compact analysis-overlay payload

- Histogram and waveform data now cross Pigeon as packed 16-bit little-endian
  bytes instead of `List<Long>`. The bridge packs on the GL analysis thread and
  the painters decode at draw time, removing the per-update boxing and list
  mapping from the platform thread. ADR 0057.

### Added — preview-only monitoring LUT

- The Look card now offers a separate `MONITOR LUT` selection that applies
  after the creative look to the preview only. The encoder and recorded file
  never see it, so an operator can judge a display or client LUT while the take
  keeps the creative LUT or the Standard pass-through.
- The renderer holds creative and monitor LUT atlases independently, with one
  shared upload path. `CameraState.luts` is the single imported catalog;
  `creativeLut` and `monitorLut` persist separately and clear when a file is
  removed. ADR 0056.

### Fixed — viewfinder exposure readouts

- The viewfinder shutter pill prints the live shutter fraction in every mode
  instead of the `auto` placeholder, matching the ISO pill and the deck card.
- WB and focus values in the exposure column now sit on the right edge like ISO
  and shutter, instead of drifting toward the centre.

### Added — independent AE and focus lock

- `AE-L` holds auto exposure in AE and P until released; in P it also freezes
  the software compensation bias. The automatic AE hold still runs when the
  operator lock is off.
- `AF-L` freezes the lens at its last reported distance by switching the request
  to AF OFF plus that distance, without changing the visible CAF/AF mode.
  Tapping the frame while locked refocuses at that point and re-freezes at the
  new distance; unlock resumes CAF or re-arms one-shot AF.
- Both locks appear as pills in the viewfinder exposure column and as toggles in
  the Exposure and Focus cards, with the disabled reason when the lens or
  exposure mode cannot hold them. ADR 0055.

### Removed — software AF engine; CAF is the default

- SAF-C is removed: the state machine, phase/snapshot debug surface, GPU
  Laplacian focus score, software focus ROI, AF sensitivity and AF speed
  settings, and the Focus-card debug strip are gone.
- CAF is the default whenever the lens reports continuous AF; one-shot AF is
  the next fallback, then MF. A persisted SAF-C choice restores as CAF.
- The Focus card lists only the modes the active lens advertises and no longer
  shows dead SAF controls. ADR 0054 supersedes ADR 0043 and ADR 0044.

### Added — LUT import and 65³ support

- The Look card now lists the available `.cube` LUTs, selects one, reloads the
  folder and imports through Android's document picker. Import progress and
  errors are shown; Standard disables the chips with a reason.
- The bridge copies the picked stream into app-private `files/luts`, validates
  the `.cube`, caps it at 32 MB and auto-selects the new LUT.
- 3D LUTs are packed into a tiled 2D atlas (`ceil(sqrt(n))` grid) instead of a
  single row. A 65³ LUT now uploads as a 585×520 texture; the log confirms
  `LUT uploaded: 65x65x65 atlas 585x520 (9x8 tiles)`. ADR 0053.

### Added — level and horizon

- New `Level` toggle in Monitoring. A Kotlin `LevelSensor` reads the rotation
  vector (accelerometer fallback), remaps to the display rotation and pushes a
  30 Hz `onLevel` snapshot only while the overlay is visible.
- The overlay draws fixed centre ticks and a horizon line that rotates with
  roll; the line turns green within 0.4° of level. Preview-only.
- Devices without a rotation vector or accelerometer show the toggle disabled.
  ADR 0052.

### Added — monitor size and opacity

- The Monitoring card now carries `Monitor size` (75–125%) and
  `Monitor opacity` (30–100%) sliders for the histogram and waveform cards.
  Size scales the card width and chart height; opacity fades the whole overlay.
  Both are preview-only and reset with the UI session.

### Added — guide types and false-colour legend

- Framing guides now offer thirds, centre, safe area (5% inset) and crosshair,
  selected from the Monitoring card. The top-bar guides button still toggles
  visibility.
- False colour now shows a legend at the top-right of the viewfinder with the
  six shader bands and their IRE ranges, matching the overlay colours exactly.

### Changed — Phase 3 closed, deferrals re-homed

- Phase 3 is closed at the recording core: HEVC 8/10-bit, 1080p nominal,
  NTSC, pause/resume, A/V sync, CBR clamp and the AVC verdict.
- Hardware/driver follow-ups moved to their owning phases: depth and colour to
  Phase 4, gyro to Phase 5, device/audio reliability to Phase 8.1, storage to
  Phase 8.2, pro-audio depth to Phase 10. Nothing was dropped.
- Phase 4 is now the active phase.

### Added — configurable zebra threshold

- The Monitoring card now offers 70 / 80 / 90 / 95 / 100 IRE zebra thresholds
  when zebra is on, instead of a fixed 70% cut. The threshold is persisted and
  sent to the shader with `setZebraThreshold`.
- Device check on the Pad 3: the same scene produced 515,754 red zebra pixels
  at 70 IRE, 394,875 at 80, 10,003 at 90 and 0 at 95; the overlay is
  monotonic with the threshold.

### Added — AVC recorded verdict

- The prober now performs a real 1920×1080 H.264 encode, reads the
  profile/level from the SPS, and records an `avc_encode` check plus
  `encoders[].avc_verified`. Probe schema 1.13.0, prober 1.14.0.
- POCO X6 Pro: `c2.mtk.avc.encoder` verified as High@4.0; the runtime H.264
  take reports the same profile and the selected encoder by name.

### Fixed — CBR target could exceed the selected encoder

- The bitrate range now comes from the hardware encoder that will actually
  record the take, not the union of every encoder on the device. The recorder
  configures that exact codec by name, so the clamp and the take agree.
- CBR presets are filtered to that encoder's range. A narrow encoder exposes
  its own endpoints, and selecting an endpoint no longer snaps back to the
  global 20 Mbps preset before clamping.
- A mode with no accepting hardware encoder now fails the take with a clear
  reason instead of silently falling back to an unclamped encode.

### Added — pause/resume a take

- The capture bar shows a pause/resume button beside the record ring while
  recording; the badge reads `PAUSED` and the clip timer freezes.
- Pause keeps one muxer and one file. The renderer stops encoder submissions
  while preview and analysis keep running, and the accumulated paused interval
  is removed from the encoder PTS, so the resumed clip is continuous. Audio
  discards paused reads and continues from the last queued sample. ADR 0050.
- A paused take skips the gyro sidecar until its timestamps can be compressed.

### Fixed — audio started ~0.22 s late

- Audio PTS now comes from the captured sample count, not the wall clock when a
  buffer is read. The read latency no longer shifts the whole track.
- The recorder holds the pre-roll, drops the samples captured before the first
  submitted video frame, and starts both tracks at the same origin. A 10 s
  take now reports audio and video `start_time = 0.000`; before, audio started
  0.268 s late. ADR 0049.

### Added — NTSC 23.976 / 29.97 / 59.94

- Recording modes now carry a rate identity instead of only an integer:
  `fps` stays the nominal sensor/encoder rate, `fpsLabel` is the operator label
  and `ntsc` marks the 1000/1001 family. Mode ids use the label, so `@24` and
  `@23.976` are distinct.
- The catalog offers 23.976, 29.97 and 59.94 wherever 24, 30 and 60 are
  supported. 10-bit NTSC reuses the per-size Main10 verdict; 59.94 is 8-bit.
- The renderer measures the camera cadence. If the sensor already delivers the
  fractional interval it encodes every frame; if it runs at the integer
  cadence it skips one encoder frame per 1001, keeping the clip in real time so
  the separately recorded audio does not drift. Preview and analysis keep every
  frame. ADR 0048.
- The frame-rate row shows `23.976`, `29.97` and `59.94` beside their integer
  siblings; unsupported rates stay red and disabled. The default remains
  integer 30.

### Changed — phase plan split into correctness and workflow

- `docs/roadmap.md` now owns a feature table per phase and an explicit
  implementation queue: Phase 2 remaining → 3 → 4 → 5 → 5.5 → 8.1 → 8.2 → 9 →
  10. Phase 8 is split into 8.1 correctness/reliability and 8.2 media/storage.
- `docs/backlog.md` now carries a P0/P1/P2 priority on every item and a
  decisions table for NTSC rates, recordable log, 1080 exact size, photo mode
  and localisation.
- Phase 3, 4 and 5 status changed from Done to Partial: the shipped core stays,
  but frame-rate, audio, log, monitoring, focus and gyro follow-ups are now
  release work rather than optional notes.
- Phase 2 closed: ADR 0047 records that `TONEMAP_MODE` and
  `COLOR_CORRECTION_MODE` stay at the HAL default, and the tone-map pin is
  dropped.

### Changed — 1080 family prefers the nominal size

- Within the 1080 family the catalog now orders `1920×1080` (16:9) and
  `1440×1080` (4:3) before a vendor's larger stream, so the POCO X6 Pro's
  `2304×1296` no longer stands in for the selected "1080" label.
- The family order is explicit, so 8K/4K/1440/1080/720 still sort largest
  first. A unit test pins the nominal-before-vendor order.
- The encoder gate no longer rejects a standard recording size for MediaCodec
  alignment. The POCO's MTK HEVC encoder reports `isSizeSupported(1920,1080)`
  false because 1080 is not a multiple of its 16-line alignment, even though
  its advertised range covers the size and the probe encodes it. Standard sizes
  inside the advertised width/height range now pass; non-standard vendor sizes
  still require `isSizeSupported`, and the take remains the final check.
- Device result on the POCO X6 Pro: the 1080 family now records
  `1920×1080 @ 30 fps` HEVC Main 8-bit, verified with `ffprobe`.

### Added — Single-mode lens strip
- In Single mode all eligible lenses appear in a strip at the bottom centre of
  the viewfinder; tapping a focal circle switches the active camera. The strip
  is hidden in Vlog and the circles are disabled while recording.

### Changed — Vlog integrated zoom
- In Vlog the zoom rail uses the selected **back** lenses as one absolute scale:
  the minimum is the widest selected lens (e.g. `0.6×`) and the maximum comes
  from the set's digital capacity. The front lens is not integrated.
- Lens stops on the rail switch the physical back lens; digital values stay on
  the highest lens at or below the value. The rail shows the full set range
  while the active lens changes.
- Short-landscape chrome insets the rail and Vlog card above/below the overlaid
  top and bottom bars; the lens strip clears the bottom bar so it is tappable.

### Fixed — manual shutter only reached 1/50 or 1/100
- The flicker-period quantisation collapsed the manual/S shutter range to the
  two whole-period values under the 1/50 ghost floor. The shutter is now
  continuous from the sensor minimum up to the floor; the Exposure card slider
  is logarithmic and the viewfinder steppers move in third stops.
- Removed `FlickerGrid.snap` and the Pigeon `shutterStepNs` field. `FlickerGrid`
  still supplies the mains period for the ghost floor and the auto default.

### Changed — SAF renamed SAF-C
- The software focus mode is labelled **SAF-C** (software continuous contrast
  autofocus) in the focus chips, viewfinder pill and docs. The wire value stays
  `software`, so the Pigeon contract and saved preferences do not change.

### Changed — frame-rate lineup
- Canonical integer rates are 24, 25, 30, 48, 50, 60, 120 and 240, with
  100/200 accepted only where the device advertises them. NTSC siblings
  23.976, 29.97 and 59.94 ship with the timing pack (ADR 0048) and are paced
  onto 1000/1001. 10-bit remains 24/25/30; high-speed stays 8-bit and
  resolution-gated. The rate row is grouped standard / slow motion / high
  speed, and a resolution or depth change falls back `30 → 25 → 24` rather than
  to a high-speed mode.

### Fixed — exposure transitions looked stepwise
- AE, P and S still move through discrete sensor/ISO/EV steps, but the
  preview and encoder now apply a short temporal exposure smoother that cancels
  each step and eases into the new level. The analysis pass stays raw, so
  metering and focus are unaffected. Bounded to ±1 EV with a 250 ms constant.

### Fixed — swipe-to-open deck stole zoom-rail drags
- The image gesture surface no longer wraps the interactive overlays. The zoom
  rail (and exposure column, lens strip and Vlog card) sits above it, so a
  vertical zoom drag changes zoom instead of opening the Controls deck. Any
  future overlay added above the image is isolated the same way.
- Drag-to-close is limited to the sheet handle, header and exposed viewfinder.
  Card bodies and sliders keep their vertical drags; the overscroll-to-close
  shortcut was removed.

### Changed — Controls deck reorganized for shooting order
- Deck cards now follow the work: Lenses & profiles, Video format, Exposure,
  Focus & stabilization, Audio input, Look, White balance, Monitoring, Image
  processing, Diagnostics.
- Split the old Picture profile card into **Look** and **White balance**; the
  device colour calibration moved to Diagnostics.
- Renamed controls to standard terms: Video format, Aspect ratio, Dynamic range,
  Shutter speed, Shutter angle, AF sensitivity, AF speed, Gain, Shading
  correction, False color, Histogram, Waveform, Image processing.
- Removed the duplicate format stepper from the header, the Last clip card, the
  duplicate CBR bitrate readout, the duplicate active-profile line and the
  developer footer text. VBR keeps its resulting bitrate readout. Recording
  errors now show as a dedicated card.
- Rows with only one possible value (resolution, aspect ratio, frame rate, bit
  depth, bitrate) are hidden.
- The Diagnostics history switch is wrapped in its own Material surface, fixing
  a Flutter `ListTile` ink assertion in debug builds.

### Changed — focus scenarios removed, SAF-C racks smoothly
- Removed the Interview/Vlogging/Wedding/Cinematic scenario chips, the
  `FocusScenario` type, `setFocusScenario`, the `focusScenario`/
  `focusScenarios` state and their prefs. Shift sensitivity and transition
  speed are the complete SAF-C tuning surface.
- SAF-C now sweeps the lens continuously instead of stepping, settling and
  sampling: it points at the current range end, samples sharpness while moving,
  and eases back to the best position. Subject-to-subject focus pulls no longer
  look like a staircase.
- The ramp uses an exponential ease-out under the transition-speed velocity cap
  instead of equal linear steps.

### Fixed — CAF hunted and SAF-C controls looked live in every mode
- Lenses with a focus range now open in SAF-C, so shift sensitivity and transition
  speed actually control autofocus; CAF/AF stay one tap away. This reverses the
  ADR 0031 CAF default because Camera2 exposes no CAF hysteresis to tune. A
  stored CAF value from the old default is ignored once; explicit choices stay.
- Shift sensitivity and transition speed are disabled outside SAF-C instead of
  looking active while doing nothing.
- The repeating request no longer writes `CONTROL_AF_TRIGGER_IDLE`, so applying
  the request again cannot be mistaken for a new AF cancel/scan.
- The SAF-C search treats a sub-1% score change as flat instead of reversing,
  locks after two flat samples, and re-baselines the lock score after the lens
  settles. A single noisy frame can no longer rack the lens back and forth.
- Tap-to-focus keeps its AF region until the next tap.

## [1.2.0] - 2026-12-01

### Added
- **Torch control**: the quick button cycles **off → on → auto**, driven by
  per-camera flash capability and the live exposure. Auto uses ISO-relative
  hysteresis with a minimum on-time; the LED turns off on camera switch/close.
- **Vlog & profiles card**: a Top-tool-bar toggle opens a compact viewfinder
  card showing the current shoot mode, active profile, lens set and profile
  chips. Single/Vlog, lens membership and profile switching share one
  `ShootProfilesPanel` with the Controls deck, where the card is now first.
- **Recording feedback**: a silent, centred cue on start (`REC`), finalize
  (`Saving clip`) and save (`Saved` with duration, format and clip name), plus a
  haptic tick. No sound is played, so the cue never bleeds into the mic.

### Changed
- **mcpro24fps studio UI**: true-black canvas, flat chrome, a single warm amber
  accent, a letterboxed centre preview, a direct left exposure column, a right
  zoom rail, a bottom action bar and a dark translucent Controls deck. The
  studio frame applies at every size with a compact variant.
- **Zoom rail**: the slider is a 6 lp track on a 12 lp dark groove with an 18 lp
  thumb and a 44–48 lp drag lane. The current zoom is an outlined pill above the
  slider, and rail taps no longer fall through to viewfinder focus.
- **Shoot mode**: the viewfinder `SHOOT` chip is removed; Single/Vlog, Vlog lens
  membership and profiles live in the Vlog & profiles card and the Controls
  deck. The bottom format pill now carries the mode (`SINGLE` / `VLOG · N`).
- **Recording UI**: start/save feedback replaces the success snackbar; the take
  timer is a live telemetry readout and updates every second.

### Fixed
- AE ISO and shutter readouts now follow the HAL-selected exposure; the
  controller publishes coalesced state and the exposure rail rebuilds from
  telemetry instead of waiting for a full-state push.
- The take timer now counts from `00:00` during recording instead of staying at
  `00:00` until the next full-state push.

### Package
- `versionName 1.2.0`, `versionCode 12000`.
- Min Android 13 (API 33).

## [1.1.2] - 2026-11-30

### Changed — unified lens pipeline
- Lens set, single lens and the zoom rail now resolve through one pure
  `LensPipeline` (`LensTarget` → `Direct` / `LogicalStop` / `Unavailable`).
  The bridge has one `applyLensRoute`; Flutter only sends intent.
- ADR 0040 records the architecture and its invariants.

### Fixed — orientation flips during recorded lens switches
- The take orientation (`recordingOrientationHint`, preview quarter turn) is
  locked at record start. Lens switches may normalize the incoming sensor but
  cannot change the clip orientation mid-take.
- Dual-session switches copy the same take lock to the incoming controller.
- A switch is released only when the target session is open, logical zoom has
  settled, and at least two incoming frames have been consumed. Until then the
  renderer holds new frames and the pump repeats the last known-good frame, so
  transitional frames cannot reach the encoder.
- Regression tests: `LensPipelineTest`, `TakeOrientationTest`,
  `LensSwitchReadinessTest`, plus the existing `SwitchFramePumpTest`.

## [1.1.1] - 2026-11-30

### Fixed — hidden/ultrawide lens discovery
- Hidden physical lenses that are covered by an eligible logical camera's zoom
  stops now join the shoot set even when direct openability is false. Selecting
  them routes through the probed logical stop (`selectLensStop`) instead of
  trying to open the hidden physical ID. This restores the POCO X6 Pro `16mm`
  ultrawide, which is reachable at `0.621x` through logical camera `4` but is
  not directly openable.
- Lens-set membership and profiles still use the physical lens ID, and the
  active highlight follows `activePhysicalCameraId` so the 16 mm circle stays
  selected at the logical ultrawide stop.
- The device scan now waits for the active and standby Camera2 controllers to
  release before probing, then retries the hidden-lens open test. A transient
  `CAMERA_IN_USE` no longer records a vendor-hidden ultrawide as permanently
  not openable.
- Hidden lenses with no openability verdict (`openable == null`, e.g. older
  reports) remain discoverable and defer the decision to the session switch.
  Only an explicit `false` on an uncovered physical lens hides it.
- Lens eligibility now lives in the pure `LensEligibility` evaluator and is
  unit-tested for exposed, hidden-openable, hidden-unknown, hidden-closed and
  macro cameras. No device/model branch was added.

## [1.1.0] - 2026-11-30

### Added — first-run device scan and report export
- A device with no probe report now gets a one-time **Prepare this device**
  dialog after the viewfinder opens: **Scan device** or **Skip for now**. The
  skip choice is persisted.
- The scan shows a full-screen progress view while the camera is briefly
  closed, then reports the discovered lens count.
- The shoot card offers **Scan device** directly when no lenses are known.
- The Device card shows report status (`ready · 2d ago` / `not scanned`), the
  report path/error, **Scan again**, **Export**, and **Reload DB**.
- **Export** opens the Android share sheet with `probe.json` for bug reports.
- Running the local scan no longer requires the report-history opt-in; the
  switch now only controls archived report copies. Contract additions:
  `deviceReportReady`, `deviceReportAtMs`, `deviceReportPromptDismissed`,
  `dismissDeviceReportPrompt` and `shareDeviceReport`.

### Added — viewfinder shoot card and slide-up controls
- The viewfinder now carries a Lens set & profiles card above the capture bar:
  Single / Lens set switch, the active shoot profile, and focal-length lens
  circles. Tap a lens to switch cameras in Single lens mode or include/exclude
  it in Lens set mode; tap the profile label to expand the profile chips.
- The standalone lens row and the shoot-mode row are folded into this card, so
  there is one lens control surface in the viewfinder instead of two.
- Slide up on the viewfinder, the shoot card or the capture bar to open the
  Controls sheet; slide down on the sheet header, handle, the exposed
  viewfinder above it or the card list at its top to close it. The Controls pill
  and chevron remain as one-tap alternatives.
- New automation keys: `capture.shoot.card`, `capture.shoot.card.toggle` and
  `capture.shoot.profile.<id>`.

## [1.0.0] - 2026-11-30

First public release. SlateCam is a manual cinema camera for Android 13+: one
GL pixel path from camera to preview, HEVC encoder and analysis, with honestly
gated hardware features.

### Highlights
- Manual exposure (P/S/M), ISO, shutter speed or angle, manual focus and white
  balance, AE hold, metering patterns and a flicker-safe shutter floor.
- HEVC + AAC recording to MediaStore, 16:9 and 4:3, 24/25/30 fps, VBR or fixed
  CBR, portrait/landscape rotation and a thermal guard.
- 8-bit SDR everywhere; verified 10-bit HLG per lens and per mode.
- Picture profiles, SlateLog, creative LUTs, histogram, waveform, zebra, false
  colour, peaking and framing guides.
- Per-lens probing and capability gating, lens sets, automatic lens matching,
  named shoot profiles, stabilisation modes, gyro sidecar and audio metering.
- Versioned device database with quirks and opt-in, inspectable device reports.
- No account, no ads, no telemetry; MIT licensed.

### Fixed — release-build viewfinder (build 2234)
- The release APK now shows the live viewfinder. Three overlays placed a
  `Positioned` behind a non-`Stack` parent (`_EdgeScrim` inside `IgnorePointer`,
  the histogram/waveform cards and the zoom rail inside `ValueListenableBuilder`).
  Debug validates the ancestor and silently skips the parent-data update; the
  AOT release build applied it and threw `ParentData is not a subtype of
  StackParentData`, which aborted the preview subtree and left a flat grey
  frame. Each `Positioned` is now a direct `Stack` child and the builders live
  inside it.
- Verified on POCO X6 Pro 5G (Android 16) and OnePlus Pad 3 (Android 17) with
  `flutter build apk --release`: live preview, telemetry and HEVC recording.

### Fixed — full-width portrait viewfinder (build 2233)
- Portrait now gives 16:9 the full screen width: the bottom chrome is compact
  (single-line lens row, shoot mode in the sheet header, 30 lp mode row, 58 lp
  record), so the 9:16 frame fits width without side bars.
- 4:3 also fits full width and stays inside the viewfinder rectangle; the fit
  is per-aspect, so neither mode runs out of the screen.
- Landscape keeps the left-anchored preview and the existing chrome.

### Changed — 16:9 default mode (build 2232)
- Fresh camera opens now select the closest enabled 16:9 1080-class mode at
  30 fps instead of open-gate 4:3. The fallback order is 1920×1080,
  1440×1080, closest wide 16:9 at 30/60 fps, then 4:3.
- Pixel-size ties prefer the higher frame rate, so a 2304×1296 family opens at
  30 fps rather than 24 when both are enabled.

### Changed — viewfinder alignment (build 2231)
- Portrait anchors the viewfinder to the top of the screen, just below the
  status bar; the top readouts float over the image and the bottom band keeps
  the capture bar clear.
- Landscape anchors the viewfinder to the left edge; the right letterbox holds
  the zoom rail and the top-right tools.
- The recording border follows the same alignment.

### Changed — fully transparent Controls sheet (build 2230)
- The Controls sheet and its cards are now fully transparent: no tint, no
  backdrop blur and no barrier dim.
- The capture bar, lens row, zoom rail and bottom scrim hide while the sheet is
  open, so the sheet never stacks a second set of controls over the preview.
- Text and chips use a shadow and hairline borders for legibility over the live
  image; sliders use a dark inactive track.
- Picture-profile tuning now shows the viewfinder through the panel, so gamma,
  black level, knee and colour changes are visible while adjusting.
- The transparent sheet still absorbs pointers and scrolls from empty card
  areas.

### Fixed — portrait viewfinder fit (build 2229)
- Portrait now letterboxes the preview between the top readout band and the
  capture bar instead of letting a 9:16 or 4:3 frame run under the controls.
- The red recording border is drawn around the same fitted rectangle.
- Landscape stays full-bleed, which already fitted correctly.

### Changed — 1.0 camera UI redesign (build 2228)
- Replaced the docked side console with a full-bleed viewfinder and a
  bottom-heavy Pixel Camera layout: translucent top cluster, lens row, capture
  bar and one Controls sheet.
- Material 3 dark theme with a cool accent, pill chips, rounded glass panels
  and Apple-style translucent material over the live preview.
- Controls sheet opens from the bottom at 68 % (portrait) or 74 % (landscape),
  stays live while recording, keeps the preview visible, and closes by grip
  drag, chevron or back gesture.
- Capture bar: gallery, 74/64 lp record, camera flip, Single/Lens-set chips and
  a duplicate-free resolution/aspect/rate mode carousel.
- Added stable automation keys (`lib/src/ui/ui_keys.dart`) and semantic labels
  for every action; schema documented in `docs/ui-design.md` §5.12.
- Reworked the launch field and readouts to the same material and accent.

### Fixed — control deck state sync (build 2227)
- Manual-focus slider now tracks the value being applied instead of sticking at
  the previous dioptre value until a later state push.
- Processing changes (hot-pixel, chromatic aberration, distortion) now push a
  full state snapshot, so the selected chip updates immediately.
- Processing defaults are re-derived when a lens hand-off offers a different
  correction list: hot-pixel and aberration fall back to FAST, distortion to
  HIGH QUALITY, while an explicit user pick still wins when valid.

### Changed — Phase 8 quality started
- Added [`docs/quality-checklist.md`](docs/quality-checklist.md): build gates,
  device matrix, recording/colour/focus/audio regression, lifecycle recovery,
  stress runs and release-candidate checks.
- Roadmap Phase 8 moved to In progress.

### Changed — audio limiter and input defaults (build 2226)
- Added a fast-attack / slow-release peak limiter to the recorder. It is on by
  default, keeps peaks below -1 dBFS, and can be switched off in the Audio card.
- The limiter runs after input gain and before the meter and AAC encoder, so a
  hot input is controlled without marking the take as clipped.
- Gain, limiter state and input choice persist.
- Input negotiation remains 48/44.1/32/16/8 kHz and stereo/mono with the AAC
  encoder configured to match.

### Changed — encoder bitrate quality and clamping (build 2225)
- VBR targets now scale for 10-bit (x1.5) and H.264 (x1.15) in addition to
  resolution and frame rate.
- CBR targets and VBR targets are clamped to the selected encoder's actual
  `bitrateRange`.
- The CBR preset list is filtered to the active encoder's supported range.
- Lens-switch fallback uses the same policy and depth/codec scale.

### Changed — flicker-aware shutter floor (build 2224)
- The shutter floor now follows anti-banding: 1/50 s for 50 Hz and 1/60 s for
  60 Hz (`auto` uses the device region).
- The active capture frame rate can tighten the floor further but never loosen
  it.
- The Exposure card's floor indicator now reflects the live mode.
- Anti-banding changes and frame-rate changes recompute the ceiling immediately.

### Changed — unified focus state machine (build 2223)
- Focus is now four explicit modes: **CAF** (continuous), **AF** (one-shot),
  **MF** (manual) and **SAF** (software contrast).
- Camera2 variants (`CONTROL_AF_MODE_CONTINUOUS_PICTURE`, `AUTO`, `MACRO`,
  `EDOF`) are no longer exposed as separate operator modes; each maps into the
  unified mode family.
- One trigger path only: SINGLE mode and a tap set a one-shot trigger flag that
  is consumed exactly once; the repeating request always carries `IDLE`.
- Manual/SAF lens distance, the software engine, scenarios and capability
  gating stay in one controller with documented invariants.
- Legacy persisted focus values are normalized on restore.
- Focus mode and trigger transitions log under `SlateCamFocus`.

### Fixed — lens white-balance matching removed (build 2222)
- Removed the AWB lock/hold completely. Each lens's AWB now runs freely and is
  never frozen mid-convergence, which removes the yellow/blue start-then-correct
  behaviour on both main and ultra-wide.
- Removed WB from `LensTrim` and from lens matching entirely. Automatic lens
  matching now corrects exposure only; scene refinement is exposure-only too.
- The camera no longer sends `CONTROL_AWB_LOCK`.

### Fixed — ultra-wide blue cast from forced HAL colour mode (build 2221)
- Removed the forced `COLOR_CORRECTION_MODE_FAST` and `TONEMAP_MODE_FAST`
  requests. The ultra-wide's FAST CCM rendered blue; the HAL default matches the
  stock camera pipeline.

### Fixed — ultra-wide blue cast (build 2221)
- AWB hold now waits 18 converged frames instead of 6, so the ultra-wide's
  slower AWB settle is not frozen at a blue intermediate state.
- The post-switch scene WB residual can now correct up to 8% instead of 4%,
  which is enough to remove a remaining blue cast without a visible jump.

### Fixed — yellow/blue lens-switch casts (build 2220)
- Automatic lens matching no longer compares HAL AWB gains across sensors;
  those gains are sensor-relative and produced a yellow main / blue ultra cast.
- Exposure matching remains. White-balance matching now uses only the
  post-switch scene residual, which compares the pixels both lenses actually
  rendered.

### Changed — lens-match trim safety (build 2220)
- WB trim clamp reduced from 12% to 10%, and the post-switch residual from
  6% to 4%.
- The residual now requires a stable scene and rejects a luma ratio beyond one
  stop or a neutral-chroma difference above 0.35, so a moving scene cannot
  produce a large colour correction.
- The bridge waits longer (10 samples, 6 stable) before applying the residual.

### Changed — Cine/SlateLook skin balance (build 2219)
- Cine no longer adds global saturation or per-hue boosts, and its S-Gamut/Cine
  matrix is milder, removing the red skin cast.
- SlateLook raises saturation and reduces the shadow lift, restoring skin
  density that had gone dull.
- The EOS Color v5 and S-Gamut/Cine matrices still preserve neutral white.

### Changed — profile colour matrices (build 2219)
- S-Gamut/Cine and EOS Color v5 look matrices now preserve neutral white
  (each row sums to 1) while increasing chroma separation, so skylines and
  white surfaces no longer gain a cast.
- SlateLook and Cine keep their flat/Cine curves and highlight shoulders; this
  pass only removes the brightness lift the former matrices introduced.

### Changed — processing defaults and correction controls (build 2219)
- Default processing is now neutral: edge sharpening `off`, noise reduction
  `off`.
- Hot-pixel correction defaults to `fast`, chromatic-aberration correction to
  `fast`, and distortion correction to `high_quality` when advertised.
- The Capture card now exposes Hot-pixel correction, Chromatic aberration and
  Distortion correction as direct mode chips.

### Fixed — AWB pumping and processing defaults (build 2218)
- Auto white balance now holds after convergence. A sustained neutral-colour
  shift above ~12% for 15 analysis samples unlocks it; a hand, a coloured object
  or a single-frame change does not.
- AWB lock is reset on manual WB, camera switches and mode changes.
- Edge sharpening and noise reduction now default to `fast` when available
  instead of `off`.
- Hot-pixel, chromatic-aberration and distortion correction are now enabled
  when the HAL advertises them, instead of being forced off. Distortion
  correction prefers `high_quality`, the others prefer `fast`.

### Fixed — AE pumping on small scene changes (build 2217)
- Pure HAL AE now uses an automatic hold: after eight converged frames the
  request locks `CONTROL_AE_LOCK`; a sustained luma change above ~0.25 EV for
  six samples unlocks, re-converges and locks again.
- A single spike, hand movement, focus hunt or one-frame highlight cannot
  release the hold.
- AE hold is only active in AE mode. P keeps its software bias live; S/M are
  already manual or ISO-driven.

### Changed — picture profiles: sensor Standard, flat SlateLook, Cine (build 2216)
- Standard is an explicit sensor pass-through: identity gamma/matrix/knee and
  no creative LUT, so the renderer shows the camera's own image.
- SlateLook is now a genuinely flat look: lifted shadows, low contrast, long
  highlight shoulder, EOS Color v5-inspired warm separation and extra shadow
  chroma.
- Added a **Cine** profile using S-Gamut/Cine-style colour separation with a
  gentler highlight rolloff and more chroma than SlateLook.
- Added `GammaPreset.FLAT` and `ColorMode.SGAMUT_CINE` / `EOS_V5` for the
  profiles and the custom editor.

### Changed — exposure modes restored, metering controls removed (build 2216)
- AE/P/S/M are back in the Exposure card. P uses a fixed multi metering pattern
  and fixed response speed; S drives ISO; M is manual; AE is stock HAL AE.
- Removed the metering pattern selector and meter-speed slider. Their state,
  Pigeon fields and host methods are gone.
- The bottom dock no longer carries an exposure-mode pill; ISO/shutter readouts
  show the active values.
- The shutter never goes slower than 1/50 s (20 ms); faster speeds remain
  available. `ExposureLimits` applies the floor to the slider and angle presets,
  and HAL AE is taken over at the floor if it asks for a slower exposure.

### Added — unified stabilisation interface (build 2215)
- OIS and EIS are now one `StabilizationMode` (`off | ois | eis | gyro`) instead
  of two independent switches. The mode list contains only what the active lens
  advertises.
- The Focus & stabilisation card exposes the supported modes as one selector.
  OIS and EIS remain mutually exclusive. See ADR 0038.
- `gyro` is reserved in the interface for the software engine. It is not
  offered until an engine reports support, and the previous experimental gyro
  implementation has been removed so it can be designed separately.

### Added — ten-bit SDR and H.264/H.265 choice (build 2215)
- The unified recording mode now carries `codec` (H.265/HEVC or H.264/AVC)
  and `transfer` (SDR or HLG) alongside resolution, aspect, rate and bit depth.
- Eight-bit offers both H.264 and H.265 where the hardware encoder accepts the
  size/rate. Ten-bit is HEVC only and offers SDR (Main10 with BT.709 metadata)
  as well as HLG. A ten-bit SDR clip no longer opens an HLG10 camera session.
- The Recording mode card gains Codec and Transfer rows inside the same card;
  the lens-set common mode and the default/fallback policy keep the chosen
  codec and range consistent.
- `ClipRecorder` writes AVC or HEVC tracks: AVC uses its avcC `csd-0` directly,
  while HEVC keeps the hvcC/SPS verification path.
- `VideoEncoderCapabilities` now checks hardware AVC as well as HEVC, including
  Main10 availability for ten-bit modes.

### Changed — capability-driven recording modes (untested-device fix)
- `RecordingModeCatalog` now derives candidate sizes from the live camera
  stream map instead of assuming the three test-device sizes. Common 2.7K,
  1440p, 8K and extra 4:3 sizes that a device exposes are offered automatically.
- 8-bit modes use the per-size `minFrameDuration` and AE range to offer
  48/50/60/120/240 fps where the sensor proves them. 10-bit stays on 24/25/30
  until verification is frame-rate aware.
- A mode is disabled when no hardware HEVC encoder accepts its size, rate or
  bit depth, so the picker no longer offers takes that cannot start.
- The default mode and lens-switch fallback target a 1080-class 8-bit mode but
  fall back to the closest enabled size (then the live stream size) instead of
  requesting a fixed 1440×1080 or 1920×1080 stream.
- Flutter resolution chips are generated from the device's mode list; 720p is
  selectable again. Frame-rate chips only offer rates that have an enabled
  mode, and shutter-angle chips that exceed the mode's exposure ceiling are
  hidden instead of silently snapping.

### Fixed — 10-bit evidence and anti-banding on untested devices
- The prober verifies every claimed 10-bit size (including 4:3 and
  FHD-only paths), capped at six sizes, instead of three fixed test-bench
  sizes plus an assumed 1920×1080 fallback.
- The cinema tier now passes when any claimed size verifies on the primary
  camera. A device whose P010 path exists only below UHD is no longer blocked
  from all 10-bit recording.
- Anti-banding defaults to `auto`, falling back to the region's 50/60 Hz mode
  only when the HAL has no auto mode. The previous 50 Hz default banded in
  60 Hz countries.
- Audio capture negotiates 48/44.1/32/16/8 kHz and stereo/mono against the
  selected input, and configures the AAC encoder to match. Mono-only mics,
  44.1 kHz USB interfaces and Bluetooth inputs no longer fail silently.
- Audio telemetry reports the negotiated rate and channel count.
- Hidden-camera discovery scans IDs through 15, and the probe reports the
  device's actual input sample rates rather than a fixed 48/44.1 kHz list.

### Fixed — Android 14 camera startup (build 2214)
- `COLOR_CORRECTION_AVAILABLE_MODES` is an API 35+ key; reading it on Android 14
  threw `NoSuchFieldError` and blocked startup on the Xiaomi Pad 6. The
  controller now sets `COLOR_CORRECTION_MODE_FAST` directly and only reads
  `TONEMAP_AVAILABLE_TONE_MAP_MODES`, which is available on API 33+.

### Added — Single-lens circles switch the active lens (build 2214)
- In `Single lens` mode, tapping a lens circle now calls `selectLens` and
  switches the active camera; in `Lens set` mode the same circle toggles set
  membership. The amber highlight follows the active lens in single mode.
- The viewfinder now has a centered lens switcher: one row of back-lens chips
  (`16mm`, `25mm`) and, above it, a separate front-camera row in a different
  accent (`F 24mm`). Every chip switches directly; recording is disabled unless
  Lens set mode is active.
- Probe-openable hidden lenses are reachable this way. On the POCO X6 Pro the
  probe exposes the 16 mm ultrawide (`camera 2`) and the 25 mm main
  (`camera 0`); tapping 16 mm switches to the ultrawide and triggers the
  automatic match.

### Added — Automatic lens matching (build 2214)
- A lens switch now derives a small exposure and white-balance trim from the
  active and standby lenses' converged HAL 3A metadata when both belong to the
  same facing. The trim is clamped to ±1 EV and ±12% per WB channel, composed
  with the device's base `InputProfile`, and cleared when exposure or WB is
  changed. Front/back switches are intentionally left alone.
- `COLOR_CORRECTION_MODE_FAST` and SDR `TONEMAP_MODE_FAST` are requested
  explicitly so both lenses use the same HAL modes; HLG keeps its default tone
  map.
- A post-switch scene pass compares the central region's mean luma and neutral
  chromaticity for same-facing lenses, then ramps a residual trim of at most
  ±0.25 EV and ±6% WB over 8 steps. It gives up if the scene is moving.
- The prober's `LensMatchVerifier` measures exposed same-facing lens pairs and
  reports the trim the runtime would apply; devices with one exposed camera per
  facing record a warning instead of opening hidden lenses.
- The user-facing ColorChecker workflow is dropped. `ColorCalibration` stays as
  a maintainer tool for optional device-database matrices. See ADR 0037.

### Added — SlateCam launcher icon (build 2213)
- Replaced the Flutter template icon with the SlateCam mark: an S-shaped
  aperture inside a viewfinder frame, in bone, amber and record red on slate
  black. Added legacy, round, adaptive and monochrome launcher layers; the
  artwork rationale and master live in `docs/branding/`.

### Changed — VBR/CBR bitrate control (build 2212)
- The Bitrate row is now selectable: **VBR** keeps the system variable-bitrate
  mode with the catalog's per-mode target, and **CBR** pins 20/40/60/80/100
  Mbps for predictable vlog and movie file sizes.
- `RecordingBitrate` owns the presets and the effective-target rule in
  `:core:camera`; `ClipRecorder` requests CBR only when the selected encoder
  advertises it, otherwise it keeps VBR at the same target instead of failing
  the take.
- The choice persists in shoot preferences and is exposed through
  `CameraState.bitrateMode`/`bitrateTarget`/`bitratePresets` and
  `setRecordingBitrate`.
- 10-bit HLG keeps the encoder default rate control: setting an explicit mode
  forces 8-bit Main on tested MediaTek encoders.

### Changed — 8-bit is the default bit depth (build 2211)
- A fresh open still picks **4:3 · 1080 · 30 fps** but now prefers the 8-bit
  SDR path instead of probe-verified 10-bit HLG, so recording starts without the
  HLG gate. 10-bit stays one tap away where the probe verifies it.
- The same preference applies when a lens switch has to fall back to a new mode,
  and the Flutter mode selectors default an unknown depth to 8-bit.

### Changed — Lens set replaces Movie/Vlog (build 2210)
- The multi-camera feature is now **Lens set** (`Single lens` / `Lens set`).
  Core owns the rules in `LensSetMode`, `LensSet` and `LensSetModes`, reusing
  the recording-mode catalog for the shared mode.
- A set requires at least two lenses. Switching to it with fewer is rejected;
  deselecting below two is rejected instead of silently falling back.
- Selecting/deselecting lenses in set mode re-resolves the recording mode from
  their common capabilities. Pigeon exposes `lensSetMode`, `lensSetLenses`,
  `setLensSetMode` and `setLensInSet`.
- The card is `Lens set & profiles` with Single lens/Lens set chips; the
  console uses S and L.

### Changed — Unified exposure modes and 48 fps shutter cap (build 2208)
- Exposure is one interface with `AE`, `P`, `S` and `M` chips; `AE` is the
  default and is stock HAL auto exposure. The separate return-to-AE button is
  gone.
- The slowest allowed exposure is 1/48 s (`ExposureLimits`). The shutter
  slider, angle presets and S/M requests clamp to it. If HAL AE asks for a
  longer exposure, the controller takes over at the cap and lets the ISO loop
  hold the image, so AE/P do not silently break the cap.
- The Exposure card shows the cap and disables the shutter slider in AE/P.

### Fixed — Front camera landscape orientation (build 2206)
- The portrait front-camera half-turn is no longer applied in landscape. The
  landscape GL frame is already upright for both facings, so front landscape
  keeps the same 0° presentation/hint as the rear camera. Portrait keeps the
  90° correction that fixed the upside-down preview.

### Fixed — Front camera preview upright (build 2205)
- The front camera's texture origin needs half a revolution relative to the
  back-camera formula. Portrait front preview now reads top-to-bottom correctly
  (head at top) instead of upside down.
- Landscape front takes use the same correction (MP4 hint 180° / two quarter
  turns) so preview and playback stay aligned.

### Added — One-tap front/back camera switch (build 2203)
- A camera-swap button in the viewfinder's top-right controls toggles between
  the exposed front and back cameras using the same `setCameraId` path as the
  lens circles. The button disables when the device exposes only one facing.

### Changed — Bitrate in the mode card, aspect chips (build 2202)
- The Recording mode card shows the selected mode's `Bitrate` (`9 Mbps`,
  `12 Mbps`, …), and the top mode pill includes it.
- Aspect selection uses the same chips as resolution/frame rate/bit depth
  instead of circular buttons.

### Changed — One recording-mode model in core (build 2201)
- Core `RecordingMode` now has explicit `resolution`, `aspect`, `fps`,
  `bitrate` and `bitDepth` elements; `width`/`height` are the derived Camera2
  size. `RecordingModeCatalog` and `RecordingBitrate` are the single policy
  owners.
- Pigeon exposes those five elements. The bridge no longer computes bitrate,
  and Flutter no longer infers the family, aspect or size ladder from pixels.
- The UI selects modes by the model fields (`4K`/`1080`, `16:9`/`4:3`,
  24/25/30, 8/10-bit) with the same fallbacks as before.

### Fixed — Rotation button uses the activity's requested orientation (build 2200)
- The one-tap rotation now calls a native bridge command that sets
  `ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE` / `PORTRAIT` on the activity,
  instead of a sensor-landscape Flutter request. This works with auto-rotate
  off and on tablets.
- Pad 3 verified portrait ↔ landscape both ways. The earlier failure was the
  device's `ignore-orientation-request` test flag left enabled; it is reset.

### Fixed — Portrait 4:3 locked to upright 3:4 (build 2197)
- Decision: portrait `4:3` is the upright 3:4 take (`1080×1440`), labelled
  `4:3` like standard phone cameras. The raw sensor frame is landscape and
  sideways in portrait, so this is what keeps reference text left-to-right
  without a top/bottom crop. `9:16` is the vertical take.
- Pad 3 verified: both portrait options read left-to-right, and the red take
  border is on all four sides (pixel-verified) because it is a topmost overlay.

### Added — Raw sensor feed diagnostic (build 2197)
- The viewfinder-quality menu can show the unrotated, uncropped camera frame
  with a `SENSOR FEED` pill. This exposes the sensor's native landscape frame
  so orientation/crop issues can be compared against the upright presentation.

### Fixed — Recording border always on all four sides (build 2192)
- The red take border is now a topmost viewfinder overlay sized to the exact
  video frame. The dock, zoom rail and status pills can no longer cover its
  bottom or right edge, including the portrait 4:3 take.

### Fixed — Portrait aspect labels and upright text (build 2191)
- Portrait keeps the standard phone-camera naming: `9:16` and `4:3`. The `4:3`
  family is delivered as an upright `1080×1440` take (the sensor 4:3 mode plus
  the quarter-turn hint), so monitor text reads left to right instead of
  top to bottom.
- Removed the short-lived 4:3 open-gate-in-portrait behaviour: it kept a
  landscape frame that appeared rotated when the phone was upright.
- The red recording border is drawn on the actual frame, all four sides, for
  both `9:16` and `4:3`.

### Added — Portrait aspect families: 9:16 video, 4:3 open gate (build 2190)
- Portrait now offers `9:16` and `4:3`, matching the reference camera layout.
  `9:16` records the vertical video take (`1080×1920`, 16:9 sensor frame plus
  the MP4 quarter turn). `4:3` is the sensor open gate and stays `4:3`
  (`1440×1080`) even while the phone is upright, shown letterboxed in the
  viewfinder with the red border on its edges.
- The earlier `3:4` label/rotation for the second portrait option is removed;
  it was the wrong convention for this UI.
- Aspect labels no longer depend on the frame rotation, only on the display
  orientation, so the buttons read `9:16` / `4:3` in portrait and `16:9` /
  `4:3` in landscape.

### Fixed — Uncrop the viewfinder and align the recording border (build 2188)
- The viewfinder no longer uses a full-bleed cover crop. It shows the complete
  recorded frame at its true aspect, so preview and file contain the same image.
- The red recording border is drawn around the video frame itself, not the
  surrounding pane. All four corners now mark exactly what is being encoded.
- Portrait sizing follows the active aspect: 3:4 and 9:16 use the frame's
  natural height, with the console taking the remainder; any letterboxing is
  outside the red frame and is not recorded.

### Fixed — Orientation-aware aspect ratios (build 2186)
- In portrait the aspect control now shows and selects the effective vertical
  ratio: `9:16` and `3:4` instead of `16:9`/`4:3`, and the header/mode labels
  show the effective size (`1080×1920`, `1080×1440`). Landscape is unchanged
  (`16:9`, `4:3`).
- Camera2 sensors still emit landscape frames; the MP4 orientation hint is the
  standard mechanism that makes a portrait take Y:X on playback. The app applies
  that same turn to the viewfinder and taps, so UI, selection and playback agree.
- A take keeps the orientation and aspect it started with; changing either
  applies after finalization.

### Changed — Full-bleed portrait viewfinder (build 2182)
- In portrait, the viewfinder now fills the available width edge to edge for
  both 4:3 and 16:9, cropping the overflow instead of showing black side bars.
  Focus taps account for the crop before the viewfinder-to-buffer transform.
  Landscape keeps the full frame visible beside the console.

### Added — One-tap orientation button (build 2181)
- A circular rotate control beside the viewfinder-quality pill flips the app
  between portrait and landscape. The icon shows the destination orientation;
  the camera stays open and the preview/MP4 hint follow the new display.

### Added — Portrait UI and portrait recording (build 2180)
- The activity now follows `fullSensor`; rotating the device keeps the camera
  open and switches the UI between a side-by-side landscape console and a
  portrait stack with the viewfinder above the same console widgets.
- Portrait uses the exact playback composition: the GL path renders one
  sensor-upright landscape frame for preview and encoder, Flutter applies the
  display quarter turn from the MP4 orientation hint, and tap-to-focus
  inversely rotates the point before the viewfinder-to-buffer transform.
- Timer/recording keeps its start orientation. Portrait clips carry the MP4
  rotation hint (POCO: 1440×1080 with a 90° hint, played as 1080×1440) instead
  of opening a second pixel path; landscape clips remain untagged.
- Rotation while idle is applied live; rotation during a take is applied when
  the clip is finalized so the encoded stream cannot change orientation
  mid-clip.

### Changed — One focus interface, CAF default (build 2174)
- `FocusController` now owns every focus decision: the mode catalog, the
  active/preferred mode, manual diopters, SAF presets and the AF/lens request
  fields. `setFocusMode`, `setFocusDiopters` and `setFocusScenario` funnel into
  one `selectMode` switch instead of each mutating separate state.
- The catalog includes every HAL focus mode the active lens reports
  (`CAF`, `CAF-P`, `AF`, `MACRO`, `EDOF`, `MF`) plus the app's `SAF`, in that
  operator order. Unknown HAL values are dropped instead of showing a chip that
  would silently become `off`.
- Camera2 continuous-video AF (`CONTINUOUS_VIDEO`) is the default. SAF is no
  longer forced on lenses with a focus range; it is selected explicitly by the
  mode chip or a shooting scenario. The operator's mode choice persists and is
  restored when a capable lens is active.
- The unused raw `setFocusShiftSpeed` command is removed from the Pigeon
  contract; transition speed remains a SAF preset value.
- Shooting-scenario chips are highlighted only while SAF is active, so a saved
  preset never looks like the current HAL focus mode.

### Fixed — Aspect-ratio switching after the first mode change (build 2172)
- The bridge tracked "camera open" in one flag that the state listener cleared
  on every transient session close. Since `applyMode` resized the preview
  surface only while that flag was true, the first aspect change left it false
  for the rest of the session, and later changes resized the camera stream but
  kept the old preview/GL surface. 4:3 frames were then stretched into a 16:9
  viewport, or the reverse.
- The lifecycle is now split into `pipelineActive` (renderer + preview surface
  started) and `sessionOpen()` (live camera session). Mode changes, the lens
  fallback and the viewfinder-quality picker all resize through the same
  `resizePreview` path whenever the pipeline exists, so repeated switches
  letterbox correctly at both 1080 and 4K.
- Recording also no longer reports "camera is not open" after a mode change;
  the live-session check is shared.

### Fixed — Lens-handoff viewfinder jitter (build 2169)
- `LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID` now travels on the lightweight
  telemetry channel instead of forcing a full `CameraState` rebuild at the
  physical handoff. The preview Texture and the whole console are no longer
  recreated while the HAL switches sensors.
- The zoom rail's active-sensor dot still updates, now from telemetry.

### Changed — Cleaner zoom rail (build 2168)
- Lens name chips no longer sit above the zoom strip. The rail now shows the
  minimum at the bottom and the maximum at the top, with a tick at every lens
  switch point.
- The current zoom is printed inside the draggable thumb in `x.xx×` form.
- The rail uses a logarithmic ratio scale, so 0.6×→1× and 1×→10× get useful
  travel instead of crowding the wide end near the bottom.
- The translucent panel behind the rail is removed; labels and marks float over
  the video with a shadow, and the reserved rail width is narrower.

### Added — Dual-session lens switching (build 2165)
- Two exposed cameras can run concurrently during a take. The renderer holds
  two OES textures but selects exactly one active source for preview, analysis
  and the single encoder/muxer path.
- A standby controller is prewarmed on record start at the same mode, with
  exposure/WB/focus/zoom copied; `setCameraId` switches renderer source and
  controller ownership without touching the recorder. The outgoing session
  becomes the next standby.
- `dualSessionSwitch_c<A>_c<B>` probe check opens both streams, joins a sample
  boundary and rejects timestamp gaps or a missing stream. The runtime path is
  gated on this verdict, concurrent IDs, exposed cameras and a matching mode.
- Pad 3: 1440×1080 10-bit HLG, two front↔back switches during one take; video
  durations 11.78 s, audio 11.78 s, max PTS delta 44.6 ms, no recorder teardown.
- Exposure/WB jump checks are not applied across two physically different
  sensors; they remain active for the same-session logical-zoom handoff.

### Designed — Dual-session lens switching (ADR 0030)
- Two concurrently open Camera2 sessions, each with its own OES texture; the
  renderer selects one active texture, so preview, analysis and the single
  encoder timeline still use one pixel path.
- Standby session is prewarmed with copied 3A/zoom/lens controls and switched
  at an encoder frame boundary; the recorder is never torn down.
- Gated per camera pair and recording mode by a future `dualSessionSwitch`
  verdict. Design only — no concurrent-session code is added until a real
  device passes that check. Logical zoom (ADR 0029) remains preferred.

### Added — Logical zoom controller and verdict (build 2160)
- Eligible **exposed** logical multi-cameras now drive lens chips through
  `CONTROL_ZOOM_RATIO` in one session: `selectLensStop` switches to the logical
  camera only when needed, then hands 0.6×/1× stops to `SmoothZoom`; pinch and
  slider use the same ratio target. No session recreation and no frame pump
  inside the logical zoom range.
- The first open prefers the logical camera when it covers the current lens, so
  recording starts on the handoff session. Macro and uncovered lenses remain on
  the existing session-switch + `SwitchFramePump` fallback.
- `LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID` is read from capture results and
  surfaces in `CameraState`; the active sensor gets a dot on its lens chip.
- `logicalZoomHandoff` now captures a short camera stream while sweeping the
  discovered stops and passes only when frame gaps, exposure and WB jumps stay
  bounded and two physical IDs are observed. The controller path is gated on
  that recorded verdict, including for vendor-hidden logical cameras.
- POCO X6 Pro logical camera `4` passes the verdict (102 frames, 3.4 s, median
  33 ms, max gap 34 ms, exposure 1.15×, WB 1.46×, physical 0/2 observed) and
  front→back returns to it correctly.
- Hidden macro `3` remains excluded: opening it invalidates the vendor camera
  list until process restart. Hidden ultrawide/tele stay eligible.

### Added — Logical zoom handoff discovery (build 2150)
- The probe now detects logical multi-cameras whose `CONTROL_ZOOM_RATIO` range
  reaches below 1.0 and records the reachable physical lens stops in
  `cameras[].logical_zoom`: `handoff_eligible`, `ratio_range`, `stops`,
  `uncovered_ratios` and a reason when rejected.
- Stops come from each physical camera's intrinsic ratio (default 1.0 if
  metadata is missing); lenses outside the logical range stay explicit fallback
  candidates. This is discovery only — the controller path stays gated on the
  future `logicalZoomHandoff` recording verdict.
- POCO X6 Pro probe: logical camera `4` (physical `0`, `2`) reports stops at
  `0.621` (ultra-wide) and `1.0`, eligible; logical camera `5` is rejected
  because its range starts at 1.0.
- Probe schema 1.12.0; see ADR 0029.

### Fixed — HLG preview brightness (build 2149)
- The HLG preview now applies the BT.2100 OOTF and normalises the 1000-nit
  reference to a 100-nit SDR display before BT.709 encoding, with a soft
  highlight shoulder. Previously HLG scene-linear values went straight to
  BT.709, making the viewfinder about 40% darker than SDR on the same scene.
- Preview only: the recorded HLG stream remains Main10 / BT.2020 /
  arib-std-b67, and metering still uses the delivery signal.
- Pad 3 A/B on the same scene: preview mean luma 57 → 106 (SDR 102); the
  10-bit clip still verifies as HLG after the change.

### Removed — In-app colour calibration (build 2147)
- Removed the guided ColorChecker screen, calibration bypass capture, solver
  API and save path. The per-lens `InputProfile`/`CalibrationEntry` loader
  stays identity; no calibration matrix is applied by the removed flow.

### Changed — Console card balance (build 2146)
- In the two-column console, Processing now sits in the right column beside
  Focus & Stabilisation instead of stacking below it, removing the empty
  lower-right gap on tablet layouts.

### Added — Audio input, monitoring and metering (build 2140)
- New **Audio** card in the console: input selection, pre-roll stereo
  peak/RMS meter with peak hold and a latching clip indicator, and an
  input-gain slider (−12…+24 dB, applied before the meter and encoder).
- Inputs are enumerated live from `AudioManager` (built-in mics, USB,
  wired, Bluetooth); telephony/dock/remote-submix pseudo-inputs are filtered
  out. The selected device is persisted by a stable type/address/name key,
  routed with `AudioRecord.setPreferredDevice`, and re-resolved on hotplug.
- Audio is captured from the cleanest source the platform supports
  (`unprocessed → camcorder → mic`). The console shows the route, rate,
  channels and the actual source in use.
- Pre-roll metering runs while the camera is open. The monitor releases the
  microphone before recording and restarts after the take.
- `AudioMeter`/`AudioLevel` in `:core:codec` compute gain-corrected peak and
  RMS in dBFS and clamp/detect clipping; JVM tests cover silence, −6 dBFS,
  full scale, mono, gain, clipping and partial buffers.
- AAC audio is now 256 kbps at 48 kHz stereo (was 192 kbps). Recording still
  works without microphone permission, with an explicit state/error instead of
  silent omission.
- Meter data is pushed on a separate `onAudio` channel at ~10 Hz, so it never
  rebuilds the viewfinder or the full console.
- See ADR 0028.

### Added — Playback and media library (build 2127)
- The console header has a **Clips** action that opens a full-screen media
  library. The camera closes while reviewing and reopens on return; recording
  must be stopped first.
- Library: clips from `Movies/SlateCam`, newest first, with lazy thumbnails,
  duration, resolution, size, date and free-space. Empty/error states included.
- Player: play/pause, scrub, mute, current/total time, name/size/date, plus
  **Share** (system chooser) and **Delete** (confirmation; removes the MediaStore
  entry and the gyro sidecar). Deleting refreshes the library.
- New `MediaLibrary` in `:core:storage`; Pigeon media API
  (`listMediaClips`, `mediaStorageInfo`, `mediaClipThumbnail`, `deleteMediaClip`,
  `shareMediaClip`).
- Flutter uses the official `video_player` plugin (ExoPlayer on Android); the
  plugin subproject is explicitly allowlisted in the module graph.
- See ADR 0026.

### Changed — Vertical right-side zoom rail (build 2125)
- The zoom panel moved from a bottom-left horizontal bar to a **vertical strip
  on the preview's right edge**, centred between the top VF pill and the bottom
  dock.
- Lens chips are stacked at the top, followed by a vertical 48 lp track
  (drag up = zoom in), zoom markers and the ratio readout. The track keeps the
  full 48 lp touch target and the smooth camera ramp (ADR 0023).
- Monitor cards moved back down into the space freed at the bottom-left.

### Changed — Per-section console accents (build 2124)
- Every `DeckCard` now takes an optional tint. The console uses one muted
  pastel accent per section, applied as a 5.5% background wash, a tinted frame
  and a tinted card title, so Recording mode, Shoot set & profiles, Exposure,
  Picture profile, Focus, Monitoring, Processing, Device and Last clip are
  visually distinguishable at a glance.
- Accents: Recording = amber, Shoot set = green, Exposure = blue,
  Picture profile = violet, Focus = cyan, Monitoring = pink,
  Processing = orange, Device = slate, Last clip = lime.
- Layout, controls and state are unchanged.

### Added — User picture profiles (build 2122)
- The Picture profile card can now **create, rename, delete and select multiple
  saved looks**, alongside the read-only Standard and SlateLook built-ins.
- Each custom row has a **per-parameter reset icon**; the card has **Reset all
  parameters**. Edits persist immediately and each profile keeps independent
  settings.
- Profiles are stored in an ordered library in `shoot-profile` preferences. The
  legacy single Custom look migrates to a user profile named **Custom** on first
  load; a missing active id falls back to Standard.
- Pigeon: `CameraState.pictureProfiles` replaces `profileNames`;
  `createPictureProfile`, `renamePictureProfile`, `deletePictureProfile` and
  `resetProfileParameter` added. See ADR 0025.

### Fixed — Viewfinder judder from state-push rebuilds (build 2120)
- The camera stream was never dropping frames: GL draws were a clean 33 ms,
  while the viewfinder presentation had repeated **83–100 ms holds**. The cause
  was the full `CameraState` snapshot and a whole-tree Flutter rebuild at
  analysis/exposure rate.
- Added a small `CameraTelemetry` Pigeon channel for live readouts. `onState` is
  now only sent on configuration changes (open/close, camera, mode, profile,
  recording start/stop); telemetry carries ISO, shutter, WB, zoom, record timer,
  error, monitor flags and gated analysis arrays.
- Flutter no longer rebuilds the preview and console on telemetry. Only the
  status pills, bottom dock, zoom control, monitor cards, recording border and
  the console's Exposure card listen through a `ValueNotifier`.
- Histogram/waveform arrays are sent only when those cards are visible, at 2 Hz.
- Measured on the Pad 3: idle viewfinder now **126/127 frames at 33.2–33.5 ms**
  with no 83/100 ms holds; recording is mostly 33.3 ms; histogram-on has ~1
  short hold/s. See ADR 0024.

### Changed — Touch-friendly zoom control (build 2106)
- The zoom control is now a two-row panel up to 560 lp wide: lens chips on top,
  then a full-width 48 lp zoom strip with a 22 lp thumb.
- The whole strip is an opaque tap/drag target — tap or drag anywhere on it, not
  just the small thumb. The thumb tracks the finger during the gesture and holds
  the target until the camera ramp catches up.
- Removed the horizontal scroll view around the zoom bar; it was stealing
  horizontal drags from the slider. Lens chips now wrap instead.
- Enlarged lens chips to a 36 lp minimum touch height.
- Fixed a single-tap zoom dropping immediately: the first ramp tick could see
  `dt = 0` and stop before moving. A tap now starts and completes the ramp like a
  drag.

### Added — Smooth zoom in core camera (build 2100)
- Slider and pinch zoom now feed a target; `core:camera`'s new `SmoothZoom`
  eases the applied ratio on the camera thread instead of snapping each input
  event into a capture request.
- The ramp chases exponentially in log space (τ = 90 ms) with a 6 log-units/s
  velocity cap, so small trims are immediate while a 1× → 10× move takes about
  0.38 s instead of a cut. One step per 33 ms camera frame keeps the recorded
  clip continuous.
- The preview, encoder and analysis frames all see the same intermediate crop;
  no second preview-only zoom path. The slider readout and thumb follow the
  applied value as it settles.
- Real-device evidence: Pad 3 build 2100 recorded 10× → 1× as
  9.7, 8.9, 7.2, 3.8, 2.9, 2.3, 1.4, 1.2, 1.1, 1.0 across ~0.7 s, and a zoom
  performed while recording is present in the saved MP4 frames.

### Added — Recording border (build 2099)
- While a clip is recording, a 3 lp danger-red border is drawn around the whole
  viewfinder pane. It disappears when recording stops, making the recorder state
  visible from any distance even when the REC timer is off-screen focus.

### Changed — Creative LUT UI hidden (build 2098)
- The **Creative LUT** dropdown and **Reload LUTs** action are removed from the
  Picture profile card. LUT loading/creation is deferred; the native
  `setCreativeLut` / `reloadLuts` paths remain in the bridge for later.
- Picture profile now flows directly from the profile controls into White
  balance.

### Changed — Aspect-true guides and VF pill restored (build 2097)
- Framing guides now paint inside the displayed image rectangle instead of the
  whole preview pane, so the thirds align with the 4:3/16:9 frame even when the
  preview is letterboxed with the deck open.
- Guides draw only the thirds grid lines; the safe-frame rectangle and centre
  crosshair are removed.
- The compact `VF Full / 1080 / 720` preview-quality pill is restored at the
  preview's top-right.

### Changed — Debug viewfinder cleanup (build 2096)
- The left/preview overlay now shows only what is needed for debugging:
  compact **output format**, **REC timer/gyro** and **ERROR** pills at the
  top-left, a flat exposure dock (record, P/S/M, ISO/shutter/WB), and the
  lens/zoom bar. Brand, camera dropdown, MOVIE pill, WB pill and the wide glass
  top bar are gone from the preview.
- The left monitor rail and VF-quality pill are removed from the viewfinder.
  Monitor toggles remain in the Control Deck's Monitoring card; histogram and
  waveform cards still render bottom-left when enabled there.
- The bottom dock is now a flat floating row with no enclosing panel, and the
  preview no longer uses the top/bottom dark gradient.

### Changed — 4:3 · 1080 · 30 fps default (build 2095)
- A fresh open now selects **1440×1080 (4:3) at 30 fps**, preferring a
  probe-verified 10-bit path, instead of 1920×1080 16:9. The same preference is
  used when a lens switch invalidates the current mode.
- Capability gating is unchanged: a camera without 1440×1080 still falls back to
  an enabled 1080p mode, then to any enabled mode, so no unsupported size is
  ever requested.

### Changed — Viewfinder resolution and preview pacing (build 2094)
- The **Full / 1080 / 720** preview-quality choice moved out of the console and
  into the viewfinder: a `VF` pill at the preview's top-right opens a menu with
  the exact preview output and a note that the recording stays at the mode
  resolution. The console's Viewfinder card is gone.
- Preview frames are now presented on the display vsync instead of on camera
  arrival, and at most one draw is pending, so a slow frame is coalesced rather
  than queued. Camera delivery is unchanged at exactly 30 fps.
- The analysis pass (histogram, waveform, metering, software-AF score) runs at
  10 Hz instead of 15 Hz. On the Pad 3 each analysis frame spent ~9 ms in a
  synchronous `glReadPixels` on the render thread, and the bridge only publishes
  monitoring data at 5 Hz.
- Measured with a temporary per-frame colour probe: GL renders every camera
  frame (1.3–1.5 ms, ~5 ms average at 10 Hz analysis), while the display held
  frames irregularly — the remaining latency is the camera → Flutter texture →
  compositor path, not the pixel pipeline (ADR 0022).

### Fixed — first-run camera access (build 2093)
- A fresh install (or cleared app data, which resets runtime permissions) no
  longer tries to open the camera before the permission prompt is answered. The
  launch screen asks for access first, refuses to open without it, and the
  viewfinder opens automatically once access is granted.
- A denied prompt now shows a plain explanation and a **Grant camera access**
  action instead of a red `SecurityException: validateClientPermissionsLocked`
  banner, and the choice can be retried without restarting the app.
- `openCamera` is transactional: a failed attempt (permission, busy camera, bad
  mode) closes the half-open session and resets the GL renderer, so a retry can
  no longer wedge the app. Previously the first failed open left the preview
  pipeline started and the next tap did nothing until the process restarted.
- Pigeon adds `cameraPermissionGranted` and `requestCameraPermissions`.

### Added — Manual white balance (build 2092)
- White balance now includes a **Manual** control: 2000–10000 K in 100 K steps
  plus a green/magenta tint from −100 to +100, shown as sliders in the Picture
  profile card with a live `3500K` readout in the viewfinder bar.
- Manual locks the HAL AWB preset nearest the requested temperature and applies
  only the kelvin/tint residual in the existing scene-linear shader WB stage
  (alongside per-lens input calibration). Measured on the Pad 3: the CCT mode
  is not advertised (`availableModes [0,1,2]`), raw Camera2 gains leave a strong
  green cast because they cannot neutralise the sensor's native white point, and
  the reported sensor colour transforms do not compose to a usable CCM.
- The temperature and tint sliders are always shown when the sensor offers a
  preset; selecting a preset moves them to that preset's nominal CCT and tint 0
  (daylight → 5500 K), and touching either slider switches to manual.
- The preset follows the slider: crossing a preset boundary switches AWB in the
  same request; kelvin/tint changes inside a preset update only the shader, so
  dragging does not rebuild the capture request.
- Manual is offered only when the sensor advertises a standard WB preset; the
  raw `Off` chip is no longer shown, and a persisted stale `off` migrates to
  manual.
- The choice and its kelvin/tint persist in `shoot-profile` across restarts and
  survive a lens switch when the new sensor advertises presets; otherwise the
  mode falls back to auto.
- `ManualWhiteBalance` is pure Kotlin (preset table, Tanner Helland black-body
  approximation, green-normalised residual clamped 0.25–4) with 13 JVM tests.
- Pigeon adds `whiteBalanceKelvin`, `whiteBalanceTint`,
  `manualWhiteBalanceSupported` and `setManualWhiteBalance`.
- Temperatures are approximate until measured per-lens calibration data ships;
  absolute accuracy is the preset's nominal CCT plus the black-body model.

### Changed — Picture profiles (build 2091)
- The Colour card is now **Picture profile** with three profiles:
  **Standard** (the camera's native look; identity, no creative processing),
  **SlateLook** (Sony S-Cinetone-inspired: soft shoulder, gentle knee, slightly
  muted saturation, warm skin) and **Custom** (user-editable, persisted).
- The SlateLog profile and the flat monitoring view are removed; `SlateLog.kt`
  and its tests are deleted. Recording always shows the active look on the
  preview and writes the same look into HLG/Rec.709.
- Custom exposes black level, gamma presets (standard/movie/still/cine1–4/
  ITU709/ITU709(800%)/S-Cinetone), black gamma range+level, knee auto/manual
  with max point/sensitivity or point/slope, color mode, saturation, colour
  phase, six-axis colour depth (R/G/B/C/M/Y) and reset.
- New scene-linear look pipeline: black level → black gamma → colour matrix/
  phase/depth → saturation → knee in working space, then the look-gamma curve
  and creative LUT in the delivery domain. Standard bypasses all of it.
- The Colour science card and its five commands (`setColorExposure` … `resetColorScience`) are removed; `ColorScience.kt`, `ToneShaper.kt` and the built-in WARM profile are deleted. Custom is the single creative path.
- Creative LUTs are now a separate persisted selection so the profile list stays
  at three.
- Pigeon adds `ProfileSettings`, `setProfileSettings`, `resetProfile`,
  `setCreativeLut`, `profileSettings`, `creativeLut` and `creativeLuts`.
- Gamma presets are look curves, not container transfers; S-Log/HLG/S-Gamut
  modes remain unavailable until a truthful recordable-log delivery exists.
  Auto knee is a static mapping; Detail controls are not yet exposed.
### Added — Phase 5.5 shoot profiles
- Per-camera capability reader (`CameraCapabilitiesReader`) for sizes, exact AE
  frame rates, autofocus modes, 10-bit claim and zoom range. Hidden/openable
  lenses are included.
- `RecordingModeCatalog`: 4K 16:9 (3840×2160), 4K 4:3 (4096×3072, 3840×2880,
  2880×2160), 1080p 16:9, 1440×1080/1920×1440 4:3 and 720p; 24/25/30 fps; 8-bit
  and probe-verified 10-bit. Invalid modes are disabled with a reason.
- Movie/Vlog shoot mode: strict common-mode intersection across probe-visible,
  openable, non-macro lenses.
- Validated switch-while-recording. Single mode rejects; movie mode accepts only
  when the target lens supports the active mode. Recorder/encoder/audio/gyro
  stay alive.
- Atomic configure-and-switch when idle, so a mode change and lens change do not
  race two session reopens.
- Autofocus is read per camera; a lens without AF is forced to manual and the UI
  disables the AF action.
- Per-camera input profile is applied on every lens switch; measured ColorChecker
  matrices are still data to add.
- Shoot-set editor: include/exclude any eligible lens; selection is persisted in
  `shoot-profile` and survives restart. Fewer than two selected lenses disables
  Movie mode with a reason; the editor stays visible so it can be fixed.
- Named shoot profiles: save the current lens set, apply, rename and delete.
  Saving an existing name (case-insensitive) updates it instead of duplicating;
  the last profile cannot be deleted. Profiles store probe-stable lens keys
  (`facing:role:focal`), so they still apply if camera ids are renumbered.
- `ShootProfileStore` is pure Kotlin behind a storage interface and covered by
  17 JVM tests (seeding, round-trip, name matching, active fallback, stale
  keys, last-profile guard).
- POCO multi-lens pass: movie mode main → ultra-wide → front in one continuous
  125.3 s clip (3733 frames). Selecting the macro is rejected with
  “lens 3 is not part of the movie lens set”; recording continues.
- Pad 10-bit movie mode: per-lens verification is complete, so the common mode
  includes 1080p and 4:3 10-bit HLG; a back→front switch kept one Main10 clip.
- Profile name prompt is a compact dialog that survives the POCO landscape IME;
  controller disposal no longer runs while the route is animating out.

### Added — Control Console and seamless switching
- Replaced the six-tab Control Deck with a single Control Console: fixed
  RECORD/STOP, previous/next camera and recording-mode steppers, and a
  Single/Movie toggle above two columns of cards. Camera, mode, shoot mode,
  exposure mode, angle, profile, white balance, processing and shoot profiles
  are direct chips/segments instead of dropdowns. The console starts open at
  760 lp on tablets and can still be collapsed.
- Condensed console pass: circular RECORD/STOP, circular S/M shoot-mode and
  per-lens badges (`B0`, `F1`) in a 44 lp hit target, icon-chip monitoring and
  three-column cards at >=720 lp (two at >=520 lp).
- Recording mode is now the industry-standard three-row selector: resolution
  (4K / 1080p / 4:3 / 720p) → frame rate (24/25/30) → bit depth (10-bit/8-bit).
  The closest enabled combination is chosen when a change is not available,
  and a size with no enabled mode reports the bridge's reason.
- Shoot-set lenses are focal-length circles (`16mm`, `25mm`, `26mm`) instead of
  verbose chips; the facing letter is added only when two lenses share a
  focal length. Tapping a circle includes/excludes that lens.
- Recording mode offers **4K** and **1080** resolution families with circular
  **16:9 / 4:3** aspect buttons. Changing aspect keeps the family: 4K 16:9 is
  3840×2160, and 4K 4:3 picks the first supported size from 3840×2880,
  4096×3072 and 2880×2160 instead of dropping to 1080. Pad 3 records
  4096×3072 30p 8-bit, POCO X6 Pro records 2880×2160 30p 8-bit. 10-bit for the
  new 4:3 sizes is probe-gated through the new `dci43_*`, `uhd43_*` and
  `qhd43_*` presets.
- Lens-shading (vignette) correction is now on by default and exposed as a
  per-sensor **Vignette correction** toggle in Processing. The controller
  requests `SHADING_MODE_HIGH_QUALITY` (else `FAST`) instead of forcing `OFF`,
  and the bridge remembers the choice per camera ID. Measured Pad 3
  corner/centre luma ratio rose from 0.284 to 0.455 with correction on.
- Focus is back as an explicit mode control: `MF`, `AF`, `CAF`, `CAF-P`,
  `MACRO` and `EDOF` appear only when the active camera reports them.
  Continuous-video AF remains the default, and selecting `MF` reveals the focus
  distance slider.
- OIS is exposed per sensor and enabled by default where the camera advertises
  `on` (POCO back). EIS is enabled by default where advertised and can be
  switched off. Both preferences persist per camera ID; the Pad 3 back only
  advertises OIS `off`, so its OIS control is hidden rather than faked.
- Exposure metering patterns: **Multi**, **Center**, **Spot**, **Average** and
  **Highlight**, plus a **Meter speed** slider from slow (0) to fast (1). The
  meter is a pure `:core:camera` engine fed by a 32×18 luma grid from the GPU
  analysis pass. P applies the error as AE compensation on top of the HAL AE; S
  applies it to ISO; M stays manual. Highlight is protect-only, so a flat scene
  is not pushed up to 0.85. The mode and speed persist across restarts.
- Software focus engine (**SAF**) for lenses with a real focus range: a pure
  contrast-detect hill-climb over `LENS_FOCUS_DISTANCE`, fed by a Laplacian
  sharpness score from the 320×180 analysis frame at 15 Hz. Adds normalized
  **Shift sensitivity** and **Transition speed** controls (0–1) and four
  shooting scenarios — **Interview**, **Vlogging**, **Wedding**, **Cinematic** —
  that set both values and activate SAF. Settings and the SAF choice persist
  across restarts. P-mode AE compensation is throttled to 5 Hz with one step per
  update so it cannot fight the focus search. No face or eye tracking.
- Viewfinder gestures: **tap to focus** at any point with a short reticle, and
  **pinch to zoom** within the lens zoom range. Taps are mapped through the live
  GL texture transform, not a guessed sensor rotation; hardware AF gets a
  weighted AF region plus a one-shot trigger, and SAF moves its contrast ROI.
  The existing zoom slider remains as a precise fallback.
- Staged colour architecture foundation: `ToneShaper` (linear pivot contrast,
  shadow toe, highlight knee), `PictureProfile` pivot/knee/toe data, and
  `InputProfile` per-lens WB/shadow trims. The device database accepts optional
  `lens_key`, `wb_r_offset`, `wb_b_offset` and `shadow_lift`, looked up by the
  stable lens key before the camera id. Missing data stays identity.
- Probe schema 1.11.0 records tone-map modes/curve points and colour-correction
  modes. No tone curve or manual AWB is forced; those remain gated on verified
  `CaptureResult` support and the future scene-linear path.
- Pad 3 probe evidence: schema 1.11.0 reports `contrast_curve`/`fast`/
  `high_quality`, 512 curve points and `transform_matrix`/`fast`/`high_quality`
  for both cameras; `gamma_value` is not advertised.
- Scene-linear colour shader: HLG/BT.709 input EOTF → linear Rec.2020 →
  per-lens WB/CCM/shadow → profile contrast/pivot/knee/toe/saturation → creative
  LUT → output routing. Encoder gets HLG or BT.709; analysis gets the delivery
  signal without monitoring transforms; preview gets BT.709 or SlateLog plus
  LUT/overlays. SlateLog is now a monitoring view only, so containers no longer
  carry a baked log signal under HLG/Rec.709 metadata.
- FP16 encoder intermediate: when the GL driver supports half-float render
  targets, the camera + look are rendered into RGBA16F at capture size and
  copied to the encoder with an ordered dither before the 8-bit surface. The
  preview/analysis path is unchanged. Falls back to the direct encoder draw when
  unsupported. Pad 2081 recorded 1080p and 4K HLG Main10 with the FP16 path.
- Colour science tuning: a live Colour science card with **Exposure**,
  **Contrast**, **Saturation**, **Temperature** and **Tint** sliders plus reset.
  The trim is applied on top of the active picture profile (including LUT
  profiles), baked into preview and recording, persisted, and unit-tested in
  `ColorScienceTuning`.
- Viewfinder resolution changer: **Full / 1080 / 720** caps the preview height
  while the camera stream and encoder stay at the recording mode size. Changing
  it retargets only the preview surface and is safe while recording. The
  Viewfinder card shows the preview output and the stream size.
- Software focus is now the default on lenses with a focus range, and hunting
  is suppressed: the Laplacian score is normalised by mean luma, smoothed with
  an EMA, searched with a 0.5% improvement threshold, and guarded by a lock
  cooldown plus wider trigger/hold defaults. The controller waits for the lens
  report after a move, and P-mode AE compensation pauses during a focus search.
  Tap-to-focus uses an 20% AF region and no redundant trigger in continuous
  modes, which stops the post-tap hunt.
- Exposure mode uses circular **P / S / M** buttons.
- The Focus card and the bottom-dock focus chip are removed for now; the camera
  keeps continuous autofocus. Manual focus returns with the tap-to-focus/AF-lock
  work.
- Device diagnostics always render last, after the shooting cards.
- `SwitchFramePump` repeats the last camera frame into the encoder while a
  movie-mode lens switch has no session, so the clip keeps a continuous
  timeline. Policy covered by 6 JVM tests.
- Pad movie switch measured at 5,969 frames / 199.3 s Main10 HLG with one
  122 ms pause; median frame interval 33.4 ms.
- `ColorCalibration` least-squares solver turns 24 observed/reference patches
  into an `InputProfile` (3×3 matrix + exposure trim) with plausible-fit
  rejection; covered by 9 JVM tests. No matrices are shipped without a measured
  target.

### Changed — Phase 3 recording completion (Pad 3)
- 10-bit HLG recording enabled by probe verification and SPS checks.
- Recorder builds `hvcC` from VPS/SPS/PPS in the first access unit when
  `outputFormat` has no `csd-0`.
- HLG encoder surface uses a non-recordable RGBA8888 EGL config; the 10-bit
  config is rejected by the driver at swap time.
- Recording modes: 16:9/4:3, 24/30 fps, 8/10-bit, selected in the Capture tab.
- Bitrate scales with resolution and frame rate.
- Verified on Pad 3: 4K 30p Main10 HLG; 1080p30 60 s (1859 frames, thermal 0);
  1080p24 8-bit 60 s (1488 frames); 4:3 1440×1080 8-bit.
- Verified on POCO X6 Pro: 4K 30p 8-bit (40.2 Mbps), 4:3 1440×1080 8-bit,
  1080p30 60 s (1859 frames, 12.0 Mbps, thermal 0). 10-bit stays disabled by the
  `poco-duchamp-force-8bit` quirk and the SPS Main/8-bit verdict.

### Changed — orientation and aspect (ADR 0006)
- GL applies sensor/display rotation to preview and encoder; encoded pixels are
  upright and the MP4 rotation hint is 0.
- Flutter no longer rotates the preview; it fits the capture aspect with
  `BoxFit.contain`, removing the horizontal stretch.
- Front camera uses its own sensor rotation (270° in landscape).

### Added — zoom/lens plugin
- `ZoomPlugin` above the transport dock: probe-verified back-lens chips
  (role + 35 mm equivalent), continuous zoom, hidden lenses marked.
- Bridge commands `selectLens`, `setZoom`; per-camera zoom state.

### Added — prober 1.9.0 / schema 1.10.0
- 4:3 presets (`fhd43_*`) and per-lens HLG10 verification: every
  exposed/openable lens gets its own `camera_hlg10_session_c<id>_<size>` verdict.
- Pad 3 now verifies 10-bit at 4K/FHD/4:3 on the back lens and FHD/4:3 on the
  front lens, enabling **10-bit HLG movie mode** across both.
- Movie mode back→front verified as one continuous 166.6 s Main10/HLG clip.
- Per-size 10-bit verification (`hevc_main10_encode_fhd`,
  `camera_hlg10_session_fhd`) and SPS bit-depth parsing for Annex B,
  length-prefixed and hvcC records.
- Lens roles (`default`/`ultrawide`/`tele`/`macro`), role basis/confidence,
  intrinsic zoom ratio and 35 mm equivalents.
- Hidden-camera scan with `exposed`/`openable`, and OEM auxiliary-camera policy
  (`camera_aux`).
- Encoder limits/HDR/P010, per-device audio inputs, gyro, RAW sizes, max frame
  duration and lens pose/intrinsics.

### Fixed
- Manual and shutter-priority exposure now snap to a flicker-safe grid because
  Camera2 ignores `CONTROL_AE_ANTIBANDING_MODE` once AE is off: 10 ms multiples
  at 50 Hz, 1/120 s multiples at 60 Hz, and the device region's mains period
  for `auto` (50 Hz fallback). The shutter slider is quantised to that grid,
  angle presets are snapped to the nearest safe exposure, and switching
  anti-banding re-snaps the held shutter. The Exposure card shows the active
  grid and resulting angle. `CameraState.shutterStepNs` exposes the step.
- Fresh install on a device with no probe report no longer crashes on the first
  state push: `activeProfileId()` handles an empty eligible-lens set instead of
  calling `.first()`.
- Probing on Android 14 no longer aborts every camera when
  `COLOR_CORRECTION_AVAILABLE_MODES` is absent from the platform framework; the
  key is read reflectively and reports an empty list when missing.
- Pad 3 front/back 10-bit configuration no longer fails the session; the mode
  falls back only where the target lens is not verified.
- Preview/recording framing now match; 4:3 no longer stretches.
- Changing resolution/aspect now recreates the preview EGL window surface. The
  old surface kept its previous buffer size, so a 4:3 (or 4K) mode was drawn
  into only part of the texture: the image looked cropped/squashed and the rest
  of the viewfinder was black. `SurfaceProducer.setSize` alone does not retarget
  the GL renderer; `forcedNewSurface` plus `updateTarget` is required.

## Earlier phases (0–4)
- Phase 0: identity, licence, module graph, probe schema.
- Phase 1: capability prober with claimed-vs-verified verdicts.
- Phase 2: Camera2 preview, manual ISO/shutter/focus/WB, P/S/M exposure.
- Phase 3: 8-bit HEVC + AAC recording, MediaStore, thermal guard.
- Phase 4: picture profiles, GPU LUT, zebra, false colour, peaking, histogram,
  waveform, framing guides.
- Phase 5: shutter angle, gyro sidecar/alignment, concurrent-camera
  verification, focus shift speed.
- Phase 7: versioned device database, quirks, calibration loading, opt-in
  reports.
- UI: cockpit layout, tablet two-column deck, monitor rail.

Detailed historical evidence is in [`docs/evidence/test-devices.md`](docs/evidence/test-devices.md).
