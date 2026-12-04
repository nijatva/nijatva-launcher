#!/usr/bin/env bash
# Check out nijatva-design at a ref (or at the ref in the lock file) into .design/.
#
#   bash tools/fetch-design.sh              # the ref in docs/NIJATVA-SOURCES.lock.yml
#   bash tools/fetch-design.sh main         # a branch, during generation
#   bash tools/fetch-design.sh <40-hex>     # a commit
set -euo pipefail
cd "$(dirname "$0")/.."

ref="${1:-}"
if [ -z "$ref" ]; then
  ref="$(python3 tools/lock.py get nijatva-design)"
fi

rm -rf .design
git init -q .design
git -C .design remote add origin https://github.com/nijatva/nijatva-design.git
git -C .design fetch -q --depth 1 origin "$ref"
git -C .design checkout -q FETCH_HEAD
echo "design: nijatva-design@$(git -C .design rev-parse --short HEAD) -> .design/"
