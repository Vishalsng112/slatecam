# ADR 0067 — Storage-full recovery

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.1 (correctness and reliability)
- **Depends on:** ADR 0026 (media library), ADR 0050 (finalization)

## Context

A take could start with almost no free space. If the disk filled during the
take, `MediaMuxer.writeSampleData` failed, but `ClipRecorder.stop()` still
reported the muxer as started, so `commitDestination` published a pending
MediaStore row containing a corrupt clip. There was no pre-record space guard
and no free-space monitor during the take.

## Decision

1. **Pre-record requirement.** `RecordingStorage.requiredFreeBytes` adds the
   payload for 60 seconds at the active mode bitrate to a 256 MB reserve. The
   launch check uses the same storage volume as MediaStore
   (`MediaLibrary.storage().freeBytes`) and refuses with the required and free
   MB values.
2. **Monitor during the take.** The existing one-second take tick checks the
   same volume. Below the 128 MB stop reserve it calls the internal stop path
   with `storage full: N MB free`, so the clip finalizes before the filesystem
   is exhausted.
3. **Fatal muxer errors discard the clip.** `ClipRecorder` now exposes
   `fatalError` for muxer start/write/stop failures and a stalled drain. The
   bridge commits only when finalization succeeded **and** `fatalError` is null;
   otherwise the pending URI/file is abandoned and the error is surfaced.
4. **One stop path.** `stopRecordingInternal(reason)` guards against double
   stops, carries the stop reason into state, and is shared by the user button
   and the storage monitor.
5. **No device-specific thresholds.** Storage checks use the active mode's
   bitrate and the destination volume, not a device name or fixed resolution.

## Consequences

- A full disk refuses the take before the muxer opens.
- An in-progress take stops cleanly with a visible reason and a short, valid
  clip up to that point.
- A muxer write failure never leaves a published corrupt clip or a pending
  MediaStore row.
- Audio failure remains non-fatal: the video clip is kept and the audio error is
  reported.
- The 60-second requirement scales with bitrate; a 4K CBR take needs more free
  space than a 1080p VBR take.

## Alternatives considered

- **Only check at start** — rejected: a long take can consume the reserve.
- **Let the muxer fail and publish anyway** — rejected: a corrupt clip is worse
  than no clip.
- **Use a fixed free-space threshold for every mode** — rejected: it ignores
  bitrate and resolution.
- **Delete the oldest clip automatically** — rejected: destructive without
  operator consent.
