# ADR 0059 — Per-rate 10-bit verification

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 4 (GPU/colour)
- **Depends on:** ADR 0034 (exposure modes), ADR 0058 (GPU/EGL collection)

## Context

The probe verified 10-bit encoding and HLG10 session setup per size, but the
encoder check hard-coded `KEY_FRAME_RATE = 30`. A pass at 30 therefore marked
every 10-bit preset at that size as verified, including `uhd60_10bit`. That is
a capability claim the probe never exercised.

## Decision

1. **Record the rate on the check.** `verification.checks[].fps` is an optional
   additive field. The HEVC Main10 check sets it; checks that are size-only
   leave it absent.
2. **Try the highest advertised rate first.** For each claimed 10-bit size, the
   prober collects the distinct preset rates, sorts them descending, and
   verifies the encoder at that rate. If the highest rate fails, it retries the
   next lower rate rather than leaving the whole size unverified.
3. **A pass covers rates at or below it.** A verified encode at 60 fps covers
   24/25/30/60 at that size; a verified encode at 30 fps covers 24/25/30 and
   never 60. `VerificationCoverage.covers` is the single rule used by the
   preset mapping, so the gate cannot drift from the probe.
4. **Keep the session check per size.** HLG10 session setup does not change with
   the requested frame rate; the session verifier proves the size and camera.
   The encoder check is the rate-specific half.
5. **Keep stable check ids.** The first (highest) attempt keeps the existing
   id; a lower-rate fallback gets a `_<fps>p` suffix so the passing attempt is
   distinguishable from the failed higher attempt.
6. **Do not terminate the process EGL display from the encoder verifier.** Like
   the GPU collector, the verifier now releases the thread instead of calling
   `eglTerminate`, because the report can run while the renderer owns the same
   display.

## Consequences

- `uhd60_10bit` is only verified when a 60 fps Main10 encode actually passed.
- A device that supports 10-bit at 30 but not 60 keeps its 24/25/30 presets
  verified; the fallback covers the lower rates.
- A device that supports 60 covers its lower rates from the same encode, so the
  probe does not spend extra time verifying 24/25/30 separately.
- Failed higher-rate attempts remain in `verification.checks`, so the report
  explains why a lower rate was used.
- Schema version becomes 1.15.0 and prober version 1.16.0.

## Alternatives considered

- **Verify every (size, fps) exactly** — rejected: a 60 fps pass proves the
  lower rates at the same size, and verifying every combination would multiply
  probe time for no extra evidence.
- **Verify only 30 fps and treat 60 as unsupported** — rejected: devices that
  genuinely do 10-bit 60 would lose a supported preset.
- **Infer 60 from the 8-bit stream map** — rejected: the stream map does not
  prove the encoder or HLG10 path at that rate.
