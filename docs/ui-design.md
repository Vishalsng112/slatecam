# SlateCam UI design

**Status:** implementation target for 1.0
**Scope:** portrait and landscape camera app for phones and tablets
**Source of truth:** Kotlin owns camera state; Flutter renders snapshots and sends commands

This document is the complete UI specification. It lists every current control,
groups the controls by task and fixes the layout. Visual language: Material 3
dark with a single cool accent, bottom-heavy Pixel Camera ergonomics, and
Apple-style translucent material so the viewfinder stays visible behind every
panel.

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
| Record & lens | Record, gallery, camera flip, lens, shoot mode | Bottom capture bar |
| Exposure | P/S/M, ISO, shutter time/angle, auto exposure | Readouts open Controls sheet; card in sheet |
| Focus | CAF / AF / MF / SAF, scenario, stabilization | Controls sheet card |
| Colour | Profile, LUT, white balance, calibration | Controls sheet card |
| Monitoring | Guides, zebra, false colour, peaking, histogram, waveform | Controls sheet card + overlay cards |
| Capture | Edge, noise reduction, antibanding, output format | Controls sheet card |
| Device | Device database, quirks, calibration state, reports | Controls sheet card (last) |
| Future AI | Subject tracking, focus assist, local assistant | Reserved |
| Media library | Clip library, playback, share/delete, free space | Clips screen |
| Settings | Theme, help, diagnostics, privacy | Reserved |

## 3. Final layout

The preview is always full-screen. Chrome is grouped into a top cluster and a
bottom capture bar; the full control surface is a translucent bottom sheet.

### Portrait

```text
┌─────────────────────────────────┐
│ 1280×960 · 24p · H.265 · 8b     │  format pill
│ [ISO 400] [1/50] [AWB]      ○VF │  readouts + rotate + VF quality
│                                 │
│                                 │
│          LIVE PREVIEW           │
│                                 │
│                                 │
│                         ┃ zoom  │
│ ┌──────────────────────┐┃ rail  │
│ │[Single][Lens set]  ▲ │┃       │  shoot card
│ │ (16mm)(25mm)(F24mm)  │[Controls]
│ └──────────────────────┘        │
│ ┌─────────────────────────────┐ │
│ │ [4K 16:9·24][4K 4:3·24] ... │ │
│ │  (gallery)   (record)  (flip)│ │
│ └─────────────────────────────┘ │
└─────────────────────────────────┘
```

### Landscape

Same widgets, one row shorter. The capture bar is centred (`maxWidth: 640`) so
it stays thumb-reachable on tablets. The shoot card sits above it with the same
mode switch, profile and lens circles; the mode carousel and shutter row remain
visible.

### Regions

1. **Top cluster (left)** — output format, record timer and error pills, then
   ISO / shutter / WB readout pills. Each readout opens the Controls sheet.
2. **Top cluster (right)** — orientation toggle and the `Full / 1080 / 720`
   viewfinder-quality menu.
3. **Live preview** — a 4:3/16:9 frame rotated to the display orientation and
   letterboxed; it is never cropped or stretched. Tap to focus, pinch to zoom.
   Guides and the focus reticle render here.
4. **Monitor cards** — histogram and waveform appear at the top-left below the
   readouts while enabled. They are translucent, no blur.
5. **Shoot card** — one translucent card above the capture bar with the
   Single / Lens set switch, the active profile name and the lens circles. It
   replaces the old standalone lens row and shoot-mode row, so lens choice stays
   one tap away without opening the sheet. Tap the profile label to expand the
   profile chips and the lens-set hint. The facing letter is prefixed when two
   lenses share a focal length.
6. **Controls pill** — opens the translucent Controls sheet. Swiping up on the
   viewfinder, the shoot card or the capture bar does the same; swiping down on
   the sheet, its header, the exposed viewfinder above it, or the card list at
   its top closes it.
7. **Capture bar** — translucent Material surface with:
   - Recording-mode carousel. One chip per enabled resolution/aspect/rate
     family; the active variant (SDR/HLG, codec, depth) is preserved when the
     family is chosen.
   - Gallery, record/stop and camera-flip actions. Record is 74 lp (64 lp on
     short screens) with a white ring and a red core; recording swaps the core
     for a rounded stop square. Shoot mode and profile live in the shoot card
     above, not in the bar.
