# Dropped

Approaches that were considered and are **not** the direction. Check this list
before implementing anything that sounds like a good idea in isolation: the
absence of code is not evidence that nobody considered it.

Reviving an entry is allowed, but it starts with an ADR that supersedes the
authority below — not with a pull request that quietly reintroduces it.

| Dropped | Why | Authority |
|---|---|---|
| User-facing colour calibration (shoot a ColorChecker, per-lens matrices) | Operators will not carry and light a chart; the HAL has already tone-mapped the stream. Calibration stays a maintainer tool. | ADR 0037 |
| A 3×3 colour matrix fitted in scene-linear just to match lenses | Clips, shifts hue and amplifies shadow noise on display-referred 8/10-bit video | ADR 0037, decision 6 |
| Cross-sensor white-balance matching on lens switch | Produced yellow-main / blue-ultra casts; each lens's own AWB is the only colour authority | ADR 0037 |
| A backward-compatibility shim for superseded internal APIs | The architecture moves forward; no legacy paths inside the app | [`../AGENTS.md`](../AGENTS.md) |
| Gating a feature on brand, model or SoC name | Claimed identity is not capability; the same build must behave identically on two devices with the same probe result | [`../AGENTS.md`](../AGENTS.md), [`compatibility.md`](compatibility.md) |
| A second camera-to-encoder path for a codec, LUT or AI extra | Breaks the single pixel path, doubles the surface and the drift | [`../AGENTS.md`](../AGENTS.md), ADR 0018 |
| Tabs or dropdowns for primary camera actions | The fixed record/lens/mode bar exists so no primary choice is behind a menu | ADR 0008, ADR 0041 |
| "Lite mode" for API 29–32 as a separate product path | Superseded by the SDK-level decision; one app, capability-gated | ADR 0002 |
| SlateLog as a recordable log delivery | Removed from the colour pipeline; profiles ship look gammas only | ADR 0020 (status of ADR 0005) |
| The metering pattern selector and response-speed control | Removed in build 2216; only the fixed multi pattern remains. No ADR records that removal yet — see [`backlog.md`](backlog.md) | [`../CHANGELOG.md`](../CHANGELOG.md), ADR 0011 |
| Accounts, ads, app telemetry, cloud processing | Not part of the product; the app is local and offline | [`../README.md`](../README.md), [`../PRIVACY.md`](../PRIVACY.md) |
| Hidden macro lenses exposed as selectable cameras | Their activation destabilises the session and the camera list | ADR 0029, [`backlog.md`](backlog.md) |
| Forcing a camera tone-map or gamma mode (`TONEMAP_MODE_GAMMA_VALUE`, `TONEMAP_MODE_FAST`) | The bench does not advertise `gamma_value`; forcing FAST made the ultra-wide render blue against the stock camera; a forced curve is risky with HLG10. The HAL default is the colour baseline | ADR 0016, ADR 0047 |

## Not on this list (still wanted)

Postponed work is in [`backlog.md`](backlog.md), and a feature that is merely
unfinished (for example true 10-bit encoder input, or the creative LUT picker)
is **not** dropped. Do not cite this page to refuse backlog work.
