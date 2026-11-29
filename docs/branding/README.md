# SlateCam branding

## App icon

The mark is an **S-shaped aperture inside a viewfinder frame**. The amber blades
form the S and read as an iris; the four bone brackets and the record-red dot
make the cinema-camera context immediate without repeating the usual lens
circle.

It is deliberately flat and geometric so it survives launcher masks and small
densities: three colours, one silhouette, no text.

| Token | Value | Use |
|---|---|---|
| Slate black | `#0E0F0E` | full-bleed background |
| Bone | `#FAF0DD` | viewfinder brackets |
| Amber | `#FEA708` | aperture S |
| Record red | `#D21E2E` | record dot |

## Assets

- `slatecam-icon-1024.png` — master artwork.
- `android/app/src/main/res/mipmap-*` — legacy, round, adaptive foreground and
  monochrome launcher assets.
- `mipmap-anydpi-v26` / `mipmap-anydpi-v33` — adaptive icon contracts; v33 adds
  the monochrome layer for themed icons.

Adaptive foregrounds scale the master to 72% of the 108 dp layer so the whole
frame stays inside the visible mask, with the artwork background flattened to
`#0E0F0E` so it blends into the icon background.

## Regenerating

From a new `slatecam-icon-1024.png`, regenerate the density set with ImageMagick
and keep the same file names. The current set was produced at:

| Folder | Legacy | Round | Foreground / monochrome |
|---|---|---|---|
| `mipmap-mdpi` | 48 | 48 | 108 |
| `mipmap-hdpi` | 72 | 72 | 162 |
| `mipmap-xhdpi` | 96 | 96 | 216 |
| `mipmap-xxhdpi` | 144 | 144 | 324 |
| `mipmap-xxxhdpi` | 192 | 192 | 432 |

Do not point the manifest back at the Flutter template icon; `ic_launcher` and
`ic_launcher_round` are the launcher entry points.
