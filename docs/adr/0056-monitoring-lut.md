# ADR 0056 — Preview-only monitoring LUT

- **Status:** Accepted
- **Date:** 2026-12-01
- **Phase:** 4 (colour/monitoring)
- **Depends on:** ADR 0016 (colour architecture), ADR 0053 (LUT import and atlas)

## Context

The Look card applies one creative LUT to the delivery signal. Both the
preview and the encoder sample that LUT, so an operator cannot judge a display
transform or a client LUT without baking it into the take. Monitoring aids such
as zebra and false colour are already preview-only; a monitoring LUT belongs in
the same layer.

## Decision

1. **Two independent LUT slots.** The renderer owns a creative slot and a
   monitor slot, each with its own atlas texture and uniforms. The existing
   upload path is shared; no second LUT parser or atlas format is added.
2. **Shared library, separate selection.** `CameraState.luts` lists every
   imported `.cube` file once. `creativeLut` and `monitorLut` record the two
   selections, persist independently and fall back to `none` when a file
   disappears.
3. **The encoder never sees the monitor slot.** The shader applies the creative
   LUT to both outputs and the monitor LUT only when `uIsPreview == 1`. The
   analysis pass, the encoder surface and the recorded file are untouched.
4. **Order after the creative look.** The monitor LUT runs after the look
   gamma and creative LUT, in the display-referred domain, so it represents the
   final monitor transform rather than another creative grade.
5. **Independent of the picture profile.** A monitoring LUT stays available
   under Standard because it never contaminates the recorded signal. The
   creative chips keep their existing Standard gate.
6. **The Look card owns the workflow.** A `MONITOR LUT` chip row lists `Off`
   plus the shared library and explains that the recording keeps the creative
   LUT. Import and reload stay in the same card; the Monitoring card keeps its
   existing preview aids.

## Consequences

- Operators can load a client or display LUT for judging the shot while the
  take keeps the creative look or the untouched Standard profile.
- The preview costs one extra texture fetch and two sampler uniforms; the
  recording path is unchanged.
- Two LUTs can be resident at once. Both atlases are freed on teardown and
  re-uploaded when the camera reopens.
- The Pigeon contract gains `monitorLut`, `setMonitorLut` and the shared `luts`
  catalog; `creativeLuts` is renamed to `luts`, not duplicated.

## Alternatives considered

- **Replace the creative LUT in the preview** — rejected: the operator would
  lose the view of the delivered look.
- **Apply the monitor LUT to both outputs** — rejected: defeats the purpose and
  silently changes the recording.
- **A separate monitoring library** — rejected: the files and atlas are the
  same; only the selection differs.
- **A monitoring-LUT toggle in the Monitoring card** — rejected: LUT selection
  already lives in the Look card, and duplicating import/reload there would
  split one workflow across two cards.
