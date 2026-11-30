#!/usr/bin/env bash
# RELEASE-POLICY.md 5.5: apksigner must show the fingerprint this app pinned.
set -euo pipefail
cd "$(dirname "$0")/.."

apk="${1:-$(ls app/build/outputs/apk/release/*.apk 2>/dev/null | head -1 || true)}"
[[ -n "$apk" ]] || { echo "::error::no release APK to verify"; exit 1; }

bt="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}/build-tools/35.0.0"
certs=$("$bt/apksigner" verify --print-certs "$apk")
echo "$certs"

actual=$(echo "$certs" | grep -m1 'certificate SHA-256 digest' | awk '{print $NF}')
if [[ -z "$actual" ]]; then
  echo "::error::apksigner reported no certificate — the APK is not signed"
  exit 1
fi

pinned="${PINNED_CERT_SHA256:-}"
if [[ -z "$pinned" ]]; then
  if [[ "${GITHUB_EVENT_NAME:-}" == "pull_request" ]]; then
    echo "::warning::no certificate pinned (PINNED_CERT_SHA256 is empty); skipping the pin check on a pull request"
    exit 0
  fi
  echo "::error::no certificate pinned. Set signing_cert_sha256 (copier update --data signing_cert_sha256=<hex>) — an unpinned release must not be published."
  exit 1
fi

if [[ "$actual" != "$pinned" ]]; then
  echo "::error::certificate mismatch: built $actual, pinned $pinned"
  exit 1
fi
echo "verify-signing: certificate matches the pin"
