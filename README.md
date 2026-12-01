<p align="center">
  <img src="docs/branding/slatecam-icon-1024.png" alt="SlateCam" width="112">
</p>

<h1 align="center">SlateCam</h1>

<p align="center">
  A manual video camera for Android.<br>
  Free, open source, no account, no ads, no telemetry.
</p>

<p align="center">
  <a href="https://github.com/Vishalsng112/slatecam/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Vishalsng112/slatecam?label=release&color=2ea44f&style=flat-square"></a>
  <a href="https://github.com/Vishalsng112/slatecam/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/Vishalsng112/slatecam/total?label=downloads&color=0969da&style=flat-square"></a>
  <img alt="Android 13+" src="https://img.shields.io/badge/Android-13%2B-3ddc84?style=flat-square&logo=android&logoColor=white">
  <img alt="MIT licence" src="https://img.shields.io/badge/licence-MIT-fea708?style=flat-square">
</p>

<p align="center">
  <img src="docs/screenshots/capture-portrait.jpg" alt="SlateCam in portrait" width="280">
  <img src="docs/screenshots/capture-landscape.jpg" alt="SlateCam in landscape" width="440">
</p>

SlateCam is a Camera2 video camera for Android. You set exposure, focus and white
balance, watch scopes while you shoot, and record HEVC clips to the system
gallery.

Features are enabled per lens and encoder. The app probes the device and runs a
test encode before offering 10-bit. If something is not available, the control
is disabled and the app shows the reason.

> [!TIP]
> **Download SlateCam 1.2.0**
>
> Get `SlateCam-1.2.0.apk` from the [latest release](https://github.com/Vishalsng112/slatecam/releases/latest).
> Android 13 or newer. The APK is signed by the project, and updates install over the previous GitHub build.

## Features

| Category | What you get |
|---|---|
| **Exposure** | AE, P, S and M. ISO, shutter speed or angle, exposure compensation, zebra, AE lock. |
| **Focus** | CAF by default where the lens supports it, plus one-shot AF and manual focus. Tap to focus, AF lock, peaking. |
| **Recording** | HEVC and AAC, 720p up to the sensor's full readout, 16:9 or 4:3. 23.976–60 fps, plus 100–240 where supported. VBR or 20–100 Mbps CBR. Pause and resume. 10-bit HLG on verified devices. |
| **Monitoring** | Histogram, waveform, zebra, false colour, guides, and live ISO, shutter, focus distance, zoom and audio levels. |
| **Colour** | Standard and custom profiles with black level, gamma, knee, saturation and hue. 3D LUTs. |
| **Lenses** | Pick any lens the probe can reach, build a lens set, keep the look matched when switching, per-lens exposure trim. |
| **Audio** | Input selection, gain, limiter, stereo meter. |
| **Stabilisation** | Off, OIS or EIS when the phone reports it. |
| **Extras** | Named shoot profiles, gyro sidecar, thermal guard, device report. |

## Tested on

| Device | 10-bit | Notes |
|---|---|---|
| POCO X6 Pro 5G | No | Main10 is advertised, but the test encode rejects it. Lens switching verified. |
| Xiaomi Pad 6 | No | 8-bit tablet. No 10-bit mode is exposed. |
| OnePlus Pad 3 | Yes | HLG verified at 4K, FHD and 4:3. Earlier test bench. |

Other devices start at 8-bit SDR. To add one, run the report from the Device card
and share `probe.json` with an issue.

## Install

1. Download the APK from the [latest release](https://github.com/Vishalsng112/slatecam/releases/latest).
2. Allow Camera, Microphone and notifications when Android asks.
3. SlateCam scans the device and opens the rear camera in a wide 1080p30 mode.
4. Use the mode chips at the bottom for resolution, aspect and frame rate. **Controls** opens everything else.

Clips are saved to `Movies/SlateCam` and appear in the in-app gallery, where you
can play, share or delete them.

> [!NOTE]
>
> F-Droid packaging is in progress. F-Droid signs its own builds, so uninstall the GitHub build before switching. Recorded clips stay in `Movies/SlateCam`.

## Limits

> [!WARNING]
>
> 10-bit HLG is not universal. It appears only after the probe and a test encode pass. Long 4K takes get hot; the thermal guard ends the take with a reason instead of dropping frames.

- Preview quality (`Full`, `1080`, `720`) only changes the viewfinder.
- Bluetooth and USB microphones are not selectable yet.
- Switching between GitHub and F-Droid builds needs one uninstall.

## Privacy

SlateCam has no account, ads, analytics or tracking SDKs. The camera and
recordings work offline. Device scans stay on the phone; a report leaves only
when you export and share it. Clips stay in `Movies/SlateCam`, and nothing is
uploaded. The project website uses a cookieless counter for visits and download
clicks. Details are in [`PRIVACY.md`](PRIVACY.md).

## Help

- **Questions and ideas:** [GitHub Discussions](https://github.com/Vishalsng112/slatecam/discussions)
- **Bugs:** [open an issue](https://github.com/Vishalsng112/slatecam/issues). Include your device, Android version and what the app reported. A device report helps for camera problems.

## Licence

SlateCam is released under the [MIT licence](LICENSE). The name, icon and
branding are covered separately in [`TRADEMARK.md`](TRADEMARK.md).

Built by [Vishal Singh](https://vishalsng112.github.io/) and contributors.

<details>
<summary>Build from source</summary>

You need Flutter and the Android SDK.

```sh
flutter pub get
flutter build apk --release
```

`flutter build apk --debug` builds the debug APK. `scripts/verify --full --strict`
runs the tests, analyzer and documentation checks.

Architecture and module ownership are in
[`docs/codebase-map.md`](docs/codebase-map.md). Start at
[`docs/README.md`](docs/README.md). Device evidence is in
[`docs/evidence/test-devices.md`](docs/evidence/test-devices.md), and F-Droid
packaging notes are in [`docs/fdroid.md`](docs/fdroid.md).

</details>
