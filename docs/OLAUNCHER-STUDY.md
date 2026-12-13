# Olauncher — how it is built

Read from `github.com/tanujnotes/Olauncher` at commit `480d897`. Every claim below is from
the source, not the README.

## Shape

| | |
|---|---|
| Kotlin files | 33 |
| Lines | 6,200 |
| Largest file | `ui/HomeFragment.kt` — 726 |
| UI toolkit | **Android Views + Fragments + ViewModel + LiveData** — not Compose |
| Licence | GPL-3.0 |

The whole launcher is smaller than one of Nijatva's screens. That is the point of it: it does
one thing and stops.

## The idea, in the code

The home screen is **not a grid of icons**. It is a short vertical list of *text*:

```kotlin
val homeAppsNum = prefs.homeAppsNum
if (homeAppsNum == 0) return
binding.homeApp1.visibility = View.VISIBLE
setHomeAppText(binding.homeApp1, prefs.appName1, prefs.appPackage1, ...)
if (homeAppsNum == 1) return
binding.homeApp2.visibility = View.VISIBLE
// ... up to eight slots
```

Eight fixed slots (`homeApp1..8`), each holding a package, an activity and an optional
shortcut id. Nothing else is on the screen: a clock, a date, and those words.

That single decision removes almost everything a normal launcher has to build — no grid, no
cell sizing, no icon loading, no folders, no drag-and-drop, no widgets.

## Files worth reading, and why

| File | Lines | What it does |
|---|---|---|
| `ui/HomeFragment.kt` | 726 | the whole home: clock, the eight slots, swipe gestures |
| `ui/SettingsFragment.kt` | 719 | every setting, as one long preference screen |
| `helper/Utils.kt` | 672 | intents, app lookup, formatting |
| `data/Prefs.kt` | 646 | ~70 preferences, each a `var` over SharedPreferences |
| `MainViewModel.kt` | 535 | app list, usage stats, private space |
| `MainActivity.kt` | 418 | fragments, permission prompts, back handling |

## Three pieces worth taking

### 1. The search matcher — `helper/AppSearchMatcher.kt`

Small, and better than a plain `contains`:

```kotlin
fun appLabelMatches(appLabel: String, query: CharSequence): Boolean {
    if (appLabel.contains(query.trim(), true)) return true
    val normalizedQuery = query.normalizeForSearch()
    return normalizedQuery.isNotEmpty() && appLabel.normalizeForSearch().contains(normalizedQuery, true)
}
```

`normalizeForSearch` strips diacritics (NFD + combining marks) and separators
(`[-_+,.`'\s]`). So **"cafe" finds "Café"** and **"googlemaps" finds "Google Maps"**. It has
its own unit test file, which is more than most of its code has.

Nijatva's `SearchRanking` does prefix and substring matching but not this normalisation.

### 2. Usage-based ordering — `helper/usageStats/`

`UsageStatsManager` queried for a day, folded into `SimpleUsageStat(day, timeUsed, package)`,
then used for the app list order and for screen time. The event-log variant
(`EventLogWrapper`, 400 lines) reconstructs foreground sessions properly, with a
`UnmatchedCloseEventGuardian` for the events that arrive out of order.

That is the honest way to know what a person actually uses — and it needs the
`PACKAGE_USAGE_STATS` permission, which is a settings toggle, not a runtime prompt.

### 3. Screen time on the home screen

Same data, shown as one line. A launcher feature that no other launcher here has, and it
costs one `TextView`.

## Two hacks to know about, not to copy

**`helper/FakeHomeActivity.kt`** — an empty activity used as a decoy so the system keeps the
real launcher registered. Fragile: OEM task cleaners and some Android versions defeat it.

**`helper/MyAccessibilityService.kt`** — an accessibility service used for exactly one thing:

```kotlin
performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
```

A whole accessibility service, and the permission prompt that comes with it, to turn the
screen off. Nijatva does the same thing with a device-admin receiver (`system/SleepAdmin.kt`),
which is narrower and does not read the screen.

## What Nijatva already has that this does not

| | Olauncher | Nijatva |
|---|---|---|
| Home screen | 8 text slots | pages, grid, folders, widgets |
| Drawer | one alphabetical list | grid/list, categories, profiles |
| Search | app names only | apps, settings, contacts, files, hub |
| Widgets | none | `AppWidgetHost`, sizes |
| Profiles | private space only | personal/work/nijatva tabs |
| Compose | no | yes |

## What is worth taking

1. **The search normalisation** — twenty lines, makes search feel better immediately.
2. **The screen-time line** — a real feature, one `TextView`, `UsageStatsManager`.
3. **Usage-based ordering for "Frequently used"** — better than Nijatva's launch counter,
   which only knows what *this* launcher started.

## What is not

- The 8-slot text home. It is the whole design of a different product.
- The accessibility service, for a job a device-admin receiver already does.
- The fake home activity.
