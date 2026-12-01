# ADR 0071 — Batch clip selection and delete

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.2 (media and workflow)
- **Depends on:** ADR 0026 (media library)

## Context

The clip library could open, share and delete one clip at a time. Cleaning a
test shoot or a full card meant repeating the single-delete flow. The library
already owns MediaStore rows and gyro sidecars through `MediaLibrary.delete`.

## Decision

1. **Selection mode in the library.** A `Select clips` header action or a
   long-press on a tile enters selection mode. Tiles show a check badge and an
   accent border; tapping toggles, and back/cancel exits without deleting.
2. **Select all / clear / count.** The header shows `N selected`, offers Select
   all, Delete selected and Cancel. Refresh and Select are hidden while
   selecting.
3. **One confirmation for the batch.** Delete selected asks
   `Delete N clips?` once, not per clip.
4. **Per-clip delete calls.** The batch loops the existing
   `deleteMediaClip(id)` host method so MediaStore row, thumbnail cache and gyro
   sidecar cleanup stay in one place. Partial failures are reported as
   `N of M clips deleted`.
5. **Single-clip flow stays.** The player still has its own Share and Delete
   actions; batch mode only exists in the grid.
6. **Reload after delete.** The library refreshes from MediaStore and prunes
   selected ids so deleted clips cannot linger in selection state.

## Consequences

- Operators can clean a batch without repeating five steps per clip.
- The confirmation states the count and the destructive action.
- A single failure does not abort the remaining deletes; the result is explicit.
- No new Pigeon method is required.

## Alternatives considered

- **Swipe-to-delete per tile** — rejected: no room for confirmation and easy to
  trigger accidentally.
- **A new `deleteMediaClips(List<String>)` host method** — rejected for now:
  the loop reuses the tested single delete path; a batch method would need the
  same partial-failure contract.
- **Select on tap without a mode** — rejected: tapping a tile must still open
  playback by default.
