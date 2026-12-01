# SlateCam UI design

**Status:** implementation target for 1.0
**Scope:** portrait and landscape camera app for phones and tablets
**Source of truth:** Kotlin owns camera state; Flutter renders snapshots and sends commands

This document is the complete UI specification. It lists every current control,
groups the controls by task and fixes the layout. Visual language: a true-black
mcpro24fps-style field monitor, flat square highlights in neutral grey, and a
single warm amber accent. The reference study of the real app is
[`../mcpro_ui.md`](../mcpro_ui.md).

The same studio-frame structure is used on phones and tablets: status and quick
access across the top, exposure on the left, record/zoom on the right, actions
along the bottom, and an unobstructed centred preview. Narrow and short
viewports use a compact version of the same frame. No mcpro24fps assets or code
are used; unsupported controls say **“Not implemented”**.

## 1. Design goals

1. **Preview first.** The image is the product. The preview is full-screen at all
   times; chrome floats over it and is translucent enough to judge exposure,
   colour and framing while changing a setting.
2. **One-handed, bottom-heavy.** Record, gallery, camera flip, lens choice and
   mode choice live in the bottom third. The controls sheet opens from the
   bottom and can be dismissed with the same thumb.
3. **One surface, no tabs.** Every control is reachable from the capture bar or
   from a single scrollable Controls sheet. Nothing requires a tab switch or a
   nested menu for a primary action.
4. **No false controls.** A feature that the probe did not prove is either
   absent or shown read-only with the reason.
5. **Cinema language, phone ergonomics.** Exposure is shown in stops, shutter
   time and shutter angle. Touch targets are at least 44 logical pixels.
6. **Monitoring never reaches the recording.** Zebra, false colour, guides,
   peaking, histogram and waveform are preview UI/shader overlays only.
7. **Deterministic traversal.** Every interactive element has a stable widget
   key and a semantic label. The key schema is part of the contract (§5.12).

## 2. Information architecture

The UI is grouped by what the operator is trying to do, not by which native
module owns the data.

| Group | Purpose | Primary location |
|---|---|---|
| Status | What the camera is doing right now | Top-left format and readout cluster |
| Record & lens | Record, gallery, camera flip, lens, shoot mode | Bottom capture bar; Lenses & profiles in the Controls deck |
| Exposure | P/S/M, ISO, shutter time/angle, auto exposure | Readouts open Controls sheet; card in sheet |
| Focus | CAF / AF / MF, AF lock, stabilization | Controls sheet card |
| Colour | Profile, LUT, white balance, calibration | Controls sheet card |
| Monitoring | Guides, zebra, false colour, peaking, histogram, waveform | Controls sheet card + overlay cards |
| Capture | Edge, noise reduction, antibanding, output format | Controls sheet card |
| Diagnostics | Device database, quirks, calibration state, reports | Controls sheet card (last) |
| Future AI | Subject tracking, focus assist, local assistant | Reserved |
| Media library | Clip library, playback, share/delete, free space | Clips screen |
| Settings | Theme, help, diagnostics, privacy | Settings screen |

## 3. Final layout

The chrome is the **mcpro24fps studio frame** described in
[`../mcpro_ui.md`](../mcpro_ui.md). It is used at every size, with a compact
variant for narrow/short viewports rather than a second design. True black is
the canvas; the preview is letterboxed and never cropped.

### Studio frame

```text
┌──────────────────────────────────────────────────────────────┐
│ (flash)(guides)(hist)(wave)     1080p · 30p     (rotate)(VF) │
│                                                              │
│ EXPOSURE                                                     │
│  AE  P  S  M                                 x10.0          │
│  − ISO 1600 +                                x4.0          │
│  − 1/50   +                                  x2.0          │
│  ‹ WB auto ›                                 x1.5          │
│  ‹ FOCUS CAF ›                               x1.0          │
│  AE-L  AF-L                                                  │
│  AUTO                                                        │
│                                                              │
│ (controls) (clips) (switch)              ( record )          │
└──────────────────────────────────────────────────────────────┘
```

1. **Top bar** — flat black strip. One centred tool cluster: flash placeholder,
   framing guides, histogram, waveform, **Vlog & profiles** and the orientation
   toggle. Viewfinder quality sits separately at the top-right as the same
   circular icon button as the other tools; its menu lists `VF Full / 1080p / 720p`.
   The recording format is not in this bar.
2. **Preview** — `BoxFit.contain`, centred vertically and horizontally for every
   aspect ratio, with a 10 lp horizontal / 6 lp vertical inset so the red take
   border is never clipped by the screen edge. The border is drawn inside the
   same aspect box as the texture, so preview and take frame cannot drift apart.
   Tap-to-focus, pinch zoom and swipe-up-to-open-controls still apply.
   In **Single** mode a bottom-centre `LENS` strip shows every eligible
   lens as a focal circle; tapping one switches the active camera. The strip
   is hidden in Vlog, where the Vlog & profiles card owns the set, and its
   circles are disabled while recording.
3. **Left exposure column** — floats at the **top-left inside the viewfinder
   frame** with no big panel behind it (scaled down when a monitor is on and the
   frame is short). `AE/P/S/M` chips, ISO step pill, shutter step pill, WB
   cycle pill, focus cycle pill, and an `AUTO` (AE) bar. Tapping the
   ISO/shutter/WB/focus pills opens the Controls deck. Shoot mode, Vlog lens
   membership and shoot profiles live in the deck's **Lenses & profiles** card.
   The `−`/`+` circles send the native step.
