# ADR 0068 — Low-battery stop

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.1 (correctness and reliability)
- **Depends on:** ADR 0067 (storage-full recovery)

## Context

A low battery can kill the process during a take. The muxer then never receives
its stop/EOS path, and the pending MediaStore row or file is left incomplete.
There was no battery check at start or during recording.

## Decision

1. **Five-percent threshold.** `RecordingBattery.shouldStop` returns true at or
   below 5% only when the device is not charging. Charging at any level is
   allowed; an unknown level never stops.
2. **Pre-take refusal.** `startRecording` refuses with
   `battery too low to record: N%` before opening the muxer, using the same
   reason surface as storage.
3. **In-take stop.** A sticky `ACTION_BATTERY_CHANGED` receiver updates the
   level and plugged state. When a take is running and the threshold is hit, it
   calls `stopRecordingInternal("battery low: N% · clip saved")`.
4. **Reuse the clean stop path.** The existing stop guard, finalization thread,
   muxer commit and fatal-error handling produce a valid partial clip and
   surface the reason.
5. **No device-specific branch.** The threshold is percentage-based and reads
   the platform battery broadcast; it does not depend on model, charger type or
   resolution.

## Consequences

- A take stops before the OS can kill the process and the clip stays valid.
- Plugging in before the threshold prevents the stop.
- An unplugged take at 5% or below cannot start.
- The receiver is registered once and unregistered in `dispose`.
- Low-battery stop is independent of thermal and storage stops; the first
  trigger wins through the single stop guard.

## Alternatives considered

- **Wait for `ACTION_BATTERY_LOW` only** — rejected: it does not give a reliable
  percentage and may arrive too late.
- **Stop at a fixed time before empty** — rejected: battery drain is
  device-dependent.
- **Stop even while charging** — rejected: charging removes the process-kill
  risk.
- **Let the process die and repair the file on next launch** — rejected: the
  muxer index may be unusable without a clean stop.
