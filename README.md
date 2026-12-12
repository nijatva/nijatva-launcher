# nijatva-launcher

**Nijatva Launcher** — `com.nijatva.launcher`. Version 0.2.0 (versionCode 2).

No Google Play Services, no account, no ads, no analytics, no cloud sync. Everything stays on
the device. App class: **utility**. UI: **compose**.

Generated from [nijatva-templates](https://github.com/nijatva/nijatva-templates) — see
`docs/OWNERSHIP.md` for which files are the template's and which are yours.

## What it does

A home screen, and only that. It answers the `HOME` intent, so Android offers it as the
default home app; the same activity stays in the app drawer so it can be opened before it
holds the role.

| Part | Behaviour |
|---|---|
| Clock | time and date at the top, refreshed in place |
| Search | its own screen: installed apps, the suite's apps grouped first, optional web search |
| Home pages | as many as you add; swipe left and right, dots under the grid |
| Folders | a tile holding apps: rename, delete, add and remove inside |
| Grid | 3–6 columns; hold an icon and drag it to reorder |
| Dock | up to five apps, in the order you added them |
| App drawer | every app, alphabetical, with an **All / Nijatva** filter |
| Widgets | real `AppWidgetHost` widgets, added from Settings |
| Shortcuts | each app's own published shortcuts, at the top of its long-press menu |
| Long press | Open · shortcuts · add/remove from home · move to page · new folder · dock · hide · app info |
| Hidden apps | stay installed; they leave the grid and can be brought back in Settings |
| Appearance | the suite's shared Appearance screen: four surfaces, three accents |
| Backup | export and import the whole setup as one JSON file, through the system file picker |

Gestures: swipe up for the drawer, swipe down for search, left and right between pages.
Every one of them also has a tap target — the "All apps" bar, the search field, the page
dots — because a gesture that exists only as a gesture is one half the users never find.

What it deliberately does not have: no wallpaper picker, no icon packs, no configurable
gestures, no notification dots, no usage-based sorting. The last two need a notification
listener or usage access, and this app holds no permissions at all.

## Permissions

**None.** The manifest declares no `uses-permission`, exactly as in 0.5.

Notification badges — the one feature that needs more than the launcher's own sandbox — are a
bound `NotificationListenerService`, not a permission: the system binds it only after the user
grants notification access in system settings, and the toggle is off until they do. It reads
the package name and the count on each notification, never text, and keeps nothing on disk.

When weather, usage-based rows or the wallpaper action arrive, their permission is added to
the manifest and to the `launcher` class in `policy/app-class-permissions.json` on the same
day — never declared ahead of the feature that uses it. That class exists so the suite's
`utility` allow-list stays as strict as it was; `tools/check-permissions.py` enforces
whichever class this app declares.

Seeing which apps exist is done with package visibility, not `QUERY_ALL_PACKAGES`: the
manifest asks for three intents — `MAIN`/`LAUNCHER`, `MAIN`/`HOME` and
`APPWIDGET_UPDATE` — so the app learns which activities can be opened, which package holds
the home role, and which apps publish a widget. Nothing else about anything installed.

Widget hosting needs no permission. Binding one goes through the system's own
`ACTION_APPWIDGET_BIND` dialog, so the user grants each widget individually.

## Tests

`app/src/test/kotlin/com/nijatva/launcher/data/HomeLayoutTest.kt` covers the home layout —
pages, folders, moves, invariants, the JSON round trip and the migration from the older
single-list shape. 23 tests, plain JVM, no device:

```bash
./gradlew :app:testDebugUnitTest
```
test
## Build

```bash
export GITHUB_ACTOR=<your-github-username>
export GITHUB_TOKEN=<token with read:packages>   # com.nijatva:signature lives in GitHub Packages
./gradlew :app:assembleDebug
```

A signed release needs the keystore, which is never in this repository:

```bash
base64 -d < keystore.b64 > nijatva-release.keystore
KEYSTORE_PASSWORD=… KEY_PASSWORD=… ./gradlew :app:assembleRelease
```

## Gates that run on every push

| Job | What it refuses |
|---|---|
| `policy` | a binary or keystore in git, a bad tag, a permission outside the `utility` allow-list, design drift, an unpinned action |
| `build` | an unminified release, a certificate that is not the pinned one, `targetSdk < 34`, a banned SDK |
| `qa` | the APK njqa rejects: banned dex, `targetSdk < 34`, debuggable, an unindexed strict check on a release |
| `release` | a tag that disagrees with `versionName` |

`docs/RELEASE-CHECKLIST.md` is the human half. Twelve lines, or it is not a release.

## Not done yet

- [ ] pin `signing_cert_sha256` — until it is set, `release` refuses to publish
- [ ] icon packs, icon shapes, wallpaper support, configurable gestures
- [ ] drag a folder onto another folder to merge them
- [ ] register the app in `nijatva-suite/docs/APP-REGISTRY.json` (reviewed PR, manual)
- [ ] index the release (`nijatva-suite`, regenerates `index-v1.json`)
- [ ] install from the index URL on a phone, then update over the previous version
   Build tested from CI.

## Licence

Nijatva is free software: you can redistribute it and/or modify it under the terms of the
GNU General Public License as published by the Free Software Foundation, either version 3 of
the License, or (at your option) any later version.

It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even
the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
[LICENSE](LICENSE) file for the full text.
