# ADR 0061 — Declared transfer and colour space

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 4 (colour/delivery)
- **Depends on:** ADR 0016 (colour architecture), ADR 0060 (ten-bit profile)

## Context

The Video format card offered `SDR` and `HLG` as a “Dynamic range” choice, but
the colour space was implicit. The encoder already sets BT.709 for SDR and
BT.2020 for HLG with limited range, and `ClipRecorder` retags the muxer track
from the actual bitstream. The UI, though, never declared which colour space
went with the selected transfer, so an operator could not tell whether HLG was
BT.2020 or whether SDR was BT.709.

## Decision

1. **Colour space is a first-class mode field.** `VideoColorSpace` is either
   `BT709` or `BT2020`; `RecordingMode.colorSpace` carries it; Pigeon exposes
   it as `colorSpace` on every recording mode.
2. **The transfer selects the colour space.** SDR maps to BT.709 and HLG maps
   to BT.2020. The app does not offer BT.2020 SDR or BT.709 HLG, because those
   are not verified delivery combinations.
3. **The menu declares both.** The transfer chips read `SDR · BT.709` and
   `HLG · BT.2020`; a muted line below states the active colour space and
   `limited range`.
4. **Metadata change with the signal.** `ClipRecorder` keeps writing
   `COLOR_STANDARD_BT709` + `COLOR_TRANSFER_SDR_VIDEO` or
   `COLOR_STANDARD_BT2020` + `COLOR_TRANSFER_HLG`, both limited range. The
   muxer tag is taken from the encoder's actual output format, and HLG tagging
   still requires a Main10 bitstream.
5. **No new host command.** Selecting a mode still calls
   `selectRecordingMode`; colour space is derived from the catalog, not sent
   independently.

## Consequences

- The operator sees the declared colour space and range for every mode.
- A new mode cannot silently pair SDR with BT.2020 or HLG with BT.709.
- The container and the UI use the same mapping.
- True free selection of primaries/transfer, wide-gamut SDR or HDR10 remains
  future work and needs its own ADR and verifier.

## Alternatives considered

- **A separate colour-space chip row** — rejected: there is one valid value per
  transfer, so separate chips would be a dead control.
- **Expose BT.2020 for SDR** — rejected: the shader and encoder do not verify
  that delivery, and the container would misrepresent it.
- **Leave the space implicit** — rejected: that is what made the current menu
  ambiguous.
