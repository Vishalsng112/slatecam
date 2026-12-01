# ADR 0057 — Compact analysis-overlay payload

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 4 (monitoring)
- **Depends on:** ADR 0022 (viewfinder presentation)

## Context

The analysis pass produces a 64-bin histogram and a 64×16 waveform grid. The
bridge stored both as `List<Int>`, then mapped them to `List<Long>` inside the
Pigeon `CameraState` and `CameraTelemetry` snapshots. That boxing and list
encoding ran on the platform thread up to twice a second whenever a monitor was
visible, even though the painters only need the unsigned counts.

## Decision

1. **Pack on the analysis thread.** The renderer callback already runs on the
   GL thread. The bridge packs each count as two little-endian bytes into a
   `ByteArray` before posting the telemetry refresh to the main thread.
2. **Carry bytes across Pigeon.** `CameraState.histogram` and
   `CameraState.waveform` become `Uint8List` (`ByteArray` on the Kotlin side).
   The same fields in `CameraTelemetry` change to the same type, so an empty
   payload is zero bytes instead of an empty list.
3. **Decode at the painter.** The histogram and waveform painters read the
   little-endian `uint16` at each index. The decode is bounded (64 and 1024
   cells) and runs only when a monitor is visible and repainting.
4. **Keep the shape and metadata unchanged.** `waveformColumns` and
   `waveformBins` still describe the grid, and the analysis pass still produces
   the same `FrameAnalysis` on the GL side. Only the transport and storage
   format change.

Counts cannot exceed the analysis frame size (`320×180 = 57,600`), so an
unsigned 16-bit cell holds every value.

## Consequences

- One visible monitor update carries 2,176 bytes instead of 1,088 boxed
  integers; the platform thread no longer maps or boxes the arrays.
- The histogram and waveform painters index bytes directly, with no decoded
  list stored in `CameraState`.
- The Pigeon contract changes for both snapshots; every consumer already reads
  the fields through the generated classes.
- The luma grid stays a `FloatArray` in `FrameAnalysis` because it feeds
  metering on the native side and never crosses Pigeon.

## Alternatives considered

- **Keep `List<Long>` and decode on a worker** — rejected: still boxes and
  serializes 1,088 values per update; the transport stays wasteful.
- **Base64 or a JSON string** — rejected: larger and slower than raw bytes.
- **A single combined buffer** — rejected: histogram and waveform are refreshed
  together but have independent lengths and metadata; two typed fields are
  simpler and remain self-describing.
