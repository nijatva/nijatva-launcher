# Decisions for this app

One entry per decision that a template update will not make for you. Newest first.

## 2026-11-30 — the launcher itself

- App class `utility`, UI `compose`, package `com.nijatva.launcher`, icon set `launcher`
  from nijatva-design.
- Scope: a real home-screen replacement. Grid, search, dock, hidden apps, grid size, and
  the suite's Appearance screen. No widgets, no icon packs, no gestures — see README.
- **No permission added.** Package visibility is declared with two `<queries>` intents
  (`MAIN`/`LAUNCHER` and `MAIN`/`HOME`) instead of `QUERY_ALL_PACKAGES`. `QUERY_ALL_PACKAGES`
  sits in the `vault` allow-list only, and a launcher does not need it: an intent query
  returns exactly the activities that answer that intent.
- `isMinifyEnabled = true` with `proguard-rules.pro`. If R8 removes something at runtime, add a keep
  rule here rather than turning minify off — RELEASE-POLICY.md 3.3.
- One activity, `launchMode="singleTask"`, `stateNotNeeded="true"`. Settings is a screen
  inside it, not a second activity: a launcher that opens a second task for its own
  settings loses the user's place on Home.
- The theme is built from `SignatureTheme` (the shared store the Appearance screen writes),
  not from a private palette, so the Appearance choice actually changes the home screen.
  The `values`/`values-night` colour resources stay design-synced and unchanged.
- `androidx.compose.material:material-icons-core` added: seven icons, the core set rather
  than the ~4 MB extended one.

## 2026-11-30 — two fixes to generated files

- `gradle/wrapper/gradle-wrapper.properties`: `distributionSha256Sum` pinned to
  `d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab` (gradle-8.9-bin.zip,
  from gradle.org/release-checksums). Without it the `policy` job fails on purpose.
- `tools/verify-build-config.sh`: the awk range used `\s`, which mawk — the default `awk`
  on Ubuntu runners — does not support, so the range ran to end of file and every app
  looked like it had `applicationIdSuffix` in its release block. Replaced with
  `[[:space:]]`. Checked both ways: the real file passes, and a deliberately added
  `applicationIdSuffix` inside `release { }` still fails.
