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
| 1 | `HubSearch.kt` is never called | `data/HubSearch.kt` | written, never wired into `SearchScreen` |
| 2 | `QuickShade.kt` is never called | `ui/QuickShade.kt` | same |
| 3 | Dock icon count is not adjustable | `HomeScreen.kt` | no preference exists; the spec asks for 3–10 |
| 4 | Widgets cannot be resized or moved | `WidgetStrip.kt` | strip is a column, not a free canvas |
| 5 | Grid changes do not migrate items | `HomeLayout.kt` | cells are positional; shrinking the grid drops the overflow silently |
| 6 | No collision detection | `HomeLayout.kt` | an item is placed by index only |
| 7 | Universal search has no sources | `SearchScreen.kt` | only apps, shortcuts, calculator, history |

Bug 5 is the serious one: it can lose a user's layout, which the specification forbids
("never silently delete content").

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

## Recommended order

1. **Bug 5 and 6** — grid migration and collision. Data loss beats every visual issue.
2. **Bug 1 and 2** — wire `HubSearch` into search, `QuickShade` into the home screen, or delete them.
3. **Bug 3** — dock count, a small real feature.
4. **Bug 7** — universal search sources, the differentiator.
5. **Bug 4** — widget resize, the largest remaining piece.

Nothing in this list is a redesign. Every item is a fix to something already built.