8. **Zoom rail** — a compact vertical glass pill on the right edge: maximum at
   the top, minimum at the bottom, lens-switch ticks, and the current ratio in
   the thumb. It clears the top cluster and the capture bar.
9. **Recording frame** — a 3 lp red border around the exact recorder frame,
   drawn above the chrome.
10. **Controls sheet** — a fully transparent bottom sheet at 68 % height in
    portrait and 74 % in landscape. Rounded top corners, grip handle (drag down
    to close), compact header with record, shoot mode, lens circles, gallery and
    close, then the scrollable cards. The sheet has no tint, no backdrop blur
    and no barrier dim: the live image is visible through every card. The
    capture bar, shoot card, zoom rail and bottom scrim are hidden while it is
    open so only one control surface is visible. Cards use hairlines, text
    shadows and dark slider tracks for legibility instead of a panel fill.

### Responsive behaviour

| Constraint | Behaviour |
|---|---|
| Portrait phone | Viewfinder is anchored to the top just below the status bar, with the top readouts floating over it and a 196 lp bottom band (shoot card and capture bar); full-width 16:9 and 4:3; sheet at 68 % |
| Landscape phone (`height < 520 lp`) | Viewfinder is anchored to the left edge; the right letterbox carries the zoom rail and top-right tools; capture bar centred at 640 lp; shoot card above it; record 64 lp |
| Tablet / wide (`width >= 720 lp`) | Sheet cards in three columns; capture bar stays 640 lp |
| Narrow sheet (`width < 520 lp`) | Cards stack in one column |

The portrait bands are measured from the top of the safe area; the preview fits
the remaining rectangle with `BoxFit.contain`, so a 16:9 recording shown as the
9:16 portrait frame is a centred strip and a 4:3 frame is full width. The red
recording border is drawn inside the same rectangle, not around the full screen.

The capture bar never hides the record button. The sheet opens with a swipe up
from the viewfinder, the shoot card or the capture bar, and can always be closed
with the chevron, the system back gesture, a downward flick on the handle or a
downward pull on the header/card list.

### Controls sheet header (fixed)

| Element | Behaviour | Why it is fixed |
|---|---|---|
| Record circle | `startRecording` / `stopRecording` | Never scroll away from the shutter |
| Lens badges `B0` / `F1` | `setCameraId` | One tap per lens |
| Single `S` / Lens-set `L` | `setLensSetMode` | One tap, no menu |
| Mode ‹ › | Cycles enabled recording modes | Disabled modes are skipped |
| Status line | shoot mode, size, fps, bit depth | Read-only context |
| Gallery / close | `onOpenClips` / pop the sheet | Leaves the sheet explicitly |

The sheet body uses the same cards as before (recording mode, lens set and
profiles, exposure, audio, picture profile, monitoring, focus and stabilisation,
processing, last clip, device), now with a translucent glass body and a thin
section-colour stripe.

### Motion and material

- Panels use a 20–28 lp corner radius and a 1 lp white-12 % hairline.
- Chrome glass = translucent tint + `BackdropFilter` blur (20–28 sigma) + faint
  top-left highlight. The Controls sheet is the exception: it is fully
  transparent with no blur so picture-profile tuning is judged against the
  untouched preview. Cards inside it have no fill, only a hairline and the
  section stripe.
- Top and bottom gradient scrims keep white text legible on a bright scene and
  fade to transparent before the centre of the frame.
- Buttons use Material ink with a circular/rounded splash; no hard shadows.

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
- The Clips action closes the sheet, closes the camera and opens the media
  library; recording must be stopped first. Returning reopens the camera.
- Saved-clip path and gyro sample count appear as a temporary snackbar, not a
  permanent paragraph.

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
- Player: play/pause, scrub, mute, current/total time, share via the system
  sheet, delete with confirmation. Deleting removes the MediaStore entry and the
  gyro sidecar, then refreshes the grid.
- Clips are app-owned in `Movies/SlateCam`; the library never uploads anything.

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

### 4.7 First-run device scan

- After camera permission succeeds and the viewfinder opens on a device with no
  report, a one-time **Prepare this device** dialog explains the local scan,
  the approximate duration and the brief camera interruption.
