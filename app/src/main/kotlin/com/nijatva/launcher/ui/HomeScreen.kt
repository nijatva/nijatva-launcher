package com.nijatva.launcher.ui

import android.appwidget.AppWidgetHost
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.AppEntry
import com.nijatva.launcher.data.HomeItem
import com.nijatva.launcher.data.LauncherPrefs
import com.nijatva.launcher.notifications.BadgeStore
import com.nijatva.launcher.data.LauncherState
import kotlin.math.abs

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
 * With a separate drawer the pages hold what you put there; without one, page one holds
 * every app and the drawer is never shown.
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
    androidx.compose.runtime.CompositionLocalProvider(
        LocalIconShape provides state.prefs.iconShape,
        LocalIconRadius provides state.prefs.iconRadius,
    ) {
    val separate = state.prefs.separateDrawer
    val pageCount = if (separate) state.prefs.layout.pages.size else 1
    val realPages = when {
        state.prefs.minimalMode -> 1
        state.prefs.separateDrawer -> state.prefs.layout.pages.size.coerceAtLeast(1)
        else -> 1
    }
    val infinite = state.prefs.infiniteScroll && realPages > 1
    val pagerState = rememberPagerState(
        initialPage = state.homePage.coerceIn(0, realPages - 1).let { saved ->
            if (infinite) Int.MAX_VALUE / 2 - (Int.MAX_VALUE / 2) % realPages + saved else saved
        },
        pageCount = { if (infinite) Int.MAX_VALUE else realPages },
    )
    androidx.compose.runtime.LaunchedEffect(pagerState, realPages) {
        androidx.compose.runtime.snapshotFlow { pagerState.currentPage }
            .collect { state.homePage = it % realPages }
    }

    var showHomeMenu by remember { mutableStateOf(false) }
    var showQuickPanel by remember { mutableStateOf(false) }
    var widgetSizing by remember { mutableStateOf<Int?>(null) }
    var showWidgets by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }
    var actionSource by remember { mutableStateOf(AppSource.HOME) }
    var folderMenuId by remember { mutableStateOf<String?>(null) }
    var openFolderId by remember { mutableStateOf<String?>(null) }
    var drag by remember { mutableFloatStateOf(0f) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var editMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var movingToPage by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(
                state.prefs.swipeLeftAction,
                state.prefs.swipeRightAction,
                state.prefs.pinchInAction,
                state.prefs.pinchOutAction,
                separate,
            ) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom > 1.25f) {
                        runGesture(context, state, state.prefs.pinchOutAction, onOpenSearch, { if (separate) onOpenDrawer() }, { showQuickPanel = true })
                    } else if (zoom < 0.8f) {
                        runGesture(context, state, state.prefs.pinchInAction, onOpenSearch, { if (separate) onOpenDrawer() }, { showQuickPanel = true })
                    }
                }
            }
            .pointerInput(state.prefs.swipeLeftAction, state.prefs.swipeRightAction, separate) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onDragEnd = {
                        val action = if (dragX <= -SWIPE_THRESHOLD) {
                            state.prefs.swipeLeftAction
                        } else if (dragX >= SWIPE_THRESHOLD) {
                            state.prefs.swipeRightAction
                        } else {
                            LauncherPrefs.ACTION_NOTHING
                        }
                        runGesture(context, state, action, onOpenSearch, { if (separate) onOpenDrawer() }, { showQuickPanel = true })
                        dragX = 0f
                    },
                    onDragCancel = { dragX = 0f },
                ) { _, amount -> dragX += amount }
            }
            .pointerInput(state.prefs.swipeUpAction, state.prefs.swipeDownAction, separate) {
                detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        val action = if (drag <= -SWIPE_THRESHOLD) {
                            state.prefs.swipeUpAction
                        } else if (drag >= SWIPE_THRESHOLD) {
                            state.prefs.swipeDownAction
                        } else {
                            LauncherPrefs.ACTION_NOTHING
                        }
                        runGesture(context, state, action, onOpenSearch, { if (separate) onOpenDrawer() }, { showQuickPanel = true })
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { _, amount -> drag += amount }
            }
            .pointerInput(state.prefs.twoFingerUp, state.prefs.twoFingerDown) {
                awaitEachGesture {
                    // Wait for a second finger before deciding anything, so one finger still
                    // scrolls pages exactly as before.
                    var pointers = 0
                    var travel = 0f
                    var twoFinger = false
                    while (true) {
                        val event = awaitPointerEvent()
                        pointers = event.changes.count { it.pressed }
                        if (pointers >= 2) twoFinger = true
                        if (twoFinger) {
                            travel += event.changes.firstOrNull()?.positionChange()?.y ?: 0f
                        }
                        if (event.changes.all { !it.pressed }) break
                    }
                    if (twoFinger && abs(travel) > SWIPE_THRESHOLD) {
                        val action = if (travel < 0) {
                            state.prefs.twoFingerUp
                        } else {
                            state.prefs.twoFingerDown
                        }
                        runGesture(context, state, action, onOpenSearch, { if (separate) onOpenDrawer() }, { showQuickPanel = true })
                    }
                }
            }
            .pointerInput(state.prefs.doubleTapAction) {
                detectTapGestures(
                    onLongPress = { showHomeMenu = true },
                    onDoubleTap = {
                        runGesture(context, state, state.prefs.doubleTapAction, onOpenSearch, { if (separate) onOpenDrawer() }, { showQuickPanel = true })
                    },
                )
            }
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        if (!state.prefs.glanceCard) {
            GlanceHeader(showBattery = state.prefs.showGlance)
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (separate) {
            PageDots(
                count = realPages,
                current = if (infinite) pagerState.currentPage % realPages else pagerState.currentPage,
                showDots = state.prefs.showPageIndicator,
                asLines = state.prefs.linePagination,
                locked = state.prefs.lockLayout,
                editMode = editMode,
                onEditToggle = {
                    editMode = !editMode
                    selected = emptySet()
                },
                onAddPage = { state.prefs.updateLayout(state.prefs.layout.withPageAdded()) },
            )
        }
        if (state.prefs.glanceCard) {
            GlanceCard(
                modifier = Modifier.padding(bottom = 10.dp),
                showDate = state.prefs.glanceDate,
                showTime = state.prefs.glanceTime,
            )
        }
        val searchBar: @Composable () -> Unit = {
            SearchBarButton(
                onClick = {
                    // A tap opens the chosen provider, the way the reference does. The
                    // launcher's own search is what runs when the provider is "App search"
                    // or when nothing on the phone can answer it.
                    val provider = com.nijatva.launcher.data.SearchProviders.byId(
                        state.prefs.searchProvider,
                    )
                    val opened = com.nijatva.launcher.data.SearchProviders
                        .openIntent(context, provider)
                        ?.let { intent -> runCatching { context.startActivity(intent) }.isSuccess }
                        ?: false
                    if (!opened) onOpenSearch()
                },
                radius = state.prefs.searchBarRadius,
                opacity = if (state.prefs.frosted) {
                    minOf(state.prefs.searchBarOpacity, 60)
                } else {
                    state.prefs.searchBarOpacity
                },
                frosted = state.prefs.frosted,
                onVoice = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VOICE_COMMAND)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
                onCamera = {
                    // Lens, in the order that works on the most phones: the Google app's own
                    // activity, then the lens:// scheme, then the web page.
                    val opened = runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("google://lens"),
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }.isSuccess
                    if (!opened) {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://lens.google.com/"),
                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                },
            )
        }
        if (!state.prefs.searchAtBottom) {
            searchBar()
            Spacer(modifier = Modifier.height(10.dp))
        }
        if (state.prefs.showSuggestions) {
            val picks = state.suggestions(5)
            if (picks.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    for (entry in picks) {
                        AppTile(
                            entry = entry,
                            onClick = { openApp(context, state, entry) },
                            onLongClick = { },
                            showLabel = state.prefs.showLabels,
                            iconSize = 44.dp,
                            labelScale = state.prefs.labelSize,
                            badge = if (state.prefs.badgesEnabled) {
                                BadgeStore.countFor(entry.packageName)
                            } else {
                                0
                            },
                        )
                    }
                }
            }
        }

        if (!isDefaultHome) {
            Spacer(modifier = Modifier.height(12.dp))
            DefaultHomeBanner(onClick = onOpenHomeSettings)
        }

        if (state.widgets.ids.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            WidgetStrip(
                host = widgetHost,
                ids = state.widgets.ids,
                cornerRadius = state.prefs.widgetRadius,
                heights = state.widgets.heights,
                onLongPress = { id -> widgetSizing = id },
            )
        }

        val pageContent: @Composable (Int) -> Unit = { page ->
            HomePage(
                state = state,
                onEmptyLongPress = { showHomeMenu = true },
                pageIndex = page,
                columns = state.prefs.columns,
                rows = state.prefs.rows,
                showLabels = state.prefs.showLabels,
                enlargedFolders = state.prefs.enlargedFolders,
                iconScale = state.prefs.iconSize,
                labelScale = state.prefs.labelSize,
                locked = state.prefs.lockLayout,
                forceAllApps = !separate,
                editMode = editMode,
                selected = selected,
                onOpenApp = { openApp(context, state, it) },
                onOpenFolder = { openFolderId = it },
                onFolderMenu = { folderMenuId = it },
                onLongPressApp = {
                    actionSource = AppSource.HOME
                    actionTarget = it
                },
                onToggleSelect = { key ->
                    selected = if (key in selected) selected - key else selected + key
                },
                onMoveSlot = { from, to ->
                    // The rule Launcher3 and Fossify follow: a drop onto an occupied cell
                    // moves nothing. An exchange only happens on an empty slot.
                    val layout = state.prefs.layout
                    state.prefs.updateLayout(
                        layout.withItemDroppedOnCell(
                            fromPage = page,
                            fromIndex = from,
                            toPage = page,
                            toIndex = to,
                            columns = state.prefs.columns,
                            rows = state.prefs.rows,
                        ),
                    )
                },
            )
        }

        if (separate) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                key = { page -> page },
            ) { page ->
                val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pageTransition(
                            offset = offset,
                            type = if (state.prefs.disableAnimations) 0 else state.prefs.transition,
                        ),
                ) {
                    pageContent(if (infinite) page % realPages else page)
                }
            }
            val removed = state.lastRemoved
            if (removed != null) {
                UndoBar(
                    label = stringResource(R.string.undo_removed, removed.label),
                    onUndo = { state.undoRemove() },
                    onDismiss = { state.clearUndo() },
                )
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { pageContent(0) }
        }

        if (editMode) {
            EditBar(
                count = selected.size,
                canMove = pageCount > 1,
                onCreateFolder = {
                    val layout = state.prefs.layout
                    val first = selected.firstOrNull()
                    if (first != null) {
                        state.prefs.updateLayout(
                            layout.withFolderCreated(
                                context.getString(R.string.folder_default),
                                selected.toList(),
                                0,
                            ),
                        )
                    }
                    editMode = false
                    selected = emptySet()
                },
                onMove = { movingToPage = true },
                onHide = {
                    selected.forEach { state.prefs.toggleHidden(it) }
                    editMode = false
                    selected = emptySet()
                },
                onDone = {
                    editMode = false
                    selected = emptySet()
                },
            )
        } else {
            if (state.prefs.showDock && !state.prefs.minimalMode) {
                Dock(
                    state = state,
                    onOpen = { openApp(context, state, it) },
                    onLongClick = {
                        actionSource = AppSource.DOCK
                        actionTarget = it
                    },
                )
            }
        }
        if (!editMode && state.prefs.searchAtBottom) {
            Spacer(modifier = Modifier.height(12.dp))
            searchBar()
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    val target = actionTarget
    if (target != null) {
        AppActionsSheet(
            app = target,
            state = state,
            source = actionSource,
            onOpen = { openApp(context, state, target) },
            onDismiss = { actionTarget = null },
        )
    }

    val menuId = folderMenuId
    if (menuId != null) {
        FolderMenuSheet(
            state = state,
            folderId = menuId,
            onDismiss = { folderMenuId = null },
            onOpenFolder = { openFolderId = menuId },
        )
    }

    val sizing = widgetSizing
    if (sizing != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { widgetSizing = null },
            title = { Text(text = "Widget size") },
            text = {
                Column {
                    for ((level, label) in listOf(1 to "Small", 2 to "Medium", 3 to "Large")) {
                        val selected = state.widgets.heightOf(sizing) == level
                        Text(
                            text = if (selected) "$label ✓" else label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    state.widgets.setHeight(sizing, level)
                                    widgetSizing = null
                                }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    state.widgets.remove(sizing)
                    widgetSizing = null
                }) {
                    Text(text = "Remove")
                }
            },
        )
    }

    if (showQuickPanel) {
        QuickPanelHost(
            state = state,
            onDismiss = { showQuickPanel = false },
            onOpenAppearance = onOpenSettings,
        )
    }

    if (showHomeMenu) {
        HomeMenu(
            onDismiss = { showHomeMenu = false },
            onWallpapers = {
                showHomeMenu = false
                runCatching {
                    context.startActivity(
                        android.content.Intent(android.content.Intent.ACTION_SET_WALLPAPER)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            },
            onWidgets = {
                showHomeMenu = false
                showWidgets = true
            },
            onEditHome = {
                showHomeMenu = false
                if (!state.prefs.lockLayout) editMode = true
            },
            onAppsList = {
                showHomeMenu = false
                onOpenDrawer()
            },
            onHomeSettings = {
                showHomeMenu = false
                onOpenSettings()
            },
        )
    }

    if (showWidgets) {
        WidgetPickerSheet(
            host = widgetHost,
            onDismiss = { showWidgets = false },
            onBound = { id -> state.widgets.add(id) },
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

    if (movingToPage) {
        MoveDialog(
            pageCount = pageCount,
            onDismiss = { movingToPage = false },
            onPick = { page ->
                selected.forEach { key -> state.moveAppToPage(key, page) }
                movingToPage = false
                editMode = false
                selected = emptySet()
            },
        )
    }
    }
}

/** One page of the home screen: a grid that can be rearranged by holding an icon. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomePage(
    state: LauncherState,
    pageIndex: Int,
    columns: Int,
    rows: Int,
    showLabels: Boolean,
    enlargedFolders: Boolean,
    iconScale: Int,
    labelScale: Int,
    locked: Boolean,
    forceAllApps: Boolean,
    editMode: Boolean,
    selected: Set<String>,
    onOpenApp: (AppEntry) -> Unit,
    onOpenFolder: (String) -> Unit,
    onFolderMenu: (String) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onToggleSelect: (String) -> Unit,
    onMoveSlot: (from: Int, to: Int) -> Unit,
    onEmptyLongPress: () -> Unit,
) {
    val prefsPadding = state.prefs.gridPadding

    // A fresh install gets a short curated set, not every installed app: the fallback used
    // to be the whole app list, which is what put 161 tiles — work profile included — on a
    // home screen nobody had set up yet.
    val emptyHome = state.prefs.layout.allKeys().isEmpty() && pageIndex == 0
    val showEverything = forceAllApps && !emptyHome
    val fallback = when {
        showEverything -> state.visibleApps()
        emptyHome -> state.firstHomeApps()
        else -> emptyList()
    }
    val slots = if (showEverything || emptyHome) emptyList() else state.pageSlots(pageIndex)

    val tiles: List<Tile> = if (showEverything || emptyHome) {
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
                        val preview = state.prefs.folderPreview
                        Tile.FolderTile(
                            item.id,
                            folder.name,
                            inside.take(preview * preview),
                            inside.size,
                            slot,
                        )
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val gap = 12.dp
        val cellHeight: Dp = ((maxHeight - gap * (rows - 1)) / rows).coerceAtLeast(64.dp)
        val iconSize = (cellHeight * 0.5f).coerceIn(36.dp, 64.dp)

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pageIndex, editMode, locked) {
                    if (editMode || locked) return@pointerInput
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            pointer = offset
                            dragMoved = false
                            val index = tileIndexAt(gridState, offset)
                            dragSlot = latestTiles.value.getOrNull(index)?.slot ?: -1
                            if (latestTiles.value.getOrNull(index) == null) onEmptyLongPress()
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
            contentPadding = PaddingValues(
                start = prefsPadding.dp, end = prefsPadding.dp, top = 12.dp, bottom = 12.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(gap, Alignment.Bottom),
        ) {
            // At a Glance, full width, on the first page only.
            //
            // Pixel puts it at the top of the home screen and nowhere else. It is a full-width
            // item rather than a header above the grid, so it scrolls with the icons and does not
            // steal a fixed band of the screen on a phone with few apps.
            if (pageIndex == 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    AtAGlance(onClick = { openClock(context) })
                }
            }
            items(
                items = tiles,
                key = { tile -> tileKey(tile) },
                span = { tile ->
                    GridItemSpan(
                        if (tile is Tile.FolderTile && enlargedFolders) minOf(2, columns) else 1,
                    )
                },
            ) { tile ->
                when (tile) {
                    is Tile.AppTile -> TileWithSelection(
                        selected = editMode && tile.entry.key in selected,
                        modifier = Modifier.height(cellHeight),
                    ) {
                        AppTile(
                            entry = tile.entry,
                            showLabel = showLabels,
                            labelScale = labelScale,
                            badge = if (state.prefs.badgesEnabled) BadgeStore.countFor(tile.entry.packageName) else 0,
                            iconSize = 52.dp * (iconScale / 100f),
                            onClick = {
                                if (editMode) onToggleSelect(tile.entry.key) else onOpenApp(tile.entry)
                            },
                            onLongClick = {
                                if (editMode) onToggleSelect(tile.entry.key) else onLongPressApp(tile.entry)
                            },
                        )
                    }

                    is Tile.FolderTile -> if (enlargedFolders) {
                        EnlargedFolderTile(
                            tile = tile,
                            showLabel = showLabels,
                            height = cellHeight,
                            onClick = { onOpenFolder(tile.id) },
                            onOpenApp = onOpenApp,
                            radius = state.prefs.folderRadius,
                            colour = state.prefs.folderColour,
                        )
                    } else {
                        FolderTileView(
                            tile = tile,
                            columns = state.prefs.folderColumns,
                            showLabel = showLabels,
                            modifier = Modifier.height(cellHeight),
                            onClick = { onOpenFolder(tile.id) },
                            onLongClick = { onFolderMenu(tile.id) },
                        )
                    }
                }
            }
        }
    }
}

/** Draws a check badge over a tile while the home screen is in edit mode. */
@Composable
private fun TileWithSelection(
    selected: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        content()
        if (selected) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = stringResource(R.string.edit_selected),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopEnd).size(20.dp).background(
                    MaterialTheme.colorScheme.surface,
                    CircleShape,
                ),
            )
        }
    }
}

