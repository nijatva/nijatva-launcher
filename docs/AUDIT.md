# Phase 0 — Codebase audit

Written against the repository at `7eef60b`, before any further feature work. Every claim
below was checked in the source; nothing here is assumed from a screenshot or a design file.

The rule this document follows, from the specification: **a UI control that changes a value
but changes no behaviour is NOT IMPLEMENTED.** It is listed as such.

## The shape of the project

| Area | Files | Lines |
|---|---|---|
| `data/` — state, preferences, app discovery, search | 16 | ~3,300 |
| `ui/` — screens and components | 26 | ~8,400 |
| `helper/` — wallpaper blur, icon bitmaps | 2 | 188 |
| `system/` — sleep, roles | 1 | 46 |
| **Total** | **45** | **~11,900** |

A native Kotlin + Jetpack Compose launcher. It is **not** a Launcher3 fork: there is no
`InvariantDeviceProfile`, no `BgDataModel`, no `LoaderTask`. App discovery goes through
`LauncherApps` and the state lives in one `LauncherState` object.

## System-by-system status

| # | System | Status | Evidence |
|---|---|---|---|
| 1 | Home screen — pages, folders, widgets, edit mode | **IMPLEMENTED** | `HomeScreen.kt` 1,180 lines; pager, folders, widget strip, multi-select |
| 2 | Grid engine — responsive cells, collision, migration | **PARTIAL** | columns/rows/padding are preferences; no collision detection, no span-aware widget placement |
| 3 | App drawer — modes, layouts, sort, A–Z, categories | **IMPLEMENTED** | `AppDrawer.kt`; grid/list, letter strip, smart categories, profile tabs |
| 4 | Search — provider, drawer search, universal | **PARTIAL** | `SearchProviders.kt` (11 providers, real intents, fallback), `SearchRanking.kt`; hub search exists but is not called |
| 5 | Dock — slots, size, labels, background | **PARTIAL** | `dockIconSize`, `dockLabels`; dock count is not a setting |
| 6 | Icons — packs, shapes, cache, labels | **IMPLEMENTED** | `IconPacks.kt`, `IconShapes.kt` (7 shapes), `IconBitmaps.kt` (off-thread) |
| 7 | Folders — create, rename, contents, appearance | **PARTIAL** | create/rename/delete/reorder; smart folders are fixed categories, not user-defined |
| 8 | Widgets — host, discovery, binding, resize | **PARTIAL** | real `AppWidgetHost`, bind and remove; no resize, no free placement |
| 9 | Gestures — swipe, double tap, two finger | **IMPLEMENTED** | `Gestures.kt`; every action is a preference with a real intent |
| 10 | App menu — info, uninstall, hide, shortcuts | **IMPLEMENTED** | `AppActionsSheet`, `QuickActions.kt` |
| 11 | Appearance — theme, accent, blur, radius | **IMPLEMENTED** | `Theme.kt`, `AccentPalettes.kt`, `WallpaperBlur.kt` |
| 12 | Animation — page, drawer, folder transitions | **PARTIAL** | Compose defaults only; no configurable animation settings |
| 13 | Wallpaper — system flow, blur | **PARTIAL** | `ACTION_SET_WALLPAPER` and blur; no live wallpaper handling, no scrolling |
| 14 | Notifications — dots, badges | **PARTIAL** | `BadgeStore` reads counts; opt-in service only |
| 15 | Work profile — separate apps, badges, paused | **IMPLEMENTED** | `LauncherApps` profiles, work tab, badge only on other profiles |
| 16 | Nijatva integration — hub, suite apps | **PARTIAL** | `SuiteApps` (13 apps), `HubSearch` written but **never called** |
| 17 | Settings — categories, plain language | **IMPLEMENTED** | 17 pages; modes renamed this round |
| 18 | Backup — versioned JSON | **IMPLEMENTED** | `exportJson`/`importJson`, `invalidate()` after restore |
| 19 | Privacy — no tracking, no ads | **IMPLEMENTED** | no analytics dependency, no account, INTERNET only for optional features |
| 20 | Architecture — modular Kotlin | **PARTIAL** | `Pref<T>` layer added; `LauncherState` is still one large object |

Counts: **9 implemented, 10 partial, 1 absent (universal search across contacts/files).**

