# ADR 0066 — Surface gate reasons next to disabled controls

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.1 (correctness and reliability)
- **Depends on:** ADR 0034 (recording modes), ADR 0060 (ten-bit profile)

## Context

`FeatureGate.reason` already reached the bridge for 10-bit/HLG and recording
errors, but the Video format card filtered disabled modes out of the chip lists.
A rate chip explained only “not supported at this resolution”, and a missing
10-bit or HLG option was silent. The operator could not tell whether the cause
was the lens, the encoder, the probe verdict or a device quirk.

## Decision

1. **Keep options that exist in the catalog, even when disabled.** The Video
   format card derives bit-depth, codec and transfer options from all matching
   modes, not only the enabled ones.
2. **Style refused options as unsupported and keep them tappable only as a
   no-op.** Their tooltip carries the actual mode reason when available.
3. **Show the reason inline for the two delivery gates.** `10-bit unavailable ·
   <reason>` and `HLG unavailable · <reason>` sit under the bit-depth and
   dynamic-range rows. HLG prefers `state.hlgReason`, because that is the probe
   gate, and falls back to the mode reason.
4. **Frame-rate tooltips use the mode reason.** A disabled rate now shows the
   real reason (encoder, bit depth, tier) instead of a generic string.
5. **Stabilization keeps unavailable OIS/EIS visible.** The Focus card shows a
   disabled OIS or EIS chip with “This lens does not advertise …” when the
   capability flag is false.
6. **No hardcoded device capability.** Reasons come from the mode catalog,
   `FeatureGate` and state flags produced by the probe. The UI never infers a
   lens or codec from a device name.

## Consequences

- A refused delivery choice is visible with its cause instead of disappearing.
- The card can show red options that were previously absent; they are
  intentionally not tappable.
- Disabled OIS/EIS chips add a stable explanation on lenses that only support
  off.
- Resolution families were left to the existing enabled-only row; they are a
  navigation dimension rather than a capability gate.

## Alternatives considered

- **A separate “unavailable” diagnostics list** — rejected: it moves the reason
  away from the control that refused the action.
- **Show every canonical resolution even when disabled** — rejected: it makes
  the format card long and repeats the rate row's behavior.
- **Toast on tapping a disabled chip** — rejected: touch targets for refused
  actions should not look actionable.
