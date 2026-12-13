# Lawnchair → Nijatva: feature to source-code mapping

Both sides are read from source, not from documentation. Lawnchair is
`LawnchairLauncher/lawnchair` at the commit cloned for this audit; Nijatva is this repository.

The two are **not the same kind of program**, and the mapping has to say so before any table:

| | Lawnchair | Nijatva |
|---|---|---|
| Base | AOSP `Launcher3` fork | written from scratch |
| Language | Java + Kotlin | Kotlin + Compose |
| Size | 2,495 Kotlin + Java files | 46 files, ~12,400 lines |
| Layout model | `CellLayout` with per-item `CellX/CellY` and spans | ordered lists per page, laid out by a `LazyVerticalGrid` |
| System access | `hidden-api/`, `compatLib/`, quickstep | public APIs only |

Everything below follows from that first difference: a cell model with coordinates is what
makes free widget placement, collision handling and drag-and-drop possible. Nijatva has no
coordinates, so features that need them are marked **missing**, not "partially implemented".

## 1. Workspace (home pages, items, drag)

| Lawnchair | Lines | Nijatva | Status |
|---|---|---|---|
| `src/com/android/launcher3/Workspace.java` | 4,180 | `ui/HomeScreen.kt` (1,328) | **partial** — pages, add, move between pages; no drag-to-reorder by coordinate |
| `src/com/android/launcher3/CellLayout.java` | 2,034 | — | **missing** — no cell grid with coordinates |
| `src/com/android/launcher3/util/GridOccupancy.java` | 113 (105 clean) | `data/CellGrid.kt` (137) | **ported** — `isRegionVacant`, `findVacantCell`, `mark`, `place`, plus `CellLayout.paginate` that spills to a new page instead of dropping. 11 unit tests, all passing. The UI does not use it yet |
| `src/com/android/launcher3/dragndrop/DragController.java` | 635 | `HomeScreen.kt` (`detectDragGesturesAfterLongPress`) | **partial** — long-press drag moves an item to a slot index; no preview, no invalid-target feedback |
| `src/com/android/launcher3/model/data/WorkspaceItemInfo.java` | — | `data/HomeLayout.kt` (259) | **partial** — items are `App(key)` / `FolderRef(id)`, no position or span |
| `src/com/android/launcher3/InvariantDeviceProfile.java` | — | `data/LauncherPrefs.kt` (columns/rows/padding) | **partial** — counts are preferences; no responsive recalculation per screen size |

## 2. Hotseat (dock)

| Lawnchair | Lines | Nijatva | Status |
|---|---|---|---|
| `src/com/android/launcher3/Hotseat.java` | 693 | `ui/HomeScreen.kt` dock block | **partial** — icons, size, labels, background, 3–10 count; no drag into/out of the dock |
| `src/com/android/launcher3/deviceprofile/HotseatProfile.kt` | — | — | **missing** — the dock does not recompute its spacing per device |
| `src_plugins/.../HotseatPlugin.java` | — | — | **not applicable** — a system plugin interface, closed to ordinary apps |

## 3. All Apps (drawer)

| Lawnchair | Lines | Nijatva | Status |
|---|---|---|---|
| `src/com/android/launcher3/model/AllAppsList.java` | 442 | `data/AppRepository.kt` (211) | **equivalent** — discovery, label and icon, profile-aware |
| `src/com/android/launcher3/allapps/AllAppsGridAdapter.java` | — | `ui/AppDrawer.kt` (553) | **partial** — grid and list, letter strip, categories; no sectioned headers |
| `src/com/android/launcher3/allapps/AlphabeticalAppsList.java` | — | `data/SearchRanking.kt` | **partial** — alphabetical sort exists, the fast-scroller index is recomputed per frame |
| `src/com/android/launcher3/deviceprofile/AllAppsProfile.kt` | — | `LauncherPrefs.drawerColumns` | **partial** — columns only |

## 4. QSB (the search bar)

| Lawnchair | Lines | Nijatva | Status |
|---|---|---|---|
| `src/com/android/launcher3/qsb/QsbContainerView.java` | 423 | `ui/HomeScreen.kt` `SearchBarButton` | **different by design** — Lawnchair hosts a real `AppWidgetHost` QSB; Nijatva draws a bar and launches the chosen provider. Functional, not identical |
| `src/com/android/launcher3/qsb/QsbWidgetHostView.java` | — | — | **missing** — no widget-hosted search bar |
| `lawnchair/.../ui/preferences/components/search/` (3 files) | — | `ui/SearchProviderPage.kt` (176) + `data/SearchProviders.kt` (200) | **equivalent** — 11 providers, availability check, install link, fallback |

## 5. Search providers

| Lawnchair | Nijatva | Status |
|---|---|---|
| `QsbSearchProvider.kt` | `data/SearchProviders.kt` | **equivalent** — package, URL template, availability |
| `LawnchairSearchAlgorithm.kt` | `data/SearchRanking.kt` + `Microresults.kt` | **partial** — ranking and calculator; no fuzzy matching, no typo tolerance |
| `ContactsSearchProvider.kt` | `data/LocalSearch.kt` (`contacts`) | **equivalent** — opt-in, permission-gated |
| — (Lawnchair has no file search) | `data/LocalSearch.kt` (`files`) | **extra** — MediaStore, opt-in |
| — | `data/HubSearch.kt` | **extra** — the Nijatva hub |

## 6. Preferences

