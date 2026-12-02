# ADR 0075 — Settings, About and Help shell

- **Status:** Accepted
- **Date:** 2026-12-02
- **Phase:** 9 (release and product shell)
- **Depends on:** ADR 0008 (console UI), ADR 0074 (storage destinations)

## Context

Phase 9 reserved a settings surface for theme, help, diagnostics, privacy,
storage and defaults, but the app had no settings route. Version, device
database and report actions were scattered in the Controls deck, and the
gesture/recording workflow had no in-app explanation.

## Decision

1. **One settings route.** A gear in the top tool cluster opens a full-screen
   `SETTINGS` screen. It is reachable from the live viewfinder but refuses while
   recording, so a take is never hidden behind a settings route.
2. **Storage lives there too.** The destination chips reuse
   `setStorageDestination` and the same state list as the Video format card; the
   library still lists every mounted volume.
3. **Diagnostics stay actionable.** Scan, Export report and Reload database call
   the existing host methods. Device key, camera, database version, report date
   and applied quirks are read-only.
4. **About uses the host version.** A new `appVersion()` host method returns
   `versionName (versionCode)` from the package manager; the UI never hardcodes
   a release number.
5. **Help is static and truthful.** Gestures, the exposure column, top tools,
   record ring and clip workflow are documented; the monitoring-only guarantee
   is stated.
6. **Privacy is a statement, not a control.** No upload, no footage network
   client; the text explains the local-only behaviour.
7. **No hollow theme control.** The app ships one true-black field-monitor theme;
   the settings screen states that instead of offering a toggle that does
   nothing.

## Consequences

- Settings, About, Help and Diagnostics have a stable home outside the shooting
  deck.
- The version string follows the installed package, so release checks do not
  need a UI edit.
- Storage changes remain consistent between Settings and Video format.
- A future theme choice can extend this route without moving the capture
  controls; the UI is English-only by decision.

## Alternatives considered

- **Add settings to the Controls deck** — rejected: the deck is the shooting
  surface and already dense.
- **Hardcode the version in Flutter** — rejected: it drifts from the APK.
- **Offer a theme toggle now** — rejected: there is only one shipped theme; a
  dead control would be dishonest.