- **Scan device** runs the prober with a full-screen progress view; **Skip for
  now** is remembered so the dialog does not return on every launch.
- The scan stores the newest report locally without opt-in. The opt-in switch
  only keeps archived report history for export.
- The viewfinder shoot card shows **Scan device** directly while no lenses are
  known, so the setup remains reachable after Skip.
- Completion shows a toast with the discovered lens count; errors stay visible
  in the Device card and as a dismissible snackbar.

## 5. Element inventory

### 5.1 Top cluster

| Element | Current source | Status |
|---|---|---|
| Output summary pill | `previewWidth`, `previewHeight`, `frameRate`, `tenBit` | Current |
| Recording timer | `recordingSeconds` | Current |
| Error pill | `recordingError`, `error` | Current |
| `SLATECAM` wordmark | launch screen only | Current |
| Camera ID / database version | Controls sheet footer | Current |
| ISO / shutter / WB readouts | `iso`, `shutterNs`, `whiteBalanceMode` | Current |
| Orientation toggle | `toggleOrientation` | Current |
| Viewfinder quality | `setPreviewQuality`, sensor-feed toggle | Current |
| Thermal status | native thermal listener only stops recording; not in state | Future |
| Battery level | not exposed | Future |
| Free storage | not exposed | Future |
| Audio meters | Audio card: post-gain, post-limiter peak/RMS, peak hold, clip latch | Current |
| GPS/timecode | not implemented | Future |

### 5.2 Capture bar and shoot card

| Element | Behaviour | Status |
|---|---|---|
| Record / stop | `startRecording` / `stopRecording` | Current |
| Gallery | opens the MediaStore clip library | Current |
| Camera flip | switches to the opposite facing | Current |
| Shoot card | viewfinder card above the capture bar: mode, profile and lens circles | **Current** |
| Lens chips | `selectLens` per exposed lens (switch) or `setLensInSet` (lens set membership) | Current |
| Single / Lens set | `setLensSetMode` in the shoot card and the sheet header | Current |
| Shoot profiles | `applyShootProfile` from the expanded shoot card / sheet card | Current |
| Mode carousel | `selectRecordingMode` per enabled family | Current |
| Controls pill | opens the Controls sheet; swipe up also opens | Current |
| ISO / shutter / WB readouts | open the Controls sheet | Current |
| Photo shutter | not in native API | Future |
| Zoom / lens selector | vertical log-scale zoom rail: min/max labels, lens-switch ticks, thumb readout; tap or drag anywhere | **Current** (`ZoomPlugin`) |
| Headphone monitoring | capture meters ship; no playback monitor path | Future |

### 5.3 Recording mode card

| Row | Values | Native call |
|---|---|---|
| Resolution | Enabled families from the device (4K, 1440, 1080, 720, vendor sizes) | `selectRecordingMode` |
| Aspect | 16:9, 4:3 circles | `selectRecordingMode` |
| Frame rate | Enabled rates at this size (24/25/30 plus 48/50/60/120/240 where proven) | `selectRecordingMode` |
| Bit depth | 10-bit, 8-bit (when the combination exists) | `selectRecordingMode` |
| Codec | H.265 (HEVC), H.264 (AVC); 10-bit is H.265 only | `selectRecordingMode` |
| Transfer | SDR, HLG; HLG is 10-bit H.265 only | `selectRecordingMode` |
| Bitrate | VBR (system) or CBR 20/40/60/80/100 Mbps | `setRecordingBitrate` |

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

The lens set lists lenses as focal-length circles (`16mm`, `25mm`, `26mm`).
The same circles appear in the viewfinder shoot card and in the Controls sheet.
In **Single lens** mode, tapping a circle switches the active lens (including a
probe-openable hidden lens); the active circle is amber. In **Lens set** mode,
tapping a circle includes or excludes that lens from the set; the facing letter
is prefixed only when two lenses share a focal length. While recording in Lens
set mode the card switches the active lens instead of editing membership.

### 5.3.1 Viewfinder gestures

