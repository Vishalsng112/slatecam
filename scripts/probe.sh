#!/usr/bin/env bash
set -euo pipefail

serial=${1:?usage: scripts/probe.sh <adb-serial> [output.json]}
out=${2:-probe-${serial}.json}
pkg=io.github.vishalsng112.slatecam
apk=${APK:-build/app/outputs/flutter-apk/app-debug.apk}
wait_seconds=${PROBE_WAIT:-20}

if [[ -f "$apk" ]]; then
  echo "installing $apk on $serial"
  adb -s "$serial" install -r -t -d "$apk" >/dev/null
else
  echo "no APK at $apk; expecting $pkg to be installed already"
fi

adb -s "$serial" shell am force-stop "$pkg"
adb -s "$serial" shell am start \
  -n "$pkg/.MainActivity" --ez run_probe true >/dev/null
echo "probing for ${wait_seconds}s..."
sleep "$wait_seconds"

adb -s "$serial" exec-out run-as "$pkg" cat files/probe.json >"$out"
echo "wrote $out ($(wc -c <"$out") bytes)"
