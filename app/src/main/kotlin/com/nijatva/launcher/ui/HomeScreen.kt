package com.nijatva.launcher.ui

import android.appwidget.AppWidgetHost
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.AppEntry
import com.nijatva.launcher.data.HomeItem
import com.nijatva.launcher.data.LauncherState

/** How far a swipe has to travel before it counts, so a wobble is not a gesture. */
private const val SWIPE_THRESHOLD = 120f

/** One square on a page: an app, or a folder holding several. */
private sealed class Tile {
    abstract val slot: Int

    data class AppTile(val entry: AppEntry, override val slot: Int) : Tile()

    data class FolderTile(
        val id: String,
        val name: String,
        val preview: List<AppEntry>,
        val count: Int,
        override val slot: Int,
    ) : Tile()
}

/**
 * The home screen: clock, search, widgets, the pages you built, and the dock.
 *
 * Swipe up opens the drawer and swipe down opens search. Both also have a tap target,
 * because a gesture that only exists as a gesture is a gesture half the users never find.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: LauncherState,
    widgetHost: AppWidgetHost,
    isDefaultHome: Boolean,
    onOpenHomeSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val context = LocalContext.current
    val pageCount = state.prefs.layout.pages.size
    val pagerState = rememberPagerState(pageCount = { state.prefs.layout.pages.size })
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var drag by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        if (drag <= -SWIPE_THRESHOLD) onOpenDrawer()
                        if (drag >= SWIPE_THRESHOLD) onOpenSearch()
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { _, amount -> drag += amount }
            }
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ClockHeader(modifier = Modifier.weight(1f))
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SearchBarButton(onClick = onOpenSearch)

        if (!isDefaultHome) {
            Spacer(modifier = Modifier.height(12.dp))
            DefaultHomeBanner(onClick = onOpenHomeSettings)
        }

        if (state.widgets.ids.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            WidgetStrip(host = widgetHost, ids = state.widgets.ids)
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            key = { page -> page },
        ) { page ->
            HomePage(
                state = state,
                pageIndex = page,
                columns = state.prefs.columns,
                onOpenApp = { openApp(context, state, it) },
                onOpenFolder = { openFolderId = it },
                onLongPressApp = { actionTarget = it },
                onMoveSlot = { from, to ->
                    val layout = state.prefs.layout
                    state.prefs.updateLayout(layout.withItemMoved(page, from, page, to))
                },
            )
        }

        PageDots(
            count = pageCount,
            current = pagerState.currentPage,
            onAddPage = { state.prefs.updateLayout(state.prefs.layout.withPageAdded()) },
        )
        AllAppsBar(count = state.visibleApps().size, onClick = onOpenDrawer)
        Dock(
            state = state,
            onOpen = { openApp(context, state, it) },
            onLongClick = { actionTarget = it },
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    val target = actionTarget
    if (target != null) {
        AppActionsSheet(
            app = target,
            state = state,
            onOpen = { openApp(context, state, target) },
            onDismiss = { actionTarget = null },
        )
    }

    val folderId = openFolderId
    if (folderId != null) {
        FolderSheet(
            state = state,
            folderId = folderId,
            onDismiss = { openFolderId = null },
            onOpenApp = { entry ->
                openFolderId = null
                openApp(context, state, entry)
            },
        )
    }
}

/** One page of the home screen: a grid that can be rearranged by holding an icon. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomePage(
    state: LauncherState,
    pageIndex: Int,
    columns: Int,
    onOpenApp: (AppEntry) -> Unit,
    onOpenFolder: (String) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onMoveSlot: (from: Int, to: Int) -> Unit,
) {
    // A fresh install has an empty layout: page one shows everything, so the home screen
    // is never blank. The moment the user adds one app, that fallback disappears.
    val showEverything = state.prefs.layout.allKeys().isEmpty() && pageIndex == 0
    val fallback = if (showEverything) state.visibleApps() else emptyList()
    val slots = if (showEverything) emptyList() else state.pageSlots(pageIndex)

    val tiles: List<Tile> = if (showEverything) {
        fallback.map { Tile.AppTile(it, -1) }
    } else {
        slots.mapNotNull { (slot, item) ->
            when (item) {
                is HomeItem.App -> state.find(item.key)?.let { Tile.AppTile(it, slot) }
                is HomeItem.FolderRef -> {
                    val folder = state.folder(item.id)
                    val inside = state.folderApps(item.id)
                    if (folder == null || inside.isEmpty()) {
                        null
                    } else {
                        Tile.FolderTile(item.id, folder.name, inside.take(4), inside.size, slot)
                    }
                }
            }
        }
    }

    val gridState = rememberLazyGridState()
    val latestTiles = rememberUpdatedState(tiles)
    var dragSlot by remember { mutableIntStateOf(-1) }
    var dragMoved by remember { mutableStateOf(false) }
    var pointer by remember { mutableStateOf(Offset.Zero) }

    if (tiles.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(
                    if (state.loaded) R.string.page_empty else R.string.launcher_loading,
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
        return
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(columns),
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(pageIndex) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        pointer = offset
                        dragMoved = false
                        val index = tileIndexAt(gridState, offset)
                        dragSlot = latestTiles.value.getOrNull(index)?.slot ?: -1
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        pointer += amount
                        dragMoved = true
                        if (dragSlot >= 0) {
                            val target = tileIndexAt(gridState, pointer)
                            val tile = latestTiles.value.getOrNull(target)
                            if (tile != null && tile.slot >= 0 && tile.slot != dragSlot) {
                                onMoveSlot(dragSlot, tile.slot)
                                dragSlot = tile.slot
                            }
                        }
                    },
                    onDragEnd = {
                        val index = latestTiles.value.indexOfFirst { it.slot == dragSlot }
                        val tile = latestTiles.value.getOrNull(index)
                        if (!dragMoved) {
                            when (tile) {
                                is Tile.AppTile -> onLongPressApp(tile.entry)
                                is Tile.FolderTile -> onOpenFolder(tile.id)
                                null -> Unit
                            }
                        }
                        dragSlot = -1
                    },
                    onDragCancel = { dragSlot = -1 },
                )
            },
        contentPadding = PaddingValues(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items = tiles, key = { tile -> tileKey(tile) }) { tile ->
            when (tile) {
                is Tile.AppTile -> AppTile(
                    entry = tile.entry,
                    onClick = { onOpenApp(tile.entry) },
                    onLongClick = { onLongPressApp(tile.entry) },
                )

                is Tile.FolderTile -> FolderTileView(
                    tile = tile,
                    onClick = { onOpenFolder(tile.id) },
                    onLongClick = { onOpenFolder(tile.id) },
                )
            }
        }
    }
}

private fun tileKey(tile: Tile): String = when (tile) {
    is Tile.AppTile -> "app:${tile.entry.key}"
    is Tile.FolderTile -> "folder:${tile.id}"
}

/** Which tile sits under a point in the grid, or -1. */
private fun tileIndexAt(gridState: LazyGridState, position: Offset): Int {
    for (item in gridState.layoutInfo.visibleItemsInfo) {
        val left = item.offset.x.toFloat()
        val top = item.offset.y.toFloat()
        if (position.x >= left && position.x <= left + item.size.width &&
            position.y >= top && position.y <= top + item.size.height
        ) {
            return item.index
        }
    }
    return -1
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTileView(tile: Tile.FolderTile, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                tile.preview.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (entry in row) AppIcon(entry = entry, size = 20.dp)
                    }
                }
            }
        }
        Text(
            text = tile.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PageDots(count: Int, current: Int, onAddPage: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until count) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(if (index == current) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (index == current) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    ),
            )
        }
        IconButton(onClick = onAddPage, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.page_add),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The search field on the home screen is a door, not a field: tapping it opens search. */
@Composable
private fun SearchBarButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(26.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.launcher_search_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AllAppsBar(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.KeyboardArrowUp,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.launcher_all_apps, count),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun DefaultHomeBanner(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.launcher_set_home),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.launcher_set_home_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onClick) {
                Text(text = stringResource(R.string.launcher_choose_home))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Dock(
    state: LauncherState,
    onOpen: (AppEntry) -> Unit,
    onLongClick: (AppEntry) -> Unit,
) {
    val docked = state.dockApps()
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        if (docked.isEmpty()) {
            Text(
                text = stringResource(R.string.launcher_dock_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                docked.forEach { entry ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = { onOpen(entry) },
                                onLongClick = { onLongClick(entry) },
                            )
                            .padding(6.dp),
                    ) {
                        AppIcon(entry = entry, size = 44.dp)
                    }
                }
            }
        }
    }
}