## Bugs found in this audit

| # | Bug | Where | Cause |
|---|---|---|---|
| 1 | ~~`HubSearch.kt` is never called~~ — **fixed this round** | `ui/SearchScreen.kt` | now queried off-thread and shown as "From your apps"; an absent hub returns nothing |
| 2 | ~~`QuickShade.kt` is never called~~ — **fixed this round** | `ui/QuickPanelHost.kt` | wired behind a "Quick panel" gesture, with three tiles that do real work: torch, Appearance, Settings. Wi-Fi and mobile data are not offered at all rather than shown dead |
| 3 | Dock count had no settings row | `SettingsPages.kt` | the preference existed, but nothing let the user change it, and the real dock ignored it while the preview honoured it — fixed this round |
| 4 | ~~Widgets cannot be resized~~ — **partly fixed** | `WidgetStrip.kt` | three heights (76 / 140 / 220 dp) per widget, stored and applied, with Remove; free positioning on a canvas is still not there |
| 5 | ~~Grid changes drop items~~ — **checked, not true** | `HomeScreen.kt` | the page grid is a `LazyVerticalGrid`, so extra items scroll; the only `.take()` is the folder preview, which is intended |
| 6 | ~~"Rows" is misleading~~ — **wording fixed** | `res/values/strings.xml` | it sets how many rows are on screen; the caption now says so, and 39 strings that had no Hindi translation were added |
| 7 | ~~Universal search has no sources~~ — **mostly fixed** | `SearchScreen.kt` | settings, contacts, photos/video and the hub all search now; messages still missing |

Bug 5 was wrong and is corrected above. It was written from reading `HomeLayout` alone, where
pages are flat lists with no positions; the rendering side turns out to scroll, so nothing is
lost. Recording the correction rather than quietly deleting it: an audit that invents a bug is
worse than no audit.

Bug 6 is real but cosmetic — the setting is called "rows" and does not limit rows. Renaming it
or making it page is a decision for the next round, not a data-loss fix.

## Tests

`data/CellGrid.kt` carries 11 unit tests and they run on a plain JVM with JUnit, no device:

```
OK (11 tests)
```

They cover the cases that matter for placement: an empty grid, the scan wrapping rows, a
span that overflows the page, a span over a corner, and the promise that twenty apps on a
4x4 page become two pages rather than sixteen apps and four lost ones.

This is the first part of the project with tests that were **executed**, not merely
compiled.

## What the guard already prevents

`tools/check-sources.py` runs before `assembleDebug` and has stopped four builds:

| Check | Caught |
|---|---|
| braces balance | a scripted edit |
| statements outside a declaration | a provider wrapping too much |
| duplicate declarations (signature and scope aware) | a file body written twice |
| property/function JVM clash | 11 setters, twice |
| string used but not declared | 3 |
| preference nothing reads | 1 |

## Lawnchair mapping

`docs/LAWNCHAIR-MAPPING.md` maps each system to its Lawnchair source file and to the Nijatva
file that answers it: 12 equivalent, 18 partial, 11 missing.

The eleven missing ones are one thing, not eleven: **a cell coordinate**. Free widget
placement, collision detection, drag preview, dock drag and the responsive grid all need the
`CellLayout` model that Lawnchair inherits from Launcher3. `HomeLayout` stores ordered lists,
so none of them can be built on it without changing what it stores.

## Recommended order

1. **Bug 5 and 6** — grid migration and collision. Data loss beats every visual issue.
2. ~~**Bug 1 and 2**~~ — both wired. `QuickShade` runs as a "Quick panel" gesture action;
   its tiles are limited to what an ordinary app may change, and it says so by not listing
   Wi-Fi or mobile data.
3. ~~**Bug 3**~~ — fixed: the dock count is a settings row, the real dock respects it, and
   the range is the specification's 3–10 instead of 3–5.
4. **Bug 7** — universal search: settings, contacts and MediaStore files are in. Messages
   still missing: reading SMS needs `READ_SMS`, which Play restricts to default-SMS apps,
   so a launcher cannot ship it on the store. Left out deliberately.
5. **Bug 4** — widget height is in. Free placement on a canvas is the remaining half, and it
   is a rewrite of the workspace model, not a patch.

Nothing in this list is a redesign. Every item is a fix to something already built.
