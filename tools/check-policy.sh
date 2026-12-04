#!/usr/bin/env bash
# check-policy.sh - SECURITY-POLICY.md 2.2 for one repository.
#
#   binaries  : nothing from .aar .apk .jar .jks .keystore, except the Gradle wrapper
#   wrapper   : gradle-wrapper.jar is allowed only with a pinned distributionSha256Sum
#   raster    : no PNG/JPG in res/ - nijatva-design ships adaptive vectors only
#
# Exit 0 clean, 1 violation, 2 setup problem.
set -euo pipefail
if root=$(git rev-parse --show-toplevel 2>/dev/null); then
  cd "$root"
else
  cd "$(dirname "$0")/.."
fi

fail=0
note() { echo "::error file=$1::$2"; fail=1; }

mapfile -t files < <(git ls-files 2>/dev/null || find . -type f -not -path './.git/*' -not -path './.design/*' -not -path './.venv/*' | sed 's|^\./||')

for f in "${files[@]}"; do
  case "$f" in
    gradle/wrapper/gradle-wrapper.jar|*/gradle/wrapper/gradle-wrapper.jar) ;;
    *.aar|*.apk|*.jar|*.jks|*.keystore)
      note "$f" "binary in git; SECURITY-POLICY.md 2.2 bans it (only gradle/wrapper/gradle-wrapper.jar is allowed)" ;;
    *.png|*.jpg|*.jpeg)
      case "$f" in
        app/src/main/res/*) note "$f" "raster drawable in res/; nijatva-design ships adaptive-icon vectors, no densities" ;;
        docs/*|web/*) ;;   # website assets are not app resources
        *) note "$f" "raster image in the repository; keep art in nijatva-design" ;;
      esac ;;
  esac
done

if [[ -f gradle/wrapper/gradle-wrapper.properties ]]; then
  if ! grep -qE '^distributionSha256Sum=[0-9a-f]{64}$' gradle/wrapper/gradle-wrapper.properties; then
    msg="the wrapper exception requires a pinned distributionSha256Sum (64 hex); without it the jar can be swapped silently. Get it: curl -fsSL https://services.gradle.org/distributions/gradle-8.9-bin.zip.sha256"
    if [[ -n "${CI:-}" ]]; then
      note "gradle/wrapper/gradle-wrapper.properties" "$msg"
    else
      echo "::warning file=gradle/wrapper/gradle-wrapper.properties::$msg"
    fi
  fi
fi

if [[ $fail -eq 0 ]]; then
  echo "check-policy: clean ($(printf '%s\n' "${files[@]}" | wc -l | tr -d ' ') files)"
fi
exit $fail
