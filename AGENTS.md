# Agent guide

Start at [`docs/README.md`](docs/README.md). It routes to the right document and
[`docs/registry/docs.json`](docs/registry/docs.json) decides what is state and
what is history. Read [`docs/codebase-map.md`](docs/codebase-map.md) for
structure, and [`docs/dropped.md`](docs/dropped.md) before proposing an approach.

## Rules

- **Hard constraint: no comments in code.** Never write code comments — no line
  comments, block comments, KDoc or docstrings — in Kotlin, Dart, Gradle, YAML
  or scripts. Names, types, structure and tests carry the explanation;
  documentation belongs in `docs/`.
- **No device-specific branches.** Gate features with probe verdicts, live
  `CameraCharacteristics` and device-database data. Never on brand/model/SoC.
- **Probe first.** Claimed capability is not verified capability; read the SPS,
  session result or recording before enabling a feature.
- **One pixel path.** Camera → GL → preview/encoder/analysis. Do not open a
  second camera-to-encoder path a codec or AI extra.
- **No legacy/backport.** Change the current architecture; do not add
  compatibility shims for superseded internal APIs.
- **Reuse, never duplicate.** Extend the component that already owns the
  concern (widget, catalog, controller, selector). Do not clone an existing
  widget, helper or algorithm, and do not add a parallel path, flag or
  one-off branch to patch a bug. A bug fix belongs in the shared component so
  one code inspection covers every caller.
- **Kotlin owns state.** Flutter renders Pigeon snapshots and sends commands.
- **State or log.** A state doc describes only the present; history goes to
  `CHANGELOG.md`, an ADR or `docs/evidence/`. `docs/registry/docs.json`
  classifies every file and decides which docs are checked for stale wording.
- **Locate, don't search.** `scripts/where <term>` returns the owning concern,
  files, symbols and ADRs. Use it before opening files.
- **Edit the registry, not the output.** Ownership, change guides, flows and
  verdict wiring live in `docs/registry/*.json`; `docs/generated/` is rendered
  by `python3 scripts/docs_gen.py` and rejected by `scripts/verify` when stale.
- **Check dropped before you build.** [`docs/dropped.md`](docs/dropped.md) lists
  approaches that were already rejected. Reviving one starts with an ADR.
- **Touch the document that owns the code.** A change under a path claimed in
  `docs/registry/docs.json` updates that state document in the same change;
  `scripts/docs_impact.py` fails otherwise. A claimed doc may not be left stale.
  Acknowledging is a last resort.

## Release actions

- **Do not create a release version, bump the version, commit, tag or push
  unless the user explicitly asks for that action in the current prompt.**
  Implementing a change, updating docs or running tests is not permission to
  publish.
- A request to implement or verify is not a request to release. Wait for an
  explicit instruction such as “commit”, “push”, “tag” or “publish the release”.
- Leave working-tree changes uncommitted until that instruction arrives.

## After a change

- Shipped behaviour: add an entry to `CHANGELOG.md`.
- New or renamed concern, flow or verdict wiring: edit `docs/registry/*.json`
  and run `python3 scripts/docs_gen.py`.
- Phase status/order changed: update `docs/roadmap.md`.
- New unfinished work: add it to `docs/backlog.md` under the owning phase; do
  not duplicate shipped history there.
- New architecture decision: add an ADR under `docs/adr/`.
- New/changed contract (Pigeon, probe schema, device DB): update the owning doc
  and regenerate Pigeon when needed.

## Verify before claiming done

`scripts/verify --full` runs the documentation checks, `flutter analyze`, the
module graph and the unit tests. Errors always fail; `--strict` also fails on
warnings. Build the debug APK when app code changed:
`flutter build apk --debug`.

Real-device tests and evidence go in `docs/evidence/test-devices.md` with the build
number and measured outputs; the current answer per device is
`docs/generated/device-matrix.md`. The current test bench is the Xiaomi Pad 6 and
POCO X6 Pro. The Xiaomi Pad 6 is 8-bit-only; historical Phase 3/5.5 evidence
from the previous OnePlus Pad 3 bench is retained in `docs/evidence/test-devices.md`.
