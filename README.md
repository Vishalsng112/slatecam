<p align="center">
  <img src="docs/branding/slatecam-icon-1024.png" alt="SlateCam icon" width="120">
</p>

<h1 align="center">SlateCam</h1>

<p align="center"><strong>Turn your Android phone into a manual cinema camera.</strong><br>
Free, open source, no account, no ads, no telemetry.</p>

<p align="center">
  <a href="https://github.com/Vishalsng112/slatecam/releases/latest"><img alt="Download the latest release" src="https://img.shields.io/github/v/release/Vishalsng112/slatecam?label=download&style=flat-square"></a>
  <a href="https://github.com/Vishalsng112/slatecam/releases"><img alt="Total APK downloads" src="https://img.shields.io/github/downloads/Vishalsng112/slatecam/total?label=downloads&style=flat-square"></a>
  <img alt="Android 13+" src="https://img.shields.io/badge/Android-13%2B-3ddc84?style=flat-square&logo=android&logoColor=white">
  <img alt="MIT licence" src="https://img.shields.io/badge/licence-MIT-fea708?style=flat-square">
</p>

<p align="center">
  <img src="docs/screenshots/capture-portrait.jpg" alt="SlateCam capture screen in portrait" width="300">
  <img src="docs/screenshots/capture-landscape.jpg" alt="SlateCam capture screen in landscape" width="470">
</p>

## What is SlateCam?

SlateCam replaces your phone's automatic camera app with a manual one built for
video: you set the exposure, focus and white balance, watch the signal with
on-screen scopes, and record HEVC clips that keep the right rotation, colour
and bit depth.

It is honest about hardware. Instead of trusting a marketing sheet, SlateCam
probes each lens and encoder, then verifies a real recording before it offers a
feature. If your phone cannot do 10-bit, the app records 8-bit SDR and tells you
why — it never silently pretends.

## Install

**Android 13 or newer is required.** SlateCam is not on Google Play.

### Download the APK (available now)

