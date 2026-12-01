# Contributing to SlateCam

Thanks for wanting to help. SlateCam is a camera app, which means bugs are
expensive and hardware is unforgiving. Please read the architecture rules
before writing code.

## Building from source

Prerequisites: Flutter 3.47 or newer, Android SDK with platform 37, and JDK 17+
(CI pins 21). The Gradle root is `android/`, not the repository root.

```sh
flutter pub get
flutter build apk --debug      # or: flutter run
```

Module boundary checks and the unit tests:

```sh
cd android
./gradlew checkModuleGraph \
  :core:common:testDebugUnitTest :core:probe:testDebugUnitTest \
  :core:device:testDebugUnitTest :core:camera:testDebugUnitTest \
  :core:codec:testDebugUnitTest :core:profile:test \
  :bridge:testDebugUnitTest
cd ..
flutter analyze
flutter test
```

### Release builds

`flutter build apk --release` works without a key and falls back to the debug
key for local testing. Real releases read `android/key.properties` (ignored by
git) and sign with the project keystore. Never publish an APK signed with the
debug key: switching signatures later forces every user to uninstall.

F-Droid packaging and the metadata recipe live in [`docs/fdroid.md`](docs/fdroid.md).

## Before you start

- Open an issue before starting substantial work. Someone may already be on it,
  and we would rather argue about design in text than in a review.
- Read [`docs/dropped.md`](docs/dropped.md) first: it lists approaches that were
  already rejected, so you do not rebuild one.
- Find the owner of what you are changing with `scripts/where <term>` instead of
  searching the tree.
- Small, focused pull requests. One concern per PR.
- Fixes that require a physical device must say which device you tested on.
- Do not submit generated or undocumented code you cannot explain.

## Developer Certificate of Origin (DCO)

Every commit must be signed off, certifying you have the right to submit it
under the MIT license. Full text: [dco.txt](dco.txt).

```sh
git commit -s -m "core: describe the change"
```

That appends:

```
Signed-off-by: Your Name <you@example.com>
```

Forgot it? `git commit --amend -s --no-edit` (last commit) or
`git rebase --signoff main` (branch). CI enforces this on every pull request.

## Architecture rules

These are not style preferences; breaking them causes real regressions.

1. **Kotlin owns state.** Dart may hold a copy for rendering, never the
   authority. Do not add camera logic to Dart.
2. **No pixels over the bridge.** Preview and analysis stay native. If you
   find yourself base64-encoding a frame, stop and reconsider.
3. **One pixel path.** All frames go camera → GL → destination. A new feature
   must not introduce a parallel camera-to-encoder path.
4. **Probe, don't guess.** Never gate a feature on `Build.MODEL`, `Build.SOC_MODEL`,
   or a brand name. Add it to the probe schema and the quirks table instead.
5. **The bridge is an API.** Pigeon definitions live in `:bridge` and are
   versioned. Renaming a field is a breaking change.

## Adding a device

Device support is data, not code:

1. Run the prober and attach its JSON output to a device report issue.
2. If the device needs a workaround, add an entry to the quirks table with
   evidence: affected Android version, the failing request, and the workaround.
3. Quirk entries are reviewed for specificity. "Always disable 10-bit" will be
   rejected; "ignore `DYNAMIC_RANGE_TEN_BIT` on this model below build X"
   is acceptable.

## Code style

- Kotlin: official Kotlin style, 4-space indent. No formatter or linter is
  wired into the build yet; match the surrounding file.
- Dart: `dart format`, 2-space indent.
- Commits: Conventional Commits (`feat:`, `fix:`, `docs:`, `core:`, `build:`).
- No commented-out code, no debug logging left enabled.

## Bridge code generation

The Pigeon contract lives in `pigeon/slatecam.dart`. Regenerate after changing it:

```sh
dart run pigeon --input pigeon/slatecam.dart \
  --dart_out lib/src/pigeon/slatecam.g.dart \
  --kotlin_out android/bridge/src/main/kotlin/io/github/vishalsng112/slatecam/bridge/pigeon/SlateCamPigeon.kt \
  --kotlin_package io.github.vishalsng112.slatecam.bridge.pigeon
```

Never hand-edit the generated files. A contract change updates the Dart and
Kotlin sides together, in the same commit.

## Testing expectations

`scripts/verify --full` runs the documentation checks, `flutter analyze`,
`flutter test`, the module graph and the unit tests. The **Verify** workflow runs
`scripts/verify --full --strict` on every pull request, then builds the release
APK and App Bundle, so the gate you run locally is the gate CI runs. The `Docs`
workflow also runs the documentation checks on their own.

If a change touches code that a state document describes, that document must be
updated in the same pull request: `scripts/docs_impact.py --base origin/main`
lists what the change is expected to touch, and CI enforces it. A claimed
document that is already stale also fails CI (`scripts/docs_impact.py --stale`).
The `docs: none` label acknowledges a case where the document genuinely did not
need a change.

| Change area | Required evidence |
|---|---|
| `:core:common`, `:core:profile` | Unit tests |
| `:core:probe` | Unit tests + probe output from at least one real device |
| `:core:camera`, `:core:codec`, `:core:gpu` | Real-device test notes; CI cannot validate these |
| `:bridge`, `:ui` | Manual test on device |

Before pushing, run the module boundary check:

```sh
cd android && ./gradlew checkModuleGraph
```

Emulator results are not accepted as evidence for camera or encoder behavior.
Remember that the Gradle root is `android/`; `./gradlew` does not exist at the
repository root.

## Reporting security issues

Do not open a public issue. See [SECURITY.md](SECURITY.md).
