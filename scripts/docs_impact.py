#!/usr/bin/env python3
"""Block documentation drift introduced by the change under review.

A state document declares the paths it describes (`claims` in
docs/registry/docs.json). When a change touches one of those paths, the same
change must touch the document, or accept the drift explicitly:

  scripts/docs_impact.py --base HEAD~1          review a range
  scripts/docs_impact.py --base origin/main --ack "copy-only change"

Exit status is 1 when a claimed document was not updated and no acknowledgement
was given. Existing staleness is not reported here: only paths this change
touches. That keeps legacy debt out of the way while making new debt
impossible to merge silently.

CI runs this per pull request; apply the `docs: none` label to acknowledge.
Stdlib only.
"""

from __future__ import annotations

import argparse
import json
import os
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REGISTRY = os.path.join(ROOT, "docs", "registry", "docs.json")


def git(*args: str) -> list[str]:
    completed = subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True)
    if completed.returncode != 0:
        raise SystemExit(f"git {' '.join(args)} failed: {completed.stderr.strip()}")
    return [line for line in completed.stdout.splitlines() if line.strip()]


def changed_files(base: str) -> set[str]:
    files = set(git("diff", "--name-only", base))
    files |= set(git("ls-files", "-o", "--exclude-standard"))
    return files


def claims() -> list[dict]:
    with open(REGISTRY, encoding="utf-8") as handle:
        registry = json.load(handle)
    return [doc for doc in registry.get("docs", [])
            if doc.get("kind") == "state" and doc.get("claims")]


def claims_registry() -> dict:
    with open(REGISTRY, encoding="utf-8") as handle:
        return json.load(handle)


def covers(claim: str, path: str) -> bool:
    return path == claim or path.startswith(claim.rstrip("/") + "/")


def main() -> int:
    parser = argparse.ArgumentParser(description="Documentation impact of a change")
    parser.add_argument("--base", default="HEAD",
                        help="git revision to compare against (default: HEAD)")
    parser.add_argument("--ack", nargs="?", const=True, default=None,
                        help="accept the drift without editing the document; "
                             "the reason is printed for the record")
    parser.add_argument("--json", action="store_true")
    parser.add_argument("--stale", action="store_true",
                        help="fail when a claimed state document is already stale "
                             "(the ratchet; no --base needed)")
    args = parser.parse_args()

    if args.stale:
        import docs_gen
        rows = docs_gen.stale_rows(claims_registry())
        stale = [row for row in rows if row["state"] == "stale"]
        if args.json:
            print(json.dumps({"stale": stale}, indent=2))
        else:
            if not stale:
                print("no claimed state document is stale")
            for row in stale:
                print(f"STALE        {row['path']}  (owner: {row['owner']})")
                print("             the code it describes changed after the last edit")
            if stale:
                print("\nUpdate each document above, or run scripts/docs_gen.py "
                      "and read build/reports/docs-suspect.md.")
        return 1 if stale else 0

    if os.environ.get("DOCS_ACK", "").lower() in {"1", "true", "yes"}:
        args.ack = args.ack or True

    touched = changed_files(args.base)
    sources = sorted(path for path in touched if path.startswith(("android/", "lib/")))
    rows = []
    missing = 0
    for doc in claims():
        hits = [path for path in sources if any(covers(c, path) for c in doc["claims"])]
        if not hits:
            continue
        updated = doc["path"] in touched
        state = "updated" if updated else ("acknowledged" if args.ack else "MISSING")
        missing += int(state == "MISSING")
        rows.append({"doc": doc["path"], "state": state, "paths": hits})

    if args.json:
        print(json.dumps({"missing": missing, "rows": rows}, indent=2))
    else:
        if not rows:
            print("no claimed document is affected")
        for row in rows:
            print(f"{row['state']:12} {row['doc']}")
            for path in row["paths"][:4]:
                print(f"             affected: {path}")
            if len(row["paths"]) > 4:
                print(f"             … and {len(row['paths']) - 4} more")
        if missing:
            print("\nUpdate the document(s) above in this change, or acknowledge:")
            print("  scripts/docs_impact.py --base <ref> --ack \"why the doc did not need a change\"")
            print("  CI: apply the `docs: none` label with the same reason in the PR body.")
        elif args.ack and rows:
            print(f"\nacknowledged: {args.ack if isinstance(args.ack, str) else '(no reason given)'}")

    return 1 if missing else 0


if __name__ == "__main__":
    sys.exit(main())
