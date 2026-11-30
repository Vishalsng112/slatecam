# mcpro24fps UI study

**Purpose:** record the real, on-device UI of **mcpro24fps** so SlateCam's UI can
be rebuilt around the same visual and interaction principles.

**How this was collected:** mcpro24fps `044dl` (versionCode 440015) was installed
and driven on both bench devices over ADB. Screenshots and `uiautomator` dumps
were taken on:

| Device | Model | Display | Role |
|---|---|---|---|
| `ef9be99a` | OnePlus OPD2415 | 3392×2400 landscape, 420 dpi | tablet |
| `6HRSYLPBJZDYYL4X` | POCO `2311DRK48I` | 1220×2712 portrait, 480 dpi | phone |

The app is the property of its author. Only layout, colour and behaviour were
studied; no mcpro assets, icons, strings or code are copied into SlateCam.

---

## 1. The one-sentence summary

mcpro24fps looks like a **broadcast field monitor that happens to record**: a
black, square, flat, amber-accented control surface wrapped around a letterboxed
image, with every important value visible at once and every cluster anchored to a
screen edge instead of floating in the middle.

It does **not** look like a Material app. There is no blue, no rounded card
stack, no frosted glass, no drop shadow and no bottom navigation.

---

## 2. Visual language

### 2.1 Palette

Sampled from the live settings and capture surfaces:

| Token | Value | Use |
|---|---|---|
| Canvas | `#000000` | letterbox, gaps, launch |
| Preview surround | `#000000` | same black; the image floats in it |
| Panel amber (base) | `#A35D0F` | settings panel body |
| Panel amber (header/active) | `#C76F07` | accordion header, selection |
| Panel amber (deep) | `#9E5906` | panel backing behind rows |
| Chrome fill (light) | `#C8C8C8` at ~90 % | ISO/shutter pills, zoom stops, record ring |
| Chrome fill (dark) | `#4A4A4A` at ~85 % | circular tool buttons |
| Selected chrome | `#C77A00` | active zoom stop, active mode letter |
| Auto/active green | `#3F7F6A` | the single `Auto` pill |
| Text on amber | `#FFFFFF` | settings rows |
| Text on chrome | `#111111` | values inside light pills |
| Muted text | `#9A9A9A` | disabled rows, secondary labels |
| Record red | `#C0392B` | only the record glyph/state |
| Media background | `#111111` | gallery surface |

Rules:

- **One accent family, not six.** Everything selected is amber/orange. The only
  other hue is a muted teal on the `Auto` button and green on the audio scale.
- **Light chrome on black, dark text on light chrome.** Controls are usually
  light grey pills, not dark glass cards.
- **The settings panel is inverted:** deep amber fill with white text. It is the
  only large coloured surface in the app, so opening it is unmistakable.
- **No gradients, no blur, no elevation.** Gradients appear only inside the
  histogram and the exposure scale, never as decoration.

### 2.2 Shape and material

- Rectangles are square or 2–4 px rounded. Pills are full-round only when they
  represent a single numeric value (`ISO 333 / 1/33`, `x4.0`).
- Circular buttons are used for tools (flash, grid, rotate, record). They are
  filled flat with a 1 px light keyline, never outlined glass.
- Panels are edge-docked and opaque. Nothing floats in the middle of the image.
- Borders are 1 px and low-contrast; separation comes from fill value, not from
  shadows.
- Text is compact, mostly 12–16 px, with tabular numerals for ISO, shutter,
  zoom and time.

### 2.3 Typography

- Plain sans serif throughout; no display faces.
- Values are larger than labels; labels are often implied by position or icon.
- Status text is a two-line sentence in a grey box
  (`30fps, 1440x1088, 50Mbps;` / `Default, 192kbps;`).
- The settings panel uses sentence case in rows and UPPER CASE in accordion
  headers.

---

## 3. Main capture screen

### 3.1 Geometry (landscape / tablet)

The screen is divided into four zones over a black canvas:

