# Quality checklist (Phase 8)

Run this before a release candidate. Record results in
[`evidence/test-devices.md`](evidence/test-devices.md) with the build number, device, mode and
measured output. A tick without evidence is not a pass.

## 1. Build gates

- [ ] `flutter analyze`
- [ ] `flutter test`
- [ ] `flutter build apk --debug`
- [ ] `flutter build apk --release`
- [ ] `flutter build appbundle --release`
- [ ] Release APK installed and smoke-tested (not just debug)
- [ ] `checkModuleGraph`
- [ ] `:core:common:testDebugUnitTest`
- [ ] `:core:probe:testDebugUnitTest`
- [ ] `:core:device:testDebugUnitTest`
- [ ] `:core:camera:testDebugUnitTest`
- [ ] `:core:codec:testDebugUnitTest`
- [ ] `:core:profile:test`
- [ ] `:bridge:testDebugUnitTest`
- [ ] Probe run on the current bench
- [ ] Fresh install with permissions cleared, first-run prompt exercised

## 2. Device matrix

At minimum:

| Device | Role |
|---|---|
| POCO X6 Pro `duchamp` | Main phone, MediaTek, 4:3 sensor |
| Xiaomi Pad 6 | 8-bit-only tablet, tablet layout, honest degradation |
| One untested phone | Fragmentation check: modes, 10-bit gate, audio, lens roles |

For each device record:

- probe report path/version
- tier and 10-bit verdict
- exposed and openable lenses
- audio inputs and negotiated format
- preview and recording sizes offered

## 3. Recording regression

For each combination that the device actually offers:

- [ ] 8-bit SDR H.265
- [ ] 8-bit SDR H.264
- [ ] 10-bit SDR H.265 where verified
- [ ] 10-bit HLG H.265 where verified
- [ ] 1080p 24/25/30
- [ ] 60 fps where offered
- [ ] 4K where offered and encoder-gated
- [ ] 4:3 and 16:9
- [ ] VBR and each CBR preset the encoder allows

Check per take:

- [ ] clip plays in the gallery
- [ ] resolution/rate match the selected mode
- [ ] colour metadata matches the selected SDR/HLG path
- [ ] no frame drops in the first 60 s
- [ ] file size is plausible for the target
- [ ] thermal status stays 0 for the short run

## 4. Lens and colour

- [ ] main → ultra → main: no yellow/blue cast
- [ ] main → front → main
- [ ] same-facing switch while recording
- [ ] lens switch with a person entering the frame
- [ ] lens switch in bright and dark scenes
- [ ] SlateLook skin tone
- [ ] Cine skin tone and highlight rolloff
- [ ] Standard matches the sensor without a creative LUT
- [ ] AWB does not pump on a static scene with a hand passing through

## 5. Exposure and focus

- [ ] AE hold: static scene, hand pass, changing light
- [ ] P/S/M transitions do not jump unexpectedly
- [ ] shutter never exceeds the live 1/50 or 1/60 floor
- [ ] 50 Hz and 60 Hz anti-banding under LED/tube light
- [ ] CAF holds focus on a static subject
- [ ] tap-to-focus moves the region once and does not hunt
- [ ] AF one-shot triggers once
- [ ] MF slider reaches near and far limits
- [ ] no soft-extras entry or dead control appears for a mode the lens does not report

## 6. Audio

- [ ] built-in mic records
- [ ] mono-only input negotiates and records
- [ ] 44.1 kHz input negotiates and records
- [ ] USB mic plug/unplug while previewing
- [ ] Bluetooth input records or is clearly unavailable
- [ ] gain slider changes level mid-take
- [ ] limiter on prevents clipping on a loud input
- [ ] limiter off preserves the raw level
- [ ] AAC track is present and in sync

## 7. Lifecycle and failure recovery

- [ ] first-run camera prompt
- [ ] permission denied, then granted from Settings
- [ ] background/foreground during preview
- [ ] background/foreground during recording
- [ ] rotate during preview
- [ ] rotate during recording
- [ ] storage full during recording
- [ ] low battery during recording
- [ ] camera busy in another app, then reopen
- [ ] USB audio removed during recording
- [ ] thermal severity stops the take without corrupting the clip

## 8. Stress

- [ ] 20-minute 1080p take
- [ ] 10-minute 4K take where offered
- [ ] 60 fps take where offered
- [ ] repeated lens switches while recording
- [ ] clips screen opens/closes while camera reopens
- [ ] app relaunch with saved profile, lens set and bitrate

Record for each: frames, duration, dropped frames, thermal status, peak memory
and final file size.

## 9. Release candidate

- [ ] version code/name bumped
- [ ] signed release APK
- [ ] F-Droid metadata, licence and privacy text
- [ ] user docs for profiles, exposure, focus and stabilization
- [ ] no new crash/ANR in the session log
- [ ] `CHANGELOG.md`, `roadmap.md` and `evidence/test-devices.md` updated

## Failure rule

If a check fails:

1. Reproduce with the same build and mode.
2. Capture logcat, the probe report and the clip metadata.
3. Fix the shared component that owns the concern, not a device branch.
4. Add a unit or probe regression where possible.
5. Re-run the affected section and the build gates.
