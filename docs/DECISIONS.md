# Decisions for this app

One entry per decision that a template update will not make for you. Newest first.

## 2026-11-30 — Phase 2–4 of the launcher brief

- **Drawer, search and settings are screens in one activity**, not activities. A launcher
  that opens a second task for its own settings loses the user's place on Home.
- **Favourites and the dock are two lists** (schema 2). The first release used one list for
  both, which would draw the same app twice on one screen. A schema 1 backup still
  restores: its single list becomes the favourites, the dock starts empty.
- **The home grid falls back to every app until the first favourite is added**, so a fresh
  install is never a blank screen.
- **Nijatva apps are found by package prefix** (`com.nijatva.`, `in.nijatva.`), never by a
  list. `nijatva-core/tools/apps.json` names repos that do not exist and misses ones that
  do, so a hardcoded catalogue would be wrong in both directions.
- **Shortcuts come from `LauncherApps`**, which needs no permission, and a
  `SecurityException` becomes an empty list rather than a crash: "not allowed to read this"
  is an answer, not an error.
- **Widgets are hosted for real** (`AppWidgetHost`, `ACTION_APPWIDGET_BIND`), added and
  removed from Settings rather than by long-pressing the widget, so a long press still
  reaches the widget itself. `APPWIDGET_UPDATE` was added to the manifest `<queries>`:
  without it Android 11+ hides every provider and the picker is empty.
- **Web search is off by default** and is one row the user taps. No query is sent anywhere
  until that tap, and it travels in an intent to the browser the user already chose.
- **Still no permissions.** Notification dots and usage-based sorting are the two features
  in the brief that would need a notification listener or usage access; both are left out
  rather than asked for.
- **No wallpaper support.** The suite's surface is a solid token colour; putting a
  photograph behind it would break the type contrast the design system sets at 7:1.

## 2026-11-30 — the launcher itself

- App class `utility`, UI `compose`, package `com.nijatva.launcher`, icon set `launcher`
  from nijatva-design.
- **No permission added.** Package visibility is declared with `<queries>` intents instead
  of `QUERY_ALL_PACKAGES`. `QUERY_ALL_PACKAGES` sits in the `vault` allow-list only, and a
  launcher does not need it: an intent query returns exactly the activities that answer
  that intent.
- `isMinifyEnabled = true` with `proguard-rules.pro`. If R8 removes something at runtime, add a keep
  rule here rather than turning minify off — RELEASE-POLICY.md 3.3.
- One activity, `launchMode="singleTask"`, `stateNotNeeded="true"`.
- The theme is built from `SignatureTheme` (the shared store the Appearance screen writes),
  not from a private palette, so the Appearance choice actually changes the home screen.
  The `values`/`values-night` colour resources stay design-synced and unchanged.
- `androidx.compose.material:material-icons-core` added: the core icon set rather than the
  ~4 MB extended one.

## 2026-11-30 — two fixes to generated files

- `gradle/wrapper/gradle-wrapper.properties`: `distributionSha256Sum` pinned to
  `d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab` (gradle-8.9-bin.zip,
  from gradle.org/release-checksums). Without it the `policy` job fails on purpose.
- `tools/verify-build-config.sh`: the awk range used `\s`, which mawk — the default `awk`
  on Ubuntu runners — does not support, so the range ran to end of file and every app
  looked like it had `applicationIdSuffix` in its release block. Replaced with
  `[[:space:]]`. Checked both ways: the real file passes, and a deliberately added
  `applicationIdSuffix` inside `release { }` still fails.