4. **Right edge of the viewfinder frame** — zoom, vertically centred inside
   the image. Circular quick stops
   (`×10` at the top down to `×0.6` at the bottom) sit beside a continuous
   vertical slider, matching the slider's bottom-to-top travel; the current zoom
   is shown in an outlined pill aligned above the slider. The slider uses log
   travel so 1×–2× gets the same room as 2×–4×, and the nearest stop fills amber.
   In Vlog the rail uses the selected **back** lenses as one absolute scale
   (widest selected lens up to the set's digital capacity); lens stops switch
   the physical back lens and the front lens is not integrated.
5. **Bottom bar** — flat black strip. Left: Controls (tune), Clips, then the
   camera switcher. Centre: the recording configuration pill
   (`1080p · 30p · SINGLE` or `1080p · 30p · VLOG 2`).
   Right: the record/stop circle with `STANDBY` or the take timer below it.
   While recording, a pause/resume button sits to its left; the badge reads
   `PAUSED` and the timer freezes. Safe-area aware.
6. **Controls deck** — portrait: bottom sheet; landscape: full-height right
   panel. Semi-transparent neutral surface (the viewfinder stays visible) with
   opaque amber section headers and translucent card bodies. The top/bottom
   capture bars are hidden while it is open so no chrome shows through. It holds
   the **Lenses & profiles** card first, then video format, exposure, focus,
   audio, look, white balance, monitoring, image processing and diagnostics
   cards.
7. **Monitor cards** — histogram and waveform sit in the bottom-left corner of
   the actual viewfinder frame while enabled. In short landscape they are
   compact and side by side so the exposure column keeps usable size.
8. **Recording frame** — a 3 lp red border around the exact recorder frame,
   inside the inset preview box; all four sides stay visible on phones.

### Responsive behaviour

| Constraint | Behaviour |
|---|---|
| `width >= 720 lp` and `height >= 560 lp` | Full studio frame; exposure column 196 lp, zoom stops 60 lp, larger record ring |
| Everything else (phone portrait, short landscape) | Compact studio frame: 148 lp exposure column, 34 lp tools, 58 lp record ring; no clipped controls |
| Short landscape (`height < 480 lp`) | Dense studio frame: the top bar, bottom bar and zoom rail **overlay the image** instead of reserving height, so the viewfinder uses the full safe-area height. 30 lp tools, 48 lp record ring; exposure scales down and monitors go side by side |
| Narrow sheet (`width < 520 lp`) | Controls cards stack in one column |
| Wide sheet (`width >= 720 lp`) | Controls cards in three columns, panel docked right in landscape |

The preview keeps the recording aspect and is centred for every ratio. A 16:9
take on the 4:3-class tablet letterboxes above and below; portrait shows the
vertical frame in the centre between the top and bottom bars. In short
landscape the chrome overlays the image instead of reserving bands, so the
viewfinder keeps the full safe-area height and is much wider (a 16:9 frame
against the tall phone edges). The red border matches that rectangle exactly.

The texture is sampled with `FilterQuality.medium`: the GL surface is often
larger than the logical viewfinder, and low-quality downscaling produced visible
aliasing on phones in landscape.

### Motion and material

- Flat surfaces, 2 lp radii (numeric pills are full-round), 1 lp white-15 %
  borders, no blur, no gradients as decoration, no drop shadows.
- Selected controls fill amber `#C77A00`; unselected chrome is light grey
  `#C8C8C8` with dark text. Tool buttons are dark discs.
- The settings deck is the only large coloured surface: amber header bars on a
  near-opaque neutral body.
- Ink ripples are retained on tappable controls; there are no elevation or
  backdrop animations.

## 4. Screen states

### 4.1 Launch / no camera

- Black field with `SLATECAM` wordmark and tagline.
- Primary `Open camera` button.
- Before camera access is granted the primary action becomes
  `Grant camera access`, with a short explanation and no red error; granting it
  opens the viewfinder automatically.
- Bridge error message for a genuine failure (not permissions).
- Probe-mode message: preview unavailable while the prober owns the camera.

### 4.2 Live camera

- Top cluster, full-screen preview and capture bar as above.
- Recording state replaces the record core with a stop square, turns the timer
  red, draws a 3 lp red border around the recorder frame, and keeps both the
  capture bar and the Controls sheet usable.
- The take timer below the record circle is a telemetry readout. It rebuilds
  from `recordingSeconds` on the telemetry notifier (1–2 Hz), not from a
  full-state push, so it counts during the take without rebuilding the preview.
- Take feedback is a silent, centred cue over the viewfinder: `REC` with the
  format on start (1.2 s), `Saving clip` with the take duration and format while
  the encoder finalizes, then `Saved` with a check, the duration, format and
  clip file name (2.8 s). It is paired with a haptic tick. No sound is played,
  so the cue never bleeds into the microphone and works in silent mode.
- The Clips action closes the sheet, closes the camera and opens the media
  library; recording must be stopped first. Returning reopens the camera.
- Errors still use the temporary snackbar; a successful save is confirmed by
  the centre cue instead of a path snackbar.

### 4.3 Probe running

- Preview closes and the launch field shows the probe state.
- Capture controls are unavailable until the prober releases the camera.
- On completion the preview reopens and the report path appears in Device.

### 4.4 Future / gated states

- Probe does not support a feature: hide the control, or show a read-only row
  with `unavailable · reason` from probe data.
- Feature exists in code but is gated (today: HLG): show `10-bit HLG · gated` in
  Capture, not an enabled toggle.
- AI not installed: AI tab not shown until `:core:ai` reports capabilities.

### 4.5 Media library and playback

- Clips opens a full-screen library from the capture bar or the sheet header.
  The camera closes while reviewing and reopens on return.
- Grid: newest first, thumbnail, duration, resolution, size, date, free space.
  Empty and error states are explicit; Refresh re-queries MediaStore.
- Batch: Select clips (or long-press a tile) enters selection with check badges.
  Select all, Delete selected and Cancel sit in the header; the confirmation
  names the count and partial failures report `N of M clips deleted`. Each clip
  removes its MediaStore row and gyro sidecar.
- Player: play/pause, scrub, mute, previous/next frame, `F <n> · time` readout,
  current/total time, share via the system
  sheet, rename and delete with confirmation. Rename updates the MediaStore
  `DISPLAY_NAME`, keeps the clip in the `Movies/SlateCam` album and renames the
  gyro sidecar to the new base name. Deleting removes the MediaStore entry and
  the gyro sidecar, then refreshes the grid. Frame step uses the clip's detected
  frame rate and is disabled when the metadata has no rate.
- Clips are app-owned in `Movies/SlateCam`; the library never uploads anything.
  Recording targets the selected MediaStore volume (primary, SD card or USB),
  while the library lists `Movies/SlateCam` from every external volume.

### 4.6 Audio

- An **Audio** card follows Exposure in the Controls sheet: live input chips, the routed
  source/rate/channels, a stereo post-gain meter and an input-gain slider.
- The meter shows peak bars, an RMS marker, a slow peak hold and a CLIP badge
  that latches for two seconds. A silent input shows a NO SIGNAL hint after
  two seconds.
- Pre-roll metering runs while the camera is open; recording locks the input
  choice but gain stays live. Missing permission shows a Grant action; a failed
  input shows the error instead of pretending audio is present.
- Inputs are live-enumerated and hotplug-aware; only real capture routes are
  offered. The source line names `unprocessed`, `camcorder` or `mic`.

### 4.7 Vlog profiles card

- The **Vlog & profiles** tool in the Top tool bar (three-circle icon) toggles a
  compact card in the top-right of the viewfinder, left of the zoom rail so the
  slider stays usable.
- The card shows the current mode (`SINGLE LENS` or `VLOG · N LENSES`), active
  profile and lens count, and the line **One take across the set. Save profiles
  in Controls.** It contains the Single/Vlog chips, lens focal circles and
  profile chips.
- Lens taps follow the mode: Single switches the active camera; Vlog includes or
  excludes a lens. Vlog requires at least two lenses and the card shows that
  warning inline. Editing the set is blocked while recording, with an explicit
  hint.
- **Manage in Controls** closes the card and opens the Controls deck, where the
  Lenses & profiles card is now the first card and owns save/rename/delete.
- The bottom format pill always carries the mode (`1080p · 30p · SINGLE` or
  `1080p · 30p · VLOG 2`), so the feature is visible with the card closed. The
  card is a toggle, not permanent chrome; the mode status is always on.

### 4.8 First-run device scan

- After camera permission succeeds and the viewfinder opens on a device with no
  report, a one-time **Prepare this device** dialog explains the local scan,
  the approximate duration and the brief camera interruption.
- **Scan device** runs the prober with a full-screen progress view; **Skip for
  now** is remembered so the dialog does not return on every launch.
- The scan stores the newest report locally without opt-in. The opt-in switch
  only keeps archived report history for export.
- The **Diagnostics** card in the Controls deck shows **Scan device** directly while
  no lenses are known, so the setup remains reachable after Skip.
- Completion shows a toast with the discovered lens count; errors stay visible
  in the Diagnostics card and as a dismissible snackbar.

### 4.9 Settings, About and Help

- A gear in the top tool cluster opens a full-screen `SETTINGS` route; it refuses
  while recording so a take is never hidden behind it.
- **Storage** lists every MediaStore destination with free space and lets the
  operator select one; existing clips do not move.
- **Diagnostics** shows device key, camera, database version, report date and
  quirks, with Scan device, Export report and Reload database actions.
- **About** shows the installed `versionName (versionCode)` from the host plus
  the device database version and the local-only statement.
- **Help** lists the viewfinder gestures, exposure column, top tools, record
  ring and clip workflow; **Privacy** states that footage and reports never
  leave the device.
- There is one true-black theme; no theme toggle is shown because there is no
  second theme to select.


## 5. Element inventory

### 5.1 Top cluster

| Element | Current source | Status |
|---|---|---|
| Torch quick button | `torchAvailable`, `torchEnabled`, `torchMode` (`off`/`on`/`auto`), `setTorchMode`; Camera2 `FLASH_INFO_AVAILABLE` + `FLASH_MODE_TORCH` | Current |
| Output summary pill | `previewWidth`, `previewHeight`, `frameRate`, `tenBit` | Current |
| Recording timer | `recordingSeconds` | Current |
| Error pill | `recordingError`, `error` | Current |
| `SLATECAM` wordmark | launch screen only | Current |
| Camera ID / database version | Controls sheet footer | Current |
| ISO / shutter / WB readouts | `iso`, `shutterNs`, `whiteBalanceMode` in an aligned vertical stack | Current |
| Exposure mode readout | `exposureMode` (`AE/P/S/M`) | Current |
| Active lens readout | `activePhysicalCameraId` / lens focal | Current |
| AE / AF lock pills | `aeLocked`, `focusLocked`; taps toggle via `setAeLock` / `setFocusLock` | Current |
| Orientation toggle | `toggleOrientation` | Current |
| Viewfinder quality | `setPreviewQuality`, sensor-feed toggle | Current |
| Vlog & profiles | Toggles the viewfinder Vlog profiles card; `lensSetMode`, `shootProfiles` | Current |
| Thermal status | native thermal listener only stops recording; not in state | Future |
| Battery level | not exposed | Future |
| Free storage | not exposed | Future |
| Audio meters | Audio input card: post-gain, post-limiter peak/RMS, peak hold, clip latch | Current |
| GPS/timecode | not implemented | Future |

### 5.2 Right control rail

| Element | Behaviour | Status |
|---|---|---|
| Controls (`tune`) | opens the Controls deck | Current |
| Zoom / lens selector | vertical log-scale slider with quick-stop circles, a 6 lp track on a 12 lp groove and a 44–48 lp drag lane; the current zoom is a distinct outlined readout above the slider. In Vlog the scale integrates the selected back lenses (0.6× … max) and switches them at lens stops; front lenses stay separate | **Current** (`ZoomStopRail` / `_VlogZoomRail`) |
| Gallery | opens the MediaStore clip library | Current |
| Record / stop | `startRecording` / `stopRecording` | Current |
| Camera flip | switches to the opposite facing | Current |
| Readout stack | `MODE`, `ISO`, `SHUTTER`, `WB`, `LENS`; taps open Controls | Current |
| Lens chips | `selectLens` / `setLensInSet` inside the Controls deck | Current |
| Single / Vlog | `setLensSetMode` chips in the Controls deck's Lenses & profiles card | Current |
| Shoot profiles | `applyShootProfile` inside the Controls deck | Current |
| Mode selection | recording-mode card in the Controls deck | Current |
| Photo shutter | not in native API | Future |
| Headphone monitoring | capture meters ship; no playback monitor path | Future |

### 5.3 Video format card

| Row | Values | Native call |
|---|---|---|
| Resolution | Enabled families from the device (4K, 1440, 1080, 720, vendor sizes) | `selectRecordingMode` |
| Aspect ratio | 16:9, 4:3 circles | `selectRecordingMode` |
| Frame rate | Enabled rates at this size: 24/25/30, 48/50/60 slow motion, 100/120/200/240 high speed where proven | `selectRecordingMode` |
| Bit depth | 10-bit, 8-bit (when the combination exists) | `selectRecordingMode` |
| Codec | H.265 (HEVC), H.264 (AVC); 10-bit is H.265 only | `selectRecordingMode` |
| Dynamic range | SDR · BT.709 or HLG · BT.2020; HLG is 10-bit H.265 only | `selectRecordingMode` |
| Recommended profile | `Device recommends HLG10` or `Device recommends HDR10 · SlateCam records HLG10 or SDR`; never an HDR10 delivery label | report `dynamic_range.recommended_profile` |
| Colour space | Read-only line for the active mode: `BT.709` or `BT.2020`, plus `limited range` | derived from the transfer |
| Bitrate | VBR (system) or CBR 20/40/60/80/100 Mbps | `setRecordingBitrate` |
| Timelapse | Off, 0.5 s, 1 s, 2 s, 5 s, 10 s, 30 s; accelerated video, audio off | `setTimelapseInterval` |
| Storage | Primary, SD card or USB volume from MediaStore; selected destination persists and falls back to primary | `setStorageDestination` |

Rows with only one possible value are hidden; the active format is always in
the deck header. A refused bit depth, codec or transfer stays visible as a red
no-op chip with its probe/encoder reason in the tooltip; 10-bit and HLG also
print `10-bit unavailable · …` / `HLG unavailable · …` under their rows. Frame
rate chips use the actual mode reason. OIS/EIS chips stay visible with “This
lens does not advertise …” when the capability flag is false. Frame rates are grouped as standard (`23.976/24/25/29.97/30`),
slow motion (`48/50/59.94/60`) and high speed (`100/120/200/240`), with a
divider between groups. Every canonical rate is shown; a rate the active
resolution/aspect cannot record is disabled and red with a “not supported at
this resolution” tooltip. A resolution or depth change that removes the active
rate falls back to `30 → 25 → 24`, never to a high-speed mode. High-speed chips
carry an 8-bit / resolution note. NTSC chips name their 1000/1001 timing in the
tooltip.

A resolution is a family, not a fixed size. 4K 16:9 is 3840×2160; 4K 4:3 picks
the first enabled size from 3840×2880, 4096×3072 and 2880×2160. The native
catalog also derives families from the live stream map, so 2.7K, 1440p, 8K and
unusual 4:3 sizes appear without an app update. Changing aspect keeps the
family instead of dropping 4K to 1080. Frame-rate chips only show rates with an
enabled mode; the current rate stays visible for explanation.

The initial selection is **16:9 · 1080p-class · 30 fps**, preferring the 8-bit
SDR path and falling back to the closest enabled wide mode, then open-gate 4:3
when a camera does not offer a wide 1080 mode. Changing a row keeps the
other two where possible and falls back to the closest enabled combination. If
no size in the family/aspect is enabled, the console reports the bridge reason
and leaves the current mode alone. A mode is disabled when the camera stream is
missing, its per-size rate is unsupported, the probe has not verified 10-bit,
or no hardware encoder accepts the size/rate/depth/codec. Ten-bit SDR is HEVC
Main10 tagged BT.709 and does not open an HLG10 camera session; HLG remains the
HDR path and is probe-gated. H.264 is eight-bit only.

Bitrate is independent of size, rate and depth. **VBR** uses the system
variable-bitrate mode with the catalog's per-mode target (12 Mbps at 1080p,
40 Mbps at 4K, scaled by frame rate). **CBR** pins one of the fixed 20/40/60/80/
100 Mbps targets for predictable vlog and movie file sizes; 20–40 Mbps suits
1080p, 60–100 Mbps suits 4K. The choice persists across takes. 10-bit HLG keeps
the encoder's default rate control because setting an explicit mode forces an
8-bit Main stream on tested MediaTek encoders.

