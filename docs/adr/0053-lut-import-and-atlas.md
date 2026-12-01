# ADR 0053 — User LUT import and a tiled 2D atlas

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 4 (colour/monitoring)
- **Depends on:** ADR 0020 (picture profiles), ADR 0018 (scene-linear shader)

## Context

`LutLibrary` could already parse `.cube` files and the bridge could apply one,
but the UI hid the controls and the only way to add a file was to place it in
the app-private `files/luts` directory. The shader also packed a LUT as a single
row of `n*n` slices. At n=65 that texture is 4225 px wide, above the 4096 limit
on many GPUs, so 65³ LUTs could not be supported honestly.

## Decision

1. **Import through the system picker.** The Look card launches
   `ACTION_OPEN_DOCUMENT` from the activity. The bridge copies the selected
   stream into `files/luts`, rejects anything over 32 MB or not parseable as a
   `.cube`, sanitises the filename, and never asks for broad storage access.
2. **Auto-select the imported LUT.** A successful import refreshes the library,
   selects the new entry, persists the choice and applies it. Duplicate names
   get a numbered suffix; cancel clears the importing flag.
3. **The Look card owns the workflow.** It lists `None` plus every LUT, offers
   Import and Reload, shows import progress and the error text. Under the
   Standard profile the chips are disabled with a one-line reason, because
   Standard is the sensor pass-through and a creative LUT must not contaminate
   it.
4. **Tile the atlas.** `LutAtlas` packs slices into a `ceil(sqrt(n))` grid:
   33³ becomes 198×198 and 65³ becomes 585×520, both inside GLES2 texture
   limits. The shader computes the tile from the blue slice and samples the
   two neighbouring tiles, exactly as before.
5. **Keep the creative LUT distinct from a monitoring LUT.** This change is the
   creative path used by preview and recording. A preview-only LUT remains a
   separate backlog item.

## Alternatives considered

- **A Flutter file-picker plugin** — rejected: adds a second platform channel
  and dependency for a native SAF job the activity already owns.
- **Write to a public Downloads folder** — rejected: scoped storage needs
  broad access and pollutes the user’s files.
- **A GLES3 3D texture** — rejected: the renderer is GLES2 and a tiled 2D atlas
  solves 65³ without a context change.
- **Keep the single-row atlas** — rejected: 65³ exceeds common texture limits.
- **Enable LUTs on Standard** — rejected: Standard is deliberately unprocessed.

## Consequences

- Operators can import a `.cube` from Downloads/Drive/USB without a file
  manager round trip.
- 65³ LUTs upload as a 585×520 atlas; the log reports the size and tile grid.
- The Look card explains why a LUT is inert under Standard.
- The imported file lives in app-private storage and is removed with the app.
