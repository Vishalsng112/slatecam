#!/usr/bin/env python3
"""Deterministic documentation checks for SlateCam.

Checks (see docs/codebase-map.md, "Keeping docs current"):

  links      every relative Markdown link resolves to a file and, when it has
             an anchor, to a heading in that file
  structure  one H1 per file, no heading-level jumps, balanced code fences
  adr        ADR numbering, closed status vocabulary, supersede graph is
             acyclic and every reference resolves
  paths      every backticked file path, Gradle module and ADR reference in a
             state document exists in the tree
  symbols    every backticked `Class.member` in a state document resolves to a
             declaration and a member in the same file
  legacy     state documents describe the present; historical wording must
             point at an ADR or the changelog instead of restating history

Default mode is advisory for WARN: findings are printed and only ERROR fails
the run. `--strict` also fails on WARN. `--json` emits machine-readable output.

No third-party packages, no network. Python 3.8+.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
from dataclasses import asdict, dataclass

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# Documents that describe the present. Evidence logs (test-devices.md) and
# decision records (adr/) are append-only and may describe history.
LOG_DOCS = {"docs/evidence/test-devices.md", "CHANGELOG.md"}

ADR_STATUS = {
    "Proposed",
    "Accepted",
    "Superseded",
    "Superseded in part",
    "Deprecated",
}

SEVERITY_ORDER = {"ERROR": 0, "WARN": 1, "INFO": 2}


@dataclass
class Finding:
    severity: str
    check: str
    path: str
    line: int
    message: str


def rel(path: str) -> str:
    return os.path.relpath(path, ROOT).replace(os.sep, "/")


def run(cmd: list[str]) -> list[str]:
    out = subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True)
    if out.returncode != 0:
        return []
    return [line for line in out.stdout.splitlines() if line.strip()]


def markdown_files() -> list[str]:
    tracked = run(["git", "ls-files", "-co", "--exclude-standard", "--", "*.md"])
    if tracked:
        return [os.path.join(ROOT, p) for p in tracked if os.path.exists(os.path.join(ROOT, p))]
    found = []
    for base, dirs, files in os.walk(ROOT):
        dirs[:] = [d for d in dirs if d not in {".git", "build", ".dart_tool", "node_modules"}]
        found += [os.path.join(base, f) for f in files if f.endswith(".md")]
    return sorted(found)


def source_files() -> list[str]:
    tracked = run(["git", "ls-files", "-co", "--exclude-standard", "--", "*.kt", "*.kts", "*.dart"])
    if not tracked:
        return []
    return [os.path.join(ROOT, p) for p in tracked]


def is_state_doc(path: str) -> bool:
    r = rel(path)
    states = state_docs()
    if states is not None:
        return r in states
    return r.endswith(".md") and r not in LOG_DOCS and not r.startswith("docs/adr/")


def slugify(heading: str) -> str:
    text = heading.strip().lower()
    text = re.sub(r"`([^`]*)`", r"\1", text)
    text = re.sub(r"\]\([^)]*\)", "", text)
    text = re.sub(r"[^\w\s-]", "", text)
    text = re.sub(r"\s+", "-", text)
    return text


def headings(path: str) -> tuple[str, set[str], set[int], list[str]]:
    """Return (raw text, anchor set, heading levels, code-block content lines)."""
    with open(path, encoding="utf-8", errors="replace") as handle:
        text = handle.read()
    anchors: set[str] = set()
    levels: list[int] = []
    in_fence = False
    for line in text.splitlines():
        stripped = line.lstrip()
        if stripped.startswith("```") or stripped.startswith("~~~"):
            in_fence = not in_fence
            continue
        if in_fence:
            continue
        match = re.match(r"^(#{1,6})\s+(.*)$", line)
        if match:
            levels.append(len(match.group(1)))
            anchors.add(slugify(match.group(2)))
    return text, anchors, set(levels), levels


def check_links(docs: list[str]) -> list[Finding]:
    findings: list[Finding] = []
    for path in docs:
        text, anchors, _, _ = headings(path)
        in_fence = False
        for number, line in enumerate(text.splitlines(), 1):
            if line.lstrip().startswith("```"):
                in_fence = not in_fence
                continue
            if in_fence:
                continue
            for match in re.finditer(r"\]\(([^)\s]+)\)", line):
                target = match.group(1)
                if target.startswith(("http://", "https://", "mailto:", "#")):
                    continue
                location, _, anchor = target.partition("#")
                resolved = os.path.normpath(os.path.join(os.path.dirname(path), location))
                if not os.path.exists(resolved):
                    findings.append(Finding("ERROR", "links", rel(path), number,
                                            f"missing link target: {target}"))
                    continue
                if anchor and resolved.endswith(".md"):
                    _, target_anchors, _, _ = headings(resolved)
                    if anchor.lower() not in target_anchors:
                        findings.append(Finding("WARN", "links", rel(path), number,
                                                f"anchor not found: {target}"))
    return findings


def check_structure(docs: list[str]) -> list[Finding]:
    findings: list[Finding] = []
    for path in docs:
        with open(path, encoding="utf-8", errors="replace") as handle:
            raw = handle.read()
        if "\r\n" in raw:
            findings.append(Finding("WARN", "structure", rel(path), 0, "CRLF line endings"))
        text, _, levels, ordered = headings(path)
        html_h1 = len(re.findall(r"^<h1\b", text, re.MULTILINE | re.IGNORECASE))
        if not rel(path).startswith(".github/"):
            if ordered.count(1) + html_h1 != 1:
                findings.append(Finding("WARN", "structure", rel(path), 0,
                                        f"expected exactly one H1, found {ordered.count(1) + html_h1}"))
        previous = ordered[0] if ordered else 1
        for level in ordered[1:]:
            if level > previous + 1:
                findings.append(Finding("WARN", "structure", rel(path), 0,
                                        f"heading jumps H{previous} to H{level}"))
                break
            previous = level
        fences = sum(1 for line in text.splitlines() if line.lstrip().startswith("```"))
        if fences % 2:
            findings.append(Finding("ERROR", "structure", rel(path), 0, "unbalanced code fence"))
    return findings


ADR_FILE = re.compile(r"^(\d{4})-([a-z0-9-]+)\.md$")
ADR_REF = re.compile(r"ADR\s+(\d{4})")


def check_adr(docs: list[str]) -> list[Finding]:
    findings: list[Finding] = []
    directory = os.path.join(ROOT, "docs", "adr")
    entries: dict[str, dict] = {}
    for name in sorted(os.listdir(directory)) if os.path.isdir(directory) else []:
        if not name.endswith(".md") or name == "README.md":
            continue
        path = os.path.join(directory, name)
        number_match = ADR_FILE.match(name)
        if not number_match:
            findings.append(Finding("ERROR", "adr", rel(path), 0,
                                    "ADR filename must be NNNN-slug.md"))
            continue
        number = number_match.group(1)
        text, _, _, _ = headings(path)
        lines = text.splitlines()
        status = date = None
        status_line = 0
        for index, line in enumerate(lines[:12], 1):
            match = re.match(r"^-\s+\*\*Status:\*\*\s*(.+?)\s*$", line)
            if match:
                status = match.group(1)
                status_line = index
            match = re.match(r"^-\s+\*\*Date:\*\*\s*(\d{4}-\d{2}-\d{2})\s*$", line)
            if match:
                date = match.group(1)
        if not lines or not lines[0].startswith(f"# ADR {number}"):
            findings.append(Finding("ERROR", "adr", rel(path), 1,
                                    f"H1 must start with '# ADR {number}'"))
        if status is None:
            findings.append(Finding("ERROR", "adr", rel(path), 0, "missing Status line"))
        elif status not in ADR_STATUS:
            findings.append(Finding("WARN", "adr", rel(path), status_line,
                                    f"status '{status}' not in {sorted(ADR_STATUS)}"))
        if date is None:
            findings.append(Finding("WARN", "adr", rel(path), 0, "missing ISO Date line"))
        superseded_by = re.search(r"^-\s+\*\*Superseded by:\*\*\s*(.+)$", text, re.MULTILINE)
        superseded_in_part = re.search(r"^-\s+\*\*Superseded in part by:\*\*\s*(.+)$",
                                       text, re.MULTILINE)
        refs = {ref for ref in ADR_REF.findall(text)}
        entries[number] = {"path": path, "status": status, "refs": refs,
                           "superseded_by": superseded_by.group(1) if superseded_by else None}
        if status == "Superseded" and not superseded_by:
            findings.append(Finding("ERROR", "adr", rel(path), 0,
                                    "status Superseded requires 'Superseded by: ADR NNNN'"))
        if status == "Superseded in part" and not superseded_in_part:
            findings.append(Finding("ERROR", "adr", rel(path), 0,
                                    "status Superseded in part requires "
                                    "'Superseded in part by:'"))
        if status not in {"Superseded", "Superseded in part"} and superseded_by:
            findings.append(Finding("WARN", "adr", rel(path), 0,
                                    "has 'Superseded by' but status is not Superseded"))

    known = set(entries)
    for number, entry in entries.items():
        entry["refs"] = {ref for ref in entry["refs"] if ref != number}
        for ref in sorted(entry["refs"]):
            if ref not in known:
                findings.append(Finding("ERROR", "adr", rel(entry["path"]), 0,
                                        f"references ADR {ref}, which does not exist"))

    # Every ADR number referenced anywhere must exist: a dangling reference is
    # how a superseded or renumbered decision starts misleading readers.
    for path in docs:
        for number, line in enumerate(open(path, encoding="utf-8", errors="replace"), 1):
            for ref in set(ADR_REF.findall(line)):
                if ref not in known:
                    findings.append(Finding("ERROR", "adr", rel(path), number,
                                            f"references ADR {ref}, which does not exist"))

    # Supersede graph: a superseding ADR must not itself be superseded by the
    # ADR it replaced (direct cycle), and supersession chains must terminate.
    for number, entry in entries.items():
        seen = [number]
        current = entry
        while current and current.get("superseded_by"):
            match = ADR_REF.search(current["superseded_by"])
            if not match:
                break
            target = match.group(1)
            if target in seen:
                findings.append(Finding("ERROR", "adr", rel(entry["path"]), 0,
                                        f"supersede cycle: {' -> '.join(seen + [target])}"))
                break
            seen.append(target)
            current = entries.get(target)
    return findings


# Documents that describe a *different* repository's layout (the F-Droid data
# repo). Their paths are validated there, not here.
EXTERNAL_LAYOUT_DOCS = {"docs/fdroid.md", "docs/fdroid/mr-description.md"}

# Prefixes that name on-device locations, not files in this repository.
DEVICE_PREFIXES = ("files/", "Android/data/", "sdcard/", "Movies/", "Download/")

# Report filenames written by the app on device, not tracked here.
DEVICE_FILES = {"probe.json", "ProbeRunner.json", "device-database.json"}

ALL_TRACKED = ["git", "ls-files", "-co", "--exclude-standard"]


def repo_basenames(files: list[str]) -> set[str]:
    tracked = run(ALL_TRACKED)
    return {os.path.basename(path) for path in files} | {os.path.basename(p) for p in tracked}


# Longest alternatives first so `.kts` is not truncated to `.kt`.
PATH_TOKEN = re.compile(
    r"[A-Za-z0-9_./-]+\.(?:kts|kt|dart|json|md|sh|yaml|yml|xml|gradle|txt|png|jpg)"
)
MODULE_TOKEN = re.compile(r":(?:app|bridge|core:[a-z]+|feature:[a-z]+)\b")
EXTENSIONS = (".kt", ".kts", ".dart", ".json", ".md", ".sh", ".yaml", ".yml",
              ".xml", ".gradle", ".txt", ".png", ".jpg")


def gradle_modules() -> set[str]:
    settings = os.path.join(ROOT, "android", "settings.gradle.kts")
    if not os.path.exists(settings):
        return set()
    with open(settings, encoding="utf-8") as handle:
        return set(re.findall(r'include\("(:[^"]+)"\)', handle.read()))


def check_paths(docs: list[str], files: list[str]) -> list[Finding]:
    findings: list[Finding] = []
    basenames = repo_basenames(files)
    modules = gradle_modules()
    for path in docs:
        if not is_state_doc(path) or rel(path) in EXTERNAL_LAYOUT_DOCS:
            continue
        for number, line in enumerate(open(path, encoding="utf-8", errors="replace"), 1):
            for token in re.findall(r"`([^`]+)`", line):
                if "//" in token:
                    continue
                for candidate in PATH_TOKEN.findall(token):
                    if candidate.startswith(("http", "www.")) or "NNNN" in candidate:
                        continue
                    if candidate.startswith(DEVICE_PREFIXES):
                        continue
                    basename = os.path.basename(candidate)
                    if basename in DEVICE_FILES:
                        continue
                    if "/" in candidate:
                        # Accept repo-root, document-relative and module-relative
                        # shorthand (the basename must still exist in the tree).
                        options = [
                            os.path.join(ROOT, candidate.lstrip("./")),
                            os.path.normpath(os.path.join(os.path.dirname(path), candidate)),
                        ]
                        if not any(os.path.exists(option) for option in options) \
                                and basename not in basenames:
                            findings.append(Finding("WARN", "paths", rel(path), number,
                                                    f"path does not exist: {candidate}"))
                    elif basename not in basenames:
                        findings.append(Finding("WARN", "paths", rel(path), number,
                                                f"file does not exist: {candidate}"))
                for module in MODULE_TOKEN.findall(token):
                    if modules and module not in modules:
                        findings.append(Finding("WARN", "paths", rel(path), number,
                                                f"Gradle module not declared: {module}"))
    return findings


DECL = re.compile(
    r"^\s*(?:@\w+(?:\([^)]*\))?\s*)*"
    r"(?:(?:public|internal|private|protected|open|abstract|sealed|data|enum|annotation|value|final|const|override|suspend|inline|operator|infix|external|lateinit|tailrec|actual|expect)\s+)*"
    r"(?:class|object|interface|fun|val|var|mixin|extension)\s+([A-Za-z_]\w*)",
)


def symbol_index(files: list[str]) -> dict[str, list[str]]:
    index: dict[str, list[str]] = {}
    for path in files:
        try:
            with open(path, encoding="utf-8", errors="replace") as handle:
                text = handle.read()
        except OSError:
            continue
        for line in text.splitlines():
            match = DECL.match(line)
            if match:
                index.setdefault(match.group(1), []).append(path)
    return index


SYMBOL_TOKEN = re.compile(r"^([A-Z][A-Za-z0-9_]*)\.([a-z][A-Za-z0-9_]*)$")


def check_symbols(docs: list[str], files: list[str]) -> list[Finding]:
    findings: list[Finding] = []
    index = symbol_index(files)
    external = set(load_registry("external_symbols.json").get("symbols", []))
    cache: dict[str, str] = {}
    for path in docs:
        if not is_state_doc(path):
            continue
        for number, line in enumerate(open(path, encoding="utf-8", errors="replace"), 1):
            for token in re.findall(r"`([^`]+)`", line):
                token = token.strip()
                if token.endswith(EXTENSIONS):
                    continue
                match = SYMBOL_TOKEN.match(token)
                if not match:
                    continue
                owner, member = match.groups()
                if owner not in index:
                    if owner in external:
                        continue
                    # Framework or third-party symbol not yet listed as external.
                    findings.append(Finding("INFO", "symbols", rel(path), number,
                                            f"external symbol, not declared here: {token}"))
                    continue
                matches = []
                for candidate in index[owner]:
                    if candidate not in cache:
                        with open(candidate, encoding="utf-8", errors="replace") as handle:
                            cache[candidate] = handle.read()
                    if re.search(rf"\b{re.escape(member)}\b", cache[candidate]):
                        matches.append(candidate)
                if not matches:
                    findings.append(Finding("WARN", "symbols", rel(path), number,
                                            f"{owner} has no member {member}"))
    return findings


LEGACY = re.compile(
    r"\b(previously|formerly|was renamed|used to be|"
    r"no longer (?:exists|supported|present))\b",
    re.IGNORECASE,
)


_STATE_CACHE: dict[str, set[str] | None] = {}


def state_docs() -> set[str] | None:
    """Paths classified as `state` in docs/registry/docs.json, if available."""
    if "value" in _STATE_CACHE:
        return _STATE_CACHE["value"]
    registry = load_registry("docs.json")
    if not registry.get("docs"):
        _STATE_CACHE["value"] = None
        return None
    _STATE_CACHE["value"] = {doc["path"] for doc in registry["docs"]
                             if doc.get("kind") == "state"}
    return _STATE_CACHE["value"]


def check_legacy(docs: list[str]) -> list[Finding]:
    findings: list[Finding] = []
    states = state_docs()
    for path in docs:
        if states is not None:
            if rel(path) not in states:
                continue
        elif not is_state_doc(path):
            continue
        for number, line in enumerate(open(path, encoding="utf-8", errors="replace"), 1):
            if not LEGACY.search(line):
                continue
            if "adr/" in line or "CHANGELOG" in line or "test-devices" in line:
                continue
            findings.append(Finding("WARN", "legacy", rel(path), number,
                                    "historical wording in a state document; move the "
                                    "history to CHANGELOG/ADR and describe only the present"))
    return findings


def check_docs_registry(docs: list[str]) -> list[Finding]:
    """Every Markdown file is classified, and every claim path exists."""
    findings: list[Finding] = []
    registry = load_registry("docs.json")
    path = "docs/registry/docs.json"
    if not registry.get("docs"):
        findings.append(Finding("ERROR", "docs", path, 0, "registry missing or empty"))
        return findings

    listed: set[str] = set()
    for entry in registry["docs"]:
        doc = entry.get("path", "")
        if doc in listed:
            findings.append(Finding("ERROR", "docs", path, 0, f"duplicate entry: {doc}"))
        listed.add(doc)
        if not os.path.exists(os.path.join(ROOT, doc)):
            findings.append(Finding("ERROR", "docs", path, 0, f"missing file: {doc}"))
        if entry.get("kind") not in {"state", "log", "other"}:
            findings.append(Finding("ERROR", "docs", path, 0,
                                    f"{doc}: kind must be state, log or other"))
        for claim in entry.get("claims", []):
            if not os.path.exists(os.path.join(ROOT, claim.rstrip("/"))):
                findings.append(Finding("ERROR", "docs", path, 0,
                                        f"{doc}: claim path does not exist: {claim}"))

    for doc in docs:
        name = rel(doc)
        if name.startswith("docs/generated/"):
            continue
        if re.match(r"^docs/adr/\d{4}-", name):
            continue
        if name not in listed:
            findings.append(Finding("WARN", "docs", name, 0,
                                    "not classified in docs/registry/docs.json "
                                    "(state, log or other)"))
    return findings


def file_declarations(files: list[str]) -> dict[str, set[str]]:
    out: dict[str, set[str]] = {}
    for path in files:
        names: set[str] = set()
        try:
            with open(path, encoding="utf-8", errors="replace") as handle:
                for line in handle:
                    match = DECL.match(line)
                    if match:
                        names.add(match.group(1))
        except OSError:
            continue
        out[rel(path)] = names
    return out


def load_registry(name: str) -> dict:
    path = os.path.join(ROOT, "docs", "registry", name)
    if not os.path.exists(path):
        return {}
    import json
    with open(path, encoding="utf-8") as handle:
        return json.load(handle)


def check_registry(files: list[str]) -> list[Finding]:
    """Every registry claim must resolve: file exists, symbol is declared,
    ADR exists, and no symbol has two owners."""
    findings: list[Finding] = []
    registry = load_registry("concerns.json")
    verdicts = load_registry("verdicts.json")
    if not registry:
        findings.append(Finding("ERROR", "registry", "docs/registry/concerns.json", 0,
                                "registry missing or empty"))
    if not verdicts:
        findings.append(Finding("ERROR", "registry", "docs/registry/verdicts.json", 0,
                                "registry missing or empty"))
    declarations = file_declarations(files)
    known_adrs = {name[:4] for name in os.listdir(os.path.join(ROOT, "docs", "adr"))
                  if re.match(r"^\d{4}-", name)}
    concern_path = "docs/registry/concerns.json"
    verdict_path = "docs/registry/verdicts.json"

    seen_ids: set[str] = set()
    claimed: dict[tuple[str, str], str] = {}
    owned: set[str] = set()
    for concern in registry.get("concerns", []):
        cid = concern.get("id", "")
        if cid in seen_ids:
            findings.append(Finding("ERROR", "registry", concern_path, 0,
                                    f"duplicate concern id: {cid}"))
        seen_ids.add(cid)
        if not concern.get("owners"):
            findings.append(Finding("ERROR", "registry", concern_path, 0,
                                    f"concern {cid} has no owner"))
        for owner in concern.get("owners", []):
            path = owner["file"]
            owned.add(path)
            if path not in declarations:
                findings.append(Finding("ERROR", "registry", concern_path, 0,
                                        f"{cid}: file not found or not a source file: {path}"))
                continue
            for symbol in owner.get("symbols", []):
                if symbol not in declarations[path]:
                    findings.append(Finding("ERROR", "registry", concern_path, 0,
                                            f"{cid}: {path} does not declare {symbol}"))
                key = (path, symbol)
                if key in claimed and claimed[key] != cid:
                    findings.append(Finding("WARN", "registry", concern_path, 0,
                                            f"{symbol} in {path.split('/')[-1]} claimed by "
                                            f"{claimed[key]} and {cid}"))
                claimed[key] = cid
        for number in concern.get("adrs", []):
            if number not in known_adrs:
                findings.append(Finding("ERROR", "registry", concern_path, 0,
                                        f"{cid}: ADR {number} does not exist"))

    for change in registry.get("changes", []):
        start = change.get("start", {})
        if start.get("file"):
            candidate = os.path.join(ROOT, start["file"])
            if start["file"] in declarations:
                for symbol in start.get("symbols", []):
                    if symbol not in declarations[start["file"]]:
                        findings.append(Finding("ERROR", "registry", concern_path, 0,
                                                f"change '{change.get('change')}': "
                                                f"{start['file']} does not declare {symbol}"))
            elif not (os.path.exists(candidate)
                      and start["file"].endswith((".md", ".json"))):
                findings.append(Finding("ERROR", "registry", concern_path, 0,
                                        f"change '{change.get('change')}': start file not found: "
                                        f"{start['file']}"))

    seen_verdicts: set[str] = set()
    for verdict in verdicts.get("verdicts", []):
        vid = verdict.get("id", "")
        if vid in seen_verdicts:
            findings.append(Finding("ERROR", "registry", verdict_path, 0,
                                    f"duplicate verdict id: {vid}"))
        seen_verdicts.add(vid)
        for role in ("evaluator", "consumer"):
            target = verdict.get(role)
            if not target:
                continue
            path = target["file"]
            if path not in declarations:
                findings.append(Finding("ERROR", "registry", verdict_path, 0,
                                        f"{vid}: {role} file not found: {path}"))
                continue
            for symbol in target.get("symbols", []):
                if symbol not in declarations[path]:
                    findings.append(Finding("ERROR", "registry", verdict_path, 0,
                                            f"{vid}: {role} file does not declare {symbol}"))
        for number in verdict.get("adrs", []):
            if number not in known_adrs:
                findings.append(Finding("ERROR", "registry", verdict_path, 0,
                                        f"{vid}: ADR {number} does not exist"))

    for path in sorted(declarations):
        if (path.startswith("scripts/") or path.startswith("test/")
                or "/test/" in path or path.endswith(".gradle.kts")):
            continue
        if path not in owned:
            findings.append(Finding("WARN", "registry", path, 0,
                                    "source file has no owner in docs/registry/concerns.json"))
    return findings


def check_probe_schema(files: list[str]) -> list[Finding]:
    """The probe schema document must match the Kotlin model it describes."""
    findings: list[Finding] = []
    model = os.path.join(ROOT, "android", "core", "probe", "src", "main", "kotlin",
                         "io", "github", "vishalsng112", "slatecam", "core", "probe",
                         "model", "ProbeReport.kt")
    doc = os.path.join(ROOT, "docs", "probe-schema.md")
    if not os.path.exists(model) or not os.path.exists(doc):
        return findings
    source = open(model, encoding="utf-8").read()
    text = open(doc, encoding="utf-8").read()

    code = re.search(r'SCHEMA_VERSION\s*=\s*"([^"]+)"', source)
    documented = re.search(r"\*\*Version:\*\*\s*`([^`]+)`", text)
    if code and documented and code.group(1) != documented.group(1):
        findings.append(Finding("ERROR", "schema", "docs/probe-schema.md", 0,
                                f"documented version {documented.group(1)} does not match "
                                f"SCHEMA_VERSION {code.group(1)}"))
    if not documented:
        findings.append(Finding("ERROR", "schema", "docs/probe-schema.md", 0,
                                "missing '**Version:** `x.y.z`' line"))

    for name in re.findall(r'@SerialName\("([^"]+)"\)', source):
        if name not in text:
            findings.append(Finding("WARN", "schema", "docs/probe-schema.md", 0,
                                    f"field '{name}' is serialized but not documented"))
    return findings


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--strict", action="store_true",
                        help="exit non-zero on any WARN or ERROR")
    parser.add_argument("--json", action="store_true", help="emit JSON")
    parser.add_argument("--check", action="append", choices=[
        "links", "structure", "adr", "paths", "symbols", "legacy", "registry", "docs", "schema",
    ], help="run only the named check (repeatable)")
    args = parser.parse_args()

    docs = markdown_files()
    files = source_files()
    runners = {
        "links": lambda: check_links(docs),
        "structure": lambda: check_structure(docs),
        "adr": lambda: check_adr(docs),
        "paths": lambda: check_paths(docs, files),
        "symbols": lambda: check_symbols(docs, files),
        "legacy": lambda: check_legacy(docs),
        "registry": lambda: check_registry(files),
        "docs": lambda: check_docs_registry(docs),
        "schema": lambda: check_probe_schema(files),
    }
    selected = args.check or list(runners)
    findings: list[Finding] = []
    for name in selected:
        findings += runners[name]()

    findings.sort(key=lambda f: (SEVERITY_ORDER[f.severity], f.check, f.path, f.line))

    if args.json:
        counts = {s: sum(1 for f in findings if f.severity == s) for s in SEVERITY_ORDER}
        print(json.dumps({"counts": counts, "findings": [asdict(f) for f in findings]}, indent=2))
    else:
        for finding in findings:
            location = f"{finding.path}:{finding.line}" if finding.line else finding.path
            print(f"{finding.severity:5} {finding.check:9} {location}  {finding.message}")
        counts = {s: sum(1 for f in findings if f.severity == s) for s in SEVERITY_ORDER}
        print(f"\n{len(docs)} markdown files, {len(findings)} findings: "
              f"{counts['ERROR']} error, {counts['WARN']} warn, {counts['INFO']} info")
        if not args.strict and (counts["ERROR"] or counts["WARN"]):
            print("advisory mode: warnings do not fail; ERROR always does")

    if counts["ERROR"]:
        return 1
    if args.strict and counts["WARN"]:
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
