# Registry

The only hand-edited source for ownership, change guides, flows and probe-verdict
wiring. `scripts/docs_gen.py` renders `docs/generated/` from these files and the
source tree; `scripts/verify` fails when the output is stale.

Do not add a second owner for an existing symbol, and do not add a concern whose
job belongs to an existing one. Extend the component that already owns it.

## `concerns.json`

| Field | Meaning |
|---|---|
| `concerns[].id` | Stable kebab-case key. Used by `scripts/where` and the generated anchor. |
| `concerns[].title` | One line, written for someone who has never opened the module. |
| `concerns[].modules` | Gradle paths (`:core:camera`) or `flutter`. |
| `concerns[].owners` | `{"file", "symbols"}`. The file owns the concern; the symbols are what to read first. |
| `concerns[].adrs` | Decisions that constrain this concern. Must exist. |
| `changes[]` | `change`, `start {file, symbols}`, `then[]`, `docs[]`. The single path for that change. |
| `flows[]` | `title`, `steps[]`. Cross-module paths only; a flow that stays inside one module is a change guide. |

Rules the validator enforces:

- every owner file exists and every listed symbol is declared in it;
- one symbol has one owning concern;
- every ADR reference resolves;
- every tracked source file (`android/`, `lib/`) has an owner.

## `pigeon.json`

Method descriptions for `docs/generated/pigeon-contract.md`, keyed by `host`
and `flutter`. The Pigeon schema carries no comments, so this file is the
description source; signatures still come from `pigeon/slatecam.dart`.

## `verdicts.json`

| Field | Meaning |
|---|---|
| `id` | Verdict family as written by the prober (`hevc_main10_encode`, `logicalZoomHandoff_cX`). |
| `meaning` | What a pass actually proves, in one sentence. |
| `evaluator` | `{"file", "symbols"}` that measures it. |
| `consumer` | `{"file", "symbols"}` gate that reads it, or `null`. |
| `role` | `evidence` when the verdict feeds the device database instead of a runtime gate. |

A verdict with no consumer is a finding to explain, not to hide: either wire it
to a gate or mark it `evidence` with a `note`.

## Adding a concern

1. Add the row with the file that already owns the behaviour.
2. `python3 scripts/docs_gen.py`
3. `scripts/verify --strict`
4. If a new source file appeared, the validator lists it until it has an owner.
