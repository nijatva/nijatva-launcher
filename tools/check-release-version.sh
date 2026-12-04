#!/usr/bin/env bash
# The tag, versionName and versionCode must agree (RELEASE-POLICY.md 2).
set -euo pipefail
cd "$(dirname "$0")/.."

tag="${1:?usage: check-release-version.sh v1.2.3}"
want="${tag#v}"
have=$(grep -oE 'versionName = "[^"]+"' app/build.gradle.kts | head -1 | cut -d'"' -f2)

if [[ "$have" != "$want" ]]; then
  echo "::error::tag $tag but versionName is $have — bump versionName before tagging"
  exit 1
fi
echo "check-release-version: $tag matches versionName $have"