```text
┌──────────────────────────────────────────────────────────────────────┐
│ (flash)(lamp)(sliders)(gauge)   ┌ histogram ┐   30fps, 1440x1088,    │
│                                 │ RGB curve │   50Mbps;              │
│                                 │ scale+bar │   Default, 192kbps;   │
│                                 └───────────┘                        │
│ ┌───────────────┐                                    ┌───────────┐  │
│ │ AE-lock  (A)  │                                    │   00:00   │  │
│ │ ISO 333       │                                    │  (record) │  │
│ │ 1/33          │            LETTERBOXED              └───────────┘  │
│ │ EV 0     - +  │              PREVIEW                x10.0         │
│ │ (Auto) (lock) │                                     x4.0          │
│ │ zebra   ND    │                                     x2.0   A      │  │
│ └───────────────┘                                     x1.5   T      │
│                                                       x1.0   M      │
│                                                              Max     │
│ (gallery)(lock)(…)                              (gallery)(gear)(video)(mic) │
└──────────────────────────────────────────────────────────────────────┘
```

- **Top-left:** a 2×2 grid of flat circular quick tools (flash/torch,
  light/lamp, image controls, settings/gauge).
- **Top-centre/left-of-centre:** a live RGB histogram with a false-colour scale
  strip and an audio level bar underneath.
- **Top-right of the top block:** two lines of plain status text on a grey
  rectangle (video format and audio format). It is not a pill.
- **Left edge:** the exposure column. It hangs off the left edge, with the
  labels clipped by the bezel in portrait. Elements top→bottom:
  1. round AE-lock (`A` with an arrow/lock),
  2. ISO/shutter pill on two lines,
  3. EV pill with a small icon,
  4. `−` / `+` circular steppers,
  5. `Auto` pill (teal),
  6. round AE lock,
  7. round zebra toggle and ND/iris toggle.
- **Right edge:** a record circle with a large `00:00` timer above it, then the
  zoom arc: a thin curved scale with round stop buttons `x10.0`, `x4.0`,
  `x2.0`, `x1.5`, `x1.0`, active stop amber. Outside the arc is a vertical
  column of mode letters `A`, `T`, `M`, `Max` in rectangular blocks, the active
  one amber.
- **Bottom-left:** three round/square tool buttons — media grid, screen lock,
  more (`…`).
- **Bottom-right (tablet):** four panel tabs: gallery, settings (gear), video,
  audio (mic). The currently open panel is highlighted amber.

### 3.2 Geometry (phone / portrait)

The same fixed layout is squeezed into a portrait phone:

- The preview becomes a tall centre strip; the black bands above and below hold
  the controls.
- The left exposure column and the right zoom arc/mode column remain in the same
  relative positions.
- The right mode column is **partially clipped** by the 1220 px width
  (`A/T/M/Max` blocks run off the right edge). This is not a responsive redesign;
  it is a landscape UI displayed in portrait.
- Conclusion for SlateCam: **copy the language, not the clipping.** Keep the same
  anchors, but compress or relocate clusters for narrow widths.

### 3.3 Behaviour

- Everything is **direct**: ISO/shutter/WB/focus/zoom/mode are adjusted from the
  main screen, not from a first-level menu.
- Values are **stepped**, not slid, in the main column (`−`/`+` circles).
- The preview is **never cropped**; black letterbox bars are part of the design.
- The UI stays visible while recording; the timer counts in place.
- Quick access buttons, the top block position, and every cluster can be set to
  `Always show`, auto-hide, or hidden in `INTERFACE` settings.

---

## 4. Settings / panels

### 4.1 Panel mechanics

- Tapping the gear or a bottom-right tab docks an **opaque amber panel** to the
  right edge. In landscape it occupies about 28 % of the width and the preview
  remains visible (not dimmed) on the left.
- It is a single scrolling column of **accordion sections**. Only headers are
  visible until expanded; one or more can be open at once.
- Every row is `label` (left) + `value` (centre, on a lighter amber block) +
  `›` / `‹ ›` steppers on the right.
- Dropdowns use a small chevron `⌄`; numeric choices use left/right arrows that
  cycle values in place. There is no separate dialog for most settings.
- The panel has no close button. Tapping the preview closes it; the active
  bottom tab highlights amber.
- A modal picker (for resolution/fps) is a translucent amber overlay with an
  `×` close and an `Apply` button.

