# fdroiddata merge request

Title: **New App: SlateCam (io.github.vishalsng112.slatecam)**

Paste this description into the merge request. Create
`metadata/io.github.vishalsng112.slatecam.yml` from
[`metadata.yml`](metadata.yml) first.

---

New app: SlateCam — an open-source manual cinema camera for Android 13+.

- **Repo:** https://github.com/Vishalsng112/slatecam
- **Tag:** v1.0.0 (commit `1ad43e36ef12c7c434ca1eb9ad3c9a1f47b6d11a`)
- **Licence:** MIT (`LICENSE`), branding excluded from the code licence
- **Dependencies:** Flutter (BSD-3-Clause), AndroidX, Pigeon, video_player —
  all FOSS. No Firebase, no GMS, no ads, no analytics, no tracking SDKs.
- **Toolchain:** Flutter 3.47.9, AGP 9.1.0, Kotlin 2.4.0, JDK 17+,
  compileSdk 37, minSdk 33.
- **Metadata:** `fastlane/metadata/android/en-US/` with title, short and full
  descriptions, 512 px icon, feature graphic, two phone screenshots and
  `changelogs/10000.txt`. AGP dependency metadata is disabled in
  `android/app/build.gradle.kts`, so no extra signing block is emitted.
- **Privacy:** no account, no telemetry, no `INTERNET` permission. Clips go to
  MediaStore. See `PRIVACY.md`.

## Build notes

- The project has no build flavours and no proprietary dependencies.
- `flutter build apk --release` produces
  `build/app/outputs/flutter-apk/app-release.apk`.
- No signing config is required: when `android/key.properties` is absent the
  release build falls back to the debug key, which F-Droid replaces.
- Camera features are gated at runtime by the hardware probe, so the same APK
  runs on 8-bit and 10-bit devices. No device-specific build is needed.
- Daemon/emulator tests are not required; `flutter analyze`, `flutter test` and
  the Gradle unit tests pass in CI and locally.

## Notes for reviewers

- 10-bit HLG is enabled only after a test encode verifies a Main10 stream. This
  is why the probe and device database modules exist; they are local only and
  do not contact any server.
- Device reports are opt-in and are exported as JSON by the user; the app has no
  `INTERNET` permission.
