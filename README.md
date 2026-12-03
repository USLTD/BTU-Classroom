# BTU Classroom Mobile

Unofficial Android client for [BTU Classroom](https://classroom.btu.edu.ge/ge/). Read courses, grades, your timetable, exams, and academic records. Previously synced data is available offline. Course registration and other account changes stay on the official portal.

## Install

Use the ARM64 APK from [Releases](https://github.com/USLTD/BTU-Classroom/releases) on an ARM64 Android device (Android 8 or later). Pre-releases are marked on GitHub. These APKs contain one copy of GeckoView for the target architecture; the universal debug APK contains four.

## Build

Use JDK 25, Android SDK 37.2, and Build Tools 36.0.0. Set `ANDROID_HOME` or specify your SDK in `local.properties`.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:lintRelease
./gradlew :app:assembleRelease
```

On Windows, use `gradlew.bat`. Local release builds are unsigned. Release uses ARM64 by default. Set `-PreleaseAbi=universal` for all ABIs, or choose your device’s ABI.

In a release build, tap the version seven times to open session diagnostics. Release diagnostics do not expose cookies or logs.

## Contribute

Use [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) for commit subjects and pull request titles, such as `fix(schedule): show cancelled classes`. Use the pull request title as the squash-merge subject.

[Changelog](CHANGELOG.md) · [Release process](docs/RELEASING.md) · [Portal contracts](docs/PORTAL_CONTRACTS.md) · [Privacy](docs/PRIVACY.md)

Not affiliated with or endorsed by Business and Technology University.
