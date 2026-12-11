#!/usr/bin/env bash
# Sign every standalone APK using the same persistent publishing certificate.
set -euo pipefail
variant="${1:?Missing variant}"
version="${2:?Missing version}"
: "${ANDROID_KEYSTORE_BASE64:?Configure the android-release environment secrets}"
: "${ANDROID_KEY_ALIAS:?Configure ANDROID_KEY_ALIAS}"
: "${ANDROID_STORE_PASSWORD:?Configure ANDROID_STORE_PASSWORD}"
: "${ANDROID_KEY_PASSWORD:?Configure ANDROID_KEY_PASSWORD}"
case "$variant" in
  debug) expected_id=ge.usltd.btu_classroom.debug ;;
  release) expected_id=ge.usltd.btu_classroom ;;
  *) exit 2 ;;
esac
umask 077
keystore="$(mktemp "$RUNNER_TEMP/android-keystore.XXXXXX")"
aligned="$(mktemp "$RUNNER_TEMP/android-aligned.XXXXXX")"
trap 'rm -f "$keystore" "$aligned"' EXIT
printf '%s' "$ANDROID_KEYSTORE_BASE64" | base64 --decode > "$keystore"
build_tools="$ANDROID_HOME/build-tools/36.0.0"
mkdir -p dist
for abi in arm64-v8a armeabi-v7a x86 x86_64 universal; do
  name="btu-classroom-$version-$variant-$abi.apk"
  "$build_tools/zipalign" -f -P 16 4 "release-input/$variant-$abi.apk" "$aligned"
  "$build_tools/apksigner" sign --v4-signing-enabled false --ks "$keystore" --ks-key-alias "$ANDROID_KEY_ALIAS" \
    --ks-pass env:ANDROID_STORE_PASSWORD --key-pass env:ANDROID_KEY_PASSWORD \
    --out "dist/$name" "$aligned"
  "$build_tools/apksigner" verify --verbose --print-certs "dist/$name"
  "$build_tools/zipalign" -c -P 16 4 "dist/$name"
  badging="$("$build_tools/aapt" dump badging "dist/$name")"
  actual_id="$(sed -n "s/^package: name='\([^']*\)'.*/\1/p" <<< "$badging")"
  actual_code="$(sed -n "s/^package: .*versionCode='\([^']*\)'.*/\1/p" <<< "$badging")"
  actual_version="$(sed -n "s/^package: .*versionName='\([^']*\)'.*/\1/p" <<< "$badging")"
  test "$actual_id" = "$expected_id"
  test "$actual_code" = "$GITHUB_RUN_NUMBER"
  test "$actual_version" = "$version"
  python3 -c 'from pathlib import Path; from tools.apk_metadata import validate_abis; import sys; validate_abis(Path(sys.argv[1]), sys.argv[2])' "dist/$name" "$abi"
  (cd dist && sha256sum "$name" > "$name.sha256")
done
