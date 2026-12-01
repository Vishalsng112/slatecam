# Codebase map

The navigation index for SlateCam. Read this before opening files; it points to
the owner of each concern and the contracts between modules.

## Documentation roles (avoid duplicates)

Every Markdown file is classified in [`registry/docs.json`](registry/docs.json)
as **state** (describes the present, edit in place), **log** (chronological,
append-only, never authoritative) or **other** (templates). ADRs are decisions:
immutable once accepted. `docs/generated/` is rendered output.

| File | Owns | Do not put here |
|---|---|---|
| [`README.md`](README.md) | Front door: task → document, doc kinds, reading paths | Content owned elsewhere |
| [`glossary.md`](glossary.md) | One canonical name per concept | Definitions of behaviour |
| [`dropped.md`](dropped.md) | Approaches already rejected, with authority | Postponed work (that is `backlog.md`) |
| [`../CHANGELOG.md`](../CHANGELOG.md) | What shipped, by date/build | Future plans |
| [`roadmap.md`](roadmap.md) | Phase order, scope, status, exit criteria | Detailed task lists |
| [`backlog.md`](backlog.md) | Not-yet-shipped work and rejected ideas | History of shipped work |
| [`../README.md`](../README.md) | Product overview, build/run, principles | Phase status tables |
| [`compatibility.md`](compatibility.md) | Tier definitions, claimed-vs-verified rules, quirks policy | Device reports |
| [`device-database.md`](device-database.md) | Database schema, quirk actions, calibration workflow | Per-device evidence |
| [`probe-schema.md`](probe-schema.md) | Probe JSON contract | Implementation history |
| [`probe-coverage.md`](probe-coverage.md) | What the prober does/does not collect | Probe schema detail |
| [`evidence/test-devices.md`](evidence/test-devices.md) | Chronological device evidence (log) | Current status; see [`generated/device-matrix.md`](generated/device-matrix.md) |
| [`quality-checklist.md`](quality-checklist.md) | Release-candidate regression, stress and lifecycle checks | Phase plans |
| [`fdroid.md`](fdroid.md) | F-Droid recipe, submission and signing rules | Store listing copy |
| [`analytics.md`](analytics.md) | Site counter, download stats and privacy rules | App telemetry (there is none) |
| [`../PRIVACY.md`](../PRIVACY.md) | User-facing privacy statement | Implementation detail |
| [`ui-design.md`](ui-design.md) | UI layout, controls, responsive rules | Native behaviour |
| [`../mcpro_ui.md`](../mcpro_ui.md) | On-device mcpro24fps UI study (layout, palette, panels) | SlateCam implementation detail |
| [`adr/`](adr/) | Accepted architecture decisions; lifecycle in [`adr/README.md`](adr/README.md) | Open questions |
| [`registry/`](registry/) | Hand-edited facts: concerns, change guides, verdict wiring | Rendered output |
| [`generated/`](generated/) | Rendered map, index, ADR index, Pigeon contract, verdict matrix | Hand edits (CI rejects) |
| [`../AGENTS.md`](../AGENTS.md) | Rules for future coding sessions, doc update policy | Product docs |

## Repository layout

```
lib/                         Flutter UI only
  main.dart                  app entry
  src/ui/                    capture screen, deck, plugins, painters
  src/pigeon/                generated Pigeon client
pigeon/slatecam.dart         Pigeon contract source
android/app/                 Flutter host, permissions, launch extras
android/bridge/              Flutter <-> Kotlin API, state mapping, profiles, switch pump
android/core/common/         pure helpers (HevcSps, ShutterAngle, GyroAligner)
android/core/probe/          capability prober, verifiers, report model
android/core/camera/         Camera2 controller, capabilities, modes
android/core/gpu/            EGL/GLES renderer and shader
android/core/codec/          HEVC/AAC recorder, gyro recorder
android/core/profile/        picture profiles, LUTs, input profile
android/core/storage/        declared, no source yet
android/core/device/         device database, quirks, calibration, gates
android/core/ai/             AI contracts only (NoOp engine)
android/feature/devicereport/ device report service
android/feature/capture/     declared, no Kotlin source
android/feature/playback/    declared, no Kotlin source
```

Dependency allowlist: `android/build.gradle.kts` (`checkModuleGraph`). The Gradle
root is `android/`, not the repository root.

## Locate anything

