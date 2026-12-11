# BTU Classroom Mobile

Unofficial Android client for [BTU Classroom](https://classroom.btu.edu.ge/ge/). Read courses, grades, your timetable, exams, and academic records. Previously synced data is available offline. Course registration and other account changes stay on the official portal.

## Install

Download the signed Release or Debug APK for your device architecture (or universal) from [Releases](https://github.com/USLTD/BTU-Classroom/releases) for Android 8 or later. Each pre-release and stable release publishes both independently as soon as its build passes. Debug uses the `.debug` application ID suffix and can coexist with Release. Both variants offer ARM64, ARMv7, x86, x86-64 and universal APKs. Do not install intermediate workflow artifacts. All published APKs use the persistent CI signing key. Every push to main creates a uniquely tagged development prerelease with generated changelog notes. Stable releases are published only when a new stable version tag is pushed. Each published release includes a changelog and `latest.json` update manifest.

## Build

Install JDK 25, Android SDK 37.2, and Build Tools 36.0.0 before building. Gradle uses the installed JDK rather than downloading a toolchain. Set `ANDROID_HOME` or specify your SDK in `local.properties`.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:lintRelease
./gradlew :app:assembleDebug :app:assembleRelease
```

On Windows, use `gradlew.bat`. Local release builds are unsigned. Release uses ARM64 by default. Set `-PreleaseAbi=universal` for all ABIs, or choose your device’s ABI.

In a release build, tap the version seven times to open session diagnostics. Release diagnostics do not expose cookies or logs.

## Contribute

Use [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) for commit subjects and pull request titles, such as `fix(schedule): show cancelled classes`. Use the pull request title as the squash-merge subject.

[Changelog](CHANGELOG.md) · [Release process](docs/RELEASING.md) · [Portal contracts](docs/PORTAL_CONTRACTS.md) · [Privacy](docs/PRIVACY.md)

Not affiliated with or endorsed by Business and Technology University.