The Vlog set lists lenses as focal-length circles (`16mm`, `25mm`, `26mm`).
The same circles appear in the Lenses & profiles card in the Controls deck and in
the viewfinder Vlog profiles card.
In **Single lens** mode, tapping a circle switches the active lens (including a
probe-openable hidden lens); the active circle is amber. In **Vlog** mode,
tapping a circle includes or excludes that lens from the set; the facing letter
is prefixed only when two lenses share a focal length. While recording in Lens
set mode the card switches the active lens instead of editing membership.

### 5.3.1 Viewfinder gestures

| Gesture | Action |
|---|---|
| Tap on the image | Focus at that point; shows a 32 lp reticle for ~900 ms |
| Pinch with two fingers | Zoom between the camera's `zoomMin` and `zoomMax` |
| Swipe up on the image | Opens the Controls sheet |
| Swipe up on the capture bar | Opens the Controls sheet |
| Swipe down on the exposed viewfinder above the sheet | Closes the Controls sheet |
| Swipe down on the sheet handle or header | Closes the Controls sheet |
| Swipe down on a card body | Scrolls the card list; never closes the sheet |

The gesture area is the active image (the AspectRatio box), not the black bars,
HUD or console. Interactive overlays (zoom rail, exposure column, lens strip,
Vlog card) sit above the image gesture surface and claim their own drags, so a
vertical zoom-rail drag never opens the sheet and a new overlay automatically
shields the image gesture beneath it. Drag-to-close is limited to the handle,
header and exposed viewfinder; sliders and the card scroller keep every vertical
drag. In **CAF** and **AF** the tap sets `CONTROL_AF_REGIONS`; in AF it also
sends a one-shot trigger. In **MF** the tap is ignored because there is no depth
information for a manual diopter value.

