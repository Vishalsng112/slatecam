# ADR 0072 — Rename clips in the SlateCam album

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 8.2 (media and workflow)
- **Depends on:** ADR 0026 (media library)

## Context

Clips are recorded with timestamp filenames and the player had no way to give
one a meaningful name. The gyro sidecar is keyed by the clip filename, so a
rename must move both the MediaStore row and the sidecar together. The album is
already the `Movies/SlateCam` MediaStore relative path.

## Decision

1. **Sanitise in shared Kotlin.** `ClipNaming.sanitize` trims, preserves
   letters/digits/spaces/`-`/`_`/`(`/`)`/`.`, replaces path/control characters
   with `_`, caps the base at 100 characters and appends `.mp4` only when
   missing.
2. **One MediaStore update.** `MediaLibrary.rename` updates
   `DISPLAY_NAME` on the existing URI. The row stays in the
   `Movies/SlateCam` album; no move or copy is performed.
3. **Move the sidecar with the clip.** The old `<base>.gyro.json` is renamed to
   the new base in app-private `files/gyro`. A missing sidecar is a no-op.
4. **Surface the result.** `renameMediaClip` returns the sanitised name or null.
   The player dialog pre-fills the current base name and reports a failure
   without changing the displayed name.
5. **Reload after success.** The library refreshes from MediaStore so the grid
   and selected player title use the new name.
6. **No album duplication.** The SlateCam album is the existing recording
   destination; rename never creates a second folder or a copy.

## Consequences

- A clip can be named for the scene while staying in the same album.
- The gyro sidecar keeps matching the clip filename.
- Empty or punctuation-only names are refused; invalid characters are replaced
  rather than rejected.
- Duplicate display names are allowed by MediaStore; the row id remains the
  stable identity.
- The thumbnail cache is keyed by media id and stays valid after a rename.

## Alternatives considered

- **Rename by moving the file** — rejected: MediaStore already owns the row and
  a move risks a copy/permission error.
- **Keep the old sidecar name** — rejected: delete and post-processing would no
  longer find it.
- **Let the UI validate only** — rejected: the same rules must apply to any
  caller, so sanitisation lives in Kotlin.
