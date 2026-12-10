# Releasing

The Android workflow runs Debug and Release independently using a shared reusable workflow. Pushes to main and pull requests produce separate build artifacts and verification reports. Debug is universal, debuggable, and uses the `.debug` application ID suffix; Release is optimized, unsigned locally, and ARM64 by default.

1. Test live sign-in and session recovery on a real device before cutting a stable release.
2. Add a matching, nonempty heading to `CHANGELOG.md`, such as `## [0.1.0]`. The workflow uses that section for the release notes.
3. Configure the `android-release` GitHub environment with `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEY_ALIAS`, `ANDROID_STORE_PASSWORD`, and `ANDROID_KEY_PASSWORD`. Use the same key for every published upgrade, including Debug. Never commit the keystore or send it in chat.
4. Tag the verified commit and push the tag. A suffix such as `v0.1.0-rc.1` creates a pre-release; `v0.1.0` creates a stable release. The release is published first, then each variant signs, verifies its APK and application ID, and uploads its APK and SHA-256 checksum independently. Neither variant waits for the other. If one fails, the successful variant remains available; rerun the failed jobs after correcting the failure.
5. Keep GitHub release immutability disabled for this incremental publishing model. A draft or immutable release would prevent immediate public downloads or later uploads.

Tagged version codes use the shared workflow run number; both variants use the same version name and code. Local builds use the default development identifiers and Debug's normal development signing key, which may differ from the published Debug certificate. Back up the publishing key securely to preserve upgrade compatibility.