/** The bar that offers to put back whatever was just taken off the grid. */
@Composable
private fun UndoBar(label: String, onUndo: () -> Unit, onDismiss: () -> Unit) {
    LaunchedEffect(label) {
        kotlinx.coroutines.delay(5_000L)
        onDismiss()
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = onUndo) {
                Text(text = stringResource(R.string.undo_action))
            }
        }
    }
}

/** A folder drawn as a 2x2 tile whose four icons open their apps directly. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EnlargedFolderTile(
    tile: Tile.FolderTile,
    showLabel: Boolean,
    height: Dp,
    onClick: () -> Unit,
    onOpenApp: (AppEntry) -> Unit,
    radius: Int = 18,
    colour: Int = 0,
) {
    Column(
        modifier = Modifier
            .height(height)
            .clip(RoundedCornerShape(radius.dp))
            .background(
                if (colour == 0) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    androidx.compose.ui.graphics.Color(colour)
                }
            )
            .combinedClickable(onClick = onClick, onLongClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            tile.preview.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (entry in row) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenApp(entry) },
                        ) {
                            AppIcon(entry = entry, size = 26.dp)
                        }
                    }
                }
            }
        }
        if (showLabel) {
            Text(
                text = tile.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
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

/** Page transitions. Offset is -1..1: how far this page is from the one on screen. */
private fun Modifier.pageTransition(offset: Float, type: Int): Modifier {
    val distance = abs(offset).coerceIn(0f, 1f)
    return when (type) {
        1 -> graphicsLayer { alpha = 1f - distance }
        2 -> graphicsLayer {
            val scale = 1f - 0.18f * distance
            scaleX = scale
            scaleY = scale
            alpha = 1f - 0.6f * distance
        }
        3 -> graphicsLayer {
            rotationY = offset * -45f
            cameraDistance = 24f * density
            alpha = 1f - 0.3f * distance
        }
        4 -> graphicsLayer {
            rotationX = offset * 60f
            cameraDistance = 24f * density
            alpha = 1f - 0.3f * distance
        }
        5 -> graphicsLayer {
            rotationX = offset * 18f
            translationY = offset * 90f
            val scale = 1f - 0.1f * distance
            scaleX = scale
            scaleY = scale
        }
        else -> this
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTileView(
    tile: Tile.FolderTile,
    columns: Int,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val icon = when (columns) {
                1 -> 36.dp
                3 -> 13.dp
                else -> 20.dp
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                tile.preview.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (entry in row) AppIcon(entry = entry, size = icon)
                    }
                }
            }
        }
        if (showLabel) {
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
}