### 5.4 Exposure card

| Element | Native call | Status |
|---|---|---|
| AE / P / S / M chips | `setExposureMode` | Current |
| ISO slider | `setIso` (manual M; auto in S) | Current |
| Shutter time slider | `setShutterNs` (S/M) | Current |
| Shutter angle presets | `setShutterAngle` | Current |
| Shutter floor indicator | core `ExposureLimits` (1/50 s or 1/60 s, flicker-derived) | Current |
| Shutter range | sensor minimum up to the ghost floor, logarithmic slider | Current |
| Exposure compensation / EV wheel | not in the Pigeon contract | Future |
| Zebra threshold for exposure | `setZebraThreshold`, 70/80/90/95/100 IRE chips | Current |
| AE lock | `setAeLock` | Current (AE/P) |

Metering pattern and meter speed are no longer operator controls. P uses a
fixed multi/centre-weighted pattern and a fixed response speed; AE is stock HAL
auto exposure; S drives ISO against the fixed shutter; M leaves exposure manual.
In AE, the controller holds exposure after convergence and releases it only on a
sustained scene change, so small movements do not pump ISO and shutter. The
`AE-L` toggle (`setAeLock`) is an operator override: it holds the lock until
released, even through scene changes. In P it also freezes the compensation bias
loop so the readouts cannot drift under a locked badge. S and M already hold
exposure, so the control is disabled there.
The shutter never goes slower than the ghost floor: 1/50 s (20 ms) in 50 Hz,
1/60 s (16.67 ms) in 60 Hz. The capture frame rate can tighten it further but
never loosen it. Faster speeds remain available across the rest of the sensor
range; the slider is logarithmic so each stop gets equal travel and the
viewfinder steppers move by one third of a stop. If HAL AE asks for a slower
exposure, the controller takes over at the floor and the ISO loop holds the
image. AE, P and S exposure transitions are temporally smoothed in the preview
and encoder; the analysis pass remains raw for metering and focus. The smoother
is bounded to ±1 EV with a 250 ms time constant. The exposure-mode pill is no longer in the bottom
dock; the mode chips live in the Exposure card.