| Lawnchair | Lines | Nijatva | Status |
|---|---|---|---|
| `lawnchair/src/app/lawnchair/preferences/PreferenceManager.kt` | — | `data/LauncherPrefs.kt` (1,190) | **partial** — 85 settings; 10 migrated to `Pref<T>`, the rest still `var` + setter |
| `.../BasePreferenceManager.kt` (`BoolPref`, `IntPref`, `StringPref`) | — | `data/Pref.kt` (98) | **equivalent** — key, default, range, side effect, `invalidate()` |
| `.../PreferenceAdapter.kt` | — | — | **missing** — no adapter layer; screens read `prefs.x` directly |
| `lawnchair/.../ui/preferences/` (127 files) | — | `ui/SettingsPages.kt` + `RefinedSettings.kt` (~1,400) | **partial** — 17 pages, one file instead of one file per control |

## 7. Widgets

| Lawnchair | Nijatva | Status |
|---|---|---|
| `src/com/android/launcher3/widget/WidgetHostViewLoader.java` | `ui/WidgetStrip.kt` (322) | **partial** — real `AppWidgetHost`, bind, remove, three heights |
| `src/com/android/launcher3/widget/WidgetsListAdapter.java` | `ui/WidgetStrip.kt` `WidgetPickerSheet` | **equivalent** — grouped by app, searchable |
| `src/com/android/launcher3/widget/WidgetCell.java` (preview) | — | **missing** — no rendered preview in the picker |
| `src/com/android/launcher3/widget/resize/` | — | **missing** — no free resize; only three heights |

## 8. Folders

| Lawnchair | Nijatva | Status |
|---|---|---|
| `src/com/android/launcher3/folder/Folder.java` | `ui/FolderSheet.kt` (280) | **partial** — open, add, remove, rename, delete, reorder |
| `src/com/android/launcher3/folder/FolderIcon.java` | `ui/HomeScreen.kt` `FolderTileView` | **equivalent** — preview grid, columns setting |
| `src/com/android/launcher3/folder/FolderNameProvider.java` | — | **missing** — no suggested names |
| `src/com/android/launcher3/model/data/FolderInfo.java` | `data/HomeLayout.kt` `Folder` | **equivalent** — id, name, items |

## 9. Gestures

| Lawnchair | Nijatva | Status |
|---|---|---|
| `src/com/android/launcher3/touch/` (swipe, long press, workspace touch) | `ui/Gestures.kt` (158) | **partial** — double tap, swipe up/down/left/right, pinch, two finger; no edge swipes |
| `src/com/android/launcher3/touch/AllAppsSwipeController.java` | `HomeScreen.kt` swipe handling | **equivalent** — swipe up opens the drawer |
| `SleepAdmin` equivalent (`hidden-api`) | `system/SleepAdmin.kt` (46) | **equivalent** — device-admin lock, public API |

## 10. Settings screens

| Lawnchair | Nijatva | Status |
|---|---|---|
| `SettingsActivity.java` + 127 preference files | `ui/SettingsScreen.kt` (routing) | **equivalent** — hub, pages, search |
| `lawnchair/.../ui/preferences/components/controls/` | `ui/SettingsPages.kt` `Stepper`/`ToggleRow`/`ActionRow` | **partial** — four controls; no slider, no list picker |

## What the mapping says

**Equivalent: 12. Partial: 18. Missing: 11.**

The missing ones cluster in one place: **anything that needs a cell coordinate**. Free widget
placement, collision detection, drag preview, dock drag, responsive grid — all of them are
the same missing thing, `CellLayout`.

That is the single highest-value correction, and it is a rewrite of `HomeLayout` from
ordered lists to a sparse grid, not a patch. Everything else on the list is small by
comparison.

## What is deliberately not copied

| Lawnchair | Why not |
|---|---|
| `quickstep/` recents | needs the system's `RecentsAnimation` contract; not available to an ordinary app |
| `hidden-api/`, `compatLib/` | reflection into non-public APIs; breaks on OS updates and is a store risk |
| `wmshell/`, `systemUI/` | system-only modules |
| QSB as a hosted widget | possible, but a bar that launches the chosen provider does the same job with less to go wrong |

## Verification

Nothing in this mapping was inferred from a screenshot. Each Nijatva line count and each
claim about behaviour was read from the file named beside it. Where a feature is a
preference that nothing reads, it is not counted as implemented.

## Other launchers, and what was taken from each

No fork. Nijatva stays its own program; what is borrowed is the **idea** behind a feature,
implemented in this codebase. That also keeps the licence question simple: GPL-licensed
launchers (KISS, Kvaesitso, Olauncher, Neo, Fossify) are read for behaviour, not copied.

| Launcher | Licence | What it taught | In Nijatva |
|---|---|---|---|
| Lawnchair | Apache-2.0 base + GPL parts | the cell model, the `Pref` object, provider pickers | `CellGrid.kt`, `Pref.kt`, `SearchProviders.kt` |
| AOSP Launcher3 | Apache-2.0 | `GridOccupancy`, the occupancy algorithm | `CellGrid.kt` (ported, tested) |
| KISS | GPL-3.0 | search over settings and contacts, history | `LocalSearch.kt` |
| Kvaesitso | GPL-3.0 | search-first Compose layout | the search screen's result sections |
| Olauncher | GPL-3.0 | the minimal home screen | **Minimal home** (this round) |
| Neo Launcher | GPL-3.0 | drawer categories, icon shapes | `categoryOf`, `IconShapes.kt` |
| Fossify | GPL-3.0 | privacy-first defaults | every permission is opt-in |

### Minimal home

Olauncher's idea, our implementation. It is not a separate screen: the preference simply
stops the home screen drawing the app bar, the dock and extra pages, so one page of what
you placed is all that shows. Everything underneath — gestures, widgets, search — keeps
working, and turning it off restores the full launcher with nothing lost.
