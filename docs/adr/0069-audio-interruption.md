# ADR 0069 — Audio interruption stops the take cleanly

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.1 (correctness and reliability)
- **Depends on:** ADR 0028 (audio), ADR 0068 (low battery)

## Context

A phone call or another app taking audio focus could interrupt `AudioRecord`
while the video encoder and muxer kept running. The audio track could truncate
or the recorder could fail without a controlled stop, and there was no focus
request to make the interruption explicit.

## Decision

1. **Request focus for an audio take.** Non-timelapse recording requests
   `AUDIOFOCUS_GAIN` with `USAGE_MEDIA` and `CONTENT_TYPE_SPEECH` before opening
   the recorder. Focus is re-requested on resume and abandoned on finalize and
   dispose.
2. **Any loss stops.** `AudioInterruption.shouldStop` treats every negative focus
   change (`LOSS`, `LOSS_TRANSIENT`, `LOSS_TRANSIENT_CAN_DUCK`) as a stop; gain
   does not.
3. **Clean stop path.** The listener calls
   `stopRecordingInternal("audio interrupted · clip saved")`, which reuses the
   single stop guard, finalize thread, gyro cleanup and valid-clip commit.
4. **Paused takes ignore focus changes.** A paused take has no audio queue, so a
   transient loss does not end it; resume re-requests focus.
5. **Timelapse is unaffected.** Timelapse records video only and does not
   request or react to audio focus.

## Consequences

- An incoming call or another audio app ends the take with a visible reason and
  a valid clip up to that point.
- Focus is released when the take finalizes or the bridge is disposed.
- A denied focus request does not prevent video-only recording; the recorder's
  existing audio error path still reports a missing audio track.
- The listener is independent of storage and battery stops; the first trigger
  wins through the shared stop guard.

## Alternatives considered

- **Ignore focus and keep recording** — rejected: audio is truncated and the
  operator has no explanation.
- **Duck the recording audio** — rejected: a take must not mix other apps'
  sound.
- **Stop only on permanent loss** — rejected: a call is transient and still
  interrupts the microphone.
- **Use a phone-state listener only** — rejected: other audio apps and
  assistants also matter, and focus covers them.