In AE and P the HAL owns ISO and shutter. The controller republishes the
HAL-selected values as coalesced telemetry (one snapshot per ~100 ms window) so
the viewfinder ISO/shutter pills and the deck's Exposure card follow AE
convergence, including a torch-induced exposure change. The viewfinder exposure
column rebuilds from the telemetry notifier, not only from full-state pushes.
The viewfinder shutter pill always prints the live shutter fraction in every
mode, including AE and P; it never falls back to an `auto` placeholder. Every
readout pill keeps its label on the left and its value on the right.

### 5.5 Focus and stabilization card

The card sits after Exposure in the primary column.

| Element | Native call | Status |
|---|---|---|
| Focus mode (`CAF`, `AF`, `MF`) | `setFocusMode` | Current |
| Manual focus slider (only when `MF`) | `setFocusDiopters` | Current |
| Stabilization chips (`Off`, `OIS`, `EIS`; `Gyro` when installed) | `setStabilizationMode` | Current |
| Focus distance readout | `focusDiopters` / `focusMax` | Current (in MF) |
| Focus pull A/B marks and Start/Cancel | `setFocusPullPoint`, `startFocusPull`, `cancelFocusPull` | Current (MF) |
| AF lock | `setFocusLock` | Current (range + AF OFF) |

Focus modes are per sensor. Stabilization is one choice: `stabilizationModes`
contains `off` plus `ois`/`eis` only when Camera2 advertises them. `gyro` is a
reserved mode and appears only when a software gyro engine is installed; the
engine, not the UI, owns its support verdict and warp. A lens that only offers
`off` shows `MF` alone; a fixed-focus lens without `off` shows only the HAL
autofocus modes it supports. Continuous AF is the default when available.

**CAF** is the default wherever the lens reports `continuous_video` or
`continuous_picture`; a lens with only one-shot AF opens in AF, and MF is the
fallback for fixed-focus lenses. Focus modes are limited to what the active lens
advertises, and the choice persists across restarts. The app has no software AF
engine at present: SAF-C was removed after repeated field failures, and a
replacement must be designed and recorded in its own ADR first. There is no face
or eye tracking.

`AF-L` freezes the lens at its last reported distance: the request switches to
AF OFF with that distance while the UI keeps showing CAF/AF. Tapping the frame
while locked re-acquires at that point and freezes again at the new distance;
the lock indicator returns when the acquisition window ends. Unsupported modes stay disabled with a reason, and
unlocking resumes CAF or re-arms one-shot AF. Selecting another focus mode, moving the MF
slider or switching lenses releases the lock. ADR 0055.

| Tap to focus | needs metering region API | Future |
| Software AF algorithm | removed; needs a new design and ADR | Future |
| Focus peaking controls | Monitoring card | Current |

### 5.5.1 Orientation

The same widgets serve both orientations; nothing is duplicated per layout.

- **Landscape / wide:** the viewfinder is anchored to the left edge and fills
  the height. The same right control rail is used, with dense spacing on short
  screens; the zoom slider is integrated in the rail. Controls opens as a
  full-height panel docked to the right edge.
- **Portrait:** the viewfinder is anchored to the top, just below the status
  bar, so the image starts at the top of the screen. The readout stack floats at
  top-left and the right control rail overlays the right edge; no bottom band is
  reserved. The Controls sheet opens at 68 %. The viewfinder never crops: 16:9
  fills the full width as a 9:16 frame and 4:3 fills the width as a 3:4 frame;
  each is fitted to the available height, with 4:3 leaving a lower black gap.
  The red recording border wraps that exact frame (all four corners). Portrait
  offers `9:16` (vertical video, effective `1080×1920`) and `4:3` (sensor open
  gate, stays `1440×1080` and is letterboxed). Landscape offers `16:9` and `4:3`.
  Labels follow the display orientation; sizes follow the actual frame.
- **Preview/recording:** the GL layer renders the sensor-upright landscape frame
  for both preview and encoder. The MP4 orientation hint describes the take
  orientation; Flutter presents the preview with that same quarter turn and
  inversely rotates focus taps. Portrait clips therefore play back exactly as
  framed without a second pixel path.
