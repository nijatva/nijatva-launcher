package com.nijatva.launcher.ui

import android.os.Process
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Surface
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.AppEntry
import com.nijatva.launcher.data.LauncherState
import com.nijatva.launcher.notifications.BadgeStore
import kotlinx.coroutines.launch

private const val FILTER_PERSONAL = 0
private const val FILTER_NIJATVA = 1
private const val FILTER_WORK = 2

/**
 * Every installed app, alphabetical, with the suite's own apps one chip away.
 *
 * When the device has a work profile, the drawer splits into Personal and Work, and a
 * letter strip on the right jumps through a long list.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
fun AppDrawer(
    state: LauncherState,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val context = LocalContext.current
    var filter by remember { mutableIntStateOf(FILTER_PERSONAL) }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }
    var smartCategory by remember { mutableIntStateOf(0) }

    val profiles = remember(state.apps) { state.profiles() }
    val personal = profiles.getOrNull(0) ?: Process.myUserHandle()
    val work = profiles.getOrNull(1)
    val onWork = filter == FILTER_WORK && work != null

    // Quiet mode is Android's own "work apps paused" switch.
    val userManager = remember { context.getSystemService(android.os.UserManager::class.java) }
    var paused by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(work) {
        fun read() {
            paused = work != null && userManager?.isQuietModeEnabled(work) == true
        }
        read()
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context?, intent: android.content.Intent?) {
                read()
                state.refresh()
            }
        }
        val changes = android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(android.content.Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            context, receiver, changes, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    val notices = remember { context.getSharedPreferences("drawer_ui", android.content.Context.MODE_PRIVATE) }
    var showNotice by remember { mutableStateOf(!notices.getBoolean("work_notice_closed", false)) }

    val suite = state.visibleApps().filter { it.isNijatva }
    val shown = when {
        filter == FILTER_NIJATVA -> suite
        // Personal and Work each carry the whole suite plus their own profile's apps.
        onWork -> (state.appsForProfile(work!!) + suite).distinctBy { it.key }
        else -> (state.appsForProfile(personal) + suite).distinctBy { it.key }
    }
        .filter { smartCategory == 0 || categoryOf(it) == smartCategory }
        .sortedBy { it.label.lowercase() }

    val columns = state.prefs.drawerColumns
    // Most used first; a fresh install is topped up from the list so the row is never empty.
    val suggested = (state.suggestions(columns) + state.appsForProfile(personal))
        .distinctBy { it.key }
        .take(columns)

    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (state.prefs.keepScrollState) {
            runCatching { listState.scrollToItem(state.prefs.drawerListIndex) }
            runCatching { gridState.scrollToItem(state.prefs.drawerGridIndex) }
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            if (state.prefs.keepScrollState) {
                state.prefs.rememberDrawerScroll(
                    listState.firstVisibleItemIndex,
                    gridState.firstVisibleItemIndex,
                )
            }
        }
    }

    // Convert the icons for what is on screen before the tiles ask for them.
    val iconPx = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.roundToPx() }
    androidx.compose.runtime.LaunchedEffect(shown, iconPx) {
        com.nijatva.launcher.helper.IconBitmaps.preload(shown, iconPx)
    }

    var pull by remember { mutableStateOf(0f) }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalIconShape provides state.prefs.iconShape,
        LocalIconRadius provides state.prefs.iconRadius,
    ) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = 8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
        ) {
            // Drag the handle down to close.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { pull = 0f },
                            onDragEnd = { if (pull > 80f) onBack() },
                        ) { _, amount -> pull += amount }
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search apps",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }

            Row(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 20.dp)) {
                for (entry in suggested) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                        AppTile(
                            entry = entry,
                            onClick = { openApp(context, state, entry) },
                            onLongClick = { actionTarget = entry },
                            showLabel = state.prefs.showLabels,
                            labelScale = state.prefs.labelSize,
                            badge = if (state.prefs.badgesEnabled) BadgeStore.countFor(entry.packageName) else 0,
                        )
                    }
                }
            }

            if (work != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val tabs = listOf(
                        FILTER_PERSONAL to stringResource(R.string.drawer_personal),
                        FILTER_NIJATVA to "Nijatva",
                        FILTER_WORK to stringResource(R.string.drawer_work),
                    )
                    for ((id, label) in tabs) {
                        val selected = filter == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    },
                                )
                                .clickable { filter = id }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            if (state.prefs.smartFolders) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for ((index, name) in SMART_CATEGORIES.withIndex()) {
                        FilterChip(
                            selected = smartCategory == index,
                            onClick = { smartCategory = index },
                            label = { Text(name) },
                        )
                    }
                }
            }

            val notice: @Composable () -> Unit = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(start = 20.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Work apps are badged and visible to your IT admin",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            showNotice = false
                            notices.edit().putBoolean("work_notice_closed", true).apply()
                        },
                    ) { Text("✕") }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val space = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = if (onWork) 96.dp else 16.dp,
                )
                if (onWork && paused) {
                    Text(
                        text = "Work apps are paused",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else if (state.prefs.drawerGrid) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = space,
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        if (onWork && showNotice) {
                            item(key = "notice", span = { GridItemSpan(maxLineSpan) }) { notice() }
                        }
                        items(shown, key = { it.key }) { entry ->
                            AppTile(
                                entry = entry,
                                onClick = { openApp(context, state, entry) },
                                onLongClick = { actionTarget = entry },
                                showLabel = state.prefs.showLabels,
                                labelScale = state.prefs.labelSize,
                                badge = if (state.prefs.badgesEnabled) BadgeStore.countFor(entry.packageName) else 0,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = space,
                    ) {
                        if (onWork && showNotice) {
                            item(key = "notice") { notice() }
                        }
                        listItems(items = shown, key = { it.key }) { entry ->
                            AppRow(
                                entry = entry,
                                onClick = { openApp(context, state, entry) },
                                onLongClick = { actionTarget = entry },
                                showPackageName = state.prefs.showPackageNames,
                                labelScale = state.prefs.labelSize,
                                badge = if (state.prefs.badgesEnabled) BadgeStore.countFor(entry.packageName) else 0,
                            )
                        }
                    }
                }

                // Scroll thumb on the right edge; drag it to move through the list.
                val grid = state.prefs.drawerGrid
                if (!(onWork && paused) && shown.size > columns * 4) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(16.dp)
                            .pointerInput(shown.size, grid) {
                                detectVerticalDragGestures { change, _ ->
                                    val fraction = (change.position.y / size.height).coerceIn(0f, 1f)
                                    val index = (fraction * (shown.size - 1)).toInt()
                                    scope.launch {
                                        if (grid) gridState.scrollToItem(index) else listState.scrollToItem(index)
                                    }
                                }
                            },
                    ) {
                        val first = if (grid) gridState.firstVisibleItemIndex else listState.firstVisibleItemIndex
                        val visible = if (grid) {
                            gridState.layoutInfo.visibleItemsInfo.size
                        } else {
                            listState.layoutInfo.visibleItemsInfo.size
                        }
                        val fraction = (first.toFloat() / (shown.size - visible).coerceAtLeast(1)).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(y = (maxHeight - 56.dp) * fraction)
                                .width(6.dp)
                                .height(56.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }

                if (onWork) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            val ok = android.os.Build.VERSION.SDK_INT >= 28 && runCatching {
                                userManager?.requestQuietModeEnabled(!paused, work!!)
                            }.isSuccess
                            if (!ok) {
                                android.widget.Toast.makeText(
                                    context,
                                    "Set this as your home app to pause work apps",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
                    ) {
                        Text(if (paused) "Turn on work apps" else "Pause work apps")
                    }
                }
            }
        }
    }
    }

    val target = actionTarget
    if (target != null) {
        AppActionsSheet(
            app = target,
            state = state,
            source = AppSource.DRAWER,
            onOpen = { openApp(context, state, target) },
            onDismiss = { actionTarget = null },
        )
    }
}


/** What an app is for, guessed from its package name — the smart-folder buckets. */
private val SMART_CATEGORIES = listOf(
    "All", "Games", "Media", "Social", "Shopping", "Finance", "Tools",
)

private fun categoryOf(entry: AppEntry): Int {
    val p = entry.packageName.lowercase()
    val name = entry.label.lowercase()
    fun has(vararg needles: String) = needles.any { p.contains(it) || name.contains(it) }

    return when {
        has("game", "gameloft", "supercell", "king.", "unity") -> 1
        has("youtube", "spotify", "netflix", "primevideo", "music", "video", "photo",
            "gallery", "camera", "mxtech", "vlc") -> 2
        has("whatsapp", "telegram", "instagram", "facebook", "twitter", "snapchat",
            "arattai", "signal", "discord", "linkedin", "sharechat") -> 3
        has("amazon", "flipkart", "myntra", "meesho", "snapdeal", "ajio", "shop") -> 4
        has("pay", "bank", "upi", "phonepe", "gpay", "bhim", "cred", "zerodha",
            "groww", "wallet") -> 5
        has("settings", "files", "calendar", "clock", "calculator", "notes",
            "vault", "launcher", "unisearch", "sampark") -> 6
        else -> 0
    }
}