| Gesture | Action |
|---|---|
| Tap on the image | Focus at that point; shows a 32 lp reticle for ~900 ms |
| Pinch with two fingers | Zoom between the camera's `zoomMin` and `zoomMax` |
| Swipe up on the image | Opens the Controls sheet |
| Swipe up on the shoot card or capture bar | Opens the Controls sheet |
| Swipe down on the sheet or the exposed viewfinder above it | Closes the Controls sheet |

The gesture area is the active image (the AspectRatio box), not the black bars,
HUD or console. In hardware AF modes the tap sets `CONTROL_AF_REGIONS` and sends a
one-shot AF trigger; in **SAF** it moves the software focus ROI and restarts the
search. In **MF** the tap is ignored because there is no depth information for a
manual diopter value.

### 5.4 Exposure card

| Element | Native call | Status |
|---|---|---|
| AE / P / S / M chips | `setExposureMode` | Current |
| ISO slider | `setIso` (manual M; auto in S) | Current |
| Shutter time slider | `setShutterNs` (S/M) | Current |
| Shutter angle presets | `setShutterAngle` | Current |
| Shutter floor indicator | core `ExposureLimits` (1/50 s or 1/60 s, flicker-derived) | Current |
| Exposure compensation / EV wheel | not in the Pigeon contract | Future |
| Zebra threshold for exposure | `setZebra` only takes on/off | Future |

Metering pattern and meter speed are no longer operator controls. P uses a
fixed multi/centre-weighted pattern and a fixed response speed; AE is stock HAL
auto exposure; S drives ISO against the fixed shutter; M leaves exposure manual.
In AE, the controller holds exposure after convergence and releases it only on a
sustained scene change, so small movements do not pump ISO and shutter.
The shutter never goes below the active flicker floor: 1/50 s (20 ms) in 50 Hz,
1/60 s (16.67 ms) in 60 Hz. The capture frame rate can tighten it further but
never loosen it. If HAL AE asks for a slower exposure, the controller takes over
at the floor and the ISO loop holds the image. The exposure-mode pill is no longer in the bottom
dock; the mode chips live in the Exposure card.

### 5.5 Focus and stabilisation card

The card sits after Exposure in the primary column.

| Element | Native call | Status |
|---|---|---|
| Focus mode (`CAF`, `AF`, `MF`, `SAF`) | `setFocusMode` | Current |
| Manual focus slider (only when `MF`) | `setFocusDiopters` | Current |
| Shooting scenario (`Interview`, `Vlogging`, `Wedding`, `Cinematic`) | `setFocusScenario` | Current |
| Shift sensitivity (0–100%) | `setFocusShiftSensitivity` | Current |
| Transition speed (0–100%) | `setFocusTransitionSpeed` | Current |
| Stabilisation chips (`Off`, `OIS`, `EIS`; `Gyro` when installed) | `setStabilizationMode` | Current |
| Focus distance readout | `focusDiopters` / `focusMax` | Current (in MF/SAF) |

Focus modes are per sensor. Stabilisation is one choice: `stabilizationModes`
contains `off` plus `ois`/`eis` only when Camera2 advertises them. `gyro` is a
reserved mode and appears only when a software gyro engine is installed; the
engine, not the UI, owns its support verdict and warp. A lens that only offers
`off` shows `MF` alone; a fixed-focus lens without `off` shows only the HAL
autofocus modes it supports. Continuous AF is the default when available.

**SAF** is the software contrast autofocus. It is shown only when the lens
reports a focus range (`LENS_INFO_MINIMUM_FOCUS_DISTANCE > 0`). CAF is the
default on every lens that reports it; SAF is selected explicitly, either by
tapping it or by choosing a shooting scenario. Selecting a scenario activates
SAF and applies the scenario's two normalized values; the sliders can then be
fine-tuned. A scenario chip is highlighted only while SAF is active, so a saved
preset cannot look like the current hardware mode. The card shows a hint when a
hardware focus mode is active, because shift sensitivity and transition speed
only affect SAF. The scenario/settings and the focus choice persist across
restarts. There is no face or eye tracking.
| Tap to focus | needs metering region API | Future |
| AF lock button | probe has lock flags, not wired | Future |
| Hybrid CDAF | hill-climb focus engine | Future |
| Focus peaking controls | Monitoring card | Current |

### 5.5.1 Orientation

The same widgets serve both orientations; nothing is duplicated per layout.