- Rotating while idle updates the preview immediately. Deciding to rotate
  during a take applies after the clip is finalized: a recording never changes
  orientation mid-stream.
- The camera-flip action in the right control rail toggles front ↔ back using
  the exposed camera list; it disables when only one facing exists.
- Lens circles live in the Controls deck. Back lenses are one row of
  focal-length circles (`16mm`, `25mm`, `24mm`); front lenses are a separate
  row above, so the facing is obvious. Each circle is a direct `selectLens`
  call, including a probe-openable hidden ultrawide. It is enabled while
  recording only in Vlog mode.
- A circular rotate control beside the viewfinder-quality pill flips the app
  between portrait and landscape without reopening the camera.
- **Sensor feed (diagnostic):** the viewfinder-quality menu can bypass display
  rotation and crop to show the camera's native frame, marked by a
  `SENSOR FEED` pill. This is used to compare raw sensor orientation with the
  presented take. Its icon shows
  the destination orientation, and it uses the same bridge rotation path as a
  physical turn.

### 5.6 Look card

| Element | Native call | Status |
|---|---|---|
| Profile chips: Standard / SlateLook / Cine + user profiles, plus **New** | `setProfile`, `createPictureProfile` | Current |
| Rename / delete the active user profile | `renamePictureProfile`, `deletePictureProfile` | Current |
| Creative LUT selection / reload | `setCreativeLut`, `reloadLuts` | Current |
| Monitor LUT selection (preview only) | `setMonitorLut` | Current — separate slot, never reaches the encoder (ADR 0056) |
| LUT SAF picker | `importLut` through the system document picker | Current |
| Detail controls (V/H, crispening, highlight) | spatial detail pass | Future |
| Creative vignette | shader effect | Future |
| Colour-space menu (SDR/HLG) | gated by probe | Future |
| Recordable log / S-Gamut delivery | needs a truthful log container | Future |
| Automatic lens match | `LensMatch` from converged 3A metadata on switch; no user action | Current |
| ColorChecker capture workflow | maintainer-only `ColorCalibration` tooling; never exposed in the app (ADR 0037) | Dropped as a user feature |

### 5.6.1 Look card

| Element | Native call | Status |
|---|---|---|
| Built-in Standard / SlateLook / Cine + saved user profiles | `setProfile` | Current |
| Create / rename / delete user profile | `createPictureProfile`, `renamePictureProfile`, `deletePictureProfile` | Current |
| Black level −15…+15 | `setProfileSettings` | Current |
| Gamma preset | `setProfileSettings` | Current |
| Black gamma range + level | `setProfileSettings` | Current |
| Knee auto/manual, point/slope/max point/sensitivity | `setProfileSettings` | Current |
| Color mode | `setProfileSettings` | Current |
| Saturation, colour phase, colour depth R/G/B/C/M/Y | `setProfileSettings` | Current |
| Per-parameter reset icon → default for that control | `resetProfileParameter` | Current |
| Reset all parameters | `resetProfile` | Current |

Standard is the sensor pass-through: identity gamma/matrix/knee and no creative
LUT. SlateLook is a flat look with lifted shadows, a long highlight shoulder and
EOS Color v5-inspired warm separation. Cine adds S-Gamut/Cine-style colour
separation with more chroma and a gentle rolloff. Built-ins are read-only. Saved
user profiles are editable copies: editing a parameter persists it immediately,
selecting another profile keeps each look independent, and deleting the active
profile falls back to Standard. Every editor row has a reset icon that restores
that one parameter; **Reset all parameters** restores the whole profile to the
library defaults.

Creative LUT selection, import and reload run from the Look card. The import
picker copies a `.cube` file into app-private storage; imported files join one
shared library, listed as `None` plus each file. `Creative LUT` is baked into
both the preview and the recording. `Monitor LUT` is a second, independent
selection that applies only to the preview after the creative look, so the
operator can judge a display or client transform while the take keeps the
creative LUT or the untouched Standard profile. The monitor row stays available
under Standard; the creative row is disabled there because Standard is the
sensor pass-through. Both selections persist and fall back to off when the file
is removed.

Gamma presets are look curves in the delivery domain, not container transfers.
S-Log/HLG/S-Gamut gamut modes are not offered until a recordable-log delivery
exists. Detail controls are deferred.

### 5.6.2 White balance card

| Element | Native call | Status |
|---|---|---|
| White balance modes (Auto, Daylight, Cloudy, …) | `setWhiteBalanceMode` | Current |
| Manual white balance (2000–10000 K, tint ±100), sliders snap to the chosen preset; dragging enters manual | `setManualWhiteBalance` | Current |

White balance is a separate card so the Look card only owns the creative
profile; the device's input calibration is reported in Diagnostics.

### 5.6.3 Viewfinder resolution (in the preview)

| Element | Native call | Status |
|---|---|---|
| `VF Full / 1080p / 720p` pill, top-right over the preview | `setPreviewQuality` | Current |
| Exact preview output in the menu | `previewOutputWidth/Height` | Current |

The control sits in the viewfinder, not the console, because it only affects
what is displayed. The pill shows the active cap (`VF 720`); the menu lists Full,
1080p and 720p with the resolved output size and check mark. Full matches the
recording mode. The quality is a height cap that preserves the recording aspect;
the camera stream, encoder and recorded file stay at the recording mode, and
only the preview EGL surface and viewport change.

### 5.7 Monitoring card (no left rail)

| Element | Native call | Status |
|---|---|---|
| Framing guides | Dart overlay | Current |
| Zebra + threshold | `setZebra`, `setZebraThreshold` | Current |
| False colour | `setFalseColor` | Current |
| Focus peaking on/off | `setPeaking` | Current |
| Peaking sensitivity | `setPeaking` | Current |
| Peaking strength | `setPeaking` | Current |
| Histogram visibility | Dart overlay from state bins | Current |
| Waveform visibility | Dart overlay from state bins | Current |
| Guide types (thirds, centre, safe area, crosshair) | Monitoring card chips | Current |
| Level / horizon | Monitoring card toggle; rotation-vector roll with a green level state | Current |
| Peaking temporal decay | shader ping-pong buffer | Future |
| False-colour legend | Shader bands with IRE labels, top-right of the viewfinder | Current |
| Monitor size/opacity settings | 75–125% size and 30–100% opacity sliders when a monitor is on | Current |

