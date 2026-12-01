# F-Droid packaging

SlateCam is published on GitHub with a project-signed APK. F-Droid rebuilds the
app from source and signs it with F-Droid's key, so the two builds cannot
update over each other.

## What is already in this repository

- `fastlane/metadata/android/en-US/` — title, short and full descriptions,
  changelog `13000.txt`, 512 px icon, feature graphic and phone screenshots.
  F-Droid reads these automatically, as does any future Play listing.
- Version tags (`v1.3.0`, …) on the commit that matches `pubspec.yaml`.
- `dependenciesInfo` is disabled in `android/app/build.gradle.kts`, so AGP does
  not add the dependency-metadata signing block that F-Droid rejects.
- Only FOSS dependencies: Flutter, Camera2, MediaCodec, MediaStore, Pigeon.

## Submission

The merge request is open at
[fdroid/fdroiddata!60080](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/60080)
(targets `v1.3.0` / versionCode `13000`); the text is kept in
[`docs/fdroid/mr-description.md`](fdroid/mr-description.md).

F-Droid takes new apps as a merge request against
[fdroiddata](https://gitlab.com/fdroid/fdroiddata). The recipe below is ready to
drop in as `metadata/io.github.vishalsng112.slatecam.yml`; replace the commit
with the value from `git rev-parse v1.3.0` and the Flutter version with the one
in `flutter --version` when the release is cut.

```yaml
Categories:
  - Camera
  - Multimedia
License: MIT
AuthorName: Vishal Singh
AuthorWebSite: https://vishalsng112.github.io/
WebSite: https://vishalsng112.github.io/slatecam/
SourceCode: https://github.com/Vishalsng112/slatecam
IssueTracker: https://github.com/Vishalsng112/slatecam/issues
Changelog: https://github.com/Vishalsng112/slatecam/releases

AutoName: SlateCam

RepoType: git
Repo: https://github.com/Vishalsng112/slatecam.git

Builds:
  - versionName: 1.3.0
    versionCode: 13000
    commit: 7adb278b7dde129b18e581ef69fe538f3e1e9f87
    output: build/app/outputs/flutter-apk/app-release.apk
    srclibs:
      - flutter@3.47.9
    rm:
      - ios
      - linux
      - macos
      - web
      - windows
      - .github
      - docs
      - local-reports
    prebuild:
      - export PUB_CACHE=$(pwd)/.pub-cache
      - $$flutter$$/bin/flutter config --no-analytics
      - $$flutter$$/bin/flutter pub get --enforce-lockfile
    scandelete:
      - .pub-cache
      - .flutter
    build:
      - export PUB_CACHE=$(pwd)/.pub-cache
      - $$flutter$$/bin/flutter build apk --release

AutoUpdateMode: Version
UpdateCheckMode: Tags
UpdateCheckData: pubspec.yaml|version:\s.+\+(\d+)|.|version:\s(.+)\+
CurrentVersion: 1.3.0
CurrentVersionCode: 13000
```

The Flutter version must be an exact release tag: `flutter@stable` and
`flutter@dev` are rejected because the build would not be reproducible.

## Signing and updates

- GitHub releases use the project key in `android/key.properties`
  (`slatecam-release.jks`, certificate SHA-256
  `bd38c7f534f11f39f8bdf6bbf2d6c4b66bb04128ed209fb7279af3fe003d148b`). Keep that
  keystore safe: losing it means users must uninstall to update.
- F-Droid signs its own builds. A user moving from the GitHub APK to F-Droid
  must uninstall once; recorded clips stay in `Movies/SlateCam`.
- If reproducible builds are enabled later, add `Binaries` and
  `AllowedAPKSigningKeys` to the recipe and match the upstream build path so the
  developer signature verifies. Not required for inclusion.

## Checking the recipe

```sh
git clone --depth=1 https://gitlab.com/fdroid/fdroiddata ~/fdroiddata
cp docs/fdroid/metadata.yml ~/fdroiddata/metadata/io.github.vishalsng112.slatecam.yml
cd ~/fdroiddata
fdroid readmeta
fdroid lint io.github.vishalsng112.slatecam
fdroid rewritemeta io.github.vishalsng112.slatecam
```

Then push a branch and open the merge request with the **New App** label.
F-Droid builds are signed in batches, so expect roughly 24–48 hours after the
merge before the app appears in the main repository.
