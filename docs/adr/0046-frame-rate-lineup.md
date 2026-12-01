# ADR 0046 — Frame-rate lineup and gating

- **Status:** Superseded in part
- **Superseded in part by:** ADR 0048 (NTSC 1000/1001 timing pack)
- **Date:** 2026-12-01
- **Phase:** 3 (recording correctness) / 5 (advanced capture)
- **Depends on:** ADR 0004 (encoding), ADR 0036 (bitrate)

## Context

The recording catalog currently offers integer rates 24, 25, 30, 48, 50, 60,
120 and 240 for 8-bit, and 24, 25, 30 for 10-bit. That covers cinema, PAL,
web and the common slow-motion multiples, but it leaves two gaps:

- PAL high-speed shooters may prefer 100/200 rather than 120/240.
- Fractional NTSC rates (23.976, 29.97, 59.94) are absent.

A camera cannot promise every rate at every size, depth and codec. The app must
show only combinations the sensor stream map, encoder and probe can actually
write.

## Decision

1. **Canonical integer rates:** 24, 25, 30, 48, 50, 60, 120, 240.
   - 24/25/30 are the normal acquisition rates.
   - 48/50/60 are the 2× slow-motion rates for 24/25/30.
   - 120/240 are high-speed rates, not normal recording rates.
2. **PAL high-speed is device-advertised, not promised.** Add 100 and 200 to
   the accepted rate list. They appear in the rate row as disabled red chips
   when the active sensor and encoder do not advertise them. Do not synthesise
   100/200 from 120/240 or vice versa.
3. **No fractional NTSC rates in v1.** 23.976/29.97/59.94 are a later “NTSC”
   pack, only after timestamp, MediaMuxer duration and audio-sample sync are
   verified. Exact integers stay the default to avoid drift and 24p confusion.
4. **10-bit follows the probe.** 24/25/30 are the current 10-bit rates. 48/50/60
   become 10-bit only when a per-(size, fps) verdict exists. 100/120/200/240 are
   8-bit only.
5. **High-speed has a resolution and codec ceiling.** 100/120 are 1080p or
   720p unless the device proves 4K. 200/240 are 1080p/720p and typically 720p.
   H.265 is the default above 60 fps; H.264 above 60 fps only where verified.
6. **Audio is not implied at high speed.** If the recorder cannot keep audio in
   sync at 100+ fps, the take is video-only and the UI says so. Do not ship a
   silent-but-labelled audio track.
7. **One UI list, grouped and complete.** The rate row always shows
   `24 25 30 | 48 50 60 | 100 120 200 240`, separated by a small gap. A rate
   the active resolution/aspect cannot record stays visible, disabled and red,
   with a “not supported at this resolution” tooltip. The active rate stays
   selected.
8. **Default is 1080p · 30 fps · 8-bit SDR.** Changing resolution or depth that
   makes the current rate unavailable falls back to the nearest supported
   standard rate (30 → 25 → 24), not to a high-speed mode.
9. **Shutter rules do not change.** The 180° default and the flicker/frame-rate
   shutter floor still apply. A 360° preset is hidden when it exceeds the live
   floor.

## Gating matrix

| Rate | Max size | Depth | Codec | Audio |
|---|---|---|---|---|
| 24 / 25 / 30 | Full sensor mode | 10-bit where verified | H.265/H.264 where verified | Yes |
| 48 / 50 / 60 | Full sensor mode | 10-bit only with per-fps verdict | H.265/H.264 where verified | Yes |
| 100 / 120 | 1080p/720p by default; 4K only with verdict | 8-bit | H.265 | Video-only if sync is not verified |
| 200 / 240 | 1080p/720p by default | 8-bit | H.265 | Video-only |

A rate is selectable only when the stream map has an enabled mode at the
current resolution, aspect and depth, and the encoder accepts the combination.
Otherwise it is shown disabled and red. The probe verdict, not the sensor
advertisement alone, decides 10-bit and HLG.

## Verification

For every rate the device claims:

- record a short clip and verify the container frame rate and duration;
- check dropped frames and thermal status for the longest supported take;
- confirm the audio track at 24–60 and confirm a video-only take at 100+ if
  audio is disabled;
- record one 10-bit clip per verified (size, fps);
- check that switching resolution/depth hides unsupported rates and falls back
  cleanly.

## Consequences

- The common creator lineup is covered without fractional-rate timestamp risk.
- Operators can see the full rate ladder and the exact rates their current
  resolution cannot record instead of wondering why a rate is missing.
- 100/200 are available for 50 Hz high-speed work when the hardware offers
  them, without forcing them onto every device.
- High-speed takes are honest about resolution, bit depth and audio.
- A future NTSC pack can add 23.976/29.97/59.94 without changing the default
  integer behaviour.

## Alternatives considered

- **Only 24/30/60/120/240** — rejected: drops 25/50 PAL acquisition and 48
  slow motion, and 240 alone is a poor PAL high-speed fit.
- **Offer every rate at every size** — rejected: encoder and thermal limits
  make most combinations dishonest.
- **Add 23.976/29.97/59.94 now** — rejected until audio and container timing
  are verified.
- **Force 100/200 globally** — rejected: most phone sensors advertise the
  120/240 family, not both.
