# ADR 0058 — GPU and EGL capability collection in the prober

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 1 (prober) / 4 (GPU)
- **Depends on:** ADR 0003 (modules), ADR 0022 (viewfinder presentation)

## Context

The probe schema reserved `system.gles`, `system.gpu_capabilities` and
`system.egl_capabilities`, but nothing emitted them. The reserved note said they
need a live EGL context, which the prober did not own. That left the 10-bit/HLG
surface work without measured renderer, float-target, colour-space or 10-bit
config facts.

## Decision

1. **The prober creates its own short-lived context.** `GpuSource` initializes
   the process default EGL display, chooses an ES2 pbuffer config, creates a
   1×1 pbuffer and an `EGL_OPENGL_ES2_BIT` context, queries GLES and EGL, then
   destroys the surface and context.
2. **Never terminate the process display.** `eglTerminate` would tear down the
   display the renderer may still be using for a live preview. The display stays
   initialized until the process exits; renderer teardown already handles its
   own lifecycle.
3. **Record raw strings and a small summary.** `gles` carries version, vendor,
   renderer, shading-language version, sorted extensions and texture/renderbuffer
   limits. `egl_capabilities` carries version, vendor, sorted extensions and the
   two config facts. `gpu_capabilities` holds the derived booleans:
   float render targets, half-float render targets, BT.2020 linear/PQ/HLG and a
   10-bit config.
4. **Measure, do not assume.** The 10-bit fact comes from `eglChooseConfig` with
   RGBA 10/10/10/2, ES2 and a window surface; the colour-space facts come from
   the EGL extension string; float targets come from the GLES extension string.
5. **Absent means not collected.** If display initialization or context creation
   fails, the affected blocks are omitted and a warning is added. They are
   never emitted as `false`.
6. **The probe owns the sweep.** The collector lives in `:core:probe` and uses
   platform EGL/GLES directly. It does not add a dependency from the prober to
   the renderer, and the renderer's camera-surface setup is not reused.

## Consequences

- A report now answers whether the process display can render to float targets,
  expose BT.2020/HLG colour spaces and choose a 10-bit window config.
- The probe costs one small pbuffer context per report run; it runs on the
  report thread and leaves no surface behind.
- The measured config is the process default display, not the renderer's live
  surface. A renderer-dependent gate must still cite the encoder or session
  verdict; this collection is a capability fact, not a replacement for those
  checks.
- Schema version becomes 1.14.0 and prober version 1.15.0.

## Alternatives considered

- **Collect from the renderer's live context** — rejected: the renderer may not
  exist on first launch, and the probe runs before the camera opens.
- **Put the collector in `:core:gpu` and make the prober depend on it** —
  rejected: it would widen the module graph and couple the capability sweep to
  the camera renderer without sharing any of its camera-surface setup.
- **Terminate the display after querying** — rejected: it can invalidate a live
  renderer context in the same process.
- **Emit `false` for a failed collection** — rejected: absence is honest;
  `false` would be a verdict the prober did not measure.
