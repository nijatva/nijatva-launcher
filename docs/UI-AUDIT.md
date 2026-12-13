# UI/UX audit — the reported issues

Written against the source, with each screenshot checked against the file that causes it.
Fixed items say what changed; the rest say why they are still open.

## A. Issues found, with root causes

### 1. Purple pills everywhere (screenshots 224569, 224571, 224577)

**Root cause:** `Theme.kt` set `primary`, `secondary`, `surface` and the rest, but never
`primaryContainer`. Every selected chip, tab and pill in the app uses
`MaterialTheme.colorScheme.primaryContainer`, so all of them fell back to Material's default
container colour, which is purple.

**Fixed.** `primaryContainer` and `onPrimaryContainer` are now built from the accent, at 22%
alpha, in both the dark and the light scheme. One change corrects the drawer tabs, the
Settings/Style pills and every other selected control, and it follows the accent palette when
the user changes it.

### 2. Home screen full of every app, work profile included (224566)

**Root cause:** `HomeScreen.kt`:

```kotlin
val showEverything = forceAllApps || (state.prefs.layout.allKeys().isEmpty() && pageIndex == 0)
val fallback = if (showEverything) state.visibleApps() else emptyList()
```

Two things fed it: "Home screen only" mode set `forceAllApps`, and an empty layout made page
one show **every** app. `visibleApps()` includes the work profile, which is why Arattai,
ChatGPT, Claude and Camera each appeared twice with a briefcase badge.

**Fixed.** A fresh home now starts from `LauncherState.firstHomeApps()`: the dialer, contacts,
messages, browser, camera, gallery and Settings where they exist, then the first few other
**personal** apps, up to eight. Work apps are excluded by `!it.isWork`. `forceAllApps` no
longer overrides an empty layout.

### 3. The same Nijatva row in Personal and Work (224569, 224571)

**Root cause:** the condition was `filter != FILTER_NIJATVA`, which is true for both of the
other tabs.

**Fixed:** the row shows only in Personal. The Nijatva tab is the full list; a second copy in
Work was the same thing twice.

### 4. Raw package names in the widget picker (224568)

**Root cause:** the label came from `PackageManager.getApplicationLabel`. That manager only
sees the launcher's own profile, so a provider installed in the work profile throws, and the
fallback was the package name — `com.snapchat.android`.

**Fixed:** `helper/WidgetLabels.kt` asks `PackageManager` first, then `LauncherApps` across
every profile, and only then builds a readable name from the package
(`com.prollery.flashlightwidget` → `Flashlightwidget`). A raw `com.x.y` can no longer reach
the screen.

### 5. "Make this your home screen" banner stays after being set (224566, 224577)

**Root cause:** `isDefaultHome()` compared `resolveActivity(CATEGORY_HOME)` to our package.
On API 29+ that can return the system resolver rather than the chosen launcher.

**Fixed:** the role manager is asked first (`RoleManager.isRoleHeld(ROLE_HOME)`), with the
intent resolution as the fallback for older versions. `onResume` already bumps the epoch that
invalidates the check, so the banner now reflects the system the moment the app comes back.

### 6. Duplicate "Add a widget" (224577)

**Root cause:** the hub had a widget row, and the home long-press menu has the same action.

**Fixed:** the hub row is now **At a Glance**, which had no entry at all.

### 7. Settings bottom content clipped (224578)

**Root cause:** `SettingsPage` put a `Spacer(24.dp)` **after** the scrolling column. A spacer
outside a scroll container adds no scrollable space, so the last controls sat under the
gesture bar.

**Fixed:** the gap moved inside the scroll (`padding(bottom = 48.dp)`) and
`navigationBarsPadding()` was added.

### 8. Search engine chips usable with web search off (224587)

**Fixed:** the chips are dimmed to 45% and disabled when `webSearch` is off. The saved choice
is kept.

## B. Files modified

```
ui/Theme.kt                     primaryContainer, secondaryContainer
ui/HomeScreen.kt                curated first home
ui/AppDrawer.kt                 Nijatva row only in Personal
ui/SettingsScreen.kt            widget row -> At a Glance
ui/SettingsPages.kt             bottom padding, engine chips
ui/WidgetStrip.kt               label lookup
data/AppRepository.kt           RoleManager
data/LauncherState.kt           firstHomeApps()
helper/WidgetLabels.kt          new
```

## C. Still open, and why

| Reported | Status | Why |
|---|---|---|
| Work tab showing personal apps (224571) | **needs a device check** | The filtering is by `UserHandle` already (`AppEntry.isWork`), and the screenshot shows work badges on every row — the rows look correct. The Nijatva row was the odd one out and is fixed. If personal apps still appear, it is a different cause and needs a log. |
| Gesture picker (224589) | **already exists** | `Gestures.kt` has seven actions and a per-gesture picker. The screenshot was not supplied. |
| Onboarding grid choice | open | `OnboardingScreen` has no grid step. |
| Dock duplicate controls (224583) | **fixed** | three controls wrote `dockCount`: a stepper at the top of the page, another in the middle, and a slider by the preview. Two removed; the slider next to the live preview is the one that stays. |
| Home screen layout modes out of sync (224580) | **fixed** | there was one flag but two controls for it on the same screen — a switch and the mode cards. Both read `separateDrawer`, so they could not disagree in value, but showing the same setting twice is what made them look out of step. The switch is gone; the cards stay. |
| Folder preview colours (224584) | open | |

## D. Testing

- `tools/check-sources.py` — clean, nine checks.
- `CellGridTest` — 11 passing. `HomeLayoutTest` — 27 passing.
- The fixes above are compile-verified and, where the logic is pure Kotlin, unit-tested.
  **None of them has been run on a device.** That limitation has not changed and is the
  reason the "needs a device check" rows above are marked that way rather than fixed.