Do not read the tree to find something. Query the generated index:

```sh
scripts/where torch                  # free text: concern, file, symbol, ADR, API
scripts/where --file CameraController.kt
scripts/where --symbol LensTrim
scripts/where --adr 0030
scripts/where --verdict logicalZoom
scripts/where --module :core:codec
scripts/where --json <query>         # for agents
```

- Ownership table: [`generated/concerns.md`](generated/concerns.md) (one row per
  concern, one owner per symbol).
- Every source file and its declarations:
  [`generated/code-index.md`](generated/code-index.md).
- Decision status: [`generated/adr-index.md`](generated/adr-index.md).
- Flutter/Kotlin methods: [`generated/pigeon-contract.md`](generated/pigeon-contract.md).
- Probe verdict wiring: [`generated/verdict-matrix.md`](generated/verdict-matrix.md).
- Current answer per bench device: [`generated/device-matrix.md`](generated/device-matrix.md).

All of them are rendered from [`registry/`](registry/) and the source tree by
`scripts/docs_gen.py`. Edit the registry, never the output.

## Flows

Cross-module paths are listed in [`generated/flows.md`](generated/flows.md).
The short version:

- Control: `Flutter → Pigeon HostApi → SlateCamBridge → module`
- Frame: `Camera2 → GlPreviewRenderer → preview surface + encoder surface + analysis FBO`
- State: `bridge onState/onTelemetry → CaptureScreen builders`
- Recording: `ClipRecorder → MediaMuxer → MediaStore`

## Where to change what

[`generated/changes.md`](generated/changes.md) holds the single path for each
common change (recording mode, capability, lens/role, orientation, colour,
AI, UI control, audio, quirk, grading, probe verdict, rename). Follow the row;
do not add a parallel path.

## Contracts

Generated list of every Pigeon method: [`generated/pigeon-contract.md`](generated/pigeon-contract.md).
The source of truth stays `pigeon/slatecam.dart`.

- **Pigeon:** `pigeon/slatecam.dart` is the source of truth. Regenerate both
  clients after edits:
  `dart run pigeon --input pigeon/slatecam.dart --dart_out lib/src/pigeon/slatecam.g.dart --kotlin_out android/bridge/src/main/kotlin/io/github/vishalsng112/slatecam/bridge/pigeon/SlateCamPigeon.kt --kotlin_package io.github.vishalsng112.slatecam.bridge.pigeon`
  Pigeon 30 emits `Uint8List` in generated code but omits it from the
  `dart:typed_data` show-list; add it (and the `unnecessary_import` ignore) after
  regenerating, and strip trailing whitespace in the Kotlin callbacks.
- **Audio API:** `listAudioInputs`, `setAudioInput`, `setAudioGain`,
  `refreshAudioInputs`; meter snapshots arrive via `onAudio` (ADR 0028).
- **Device report API:** `runDeviceReport`, `dismissDeviceReportPrompt`,
  `shareDeviceReport`; state carries `deviceReportReady`, `deviceReportAtMs`
  and `deviceReportPromptDismissed`. The newest report is local setup; opt-in
  only controls archived history.
- **Probe JSON:** schema 1.13.0, `docs/probe-schema.md`.
- **Media API:** `listMediaClips`, `mediaStorageInfo`, `mediaClipThumbnail`,
  `deleteMediaClip`, `shareMediaClip` in `pigeon/slatecam.dart`; MediaStore
  ownership is in `:core:storage` (ADR 0026).
- **Device DB:** `slatecam.device-db` v1, `docs/device-database.md`.
- **Orientation/aspect:** ADR 0006.
- **Lens-shading (vignette) correction:** ADR 0009.
- **Stabilisation and focus modes:** ADR 0010, unified stabilisation and gyro: ADR 0038.
- **Manual exposure and shutter floor:** `ExposureLimits` (ADR 0011 is superseded by the manual-only interface).
- **Software focus engine:** ADR 0012; SAF-C default: ADR 0043; continuous sweep: ADR 0044.
- **Viewfinder gestures and tap-to-focus:** ADR 0013.
- **Viewfinder presentation and resolution control:** ADR 0022.
- **Telemetry push and preview presentation:** ADR 0024.
- **Colour-science trim (superseded):** ADR 0014.
- **Independent viewfinder resolution:** ADR 0015.
- **Staged colour architecture:** ADR 0016.
- **FP16 encoder intermediate:** ADR 0017.
- **Scene-linear shader and routing:** ADR 0018.
- **Mains flicker floor:** ADR 0019, refined by ADR 0042.
- **Picture profiles and look pipeline:** ADR 0020.
- **User picture profiles:** ADR 0025.
- **Media library and playback:** ADR 0026.
- **Manual white balance:** ADR 0021.
- **Shoot profiles / lens set:** ADR 0007, renamed and unified in ADR 0035.
- **Unified lens pipeline and take orientation:** ADR 0040.
- **mcpro24fps studio frame (all sizes):** ADR 0041, reference study in
  [`../mcpro_ui.md`](../mcpro_ui.md).
