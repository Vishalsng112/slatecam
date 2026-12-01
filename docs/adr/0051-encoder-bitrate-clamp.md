# ADR 0051 — One encoder selection for gating, clamping and recording

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 3 (recording correctness)
- **Depends on:** ADR 0004 (encoding), ADR 0036 (bitrate)

## Context

The catalog gated a mode when **any** hardware encoder accepted the size and
rate. The bitrate range was then the **union** of every accepting encoder:

```
encoder A: 1–50 Mbps
encoder B: 50–160 Mbps
reported:  1–160 Mbps
```

A 75 Mbps CBR target is inside the reported range but outside encoder A, and
`MediaCodec.createEncoderByType` is free to pick either encoder. The UI could
also show a narrow encoder's range endpoints (for example 1 and 10 Mbps), but
`setRecordingBitrate` snapped an unknown value back to the global 20 Mbps
preset before clamping, so selecting the 1 Mbps endpoint silently became
10 Mbps.

## Decision

1. **Select one encoder.** `VideoEncoderCapabilities.select()` returns the
   first hardware encoder that accepts the mode, with its own
   `VideoCapabilities.bitrateRange`. The first accepted encoder is the one the
   recorder will use.
2. **The recorder is configured by name.** `ClipRecorder` uses
   `MediaCodec.createByCodecName(selection.name)`. If that codec cannot be
   created, the take fails with a reason; it never silently falls back to a
   different encoder with a different range.
3. **Clamp against that range.** The bridge clamps VBR and CBR targets to the
   selected encoder's range and reports the clamped target in state. A mode
   with no accepting hardware encoder fails instead of encoding unclamped.
4. **Presets come from the same range.** The CBR list filters the global
   presets to the selected encoder. A narrow encoder exposes its own endpoints
   (`range.first`, `range.last`) when no global preset fits.
5. **Do not snap to the global list before clamping.** The UI sends the preset
   it displayed; the bridge clamps that value. An endpoint is therefore
   selectable even when it is not one of the 20/40/60/80/100 Mbps constants.
6. **The 10-bit fallback reselects.** If a Main10 take is refused and retried
   as 8-bit SDR, the bridge selects the 8-bit encoder and clamps again before
   starting the retry.

## Alternatives considered

- **Keep the union range** — rejected: a target can sit in a gap no single
  encoder supports.
- **Query the encoder after `createEncoderByType` and clamp then** — rejected:
  the target is already in the `MediaFormat` at configure time; the selection
  must happen before the recorder starts.
- **Allow a software fallback when the named encoder fails** — rejected: the
  software encoder usually has a much lower range and would hide the mismatch.
- **Leave the endpoint snap** — rejected: the UI would show a chip that does
  not produce the value it names.

## Consequences

- The bitrate shown under the video-format card is the value the selected
  encoder will receive.
- On the POCO X6 Pro the HEVC selection is `c2.mtk.hevc.encoder` with a
  1–160 Mbps range, and the recorder log confirms the same codec name.
- `BitratePolicy` owns clamping and preset filtering; unit tests cover below,
  above, inside, missing range and narrow-encoder endpoints.
- `RecordingBitrate.cbrTarget` is now only an initial default; operator
  selections travel as the displayed value and are clamped, not re-snapped.
