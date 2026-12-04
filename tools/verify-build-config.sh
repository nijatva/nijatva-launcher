#!/usr/bin/env bash
# The build config must be a release config. Runs after assembleRelease.
set -euo pipefail
cd "$(dirname "$0")/.."

fail=0
note() { echo "::error::$1"; fail=1; }

grep -qE '^\s*isMinifyEnabled\s*=\s*true' app/build.gradle.kts \
  || note "isMinifyEnabled is not true — RELEASE-POLICY.md 3.3 requires a minified release"

if grep -qE 'applicationIdSuffix' app/build.gradle.kts && \
   awk '/release \{/,/^[[:space:]]*\}/' app/build.gradle.kts | grep -q applicationIdSuffix; then
  note "applicationIdSuffix is set inside the release block — debug only (RELEASE-POLICY.md 3.4)"
fi

apk=$(ls app/build/outputs/apk/release/*.apk 2>/dev/null | head -1 || true)
if [[ -n "$apk" ]]; then
  bt="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}/build-tools/35.0.0"
    target=$("$bt/aapt2" dump badging "$apk" | grep -o "targetSdkVersion:'[0-9]*'" | head -1 | tr -dc '0-9')
  pkg=$("$bt/aapt2" dump badging "$apk" | grep -o "package: name='[^']*'" | cut -d"'" -f2)
  [[ "${target:-0}" -ge 34 ]] || note "built APK has targetSdk ${target:-unknown}, needs >= 34"
  [[ "$pkg" != *.debug ]] || note "built release APK has a .debug applicationId"
  echo "verify-build-config: $pkg targetSdk $target"
else
  echo "verify-build-config: no release APK in the workspace, checked the build file only"
fi

exit $fail
