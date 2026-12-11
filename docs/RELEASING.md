# Releasing

The Android workflow runs Debug and Release build variants independently. GitHub release type is separate from build variant.

| Trigger | Publication | Version |
| --- | --- | --- |
| Push to main | Unique prerelease, never latest | `ci-<run number>` / `<base>-dev.<run number>` |
| Newly created stable version tag | Stable release | `v0.1.0` |
| Newly created version tag with prerelease suffix | Versioned prerelease | `v0.1.0-rc.2` |
| Pull request or manual workflow run | Verification artifacts only | Local development version |

Release titles always display the application version with a `v` prefix (for example `v0.1.0-dev.23`), rather than the internal CI tag. Generated `ci-*` tags do not match the version-tag trigger. Main push runs have independent concurrency groups; a newer push does not cancel an older push. Rerunning the same run uses its existing release tag and version code. The base version for automatic prereleases is the application default version in the checked-out source, so later tags cannot change the version name on a rerun.

## Changelog

Each published release has generated Markdown release notes, a downloadable `CHANGELOG.md` asset, and a `release-notes` workflow artifact. Push prereleases include the commits introduced by that push and the curated Unreleased section when present. Version tags include commits since the previous reachable version tag plus the exact version section from CHANGELOG.md, or Unreleased highlights if that section is absent. If the previous push boundary is unavailable, the generator falls back to the previous version tag. The generated list is capped at 100 commits, with an explicit omission notice.

Keep CHANGELOG.md updated for curated highlights. Move the relevant entries from Unreleased to a version heading before a formal release when possible. The workflow does not commit generated files back to main, avoiding recursive builds.

## Signing and publication

1. Configure either the repository Actions secrets or the `android-release` GitHub environment with `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEY_ALIAS`, `ANDROID_STORE_PASSWORD`, and `ANDROID_KEY_PASSWORD`. Allow deployments from main and version tags. Never commit the keystore.
2. Test live sign-in and session recovery before creating a stable version tag.
3. Push main for automatic prereleases. To cut a stable release, create and push a new stable version tag.
4. Debug and Release build and sign independently. Only after one variant has all five signed, verified APKs does its serialized publication job create a draft with those APKs, checksums and changelog, generate and upload the manifest, then publish. The other successful variant extends that release and refreshes the manifest. If both builds or signing jobs fail, no release is created. If upload fails before initial publication, the draft remains unpublished and can be retried. Never replace a published APK with different bytes under the same name; use a new version.
5. Keep GitHub release immutability disabled because the assets are added independently.

Both Debug and Release publish five standalone APKs: arm64-v8a, armeabi-v7a, x86, x86_64, and universal. Debug has a .debug application ID suffix; Release is optimized. Local builds default to the previous ABI settings; use -PciAbiSplits=true to generate all five outputs. Published builds use the persistent CI signing key and workflow run number as version code. Local builds use the default development identifiers and ordinary Debug signing key. Keep the signing key backed up.

## Update metadata

Each published release includes `latest.json` (schema version 1), listing the version, version code, tag, commit, prerelease flag, completeness flag, and published APK variant, ABI, application ID, download URL, size and SHA-256. It is generated before the first publication and refreshed after the second successful variant uploads. It includes only verified uploaded APK/checksum pairs and may be partial if one job fails. Stable clients can use `https://github.com/USLTD/BTU-Classroom/releases/latest/download/latest.json`; development clients must select a prerelease tag (GitHub's latest endpoint excludes prereleases).

Only signed GitHub Release assets or `android-*-signed` workflow artifacts are intended for installation. Intermediate APKs are not distributable (Release is unsigned; Debug uses a temporary key). The signing job checks signatures, 16 KiB ZIP alignment, ABI contents, package ID and version for every APK. Existing installs signed by a different key require a backup and uninstall before installing a published APK; no signature checks are bypassed.
