# Architecture decision records

One decision per file, named `NNNN-slug.md`, numbered sequentially from 0001.
The body is immutable once accepted: later reasoning goes in a new ADR that
supersedes it, not in an edit of the original. `scripts/verify` enforces the
header and the supersede graph.

## Header fields

```markdown
# ADR NNNN — Short title

- **Status:** <value from the table below>
- **Date:** YYYY-MM-DD
- **Phase:** <roadmap phase>
- **Depends on:** ADR NNNN (topic), …        optional
- **Updated by:** ADR NNNN (what changed)   optional
- **Superseded by:** ADR NNNN (topic)       required when Status is Superseded
- **Superseded in part by:** …              required when Status is Superseded in part
```

## Status values

| Status | Meaning | Required field |
|---|---|---|
| `Proposed` | Under discussion, not implemented | — |
| `Accepted` | Implemented and current | — |
| `Superseded` | Replaced entirely; read the successor instead | `Superseded by:` |
| `Superseded in part` | Some decisions replaced, the rest still current | `Superseded in part by:` |
| `Deprecated` | Still in the tree, no longer the direction; do not extend it | — |

Qualifiers are fields, not prose on the `Status` line: a decision that changed
under a successor ADR uses `Updated by:`, a design note added later uses
`Amended:`. `Status` itself must be exactly one value from the table so a
reader — human or agent — can answer "is this still the goal?" without parsing
sentences.

## Before implementing an ADR

Check the status. `Superseded` and `Deprecated` records must not be
re-implemented; follow the successor or `docs/backlog.md`. When a decision
changes, write the new ADR first, point the old one at it, then change code.

## Gaps

A decision that was reversed without an ADR is a defect: the current state has
no record. `docs/backlog.md` tracks those gaps (for example the metering removal
recorded only in `CHANGELOG.md`).
