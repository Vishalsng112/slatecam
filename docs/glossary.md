# Glossary

One name per concept. When a term is ambiguous in a review or an issue, link
here and use the canonical name. Renames are recorded in the ADR column, not by
keeping both names alive.

## Devices and capability

| Term | Canonical meaning | In code | Decision |
|---|---|---|---|
| **Probe** | The on-device capability run that writes `probe.json`. Also called the device report in the UI. | `ProbeRunner` | ADR 0001 |
| **Verdict** | One evaluated answer from the probe, for a specific camera/preset (for example `logicalZoomHandoff_c0`). A verdict covers only what it measured. | `VerificationCheck`, `docs/generated/verdict-matrix.md` | ADR 0004 |
| **Tier** | Cinema / Standard / Basic / Unsupported, derived from claimed capability then demoted by verification. | `TierEvaluator`, `TierVerdict` | [`compatibility.md`](compatibility.md) |
| **Gate** | The runtime decision that enables a feature from a verdict plus device data, with a reason string for the UI. | `FeatureGate`, `CapabilityGates` | ADR 0004, 0029, 0030 |
| **Quirk** | A per-device-database correction (force 8-bit, antibanding, NR) applied because a known HAL behaviour breaks an otherwise valid path. | `QuirkEntry`, `QuirkActions` | [`device-database.md`](device-database.md) |
| **Calibration** | Optional per-lens data in the device database. Never a user workflow. | `CalibrationEntry`, `InputProfile` | ADR 0037 |
| **Device key** | Stable identity of a device report, so a report from another device is never applied. | `DeviceIdentity` | ADR 0001 |

## Lenses and shooting

| Term | Canonical meaning | In code | Decision |
|---|---|---|---|
| **Lens** | A camera the app can select. "Physical" is a sensor; "logical" is a HAL camera that may switch sensors internally. | `CameraRoles`, `LensCandidate` | ADR 0029 |
| **Shoot mode** | The top-level choice between **Single** (one lens) and **Vlog** (a multi-lens set). | `LensSetMode`, `ControlDeck` (Vlog & profiles) | ADR 0007 |
| **Vlog** | The multi-lens set. Replaced the older name **Lens set**; use Vlog in product text, `LensSet` in code. | `LensSet`, `LensSetMode` | ADR 0035 |
| **Shoot profile** | A saved, named configuration of shoot mode and lens membership. | `ShootProfileStore`, `ShootProfileEntry` | ADR 0007 |
| **Lens pipeline** | The single routing path from a lens request to a camera id and zoom. Not the pixel pipeline. | `LensPipeline`, `LensRoute` | ADR 0040 |
| **Pixel pipeline** | Camera → GL → preview + encoder + analysis. There is exactly one. | `GlPreviewRenderer` | ADR 0018 |
| **Frame pump** | Repeats the last frame to the encoder while a new camera session starts, so a lens switch does not tear down the recorder. | `SwitchFramePump` | ADR 0030 |
| **Take** | One recording, from start to stop, including its orientation lock. | `TakeOrientation`, `ClipRecorder` | ADR 0040 |
| **Take orientation** | The orientation the take is written with, fixed at start and reused across lens switches. | `TakeOrientation` | ADR 0040, 0032 |

## Exposure, colour and audio

| Term | Canonical meaning | In code | Decision |
|---|---|---|---|
| **AE / P / S / M** | The four exposure modes: HAL auto, program auto, shutter priority, manual. | `ExposureMode`, `ExposureController` | ADR 0034 |
| **AE hold** | Freezing the current exposure while the operator recomposes. Not the same as manual mode. | `AeHoldController` | ADR 0034 |
| **Shutter angle** | Exposure expressed as a fraction of the frame interval (180° = half the interval). | `ShutterAngle` | ADR 0011 |
| **Metering pattern** | How the luma grid is weighted to choose an exposure. Only the fixed multi pattern is shipped; the selector was removed. | `MeteringMode`, `ExposureMeter` | ADR 0011 |
| **Lens match** | The automatic exposure trim applied when switching between same-facing lenses. Exposure only; white balance is never matched across sensors. | `LensMatch`, `LensTrim` | ADR 0037 |
| **Picture profile** | The look pipeline: gamma, knee, black gamma, colour mode. "Look" is the visible result, not a separate object. | `PictureProfile`, `ProfileSettings` | ADR 0020 |
| **HLG / 10-bit** | HLG10 delivery. The encoder may receive an FP16 intermediate but the surface stays RGBA8888 until a true 10-bit path exists. | `VideoTransfer`, `GlPreviewRenderer.renderEncoder` | ADR 0017 |
| **Monitor** | Listening to the microphone while the camera is open. Mutually exclusive with recording. | `AudioMonitor` | ADR 0028 |
| **Meter** | The audio level readout, separate from the monitor and never on the camera thread. | `AudioMeter`, `AudioLevel` | ADR 0028 |
| **Pre-roll** | The short monitoring window before the recorder opens its own audio capture. | `AudioMonitor` | ADR 0028 |

## Interface

| Term | Canonical meaning | In code | Decision |
|---|---|---|---|
| **Control Console** | The single control surface with a fixed bar. Tabs and primary-action dropdowns were removed. | `capture_screen.dart`, `control_deck.dart` | ADR 0008, 0039 |
| **Studio frame** | The mcpro24fps-inspired chrome: black canvas, flat square controls, amber accent, exposure column inside the viewfinder. | `ui_tokens.dart`, `ui-design.md` | ADR 0041 |
| **Viewfinder** | The displayed camera image. "Preview" means the same thing; use viewfinder in product text. | `GlPreviewRenderer` | ADR 0022 |