@Composable
private fun EditBar(
    count: Int,
    canMove: Boolean,
    onCreateFolder: () -> Unit,
    onMove: () -> Unit,
    onHide: () -> Unit,
    onDone: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.edit_count, count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp).weight(1f),
            )
            TextButton(onClick = onCreateFolder, enabled = count > 0) {
                Text(text = stringResource(R.string.edit_folder))
            }
            TextButton(onClick = onMove, enabled = count > 0 && canMove) {
                Text(text = stringResource(R.string.edit_move))
            }
            TextButton(onClick = onHide, enabled = count > 0) {
                Text(text = stringResource(R.string.edit_hide))
            }
            TextButton(onClick = onDone) {
                Text(text = stringResource(R.string.nj_done))
            }
        }
    }
}

@Composable
private fun MoveDialog(pageCount: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.edit_move)) },
        text = {
            Column {
                for (page in 0 until pageCount) {
                    Text(
                        text = stringResource(R.string.action_move_to_page, page + 1),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(page) }
                            .padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.nj_cancel))
            }
        },
    )
}

@Composable
private fun PageDots(
    count: Int,
    current: Int,
    showDots: Boolean,
    asLines: Boolean,
    locked: Boolean,
    editMode: Boolean,
    onEditToggle: () -> Unit,
    onAddPage: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showDots) for (index in 0 until count) {
            val colour = if (index == current) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
            if (asLines) {
                // A short bar per page, wider for the one you are on.
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(4.dp)
                        .width(if (index == current) 18.dp else 10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colour),
                )
            } else {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(8.dp)
                        .width(if (index == current) 16.dp else 8.dp)
                        .clip(CircleShape)
                        .background(colour),
                )
            }
        }
        if (editMode && !locked) IconButton(onClick = onEditToggle, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.edit_mode),
                tint = if (editMode) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        if (editMode) IconButton(onClick = onAddPage, modifier = Modifier.size(32.dp)) {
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
private fun SearchBarButton(
    onClick: () -> Unit,
    radius: Int,
    opacity: Int,
    frosted: Boolean,
    onVoice: (() -> Unit)? = null,
    onCamera: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(radius.dp)
    Surface(
        modifier = Modifier.fillMaxWidth().height(52.dp).clip(shape).clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface.copy(alpha = opacity / 100f),
        shape = shape,
        border = if (frosted) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)) else null,
    ) {
        Row(
            modifier = Modifier.padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Our own mark, in the place the reference puts its logo.
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "N",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (onVoice != null) {
                IconButton(onClick = onVoice, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = BarIcons.Mic,
                        contentDescription = "Voice search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            if (onCamera != null) {
                IconButton(onClick = onCamera, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = BarIcons.Camera,
                        contentDescription = "Search with Google Lens",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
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
    val docked = state.dockApps().take(state.prefs.dockCount)
    val showBackground = state.prefs.dockBackground
    val pad = 10.dp * (state.prefs.dockPadding / 100f)
    Column(modifier = Modifier.fillMaxWidth()) {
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
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .then(
                        if (showBackground) {
                            Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = pad),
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
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AppIcon(
                                entry = entry,
                                size = 52.dp * (state.prefs.dockIconSize / 100f),
                                badge = if (state.prefs.badgesEnabled) BadgeStore.countFor(entry.packageName) else 0,
                            )
                            if (state.prefs.dockLabels) {
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** At-a-glance block: charging state while plugged in, otherwise the date. */
@Composable
private fun GlanceHeader(showBattery: Boolean) {
    val context = LocalContext.current
    val (level, charging) = rememberBattery()
    val colour = MaterialTheme.colorScheme.onBackground
    Column(modifier = Modifier.padding(start = 6.dp, top = 12.dp)) {
        Text(
            text = if (charging) {
                "Charging"
            } else {
                android.text.format.DateFormat.getMediumDateFormat(context).format(java.util.Date())
            },
            style = MaterialTheme.typography.titleLarge,
            color = colour,
        )
        if (showBattery && level >= 0) {
            Text(
                text = (if (charging) "⚡ " else "") + level + "%",
                style = MaterialTheme.typography.bodyLarge,
                color = colour,
            )
        }
    }
}
