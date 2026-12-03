# Releasing

The Android workflow tests and lints pull requests, then builds an optimized, unsigned ARM64 APK. A version tag also starts a publishing job. A tag with a suffix such as `v0.1.0-rc.1` becomes a GitHub pre-release; `v0.1.0` becomes a stable release.

1. Test live sign-in and session recovery on a real device before cutting a stable release.
2. Add a matching, nonempty heading to `CHANGELOG.md`, such as `## [0.1.0]`. The workflow uses that section for the release notes.
3. Configure the `android-release` GitHub environment with `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEY_ALIAS`, `ANDROID_STORE_PASSWORD`, and `ANDROID_KEY_PASSWORD`. Use the same release key for every upgrade. Never commit the keystore or send it in chat.
4. Tag the verified commit and push the tag. Publishing attaches the signed ARM64 APK and its SHA-256 checksum only after APK signature verification.

Android version codes for tagged builds use the Android workflow's monotonically increasing run number. The local defaults remain available for development; they are not release identifiers.
