# ADR 0040 — Unified lens pipeline and take-scoped orientation

- **Status:** Accepted
- **Date:** 2026-11-30
- **Phase:** 5.5 / 8
- **Related:** ADR 0029 (logical zoom handoff), ADR 0030 (dual-session switch),
  ADR 0035 (lens set mode), ADR 0006 (orientation)

## Context

Lens selection had three public entry points: header camera circles
(`setCameraId`), shoot-card lens chips (`selectLens`) and zoom stops
(`selectLensStop`). They converged on `requestLensSwitch`, but each path carried
its own reachability checks, and orientation was recomputed from every incoming
camera's `CameraCharacteristics`.

Two failures followed from that split:

1. A hidden physical ultrawide could be reachable through a logical camera's
   probed zoom stop while reporting `openable=false`. The shoot card omitted it,
   even though the zoom rail offered the same stop.
2. During a recorded lens switch, transitional frames from the incoming stream
   could be presented while its transform or zoom was still settling. Because
   preview and encoder share the same GL frame, the flip was written into the
   MP4 as well as shown in the viewfinder.

Flutter also held too much lens policy: mode, membership, reachability and the
ID/stop to send. The bridge must own that state.

## Decision

### 1. One lens target and one resolver

`:core:camera` owns a pure `LensPipeline`:

- `LensTarget` is what the UI requests: a lens ID and an optional logical stop.
- `LensCandidate` is one routable lens from the probe report.
- `LensPipeline.route()` returns exactly one route:
  - `Direct(cameraId)` — open the camera, optionally apply a zoom;
  - `LogicalStop(cameraId, stopRatio, physicalCameraId)` — switch to the
    logical camera and drive `CONTROL_ZOOM_RATIO`;
  - `Unavailable(reason)`.
- A hidden physical lens covered by an eligible logical stop resolves to
  `LogicalStop`. A hidden lens with no covering stop is `Unavailable`.

All entry points call one bridge method, `applyLensRoute`. No UI path owns
switching policy. Flutter sends lens intent and renders the returned state.

### 2. Take-scoped orientation

`TakeOrientation` is captured once before the first encoded frame:

- `recordingOrientationHint` and `previewQuarterTurns` are immutable for the
  clip; a lens switch cannot change them.
- The GL rotation is normalized by the incoming sensor delta, so a different
  sensor is still presented upright relative to the locked take.
- A controller that becomes active through the dual-session path receives the
  same lock before its first frame.

### 3. Switch readiness gate

A lens switch is not "ready" merely because the new camera ID appears. The
bridge requires all of:

- the target camera is active and the session is open;
- any pending logical zoom has been applied;
- the reported zoom is within tolerance of the requested stop;
- at least two frames have been received from the incoming stream.

Until then the renderer holds incoming frames: it updates the texture and
transform snapshot but does not present or encode them. The switch pump repeats
the last known-good frame at the active frame rate. Only a stable frame is
released to preview and encoder.

## Consequences

- Lens set, single lens and the zoom rail cannot diverge in reachability or
  switching behaviour.
- Hidden physical lenses covered by probed logical stops remain discoverable
  without a device/model branch.
- A recorded clip cannot acquire a transitional orientation or transform during
  a switch.
- The switch may hold the last frame slightly longer while zoom settles; this
  is deliberate and bounded by the existing pump timeout.
- New lens sources, stop types or switching strategies are added to
  `LensPipeline`/`applyLensRoute`, not to individual UI controls.

## Regression tests

- `LensPipelineTest` — direct, logical stop, hidden-covered, unknown, uncovered
  hidden, and logical-without-stop routes.
- `TakeOrientationTest` — same sensor, different sensor, immutable hint/quarter
  turn.
- `LensSwitchReadinessTest` — camera, session, pending zoom, settled zoom and
  minimum received frames.
- `SwitchFramePumpTest` — repeat/hold/done and timeout behaviour.
- Hardware: POCO X6 Pro 5G, 16 mm through logical camera `4` at `0.621x`; record
  with lens switches and inspect the MP4 for orientation changes.
