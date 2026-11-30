#!/usr/bin/env bash
# First commit, because `copier update` needs a git repo and a clean tree.
set -euo pipefail
cd "$(dirname "$0")/.."

name="${1:-nijatva-app}"

if git rev-parse --git-dir > /dev/null 2>&1; then
  echo "init-repo: already a git repository, leaving it alone"
  exit 0
fi

git init -q -b main .
git add -A
git -c user.name="nijatva-templates" -c user.email="templates@nijatva.in" \
  commit -q -m "Initial commit from nijatva-templates: ${name}"
echo "init-repo: committed $(git rev-list --count HEAD) commit on $(git branch --show-current)"
