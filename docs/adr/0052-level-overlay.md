# ADR 0052 — Gravity level overlay

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 4 (monitoring)
- **Depends on:** ADR 0006 (orientation/aspect)

## Context

Handheld video needs a roll reference: a horizon line that stays level with the
world while the camera tilts. The app already has the display-orientation
rotation and a Kotlin-owned camera state, but no continuous gravity stream. A
Flutter sensor plugin would add a second device-state owner and an extra
dependency; the architecture keeps device state in Kotlin.

## Decision

1. **Kotlin owns the sensor.** `LevelSensor` (in `:core:camera`) reads the
   rotation vector first and falls back to the accelerometer. It remaps the
   gravity frame to the current display rotation, so portrait and landscape
   share one horizon, and lightly low-passes roll/pitch to stop jitter.
2. **Only run while visible.** `setLevelOverlayVisible(true)` registers the
   sensor; hiding the overlay unregisters it. There is no always-on sensor.
3. **A lightweight callback, not a state push.** `LevelTelemetry`
   (`available`, `rollDegrees`, `pitchDegrees`) travels through a dedicated
   `onLevel` Flutter API at ~30 Hz. The full camera state is not re-sent for
   every sensor sample.
4. **Flutter paints; it does not decide.** `LevelPainter` draws a fixed pair of
   centre ticks and a horizon line rotated by roll. The line turns green when
   |roll| < 0.4°; otherwise it stays neutral white. The overlay never reaches
   the encoder.
5. **No false control.** `CameraState.levelSupported` disables the Monitoring
   toggle with a “no rotation sensor” reason when neither sensor exists.
6. **Visibility is state.** `CameraState.levelVisible` lets the deck and a
   launch-test override agree with the bridge; the overlay is not a Flutter-only
   flag that can drift from the running sensor.

## Alternatives considered

- **`sensors_plus` in Flutter** — rejected: it creates a second state owner and
  adds a plugin for one overlay.
- **Accelerometer only** — kept as fallback, but the rotation vector is fused
  and much steadier when the device is moving.
- **Always-on sensor** — rejected: battery cost for a monitoring aid that is
  only useful while visible.
- **Route level through `onTelemetry`** — rejected: the telemetry payload is
  heavy and pushed at analysis rate, not sensor rate.

## Consequences

- The Monitoring card gains a `Level` toggle; it is disabled on devices without
  a rotation vector or accelerometer.
- A 30 Hz `onLevel` callback updates only a `ValueNotifier` and the painter, so
  the rest of the capture UI does not rebuild per sample.
- Device testing can launch with `--ez level true`; production toggles it from
  the deck.
- The level is preview-only; recorded pixels and metadata are untouched.