- **Landscape / wide:** the viewfinder is anchored to the left edge and fills
  the height; the right letterbox carries the zoom rail and top-right tools.
  The capture bar is centred at `maxWidth: 640` and the Controls sheet opens
  from the bottom at 74 % height.
- **Portrait:** the viewfinder is anchored to the top, just below the status
  bar, so the image starts at the top of the screen. The top readouts float over
  it and a 196 lp bottom band holds the shoot card and capture bar; the
  Single / Lens set switch is in the card and the sheet header. The capture bar
  is full-width and the Controls sheet opens at 68 %. The viewfinder never
  crops: 16:9 fills the full width as a 9:16 frame and 4:3 fills the width as a
  3:4 frame; each is fitted to the available height, with 4:3 leaving a lower
  black gap. The bottom chrome uses a single-line lens row inside the shoot
  card, a 30 lp mode carousel and a 58 lp record button to keep the 16:9 frame
  full-width. The red recording border wraps that
  exact frame (all four corners). Portrait offers
  `9:16` (vertical video, effective `1080×1920`) and `4:3` (sensor open gate,
  stays `1440×1080` and is letterboxed). Landscape offers `16:9` and `4:3`.
  Labels follow the display orientation; sizes follow the actual frame.
- **Preview/recording:** the GL layer renders the sensor-upright landscape frame
  for both preview and encoder. The MP4 orientation hint describes the take
  orientation; Flutter presents the preview with that same quarter turn and
  inversely rotates focus taps. Portrait clips therefore play back exactly as
  framed without a second pixel path.
- Rotating while idle updates the preview immediately. Deciding to rotate
  during a take applies after the clip is finalized: a recording never changes
  orientation mid-stream.
- The camera-flip action in the capture bar toggles front ↔ back using the
  exposed camera list; it disables when only one facing exists.
- A lens chip row sits above the capture bar. Back
  lenses are one row of focal-length chips (`16mm`, `25mm`, `24mm`); front
  lenses are a separate row above, in the info-blue accent (`F 24mm`), so the
  facing is obvious. Each chip is a direct `selectLens` call, including a
  probe-openable hidden ultrawide. It is enabled while recording only in Lens
  set mode.
- A circular rotate control beside the viewfinder-quality pill flips the app
  between portrait and landscape without reopening the camera.
- **Sensor feed (diagnostic):** the viewfinder-quality menu can bypass display
  rotation and crop to show the camera's native frame, marked by a
  `SENSOR FEED` pill. This is used to compare raw sensor orientation with the
  presented take. Its icon shows
  the destination orientation, and it uses the same bridge rotation path as a
  physical turn.

### 5.6 Picture profile card

| Element | Native call | Status |
|---|---|---|
| Profile chips: Standard / SlateLook / Cine + user profiles, plus **New** | `setProfile`, `createPictureProfile` | Current |
| Rename / delete the active user profile | `renamePictureProfile`, `deletePictureProfile` | Current |
| White balance mode | `setWhiteBalanceMode` | Current |
| Manual white balance (2000–10000 K, tint ±100), sliders snap to the chosen preset; dragging enters manual | `setManualWhiteBalance` | Current |
| Input calibration status | device database / InputProfile | Current (display only) |
| Creative LUT selection / reload | `setCreativeLut`, `reloadLuts` | Future (native path exists, UI hidden) |
| LUT SAF picker | requires plugin/native picker | Future |
| Detail controls (V/H, crispening, highlight) | spatial detail pass | Future |
| Creative vignette | shader effect | Future |
| Colour-space menu (SDR/HLG) | gated by probe | Future |
| Recordable log / S-Gamut delivery | needs a truthful log container | Future |
| Automatic lens match | `LensMatch` from converged 3A metadata on switch; no user action | Current |
| ColorChecker capture workflow | maintainer-only `ColorCalibration` tooling; never exposed in the app (ADR 0037) | Dropped as a user feature |

### 5.6.1 Picture profile card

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
| White balance modes | `setWhiteBalanceMode` | Current |
| Manual white balance (2000–10000 K, tint ±100), sliders snap to the chosen preset; dragging enters manual | `setManualWhiteBalance` | Current |

