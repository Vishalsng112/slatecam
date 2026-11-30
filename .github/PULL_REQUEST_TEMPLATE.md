## What this changes

<!-- One or two sentences. Link the issue if there is one. -->

Closes #

## Architecture checks

- [ ] No camera or encoder logic added to Dart
- [ ] No pixel data crosses the Flutter bridge
- [ ] Frames still follow the single camera → GL → destination path
- [ ] No feature gated on model, brand, or SoC name
- [ ] Bridge changes in `:bridge` are versioned and documented

## Documentation

A state document declares the code it describes in `docs/registry/docs.json`
(`claims`). If this change touches a claimed path, update that document too —
`python3 scripts/docs_impact.py --base origin/main` lists what it expects.

- [ ] Affected state docs updated, or the `docs: none` label applied with a reason
- [ ] `python3 scripts/docs_gen.py --check` and `python3 scripts/docs_check.py --strict` pass

## Testing

Device(s) tested on (required for `:core:camera`, `:core:codec`, `:core:gpu`):

| Device | Android version | Result |
|---|---|---|
|  |  |  |

- [ ] Unit tests added or updated
- [ ] `git commit -s` used (DCO sign-off present)
