# ADR 0074 — External storage destinations

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.2 (media and workflow)
- **Depends on:** ADR 0026 (media library), ADR 0067 (storage-full recovery)

## Context

Recording always targeted `VOLUME_EXTERNAL_PRIMARY`. SD cards and USB-C SSDs
were invisible even when mounted. The library also assumed a single MediaStore
volume and used bare numeric IDs, so clips from a second volume could not be
identified safely.

## Decision

1. **Destination is a MediaStore volume id.** `MediaLibrary.volumeNames` reads
   `MediaStore.getExternalVolumeNames`; the primary volume remains the default.
   The selection persists in shoot preferences and falls back to the primary
   when the selected volume disappears.
2. **Composite clip ids.** A clip id is `<volume>:<numericId>`. `MediaLibrary`
   parses it for thumbnail, delete, share, rename and frame-rate lookups, so
   operations always target the correct volume.
3. **List every volume.** The library queries each external volume for the
   `Movies/SlateCam` relative path and merges the results newest first. Recording
   inserts into the selected volume's collection.
4. **Destination labels and space.** `destinations()` pairs MediaStore volume
   names with `StorageManager` volume descriptions, removable flags and
   `StatFs` free/total bytes. State carries the list and the selected id; the
   Video format card shows a selector when more than one volume exists and a
   `Recording to <label> · <free>` line always.
5. **All storage gates use the selection.** The pre-record budget and in-take
   monitor call `storage(volume)` for the selected destination. Losing the
   destination mid-take stops with `storage removed · clip saved`.
6. **No hardcoded device storage.** The list, labels and capacity come from the
   platform; no model or mount-path branch.

## Consequences

- A mounted SD card or USB-C SSD can be selected, recorded to, listed and
  played back.
- Existing primary-volume clips still work through the composite id.
- Removing a selected drive falls back to primary before a new take and stops a
  running take rather than writing into a vanished volume.
- The library query runs once per volume; thumbnail/frame-rate reads remain
  lazy.
- A volume that MediaStore has not indexed will not appear even if mounted.

## Alternatives considered

- **SAF tree URIs only** — rejected: MediaStore already owns playback, share and
  delete; a second storage abstraction would duplicate the library.
- **Keep numeric IDs** — rejected: ids collide across volumes.
- **Destination per clip in a separate table** — rejected: the volume is encoded
  in the MediaStore URI already; an id prefix is enough.