Standard is the sensor pass-through: identity gamma/matrix/knee and no creative
LUT. SlateLook is a flat look with lifted shadows, a long highlight shoulder and
EOS Color v5-inspired warm separation. Cine adds S-Gamut/Cine-style colour
separation with more chroma and a gentle rolloff. Built-ins are read-only. Saved
user profiles are editable copies: editing a parameter persists it immediately,
selecting another profile keeps each look independent, and deleting the active
profile falls back to Standard. Every editor row has a reset icon that restores
that one parameter; **Reset all parameters** restores the whole profile to the
library defaults.

Creative LUT selection and reload are not exposed while the LUT workflow is
deferred; the native `setCreativeLut` / `reloadLuts` paths stay in the bridge.

Gamma presets are look curves in the delivery domain, not container transfers.
S-Log/HLG/S-Gamut gamut modes are not offered until a recordable-log delivery
exists. Detail controls are deferred.

### 5.6.2 Viewfinder resolution (in the preview)

| Element | Native call | Status |
|---|---|---|
| `VF Full / 1080 / 720` pill, top-right over the preview | `setPreviewQuality` | Current |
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
| Zebra | `setZebra` | Current |
| False colour | `setFalseColor` | Current |
| Focus peaking on/off | `setPeaking` | Current |
| Peaking sensitivity | `setPeaking` | Current |
| Peaking strength | `setPeaking` | Current |
| Histogram visibility | Dart overlay from state bins | Current |
| Waveform visibility | Dart overlay from state bins | Current |
| Guide types (thirds, centre, safe area, crosshair) | not wired | Future |
| Level / horizon | not wired | Future |
| Peaking temporal decay | shader ping-pong buffer | Future |
| False-colour legend | UI only | Future |
| Monitor size/opacity settings | UI only | Future |

All monitor toggles live in the Controls sheet's Monitoring card. Overlays render
over the preview, and the histogram/waveform cards appear only while enabled.
Framing guides draw only the thirds grid lines, confined to the displayed image
rectangle, so they stay aligned with the recorded aspect when the preview is
letterboxed.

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
| Lens set | Single lens vs shared-mode set (at least two) | **Current** |
| Single-lens switcher | lens circles switch the active lens, including probe-openable hidden lenses | **Current** |
| Recording mode | per-camera size/fps/bit-depth incl. 4K/1080p/720p, 16:9/4:3 and 4K 4:3 families, probe-gated | **Current** |
| Resolution / frame-rate selector | replaced by the recording-mode catalog | **Current** |
| Codec / bitrate selector | fixed HEVC; VBR (system) or fixed CBR targets | **Current** |
| Audio source and level | Audio card: input, source, gain, limiter, stereo meter | **Current** (ADR 0028) |
| Stabilisation / OIS / EIS | one mode selector in Focus & stabilisation card; Gyro reserved | **Current** |
| RAW / DNG burst | Camera2 still capture not implemented | Future |
| Photo mode | not implemented | Future |

### 5.9 Device card

| Element | Native source | Status |
|---|---|---|
| Device key + camera | `deviceKey`, `cameraId` | Current |
| Database version | `deviceDatabaseVersion` | Current |
| Calibration status/source | `deviceCalibrationActive`, `deviceCalibrationSource` | Current |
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
shoot card with a direct **Scan device** action and the 10-bit lens gating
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
| `capture.top` / `capture.bottom` | Top cluster / capture bar |
| `capture.format` / `capture.readouts` | Format pill / readout row |
| `capture.rec` | Recording timer pill |
| `capture.readout.iso` / `.shutter` / `.wb` | Exposure readouts |
| `capture.rotate` / `capture.vf-quality` | Orientation / viewfinder-quality menu |
| `capture.lens.<cameraId>` | Lens chip |
| `capture.lens` | Lens chip row |
| `capture.shoot` / `.shoot.single` / `.shoot.set` | Shoot-mode row and chips in the card |
| `capture.shoot.card` | Viewfinder shoot card |
| `capture.shoot.card.toggle` | Expand/collapse the profile chips |
| `capture.shoot.profile.<id>` | Shoot profile chip inside the expanded card |
| `capture.shoot.scan` | Scan-device action in an unscanned shoot card |
| `capture.report.prompt` / `.prompt.scan` / `.prompt.skip` | First-run scan dialog |
| `capture.report.scan` | Full-screen scan progress overlay |
| `capture.mode.<resolution>-<aspect>-<fps>` | Mode-carousel family chip |
| `capture.record` / `capture.gallery` / `capture.flip` | Shutter row |
| `capture.controls` | Open Controls sheet |
| `capture.zoom` / `capture.monitors` | Zoom rail / analysis cards |
| `deck` / `deck.handle` / `deck.close` | Sheet surface / grip / close |
| `deck.record` | Record inside the sheet |
| `deck.scroll` | Sheet card scroller |
| `deck.card.<id>` | Card (`recording`, `lens-set`, `exposure`, `audio`, `picture-profile`, `monitoring`, `focus`, `processing`, `device`, `last-clip`) |
| `deck.chip.<group>.<value>` | Choice chip inside a card |
| `deck.lens.<cameraId>` | Header lens circle |
| `deck.mode.previous` / `.next` | Mode stepper |
| `deck.report.run` / `.export` / `.reload` | Device report scan, export and DB reload |

