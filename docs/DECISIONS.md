# Decisions for this app

One entry per decision that a template update will not make for you. Newest first.

## 2026-12-01 — v0.3.0: grid, drawer modes, folders, edit mode, transitions, profiles

- **Every app now comes from `LauncherApps`, not `PackageManager`.** One call per profile
  gives personal and work apps in one list, with badged icons, and launching goes through
  `startMainActivity(component, user)` so a work app opens in its own profile. No permission
  either way — this is the API that knows about profiles.
- **`AppEntry.key` carries the profile.** The same package in two profiles is two tiles
  with two sets of preferences, not one tile that flips.
- **Rows is a real measurement, not a label.** The grid asks `BoxWithConstraints` for the
  height it has and sizes each cell so exactly `rows` of them fit. "5×7" therefore looks
  like 5×7 on any screen instead of being a number in a settings list.
- **Enlarged folders span two columns.** `LazyVerticalGrid` can span columns but not rows,
  so the tile is two columns wide and one row tall, with a 2×2 of 26dp icons inside. Each
  icon opens its app directly; tapping the tile opens the folder.
- **Edit mode is the accessible route.** Drag still reorders one slot at a time, but a
  screen reader cannot drag: the Edit button on the dots row gives checkbox selection and
  Folder / Move / Hide, which does the same work without a gesture.
- **Transitions are a `graphicsLayer` on the pager, not a custom pager.** Offset is
  `(currentPage - page) + currentPageOffsetFraction`, so Slide, Fade, Card, Cube, Flip and
  Tilt are six small functions over one number.
- **New settings ride in the existing backup schema.** `rows`, `showLabels`,
  `separateDrawer`, `enlargedFolders` and `transition` are additive keys read with defaults,
  so a schema-3 file from 0.2 still restores and no migration was needed.
- **Not done, deliberately:** notification badges and usage-based sorting (both need a
  permission the suite does not hold), swipe-down-for-notification-shade and
  double-tap-to-lock (both need accessibility or device admin), and real background blur
  (a launcher can only blur its own content or a snapshot of the wallpaper).

## 2026-11-30 — Phase 2: pages, folders, drag

- **The home layout is a model, not a list.** `HomeLayout` holds pages of `HomeItem`s and
  the folders they point at. Every change returns a new layout, so persisting is one JSON
  string and restoring is exact rather than best-effort.
- **`HomeLayout` has no Android imports.** That is what lets `HomeLayoutTest` run on a plain
  JVM: 23 tests over pages, folders, moves, invariants, the JSON round trip and the schema 1
  and 2 migrations. Run them with `./gradlew :app:testDebugUnitTest`.
- **Uninstalled and hidden apps are filtered at read time**, not deleted from the layout.
  Uninstalling an app hides its tile; reinstalling it brings the tile back where it was.
- **Drag reorders one slot at a time.** The gesture hit-tests `LazyGridState.layoutInfo` and
  calls `withItemMoved` per neighbour, so the layout stays consistent even if the finger
  leaves the screen mid-gesture. A long press that never moves opens the action sheet
  instead, which is also the only route for a screen reader.
- **Folders are dropped when empty** by `normalised()`, so a folder cannot leave a dead tile
  behind. Deleting a folder returns its apps to the page rather than deleting them.
- **A fresh install shows every app on page one** until the first app is added, so the home
  screen is never blank and the first run behaves like 0.1.
- **Pages are added from the dots row or Settings**; removing the last page is refused.
- **Version 0.2.0 (versionCode 2).** The backup schema moved to 3; files written by 1 and 2
  still restore.

## 2026-11-30 — Phase 3–4: drawer, search, shortcuts, widgets, backup

- **Drawer, search and settings are screens in one activity**, not activities. A launcher
  that opens a second task for its own settings loses the user's place on Home.
- **The dock is its own ordered list**, separate from the home pages. The first release used
  one list for both, which would draw the same app twice on one screen.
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
