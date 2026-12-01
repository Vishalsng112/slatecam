# ADR 0065 — Lens-role heuristics for wide phones and relative macros

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 5.5 (lens set)
- **Depends on:** ADR 0029 (logical zoom), ADR 0037 (calibration)

## Context

Android exposes no “main camera” flag. The prober assigns roles relative to a
reference lens in the 50°–100° horizontal-FOV band. Phones whose main lens is
itself at or above 100° have no candidate in that band, so every lens became
`ultrawide` and the UI lost a default lens. The macro rule also used an absolute
2.5 MP cut, which misses macros on 108 MP-class mains and can mislabel large
fixed-focus lenses.

## Decision

1. **Wide-phone fallback.** When no lens is in the normal-FOV band and at least
   two lenses are at or above 100°, the narrowest wide lens becomes the
   reference if its FOV ratio to the widest is at least 0.6. The other wide
   lenses stay relative to it. A single wide lens plus a tele keeps the
   `absolute_fov` fallback, so an ultrawide is not invented as the main lens.
2. **Reference is always default.** The chosen reference is classified
   `default` even when its FOV is above 100°; the rule that a wide FOV is
   `ultrawide` applies only to non-reference lenses.
3. **Relative macro cut.** A normal-FOV, fixed-focus lens is `macro` when its
   pixel count is at most 25% of the largest default sensor. The absolute 2.5 MP
   ceiling is removed.
4. **Unknown stays visible.** A camera without usable sensor/FOV data keeps
   `role: unknown`; the bridge's lens list accepts `unknown` instead of
   filtering it out.
5. **No device-name or brand branches.** The heuristics use relative FOV, pixel
   count, capability score and fixed-focus state only.

## Consequences

- A wide-phone main lens becomes the default and the ultrawide remains relative
  to it.
- A 108 MP main with a 5 MP fixed-focus macro classifies correctly.
- A fixed-focus 24 MP lens against a 50 MP default stays default, not macro.
- Lenses with missing physical size remain available in the lens UI instead of
  disappearing.
- Existing reports keep their recorded roles; re-running the probe applies the
  new heuristics.

## Alternatives considered

- **Treat every lens above 100° as ultrawide** — rejected: leaves wide-phone
  devices with no default lens.
- **Use the highest-score lens as the default unconditionally** — rejected:
  capability score alone does not express focal length and can promote a tele.
- **Keep the fixed 2.5 MP macro cut** — rejected: it is tied to one sensor class.
- **Hide unknown lenses** — rejected: the operator loses a usable camera.
