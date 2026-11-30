#!/usr/bin/env bash
# RELEASE-POLICY.md 2: vMAJOR.MINOR.PATCH only. Rejects latest, *-debug, *-preview, dates.
set -euo pipefail
tag="${1:?usage: check-tag.sh v1.2.3}"
if [[ ! "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "::error::tag '$tag' is not vMAJOR.MINOR.PATCH (RELEASE-POLICY.md 2)"
  exit 1
fi
echo "check-tag: $tag"
