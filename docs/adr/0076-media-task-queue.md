# ADR 0076 — Media library on a background task queue

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.2 (media, storage and workflow)
- **Depends on:** ADR 0026 (media library and playback), ADR 0003 (modules)

## Context

ADR 0026 put MediaStore listing, storage sizing, frame-rate reads and thumbnail
generation behind synchronous Pigeon host methods. Pigeon invokes a synchronous
host method on the platform thread, so opening the library or scrolling a large
grid ran database queries and JPEG encoding against the same thread that drives
the Flutter UI. The Android frame pipeline shares that thread during camera
state work, so a slow volume scan could surface as a preview hitch rather than
just a slow list.

## Decision

1. **Read-side media methods run on a Pigeon task queue.** `listMediaClips`,
   `mediaStorageInfo`, `mediaClipThumbnail` and `mediaClipFrameRate` are marked
   `@TaskQueue(type: TaskQueueType.serialBackgroundThread)` in
   `pigeon/slatecam.dart`.
2. **Writes share the queue.** `deleteMediaClip` and `renameMediaClip` use the
   same serial queue so MediaStore mutations cannot interleave with a listing or
   a thumbnail read for the same clip.
3. **Share stays on the platform thread.** `shareMediaClip` starts an activity
   and remains a synchronous platform-thread call.
4. **One library owner.** The queue runs the existing `MediaLibrary` methods;
   no second media query path is added. The serial queue preserves call order,
   so a delete issued after a list is observed by the next list.
5. **Dart contract is unchanged.** Pigeon still exposes futures to Flutter; the
   annotation only moves handler execution. No Flutter call site changes.

## Consequences

- The library can query several volumes and decode thumbnails without occupying
  the platform thread.
- Thumbnail requests are serialized. The grid remains lazy, and a burst of
  visible tiles is processed in order rather than concurrently; this trades
  peak CPU for predictable ordering on one queue.
- Delete and rename see the same order as listing and thumbnail reads.
- Share keeps its activity-launch behaviour on the platform thread.

## Alternatives considered

- **Make the methods `@async` and dispatch inside `SlateCamBridge`** — adds a
  custom executor and callback plumbing for the same result; the Pigeon task
  queue is the supported mechanism.
- **Add a new asynchronous media API alongside the synchronous one** — creates
  two media paths and a compatibility shim, against the one-owner rule.
- **Keep the platform-thread calls** — acceptable only while the library is
  small; the backlog item exists because the grid and volume scans grow.
