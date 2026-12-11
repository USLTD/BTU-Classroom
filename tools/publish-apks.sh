#!/usr/bin/env bash
# Called only after a complete signed variant artifact is available.
# Publication jobs for the same tag are serialized by Actions.
set -euo pipefail
: "${RELEASE_TAG:?Missing release tag}"
: "${TARGET:?Missing target commit}"
: "${VERSION:?Missing version}"
: "${GITHUB_RUN_NUMBER:?Missing run number}"
repo="$GITHUB_REPOSITORY"
case "$VARIANT" in debug|release) ;; *) exit 2 ;; esac
case "$PRERELEASE" in true|false) ;; *) exit 2 ;; esac

# Check the entire signed artifact before making any release API writes.
files=()
for abi in arm64-v8a armeabi-v7a x86 x86_64 universal; do
  name="btu-classroom-$VERSION-$VARIANT-$abi.apk"
  test -s "dist/$name"
  test -s "dist/$name.sha256"
  (cd dist && sha256sum --strict -c "$name.sha256")
  files+=("dist/$name" "dist/$name.sha256")
done
test -s release-notes.md
cp release-notes.md CHANGELOG.md

# A manually created version tag must exist and point at this exact commit.
if actual="$(gh api "repos/$repo/commits/$RELEASE_TAG" --jq .sha 2>/dev/null)"; then
  test "$actual" = "$TARGET"
elif [[ "$RELEASE_TAG" != ci-* ]]; then
  echo "Version tag does not resolve to the expected commit" >&2
  exit 1
fi

if ! gh release view "$RELEASE_TAG" --repo "$repo" --json databaseId,isDraft,isPrerelease,targetCommitish > release-view.json; then
  flags=(--draft --title "$RELEASE_TAG" --notes-file release-notes.md)
  if [[ "$PRERELEASE" == true ]]; then flags+=(--prerelease); fi
  if [[ "$RELEASE_TAG" == ci-* ]]; then
    flags+=(--target "$TARGET")
  else
    flags+=(--verify-tag)
  fi
  # The first verified APK set accompanies the draft creation.
  # A failed upload must never publish an empty release.
  gh release create "$RELEASE_TAG" "${files[@]}" CHANGELOG.md --repo "$repo" "${flags[@]}"
  gh release view "$RELEASE_TAG" --repo "$repo" --json databaseId,isDraft,isPrerelease,targetCommitish > release-view.json
else
  jq -e --argjson pre "$PRERELEASE" '.isPrerelease == $pre' release-view.json >/dev/null
  if [[ "$RELEASE_TAG" == ci-* ]] && jq -e '.isDraft' release-view.json >/dev/null; then
    jq -e --arg target "$TARGET" '.targetCommitish == $target' release-view.json >/dev/null
  fi
  # Never delete a previously published APK during a rerun. Identical assets
  # can be reused; a different digest requires a new release version.
  id="$(jq -er '.databaseId' release-view.json)"
  gh api "repos/$repo/releases/$id" > release.json
  for file in "${files[@]}" CHANGELOG.md; do
    name="$(basename "$file")"
    if jq -e --arg n "$name" '.assets[] | select(.name == $n and .state == "uploaded")' release.json >/dev/null; then
      hash="$(sha256sum "$file" | cut -d ' ' -f1)"
      jq -e --arg n "$name" --arg digest "sha256:$hash" '.assets[] | select(.name == $n and .state == "uploaded" and .digest == $digest)' release.json >/dev/null || {
        echo "Existing asset differs: $name. Refusing to overwrite verified assets." >&2
        exit 1
      }
    else
      gh release upload "$RELEASE_TAG" "$file" --repo "$repo"
    fi
  done
fi

id="$(jq -er '.databaseId' release-view.json)"
gh api "repos/$repo/releases/$id" > release.json
mkdir -p checksums
# Download checksum assets by ID so this also works for an unpublished draft.
while IFS=$'\t' read -r asset_id name; do
  [[ "$name" =~ ^btu-classroom-[A-Za-z0-9._-]+\.apk\.sha256$ ]] || exit 1
  gh api "repos/$repo/releases/assets/$asset_id" -H 'Accept: application/octet-stream' > "checksums/$name"
done < <(jq -r '.assets[] | select(.state == "uploaded" and (.name | endswith(".apk.sha256"))) | [.id,.name] | @tsv' release.json)
python3 tools/apk_metadata.py manifest release.json "$VERSION" "$GITHUB_RUN_NUMBER" "$TARGET" "$repo" checksums latest.json
# A valid manifest must contain every APK from this successful variant.
jq -e --arg v "$VARIANT" '[.files[] | select(.variant == $v)] | length == 5' latest.json >/dev/null
gh release upload "$RELEASE_TAG" latest.json --repo "$repo" --clobber

if jq -e '.isDraft' release-view.json >/dev/null; then
  latest=true
  if [[ "$PRERELEASE" == true ]]; then latest=false; fi
  gh release edit "$RELEASE_TAG" --repo "$repo" --draft=false --latest="$latest"
fi
actual="$(gh api "repos/$repo/commits/$RELEASE_TAG" --jq .sha)"
test "$actual" = "$TARGET"
