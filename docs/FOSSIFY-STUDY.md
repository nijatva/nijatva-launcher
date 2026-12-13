# Fossify Launcher — how it is built

Read from `github.com/FossifyOrg/Launcher` at commit `5d61375`. Every claim is from the
source.

## Shape

| | |
|---|---|
| Kotlin files | 42 |
| Lines | 6,750 |
| **`views/HomeScreenGrid.kt`** | **2,473 — one custom View does the whole grid** |
| `activities/MainActivity.kt` | 1,372 |
| UI toolkit | Android Views, a hand-drawn grid on a `Canvas` |
| Storage | **Room database**, not preferences |
| Licence | GPL-3.0 |

One file is a third of the project. That is the honest cost of a real cell grid: drag,
drop, resize, folders, dock, widgets and page scrolling all live in `HomeScreenGrid`.

## The model — this is the part worth studying

```kotlin
@Entity(tableName = "home_screen_grid_items")
data class HomeScreenGridItem(
    @PrimaryKey(autoGenerate = true) var id: Long?,
    var left: Int, var top: Int, var right: Int, var bottom: Int,
    var page: Int,
    var packageName: String, var activityName: String, var title: String,
    var type: Int,
    var widgetId: Int,
    var shortcutId: String,
    var icon: Bitmap? = null,
    var docked: Boolean = false,
    var parentId: Long? = null,
)
```

Four integers are the whole layout: **a rectangle**. An icon is 1×1, a widget is n×m, a
folder is an item with children. Nothing else is needed.

Three decisions in this one class:

**1. The dock is the last row of the same grid.** There is no separate hotseat container:

```kotlin
docked = yIndex == rowCount - 1
fun getDockAdjustedTop(rowCount: Int) = if (!docked) top else rowCount - 1
```

The dock is `rowCount - 1`, and items marked `docked` ignore their own `top`. One flag
removes an entire subsystem.

**2. A folder is `parentId`.** Not a separate table, not a nested structure — the folder is
a row, and its contents are rows pointing at it:

```kotlin
@Query("SELECT * FROM home_screen_grid_items WHERE parent_id = :folderId")
fun getFolderItems(folderId: Long): List<HomeScreenGridItem>
```

**3. Widget identity survives restarts** because `widgetId` is a column and the host's ids
are stored, not regenerated.

## The drop algorithm — `moveItem()`

This is the function every grid launcher needs, and it is 70 lines:

```kotlin
// 1. The nearest cell to where the finger is, by Manhattan distance.
val center = gridCenters.minBy {
    abs(it.x - draggedItemCurrentCoords.first + sideMargins.left) +
    abs(it.y - draggedItemCurrentCoords.second + sideMargins.top)
}

// 2. Is that cell taken? Walk every visible item's rectangle.
gridItems.filterVisibleOnCurrentPageOnly().forEach { item ->
    for (xCell in item.left..item.right) {
        for (yCell in item.getDockAdjustedTop(rowCount)..item.getDockAdjustedBottom(rowCount)) {
            if (wantedCell == Pair(xCell, yCell)) isDroppingPositionValid = false
        }
    }
}

// 3. Invalid drop does nothing at all. The item stays where it was.
if (isDroppingPositionValid) { /* write left/top/page/docked */ }

// 4. A page that just became empty is deleted.
if (page != oldPage && oldPage != 0 && gridItems.none { it.page == oldPage && it.parentId == null }) {
    deletePage(oldPage)
}
```

Note what it does **not** do: no swap, no push-aside, no folder creation. A drop on an
occupied cell is simply refused. Nijatva currently swaps; both are defensible, and refusing
is the safer of the two because nothing moves unless the user aimed at empty space.

## The one destructive case, and it is deliberate

```kotlin
fun resizeGrid(newRowCount: Int, newColumnCount: Int) {
    ...
    gridItems.filter { it.type == ITEM_TYPE_WIDGET }.forEach {
        appWidgetHost.deleteAppWidgetId(it.widgetId)
    }
}
```

Changing the grid **deletes every widget**. Icons are kept (they are 1×1 and always fit);
widgets are removed because a 3×2 widget has no defined place on a 2×5 grid. Fossify chose
removal over silently overlapping. That is the same problem I wrongly attributed to Nijatva
in the first audit — here it is real, and handled by being explicit.

## Other files worth knowing

| File | What it does |
|---|---|
| `views/MyAppWidgetResizeFrame.kt` (368) | real resize handles around a widget: eight drag targets, live preview |
| `views/MyAppWidgetHostView.kt` | the host view, with long-press and resize wiring |
| `helpers/IconCache.kt` | icon cache keyed by package/activity |
| `databases/AppsDatabase.kt` | Room, three DAOs: grid items, hidden icons, app launchers |
| `activities/HiddenIconsActivity.kt` | hide apps as a first-class screen |
| `extensions/WallpaperColors.kt` | pulls colours from the wallpaper for theming |
| `fragments/AllAppsFragment.kt` | the drawer, alphabetical with a section index |

## What Nijatva should take

**1. The rectangle model.** `Placed(key, cellX, cellY, spanX, spanY)` in `CellGrid.kt` is
already this. What is missing is storing it: `HomeLayout` keeps ordered lists.

**2. The dock as the last row.** Nijatva has a separate dock list and a separate `dockCount`.
Marking the bottom row `docked` would merge them and delete a subsystem.

**3. Refusing an invalid drop.** Nijatva swaps. Refusing is what this reference does, and it
cannot surprise anyone.

**4. `parentId` for folders.** Nijatva keeps folders in a `Map<String, Folder>` beside the
pages. One column would replace it.

## What not to take

- The 2,473-line custom View. It exists because Fossify draws everything itself; Compose
  gives us the same result with `LazyVerticalGrid` and `offset`.
- Deleting widgets on a grid change. If we ever store widget rectangles, a widget can be
  clamped to the new bounds instead of destroyed.
- Room, for a launcher with 85 preferences. The JSON layout is easier to back up, and backup
  is a feature we already ship.

## The comparison in one table

| | Fossify | Nijatva |
|---|---|---|
| Grid model | rectangle per item, in a DB | ordered list per page |
| Dock | last row, `docked` flag | separate list |
| Folders | `parentId` | `Map<String, Folder>` |
| Drag | nearest cell, refuse if taken | swap |
| Widgets | free placement + resize handles | strip, three heights |
| Storage | Room | JSON in preferences |
| Lines | 6,750 | ~12,600 |