### 4.2 Global settings sections

`VIEWFINDER SETTINGS`
- Use GPU (Yes/No)
- HDMI Output (Off / when possible)
- Frame rate limit
- Screen Mode (`Default`)
- Viewfinder LUT (`Off`)
- Resolution limit in preview mode (`1080p`)
- Resolution limit when recording (`1080p`)
- Histogram (`RGB`)
- Turn off when recording
- EV of scene / EV measuring area
- Scene colour temperature / Kelvin measuring area
- Focus peaking / mode / strength
- Expo-peaking
- Grid
- Desqueeze viewfinder
- Audio level meter / meter type (`Horizontal on top`)

`CONTROL`
- Stop recording by (`Tap`)
- Audio signals
- AWB autolock
- AE autolock
- Maximum zoom
- Infinity focus mode
- Face focus
- Volume Buttons (`Recording Control`)
- Zoom Buttons (`Zoom control`)
- Camera Button

`INTERFACE`
- Theme (`Light` / System)
- UI brightness (slider)
- UI opacity (slider)
- Navigation bar (Hide)
- Margin left (top) / Margin right (bottom)
- Top block position (Left)
- Per-cluster visibility: quick access buttons, image controls, settings
  buttons, focus and zoom controls, exposure controls, record button,
  indicators & information area — each `Always show` / auto / hide
- Zoom factor buttons (Show)
- Smooth zoom factor switching (Yes)
- Shutter display (`Seconds`)
- **Show information** checkboxes:
  - Video: Resolution, FPS, Codec, Bit depth, Bitrate
  - Audio: Source, Bitrate, Level, L>R
  - Other: WB, Curve, GPU curve

`STORAGE SETTINGS`
- (storage destination / file handling; opened from the same accordion)

`OTHER SETTINGS`
- Global settings reset/export/import (three round icons)
- RAW Bundle (paid)
- Support the project
- Device information (model, SoC, Android, build, network)
- Used libraries and licences

### 4.3 Video panel

Header row: `Resolution and FPS` → `1280x720, 30fps / GPU disabled` + `⋮`.

Rows:
- Target frame rate (`Off`)
- Time-lapse (`Off`)
- Allow snapshots (`Off`)
- HDMI Output (`Off`)

`CODEC AND CONTAINER SETTINGS`
- Codec (`AVC (h264)`)
- Colour depth (`8-bit`)
- H.264 profile (`Auto`)
- Bitrate slider (`50Mbps`, with a range marker)
- Bitrate mode (`Default`)
- I-frames (`Every 30 frames`)
- Deblocking filter (`Auto`)
- Constant FPS Mode (`Off`)
- Maximum buffer size (`4 sec`)
- Bitrate hack (`Off`) — "Possible bitrate up to x2"
- Container (`MOV`)

`METADATA SETTINGS`, `GPU SETTINGS`, `HARDWARE SETTINGS` are further accordions.

**Resolution/fps picker** is a matrix, not two lists:
`1280x960 (4:3)`, `1080x1080 (1:1)`, `30fps 1280x720 (16:9) Off`,
`25fps 720x720 (1:1) GPU`, `24fps …`. Each cell combines resolution + rate +
GPU/encoder flag; footer `Apply`.

### 4.4 Audio panel

- Source (`Default`)
- Bitrate (`192kbps`)
- Sample rate (`48000Hz`)
- Level (`Bypass`, slider)
- Monitoring level (slider)
- Swap channels (`No`)

### 4.5 Media library

- Full-screen `#111111`, no chrome except:
  - top-left `INTERNAL` storage chip with a phone icon;
  - tab row `Videos` / `RAW` / `Snapshots`, active tab in an outlined pill;
  - circular `×` close at top-right.
- Empty state is just black. No empty-state illustration or marketing copy.
- Grid thumbnails are the only imagery.

---

## 5. Interaction model

- **Two taps maximum** from the viewfinder to any shooting value.
- **Direct manipulation:** zoom has named stops on an arc; exposure has
  `−`/`+`; WB/focus cycle in place.
- **No modal workflow** for exposure. Modal pickers exist only for compound
  choices (resolution × fps).