- **Unified stabilisation / gyro:** ADR 0038.

## Keeping docs current

- Shipped: `CHANGELOG.md`.
- Phase order/status: `docs/roadmap.md`.
- Unfinished work: `docs/backlog.md` (not a history).
- Contract/architecture change: owning doc + ADR.
- Ownership, change guides, flows, verdict wiring: `docs/registry/*.json`
  (then `python3 scripts/docs_gen.py`).
- Device evidence: `docs/evidence/test-devices.md` with build number and outputs;
  current status per device is [`generated/device-matrix.md`](generated/device-matrix.md).

`scripts/verify --strict` fails when a link, ADR status, registry claim, doc
classification, generated file or historical wording in a state doc is out of
date. `scripts/docs_impact.py --base <ref>` fails when a change touches code a
state doc claims without touching that doc (CI: `docs: none` label);
`--stale` fails when a claimed state doc is already behind the code it
describes. `python3 scripts/docs_gen.py` also writes
`build/reports/docs-suspect.md`. That list is the standing documentation debt
queue.

## Build, test, run

```sh
scripts/verify                      # documentation checks (advisory)
scripts/verify --strict             # documentation checks, fail on WARN/ERROR
scripts/verify --full               # docs, flutter analyze, unit tests, module graph
flutter pub get
flutter analyze
flutter build apk --debug
cd android && ./gradlew checkModuleGraph :core:common:testDebugUnitTest \
  :core:probe:testDebugUnitTest :core:device:testDebugUnitTest \
  :core:camera:testDebugUnitTest :core:codec:testDebugUnitTest
scripts/probe.sh <serial> [out.json]     # PROBE_WAIT=160 for Main10-failing devices
```

Debug install on the current tablet uses push + `pm install -r -t -d -g` because streamed
installs can drop adbd. `-g` pre-grants runtime permissions, so it does **not**
exercise the first-run prompt: drop `-g` (or uninstall and reinstall without it)
when testing camera access. Probe launch:
`am start -n io.github.vishalsng112.slatecam/.MainActivity --ez run_probe true`.

## Known current limits

- True 10-bit GL intermediate is not available; HLG encoder surface is
  RGBA8888, but the encoded stream is Main10/HLG and SPS-checked. Pad movie mode
  is 10-bit; POCO stays SDR because its encoder fails Main10.
- Colour matching depends on measured per-camera matrices (not shipped).
- Logical zoom handoff is implemented and gated by the recorded
  `logicalZoomHandoff` probe verdict; hidden macro lenses remain excluded
  (ADR 0029).
- Dual-session lens switching is implemented for exposed pairs with a passing
  `dualSessionSwitch` verdict; the frame pump remains for other pairs/modes
  (ADR 0030).
- Audio capture negotiates PCM16 48/44.1/32/16/8 kHz and stereo/mono; input
  selection, gain and the peak limiter are data.
  Headphone monitoring, 24-bit capture and a limiter are not implemented.
- Manual white balance anchors on the nearest HAL AWB preset and applies the
  kelvin/tint residual in the scene-linear shader; absolute kelvin accuracy is
  the preset's nominal CCT plus a black-body approximation (ADR 0021).
- Shoot profiles live in `ShootProfileStore` (pure Kotlin, persisted through a
  storage interface; JVM tests in `bridge/src/test`).
- The Control Console is one surface with a fixed record/lens/mode bar; avoid
  reintroducing tabs or dropdowns for primary actions.
- Phase 5.5 remaining: captured colour-target data; the solver already exists.

- `:feature:capture` and `:feature:playback` remain marker modules; media
  access lives in `:core:storage` and the Flutter clips screen.
