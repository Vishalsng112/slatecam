# ADR 0038 — Unified stabilisation interface

- **Status:** Accepted
- **Date:** 2026-11-29
- **Phase:** 5
- **Depends on:** ADR 0010 (stabilisation and focus)

## Context

OIS and EIS were two independent switches. That let both run at once and gave no
single place to describe the stabilisation actually in force. A software gyro
stabiliser is planned but its algorithm is still being designed, so the
interface must not depend on a particular implementation.

## Decision

1. `StabilizationMode` is the single model: `off | ois | eis | gyro`. The camera
   state exposes the active mode plus the modes the active lens supports; OIS
   and EIS appear only when their Camera2 capability is advertised.
2. `CameraController` owns OIS/EIS application. If `gyro` is selected once an
   engine is installed, both HAL paths must be turned off so they cannot
   counter-move the software warp.
3. `gyro` is reserved. It is not offered by `StabilizationMode.available` until
   an engine reports support and a renderer/resampler path is installed.
4. Flutter renders the mode list and sends `setStabilizationMode`; it contains
   no stabilisation maths or sensor handling.

The previous experimental gyro stabiliser (quaternion integration, smoothing,
homography warp and rolling-shutter shear) has been removed. Its design notes
remain in the backlog for the future engine.

## Consequences

- Stabilisation is one control, not two toggles.
- OIS and EIS remain usable while the gyro engine is designed.
- A future engine must provide its own support verdict, sensor input, frame
  warp and preview/encoder consistency; the interface is the only contract.
- The recorded gyro sidecar remains independent and can still drive post-process
  alignment.