Every button also carries a `Semantics(button: true, label: …)` label; selected
chips expose `selected: true`.

## 6. Interaction rules

- Tapping a top readout opens the Controls sheet.
- Swiping up on the viewfinder, the shoot card or the capture bar opens the
  sheet; swiping down on the sheet, its handle, the exposed viewfinder above it,
  or the card list at its top closes it. Tapping the exposed viewfinder also
  closes it. The record button never moves.
- The shoot card shows the Single / Lens set mode, the active shoot profile and
  every exposed lens. Tap the profile label to expand the profile chips and the
  lens-set hint. In Single lens mode a lens tap switches the active camera; in
  Lens set mode it includes or excludes the lens.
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

Material 3 dark, one cool accent, true-black camera background.

| Token | Value |
|---|---|
| Background | `#000000` |
| Surface | `#0B0D10` |
| Raised surface | `#15181D` |
| Glass tint | `#7A0C0E12` |
| Strong glass (sheet) | `#C40C0E12` |
| Glass hairline | white 18 % |
| Accent / selected | `#D3E3FD` |
| On accent | `#062E6F` |
| Text | `#F1F3F4` |
| Muted text | `#AEB3BC` |
| Recording / error | `#FF5252` |
| Success | `#6DD58C` |
| Info / focus | `#A8C7FA` |

### Section accents

Each `DeckCard` carries one muted accent, rendered as a 3 lp left stripe and the
card title colour:

| Section | Accent |
|---|---|
| Recording mode | `#D3E3FD` |
| Lens set & profiles | `#9BD9B4` |
| Exposure | `#A8C7FA` |
| Audio | `#7FD8CE` |
| Picture profile | `#D0BCFF` |
| Focus & stabilisation | `#8FD3E8` |
| Monitoring | `#F2B8D0` |
| Processing | `#FFB68A` |
| Device | `#C4C7C5` |
| Last clip | `#C9E88A` |

- Radii: 20 cards, 14 controls, 28 capture bar/sheet, pill for chips.
- Spacing: 4/8/12/16/24.
- Numeric readouts use tabular figures.
- Minimum touch target: 44 logical pixels.
- Glass: translucent tint + backdrop blur + top-left highlight + hairline.
- Scrims: top and bottom gradients, fading before the frame centre.
- Icons: Material rounded/outlined (`tune`, `photo_library`, `cameraswitch`,
  `screen_rotation`, `visibility`, `fiber_manual_record`).

## 8. Implementation decision

The final implementation is:

- a full-bleed preview in portrait and landscape;
- a compact top cluster (format, readouts, rotation, viewfinder quality);
- a translucent bottom capture bar with the shoot card (lens set & profiles,
  lens circles), mode carousel, gallery, record and camera flip;
- one translucent Controls sheet holding the recording-mode, lens-set,
  exposure, audio, picture-profile, monitoring, focus, processing, last-clip and
  device cards;
- optional histogram/waveform cards and shader overlays on the preview;
- stable automation keys and semantic labels on every action;
- no AI tab and no reserved dead controls; future options live in this document
  and appear only when the native path exists.

`CameraState` and `SlateCamHostApi` remain the only bridge contract.