All monitor toggles live in the Controls sheet's Monitoring card. Overlays render
over the preview, and the histogram/waveform cards stack at the bottom-left of
the image frame only while enabled. The histogram and waveform cross the bridge
as packed 16-bit little-endian bytes; the painters decode them at draw time, so
no boxed integer lists are built on the platform thread.
Framing guides draw one selected type, confined to the displayed image
rectangle: thirds, centre cross, a 5% safe-area inset, or a gapped crosshair.
They stay aligned with the recorded aspect when the preview is letterboxed.
The false-colour legend sits at the top-right of the viewfinder and names the
six shader bands (0–2, 2–15, 15–40, 40–55, 55–75, 75+ IRE). The Monitoring
card carries `Monitor size` (75–125%) and `Monitor opacity` (30–100%) sliders
for the histogram/waveform cards; both are preview-only. The `Level` toggle
draws a gravity horizon at the frame centre: fixed reference ticks plus a line
that rotates with roll and turns green within 0.4°. Devices without a rotation
sensor show the toggle disabled.

### 5.8 Capture tab

| Element | Native call | Status |
|---|---|---|
| Edge mode | `setEdgeMode` | Current; defaults to off |
| Noise reduction | `setNoiseReduction` | Current; defaults to off |
| Hot-pixel correction | `setHotPixelMode` | Current; defaults to fast |
| Chromatic aberration | `setAberrationMode` | Current; defaults to fast |
| Distortion correction | `setDistortionMode` | Current; defaults to high quality |
| Vignette correction (per sensor) | `setShadingCorrection` | Current |
| Antibanding | `setAntibanding` | Current |
| Output summary | preview size + frame rate from state | Current |
| HLG gate status | current bit depth + probe reason | Current |
| Vlog | Single lens vs shared-mode set (at least two) | **Current** |
| Single-lens switcher | lens circles switch the active lens, including probe-openable hidden lenses | **Current** |
| Video format | per-camera size/fps/bit-depth incl. 4K/1080p/720p, 16:9/4:3 and 4K 4:3 families, probe-gated | **Current** |
| Resolution / frame-rate selector | replaced by the recording-mode catalog | **Current** |
| Codec / bitrate selector | fixed HEVC; VBR (system) or fixed CBR targets | **Current** |
| Audio source and level | Audio input card: source, gain, limiter, stereo meter | **Current** (ADR 0028) |
| Stabilisation / OIS / EIS | one mode selector in the Focus & stabilization card; Gyro reserved | **Current** |
| RAW / DNG burst | Camera2 still capture not implemented | Future |
| Photo mode | not implemented | Future |

### 5.9 Diagnostics card

| Element | Native source | Status |
|---|---|---|
| Device key + camera | `deviceKey`, `cameraId` | Current |
| Database version | `deviceDatabaseVersion` | Current |
| Color calibration status/source | `deviceCalibrationActive`, `deviceCalibrationSource` | Current |
| Applied quirks | `deviceQuirks` | Current |
| Report status (`ready · 2d ago` / `not scanned`) | `deviceReportReady`, `deviceReportAtMs` | Current |
| First-run scan prompt (Scan / Skip, remembered) | `runDeviceReport`, `dismissDeviceReportPrompt` | Current |
| Run / scan again | `runDeviceReport` (no opt-in needed) | Current |
| Export report | `shareDeviceReport` → Android share sheet | Current |
| Keep report history (archive only) | `setDeviceReportOptIn` | Current |
| Reload database | `reloadDeviceDatabase` | Current |
| Last report path / error | `deviceReportPath`, `deviceReportError` | Current |
| Report upload / share | system share sheet only; no network client | Current |
| Quirk editor | database is reviewed JSON | Future |

A device with no report shows a one-time **Prepare this device** dialog after the
camera opens: Scan device or Skip for now. The choice is persisted natively.
The scan runs locally with the camera briefly closed and always stores the
newest `probe.json`; the **Keep report history** switch only controls archived
copies and is not required to scan. Export copies the latest report to a
temporary share directory and opens the system share sheet. Skipping leaves the
**Diagnostics** card with a direct **Scan device** action and the 10-bit lens gating
reason.

### 5.10 Future AI tab

Not shown while `:core:ai` reports unavailable.

| Element | Contract | Status |
|---|---|---|
| AI master opt-in | `AiConfig.enabled` | Future |
| Frame-rate cap / thermal budget | `AiFrameGate` | Future |
| Subject tracking overlay | `SubjectTrack` bounds | Future |
| Focus assist suggestion | `FocusSuggestion` | Future |
| Tracking target selection | AF region / UI tap | Future |
| Local assistant | separate text interface | Future |
| Model download / status | not designed | Future |

### 5.11 Media and future settings

| Element | Notes |
|---|---|
| Clip library / playback | Current: `:core:storage` MediaLibrary + Flutter clips screen |
| Export / share sheet | Current: Android share intent |
| Storage-free warning | Current: free space in the library header |
| Multi-select / batch delete | Future |
| Rename / album | Future |
| Proxy / transcode | Future |
| SD / USB-C SSD destination | Future |
| Theme/accent choice | optional later |
| Diagnostics / about | can consume probe and device DB |
| Help / gestures | after interaction model stabilises |

### 5.12 Automation keys

Defined in `lib/src/ui/ui_keys.dart`. Keys are stable, lowercase and dotted;
they are the preferred selector for widget tests and AI traversal.

