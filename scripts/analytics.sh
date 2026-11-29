#!/usr/bin/env bash
# Print SlateCam site and download counts.
#
#   scripts/analytics.sh
#
# Site counters are anonymous integers hosted by Abacus. The GitHub release
# asset counts are the authoritative download numbers for the GitHub build.
# F-Droid does not publish per-app download counts.
#
# The Abacus namespace is public (it is in the website JavaScript). Admin keys
# for resetting a counter live in ~/.slatecam-analytics.env and must never be
# committed.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [ -f "$HOME/.slatecam-analytics.env" ]; then
  # shellcheck disable=SC1090
  . "$HOME/.slatecam-analytics.env"
fi

NAMESPACE="${ABACUS_NAMESPACE:-slatecam.vishalsng112.github.io}"
BASE="https://abacus.jasoncameron.dev"

counter() {
  curl -fsS "$BASE/get/$NAMESPACE/$1" 2>/dev/null |
    python3 -c 'import json,sys; print(json.load(sys.stdin).get("value", 0))' 2>/dev/null ||
    echo "unavailable"
}

echo "SlateCam analytics"
echo "------------------"
echo "Site visits (one per browser per day): $(counter visits)"
echo "Download clicks (all channels):        $(counter download-clicks)"
echo

echo "GitHub release downloads"
echo "-----------------------"
if command -v gh >/dev/null 2>&1; then
  gh api repos/Vishalsng112/slatecam/releases --paginate \
    --jq '.[] | .tag_name as $tag | .assets[] | [$tag, .name, .download_count] | @tsv' |
    awk -F'\t' '{printf "%-10s %-40s %s\n", $1, $2, $3; total += $3}
                END {printf "%-10s %-40s %s\n", "", "TOTAL", total}'
else
  curl -fsS "https://api.github.com/repos/Vishalsng112/slatecam/releases?per_page=100" |
    python3 -c '
import json, sys
total = 0
for release in json.load(sys.stdin):
    for asset in release.get("assets", []):
        print(f"{release.get(\"tag_name\", \"\"):10} {asset[\"name\"]:40} {asset[\"download_count\"]}")
        total += asset["download_count"]
print(f"{\"\":10} {\"TOTAL\":40} {total}")'
fi

echo
echo "F-Droid installs are not published by F-Droid; use the F-Droid listing"
echo "and the release asset counts above as the available signals."
