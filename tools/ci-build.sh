#!/usr/bin/env bash
# Build exactly one variant; retry transient dependency resolution failures only.
set -euo pipefail

variant="${1:?Expected debug or release}"
version="${2:-}"
args=()
if [[ -n "$version" ]]; then
  args+=("-PversionName=$version" "-PversionCode=${GITHUB_RUN_NUMBER:?Missing CI run number}")
fi

case "$variant" in
  debug)
    tasks=(:app:testDebugUnitTest :app:lintDebug :app:assembleDebug)
    apk=app/build/outputs/apk/debug/app-debug.apk
    ;;
  release)
    tasks=(:app:lintRelease :app:assembleRelease)
    apk=app/build/outputs/apk/release/app-release-unsigned.apk
    ;;
  *) echo "Unsupported variant: $variant" >&2; exit 2 ;;
esac

mkdir -p build-output
for attempt in 1 2 3; do
  log="build-output/gradle-attempt-$attempt.log"
  echo "Building $variant (attempt $attempt/3)"
  if ./gradlew "${tasks[@]}" --continue --console=plain --stacktrace "${args[@]}" 2>&1 | tee "$log"; then
    cp "$apk" build-output/app.apk
    exit 0
  fi
  # Do not retry failed tests, Kotlin compilation, lint, or R8 errors.
  if [[ "$attempt" == 3 ]] ||
    ! grep -Eiq 'Plugin \[id:.*was not found|could not resolve (plugin artifact|all (files|artifacts)|[[:alnum:]_.-]+:)|could not (GET|HEAD|download|transfer)|connection (timed out|reset)|read timed out|temporary failure in name resolution' "$log" ||
    grep -Eq '^> Task .*(:test[^ ]*|:compile[^ ]*|:lint[^ ]*|:minify[^ ]*) FAILED$' "$log"; then
    exit 1
  fi
  echo "::warning::Dependency resolution failed; retrying $variant."
  sleep "$((attempt * 15))"
done
