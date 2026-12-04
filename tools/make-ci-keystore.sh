#!/usr/bin/env bash
# A throwaway key so a pull request can run assembleRelease without the release key.
# Never used for a release: verify-signing.sh refuses to match it against a pin.
set -euo pipefail
cd "$(dirname "$0")/.."

pass="ci-only-$(date +%s)"
keytool -genkeypair \
  -keystore nijatva-release.keystore \
  -storepass "$pass" -keypass "$pass" \
  -alias nijatva -keyalg RSA -keysize 2048 -validity 1 \
  -dname "CN=CI Only, O=Nijatva, C=IN" > /dev/null

if [[ -n "${GITHUB_ENV:-}" ]]; then
  {
    echo "KEYSTORE_PASSWORD=$pass"
    echo "KEY_PASSWORD=$pass"
  } >> "$GITHUB_ENV"
fi
echo "make-ci-keystore: throwaway key created for this pull request"