- **Persistent status:** format and audio format are always printed; histogram
  is on by default.
- **The image is the hero:** controls live in black bands, on the bezel edges,
  or in a docked side panel. They do not form a centred card stack.
- **Customisable chrome:** every cluster can be hidden, which is why the layout
  can survive both phone and tablet.

---

## 6. What mcpro gets right (and what SlateCam should copy)

Copy:
1. True-black canvas and letterboxed preview.
2. One warm amber accent; neutral grey chrome; no blue.
3. Flat, square controls; circular buttons only for tools.
4. Edge-anchored clusters: exposure left, record+zoom right, status top, tools
   bottom.
5. Live numbers always visible (ISO, shutter, zoom, timer, format).
6. In-place steppers and cycling, not a form.
7. An amber, opaque, right-docked accordion settings panel with label/value
   rows.
8. A minimal, dark media library with storage chip + category tabs.
9. Configurable information density.

Do not copy:
1. Portrait clipping / fixed landscape geometry on a phone.
2. A paid RAW bundle or donation UI inside settings.
3. Hidden/undiscoverable controls (the phone `…` and clipped mode column).
4. Colour-only state for essential controls without labels.

---

## 7. SlateCam mapping (implementation contract)

SlateCam keeps **Kotlin as the source of truth** and **Flutter as pixels**. The
redesign reuses the existing Pigeon calls; no new camera logic is added for
appearance.

| mcpro element | SlateCam owner / action |
|---|---|
| Exposure column | `CaptureScreen`: `setExposureMode`, `setIso`, `setShutterNs`, `setWhiteBalanceMode`, `setFocusMode` |
| ISO/shutter pill + steppers | `iso`, `shutterNs`, `isoMin/Max`, `shutterMin/Max`, `shutterStepNs` |
| `Auto` | `setExposureMode('AE')` |
| Zoom arc stops | `zoomRatio`, `zoomMin`, `zoomMax`, `setZoom` |
| `A/T/M/Max` column | SlateCam equivalent: `AE`, `P`, `S`, `M` exposure modes |
| Record + timer | `startRecording`, `stopRecording`, `recordingSeconds` |
| Top histogram | `histogram` telemetry + `HistogramPainter` |
| Status text | `recordingMode`, `frameRate`, `bitRate`, `audioSampleRate` |
| Quick tools | flash (placeholder), rotate, guides, viewfinder quality |
| Bottom tabs | gallery, controls, monitor toggles |
| Amber settings panel | `ControlDeck` surface restyled, same cards |
| Media library | `PlaybackScreen` restyled |
| Settings accordions | `ControlDeck` card sections (not a new settings tree) |

### Resulting SlateCam layout

```text
landscape / wide
┌──────────────────────────────────────────────────────────────┐
│ (quick tools)   HISTOGRAM           format · fps · bitrate   │
│                                                              │
│ EXPOSURE                                                     │
│  AE  P  S  M                                  (×10)        │
│  ISO 1600   − +                               (×4)  │      │
│  1/50       − +                               (×2)  │ slider│
│  WB auto    ‹ ›                               (×1)  │      │
│  FOCUS CAF  ‹ ›                              (×0.6) │      │
│                                                              │
│ (controls) (gallery) (flip)              ( record 00:00 )   │
└──────────────────────────────────────────────────────────────┘

portrait / narrow
- same order, compact sizes
- exposure column top-left, zoom centred on the right edge, record bottom-right
- no clipped controls; if a cluster cannot fit it collapses to an icon
```

### Visual tokens for SlateCam

| Token | Value |
|---|---|
| Background | `#000000` |
| Panel | `#141414` |
| Panel raised | `#1C1C1C` |
| Settings amber | `#A35D0F` |
| Settings amber active | `#C76F07` |
| Accent | `#E08B24` |
| Selected fill | `#C77A00` |
| Light chrome | `#C8C8C8` |
| Text | `#EDEDED` |
| Muted | `#9C9C9C` |
| Danger | `#E5484D` |
| Radius | 2 px (pills 999) |

This document is the reference for the SlateCam UI redesign; the layout itself
is specified in [`docs/ui-design.md`](docs/ui-design.md).