| Key | Widget |
|---|---|
| `capture` | Root capture stack |
| `capture.launch` / `capture.launch.open` | Launch field / open-camera button |
| `capture.preview` | Full-screen preview |
| `capture.top` / `capture.rail` | Top cluster / right control rail |
| `capture.bottom` | Bottom action bar |
| `capture.exposure-rail` | Studio-left exposure column |
| `capture.quick.flash` | Torch toggle (disabled when the camera has no flash) |
| `capture.vlog` / `capture.vlog.card` | Vlog & profiles tool / viewfinder card |
| `capture.single-lenses` | Single-mode bottom lens strip |
| `capture.format` / `capture.readouts` | Format + shoot-mode pill / readout stack |
| `capture.rec` | Recording timer pill |
| `capture.take-cue` | Centre take cue (`REC` / `Saving clip` / `Saved`) |
| `capture.readout.iso` / `.shutter` / `.wb` | Exposure readouts |
| `capture.readout.mode` / `.lens` | Exposure mode and active lens readouts |
| `capture.readout.focus` | Focus-mode cycle pill |
| `capture.readout.ae-lock` / `.af-lock` | AE / AF lock pills |
| `capture.rotate` / `capture.vf-quality` | Orientation / viewfinder-quality menu |
| `capture.report.prompt` / `.prompt.scan` / `.prompt.skip` | First-run scan dialog |
| `capture.report.scan` | Full-screen scan progress overlay |
| `capture.record` / `capture.pause` / `capture.gallery` / `capture.flip` | Rail actions |
| `capture.controls` | Open the Controls deck |
| `capture.zoom` / `capture.monitors` | Rail zoom / analysis cards |
| `deck` / `deck.handle` / `deck.close` | Sheet surface / grip / close |
| `deck.record` | Record inside the sheet |
| `deck.scroll` | Sheet card scroller |
| `deck.card.<id>` | Card (`recording`, `lens-set`, `exposure`, `audio`, `look`, `white-balance`, `monitoring`, `focus`, `processing`, `device`, `recording-error`) |
| `deck.chip.<group>.<value>` | Choice chip inside a card |
| `deck.chip.creative-lut.<id>` / `deck.chip.monitor-lut.<id>` | Creative / preview-only monitoring LUT chips |
| `deck.lens.<cameraId>` | Header lens circle |
| `deck.report.run` / `.export` / `.reload` | Device report scan, export and database reload |

Every button also carries a `Semantics(button: true, label: …)` label; selected
chips expose `selected: true`.

## 6. Interaction rules

- Tapping a top readout opens the Controls sheet.
- Swiping up on the viewfinder or the capture bar opens the
  sheet; swiping down on the sheet, its handle, the exposed viewfinder above it,
  or the card list at its top closes it. Tapping the exposed viewfinder also
  closes it. In landscape the deck is a right-side panel: tap the exposed
  viewfinder or flick the panel right to close it. The record button never
  moves.
- The Lenses & profiles card in the Controls deck owns Single/Vlog, lens
  membership and shoot profiles. In Single mode a lens tap switches the active
  camera; in Vlog mode it includes or excludes the lens.
- The sheet stays live while recording; its header record button and the bottom
  capture bar are the same command.
- Sliders preview their value immediately and send the native command on release.
  Native state remains authoritative.
- Switching to S disables ISO editing but leaves shutter editing enabled.
- Switching to P disables manual ISO and shutter editing.
- Switching to M enables both.
- Native toggles (zebra, false colour, peaking) show the state returned by Kotlin,
  not a local guess.
- Local toggles (guides, histogram visibility, waveform visibility) only affect
  the Flutter overlay and are deliberately not part of the camera contract.
- When recording, the deck remains usable except for actions that would stop the
  camera (probe/reload that reopens the device).
- Errors are shown as a dismissible banner and remain in the deck where relevant.

## 7. Visual system

mcpro24fps field-monitor language: true black, flat neutral chrome, one warm
amber accent. No blue, no glass, no rainbow section colours.

| Token | Value |
|---|---|
| Background | `#000000` |
| Surface | `#141414` |
| Raised surface | `#1C1C1C` |
| Border | white 24 % |
| Chrome (light pill) | `#C8C8C8` |
| On chrome | `#111111` |
| Chrome (dark tool) | `#4A4A4A` at 70 % |
| Settings panel / header | `#A35D0F` / `#C76F07` |
| Accent / selected | `#E08B24` / `#C77A00` |
| On accent | `#1A1105` |
| Auto | `#3F7F6A` |
| Text | `#EDEDED` |
| Muted text | `#9C9C9C` |
| Recording / error | `#E5484D` |
| Success | `#55B87A` |

### Section accents

Card headers are amber; the small leading stripe uses one muted warm tone per
section. There are no Material-blue or pastel card washes.

| Section | Stripe |
|---|---|
| Video format | `#E08B24` |
| Lenses & profiles | `#C9A227` |
| Exposure | `#E08B24` |
| Audio | `#7FA88A` |
| Look | `#C9A227` |
| Focus & stabilization | `#E08B24` |
| Monitoring | `#D9B25F` |
| Image processing | `#C98A4B` |
| Diagnostics | `#9C9C9C` |

- Radii: 2 lp everywhere except numeric pills, which are full-round.
- Spacing: 3/4/8/12/16/24.
- Numeric readouts use tabular figures.
- Minimum touch target: 44 logical pixels (compact tool disks may draw smaller
  glyphs inside a 44 lp hit area).
- No blur, gradients or drop shadows on chrome. Gradients are reserved for the
  histogram and exposure scale.
- Icons: Material rounded/outlined, rendered in light grey or amber.

## 8. Implementation decision

The final implementation is:

- a black studio frame with a letterboxed centre preview;
- quick tools, format and orientation on the top bar;
- a direct left exposure column (AE/P/S/M, ISO, shutter, WB, focus, AUTO) with
  native steppers and cycle controls;
- record plus named zoom stops on the right;
- clips, camera flip and Controls on the bottom bar;
- one Controls deck, restyled as a dark panel with amber section headers;
- optional histogram/waveform cards and shader overlays on the preview;
- stable automation keys and semantic labels on every action;
- no AI tab and no reserved dead controls; future options live in this document
  and appear only when the native path exists.

`CameraState` and `SlateCamHostApi` remain the only bridge contract. Kotlin owns
camera state and recording logic; Flutter renders the snapshot and sends
commands. The reference study for the visual language is
[`../mcpro_ui.md`](../mcpro_ui.md).
