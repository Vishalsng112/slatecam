# ADR 0048 — NTSC 1000/1001 timing pack

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 3 (recording correctness)
- **Depends on:** ADR 0046 (integer frame-rate lineup)
- **Supersedes in part:** ADR 0046 decision 3 (no fractional NTSC rates in v1)

## Context

ADR 0046 deferred 23.976/29.97/59.94 until timestamp, muxer duration and
audio sync were verified. The product decision on 2026-12-01 is to add them:
US 24p/30p delivery needs the fractional family.

Camera2 exposes only integer target frame rates. On the current bench both the
POCO X6 Pro and the OnePlus Pad 3 clock their "30 fps" mode at exactly 30.000:
48 consecutive packet PTS deltas measured 33.333/33.334 ms, not 33.3667 ms.
A phone that clocks 30 as 29.97 would need no correction. A phone that clocks
it at 30.000 cannot be asked for 29.97 through `CONTROL_AE_TARGET_FPS_RANGE`.

Stamping 30.000 frames on a 29.97 grid without changing the frame count makes
the video timeline 0.1% longer than real time. The separately recorded audio
stays at real time, so the two drift apart. Over a 10-minute take that is about
0.6 s of lip-sync error, which is not acceptable.

## Decision

1. **The mode carries a rational identity, not a float.** `fps` stays the
   integer the sensor and encoder are asked for. `fpsLabel` is the
   operator-facing rate (`24`, `23.976`, `29.97`, `59.94`) and `ntsc` marks the
   1000/1001 family. The mode id uses the label, so `@24` and `@23.976` are
   distinct modes.
2. **NTSC siblings follow the integer rate.** 23.976, 29.97 and 59.94 are
   offered wherever 24, 30 and 60 are supported by the live stream map and
   encoder. 25, 48, 50, 100, 120, 200 and 240 have no NTSC sibling. 10-bit
   NTSC 23.976/29.97 reuses the per-size Main10 verdict.
3. **The sensor is asked for the nominal integer.** Camera2 and MediaCodec
   keep their integer `CONTROL_AE_TARGET_FPS_RANGE` and `KEY_FRAME_RATE`.
4. **The encoder timeline is paced onto 1000/1001 only when the sensor misses
   it.** The renderer keeps the preview and analysis on every camera frame. It
   measures the camera timestamp cadence over 24 frames:
   - If the sensor already delivers the fractional interval, every frame is
     encoded and no correction is applied.
   - If the sensor delivers the integer interval, the encoder skips one frame
     per 1001. The clip stays in real time, so the separately recorded audio
     does not drift. The cost is a single-frame gap roughly every 33 s at
     30 fps, 42 s at 24 fps and 17 s at 60 fps.
   - An interval longer than 1 s (a lens switch or a stall) is ignored rather
     than poisoning the cadence.
5. **The default stays integer 30.** NTSC is an explicit operator choice, not
   a silent default.
6. **Short clips are honest about convergence.** The 1000/1001 average is
   reached over the drop period; a clip shorter than the first drop encodes
   every frame and its measured average is the integer rate. The label names
   the mode, not a promise that every finite clip has the exact mean.
7. **The timing pack does not change audio.** AAC stays at its captured rate
   and real timestamps; only encoder frames are skipped.

## Alternatives considered

- **Retime PTS to 29.97 without dropping** — rejected: video runs 0.1% slow
  against real-time audio.
- **Time-stretch the audio** — rejected: requires an audio resample/re-encode
  on the recording path and changes pitch.
- **Offer NTSC only on devices whose probe proves fractional cadence** —
  rejected for the initial pack: it would hide the rate on the bench even
  though the one-frame drop is valid, and the runtime measurement is exact and
  self-contained.
- **Fractional rates below 23.976 or above 59.94** — out of scope; the pack is
  the three standard NTSC siblings.

## Consequences

- The frame-rate row shows `23.976`, `29.97` and `59.94` beside their integer
  siblings; unsupported rates stay red and disabled.
- The pacer is pure Kotlin in `:core:common` and covered by unit tests for
  integer 30, integer 24, fractional 29.97, non-NTSC and reconfigure cases.
- The encoder timestamp capture used for gyro alignment only contains the
  frames that were encoded, so the sidecar matches the clip.
- A future device that delivers fractional cadence automatically skips the
  drop path; no device-specific branch is needed.
