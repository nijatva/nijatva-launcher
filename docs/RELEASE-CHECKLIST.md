# Release checklist — Nijatva Launcher

Paste this into the release PR. All twelve lines, or it is not a release (RELEASE-POLICY.md 9).

```
[ ] tag matches vMAJOR.MINOR.PATCH, no debug/preview/latest suffix
[ ] versionCode incremented
[ ] assembleRelease, minified, no applicationIdSuffix
[ ] signed with the suite key, password from a secret (no hardcoded value)
[ ] apksigner cert SHA-256 matches the pin (NOT PINNED — set signing_cert_sha256)
[ ] no-gms-check passed in this workflow
[ ] git ls-files has no binary
[ ] sha256 recorded (build/evidence/sha256.txt)
[ ] index entry updated: versionCode, versionName, sha256, signer, permissions, summary
[ ] installed from the index URL on a physical phone
[ ] updated over the previous version without uninstall
[ ] release note written (changes, permissions delta, minSdk)
```

## After the tag

1. `nijatva-suite/docs/APP-REGISTRY.json` — add or update this app, in a reviewed PR.
2. `nijatva-suite` regenerates `index-v1.json` from the release asset.
3. `verify-indexed.yml` runs njqa with `strict-index: true` against the published APK.
4. A `nijatva-core` release picks the app up on the Developer card.

App class: `utility`. Pinned design: see `docs/NIJATVA-SOURCES.lock.yml`.
