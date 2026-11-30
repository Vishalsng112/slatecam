# SlateCam documentation

Start here. Every other document is one hop away, and nothing here is
authoritative when it disagrees with the code.

## Find something in one step

```sh
scripts/where torch               # concern, file, symbol, ADR, API
scripts/where --file CameraController.kt
scripts/where --adr 0030
scripts/where --verdict logicalZoom
```

Ownership lives in [`registry/concerns.json`](registry/concerns.json) and is
rendered into [`generated/concerns.md`](generated/concerns.md). Do not read the
tree to find a symbol.

## I want to…

| Task | Start at |
|---|---|
| Build and run the app | [`../README.md`](../README.md), then [`../CONTRIBUTING.md`](../CONTRIBUTING.md) |
| Understand the architecture | [`codebase-map.md`](codebase-map.md) |
| Change a feature | [`generated/changes.md`](generated/changes.md) |
| Check whether an idea is already rejected | [`dropped.md`](dropped.md) |
| Learn the vocabulary | [`glossary.md`](glossary.md) |
| Know which phase we are in | [`roadmap.md`](roadmap.md) |
| See what is not done | [`backlog.md`](backlog.md) |
| Know why a design is the way it is | [`generated/adr-index.md`](generated/adr-index.md) → the ADR |
| Run a device test | [`quality-checklist.md`](quality-checklist.md), record in [`evidence/test-devices.md`](evidence/test-devices.md) |
| Know what a device supports | [`generated/device-matrix.md`](generated/device-matrix.md) |
| Cut a release | [`quality-checklist.md`](quality-checklist.md), [`fdroid.md`](fdroid.md) |
| Contribute code or review | [`../CONTRIBUTING.md`](../CONTRIBUTING.md), [`../.github/PULL_REQUEST_TEMPLATE.md`](../.github/PULL_REQUEST_TEMPLATE.md) |

## Three reading paths

**Contributor, first week.** `README` → `CONTRIBUTING` → `codebase-map` →
`glossary` → `generated/changes`. Run `scripts/verify --full` once before
opening a pull request.

**Coding agent.** `../AGENTS.md` (rules) → `scripts/where` → `generated/` →
`dropped.md`. Never read the whole tree; the index answers the location
questions.

**Release.** `roadmap` (phase 9) → `quality-checklist` → `fdroid` →
`generated/device-matrix` → `evidence/test-devices`.

## Six kinds of document

| Kind | Behaviour | Where |
|---|---|---|
| **State** | Describes only the present. Edit in place. | `roadmap`, `codebase-map`, `compatibility`, `device-database`, `probe-*`, `ui-design`, `quality-checklist`, `fdroid`, `analytics` |
| **Log** | Append-only history. Never authoritative for current behaviour. | `../CHANGELOG.md`, `evidence/test-devices.md` |
| **Decision** | Immutable once accepted; superseded by a new ADR. | `adr/` (lifecycle in [`adr/README.md`](adr/README.md)) |
| **Registry** | Hand-edited facts the generators read. | `registry/*.json` |
| **Generated** | Rendered output; CI rejects hand edits. | `generated/` |
| **Policy** | Rules for people and agents. | `../AGENTS.md`, `../CONTRIBUTING.md`, `../PRIVACY.md` |

Every Markdown file is classified in [`registry/docs.json`](registry/docs.json).
An unclassified file is a finding, so a new document has to declare which kind
it is.

## When documentation and code disagree

The code is right. Fix the document in the same change and run
`scripts/verify --strict`; a state doc that contradicts the code is a defect,
not a stale note. If the disagreement is about intent, the missing piece is an
ADR, not an older paragraph.

This is enforced, not requested: each state document declares the code it
describes in [`registry/docs.json`](registry/docs.json) (`claims`). A change
under those paths must touch the document, or carry the `docs: none` label with
a reason. `scripts/docs_impact.py --base origin/main` shows what a change owes
before the pull request is opened.

## Documentation debt

`scripts/docs_gen.py` writes `build/reports/docs-suspect.md`: state documents
whose owning paths changed after the document was last edited. That list is the
queue; do not treat a stale document as authoritative just because it exists.
