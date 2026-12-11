# Changelog

## [Unreleased]

### Added

- Publish standalone ABI-specific and universal APKs for both Debug and Release, with a signed-asset update manifest (`latest.json`).

- Publish a uniquely tagged prerelease on each push to main, with an automatically generated changelog of the pushed commits.
- Publish stable releases only from newly created stable version tags; preserve explicit versioned release candidates.
- Include curated highlights and generated commit history in release notes and a downloadable changelog; keep both APK variants independently publishable.

- Add a separate, searchable All courses screen with offline snapshots and verified official course links.
- Recognize verified English course, score, resource, timetable, program, statement, rating and academic-card structures while retaining canonical native fetch routes.

### Changed

- Adopt the Campus Pulse reference palette, white outlined cards, compact course metrics, date strip and timetable rows, live weekly-pattern overview and quick academic services.
- Add direct bilingual header controls, retaining native Compose and real synchronized values.

- Compact native screens with smaller cards, neutral surfaces, inline schedule actions, visible course counts and denser academic navigation.

- Isolate variable assessment parsing and test differing component counts, missing limits, duplicate labels, zero scores and authoritative totals.
- Centralize observed interface label aliases and isolate academic-card parsing; add synthetic regression fixtures.

### Fixed

- Display semantic application versions as GitHub release titles instead of internal CI tag names.

- Recognize the selected-courses credit-total footer observed in both portal languages instead of rejecting an otherwise valid snapshot.
- Show truthful cache status and an All courses fallback on selected-course refresh failure.

- Publish only after at least one complete signed APK variant is verified; serialize release uploads and refresh the update manifest as each variant succeeds.
- Forward repository signing secrets into reusable workflows and diagnose missing signing configuration before attempting APK signing.

- Verify signing, APK alignment, package ID, version and native ABI contents before publication; explicitly distinguish intermediate APKs from installable signed artifacts.

- Recognize explicit empty examination pages and additional academic-card transcript sections in both languages.
- Remove the redundant Foojay Gradle resolver and retry dependency-resolution failures in CI.
- Use the runner's installed Android SDK command-line tools directly.

## [0.1.0-rc.1]

- First public release candidate for the native client. Read courses, grades, schedules, exams, and academic records, with offline access to previously synced data.
- Added private course-file downloads, optional class reminders, and English and Georgian UI.
- Distributed as a smaller ARM64 APK. Tap the version seven times to open release diagnostics.
- Course registration remains on the official portal. Live sign-in and interrupted or expired sessions need broader device testing before a stable release.