1. Open the [latest release](https://github.com/Vishalsng112/slatecam/releases/latest).
2. Download **`SlateCam-1.0.0-arm64-v8a.apk`** for nearly all modern phones and
   tablets. Use `SlateCam-1.0.0-universal.apk` only if the arm64 build refuses
   to install.
3. Open the downloaded file and allow your browser or file manager to install
   unknown apps when Android asks.
4. If Google Play Protect warns about an app from outside the store, choose
   **Install anyway**. The release is signed by the project; the signing
   certificate is attached to every release.

Updates install over the previous GitHub build and keep your settings and
profiles.

### F-Droid

An F-Droid submission is being prepared. When SlateCam appears in F-Droid it
will be built and signed by F-Droid, so uninstall the GitHub build once before
installing from F-Droid. Your recorded clips stay in `Movies/SlateCam`.

### First launch

1. Allow **Camera**, **Microphone** and notifications.
2. SlateCam probes the device, opens the rear camera and selects a wide 1080p
   mode at 30 fps.
3. Use the recording-mode chips along the bottom for resolution, aspect and
   frame rate. Tap **Controls** for everything else.
4. Clips are saved to `Movies/SlateCam` and also appear in the in-app gallery
   (the frame icon, bottom left), where you can play, share or delete them.

## What you can do

**Exposure and focus**
- Program, shutter-priority and manual exposure
- ISO, shutter speed or shutter angle (including a flicker-safe 1/50 floor)
- Tap to focus, pinch to zoom, focus peaking and framing guides
- Manual white balance with Kelvin and tint, or automatic
- AE hold, zebra and exposure compensation

**Recording**
- HEVC video with AAC audio, straight to the system gallery
- 16:9 and 4:3, 24 / 25 / 30 fps, from 720p up to the sensor's open gate
- 8-bit SDR everywhere; **10-bit HLG only when a test encode proves it**
- Variable bitrate, or fixed CBR at 20 / 40 / 60 / 80 / 100 Mbps
- Portrait and landscape clips with the correct rotation
- Audio input selection, gain in dB, a peak limiter and a stereo meter
- Gyro sidecar recording for stabilisation in post
- Thermal guard: the take stops with a reason instead of dropping frames

**Monitoring**
- Histogram, waveform, zebra, false colour, peaking and guides
- Live ISO, shutter, focus distance, zoom and audio levels
- All scopes read the same frame that is recorded

**Looks**
- Built-in and custom picture profiles: black level, gamma, knee, saturation, hue
- SlateLog and scene-linear working profiles
- Creative 3D LUTs with a live preview
- Saved per-device looks

**Lenses and shoot profiles**
- Every physical lens is probed and can be picked individually
- A lens set shows only the modes every selected lens supports
- Automatic lens matching keeps the look consistent when you switch
- Named shoot profiles save a lens selection and its look
- Per-lens exposure trim and calibration

**Stabilisation**
- Off, optical (OIS), electronic (EIS) or combined, when the device offers it

## Device support

SlateCam runs on Android 13+ devices with Camera2. Features are enabled per
lens and per encoder, not per brand.

| Device | What we verified |
|---|---|
| POCO X6 Pro 5G | Full manual control, 8-bit SDR HEVC (its encoder rejects Main10) |
| OnePlus Pad 3 | Full manual control, verified 10-bit HLG, lens switching |
| Xiaomi Pad 6 | Tablet layout on an 8-bit-only device; honest SDR fallback |

Other phones usually land in the standard 8-bit tier. Devices can be added to
the database from the **Device report** screen: run the probe, read the report,
and share it only if you want to.

If a control is missing or disabled, the app shows the reason on screen.

## Tips and known limits

- **10-bit is not universal.** It appears only after the prober and a test
  encode confirm Main10 at that size and frame rate.
- **Preview quality** (`Full`, `1080`, `720`) only changes the viewfinder; the
  recording keeps the selected mode.
- **Heat is real.** Long 4K takes warm the phone; the thermal guard protects the
  clip. Let the device cool between long takes.
- **Switching from GitHub to F-Droid** requires one uninstall, because the two
  builds use different signing keys.
- **Bluetooth and USB microphones** are not selectable yet; built-in and
  headset mics are.

## Privacy

- The app has no account, ads, analytics or tracking SDKs.
- The camera and recordings work fully offline.
- Device scans run locally so the app can verify camera capabilities. Report
  history is opt-in, and exporting `probe.json` only happens when you tap
  **Export** and choose an app in the system share sheet.
- Clips live in the system gallery under `Movies/SlateCam`; nothing is uploaded.
- The project website uses a cookieless aggregate counter for visits and
  download clicks (no cookies, no fingerprints, no personal data); see
  [`PRIVACY.md`](PRIVACY.md).

## Help and feedback

- **Questions and ideas:** [GitHub Discussions](https://github.com/Vishalsng112/slatecam/discussions)
- **Bugs:** [open an issue](https://github.com/Vishalsng112/slatecam/issues) and
  include your device model, Android version and what the app reported. For
  camera problems, a device report helps a lot.
- **Device reports:** run the in-app device scan, then use **Export** in the
  Device card to attach `probe.json` to an issue.

## Licence and credits

SlateCam is released under the [MIT licence](LICENSE). The SlateCam name, icon
and branding are not covered by the code licence; see [TRADEMARK.md](TRADEMARK.md).

Built by [Vishal Singh](https://vishalsng112.github.io/) and contributors.

---

<details>
<summary>For developers</summary>

Source, architecture and build instructions are in
[CONTRIBUTING.md](CONTRIBUTING.md) and [`docs/`](docs/). The short version:

```sh
flutter pub get
flutter build apk --release
cd android && ./gradlew checkModuleGraph
```

The module map is in [`docs/codebase-map.md`](docs/codebase-map.md); start at
[`docs/README.md`](docs/README.md) for everything else. Device evidence is in
[`docs/evidence/test-devices.md`](docs/evidence/test-devices.md), and F-Droid
packaging notes in [`docs/fdroid.md`](docs/fdroid.md).

</details>
