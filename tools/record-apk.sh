#!/usr/bin/env bash
# RELEASE-POLICY.md 3.8: archive sha256, badging and certificates with the release.
set -euo pipefail
cd "$(dirname "$0")/.."

apk=$(ls app/build/outputs/apk/release/*.apk | head -1)
bt="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}/build-tools/35.0.0"
mkdir -p build/evidence

sha256sum "$apk" > build/evidence/sha256.txt
"$bt/aapt2" dump badging "$apk" > build/evidence/badging.txt
"$bt/apksigner" verify --print-certs "$apk" > build/evidence/certs.txt
{
  echo "apk: $(basename "$apk")"
  echo "size: $(stat -c%s "$apk") bytes"
  echo "commit: ${GITHUB_SHA:-local}"
  echo "built: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
} > build/evidence/build.txt

cat build/evidence/sha256.txt
echo "record-apk: evidence in build/evidence/"
