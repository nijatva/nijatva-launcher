package com.nijatva.launcher.ui

import android.os.Process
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
    var suiteOpen by remember { mutableStateOf(false) }

    val profiles = remember(state.apps) { state.profiles() }
    val personal = profiles.getOrNull(0) ?: Process.myUserHandle()
    val work = profiles.getOrNull(1)
    val nijatva = state.visibleApps().filter { it.isNijatva }

    // Personal and Work each carry the whole suite plus their own profile's apps.
    val base = when (filter) {
        FILTER_NIJATVA -> nijatva
        FILTER_WORK -> work?.let { state.appsForProfile(it) + nijatva } ?: nijatva
        else -> state.appsForProfile(personal) + nijatva
    }.distinctBy { it.key }.sortedBy { it.label.lowercase() }

    var smartCategory by remember { mutableIntStateOf(0) }
    val shown = base.filter { smartCategory == 0 || categoryOf(it) == smartCategory }

    val haptics = LocalHapticFeedback.current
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

    val letters = remember(shown) {
        shown.mapNotNull { it.label.firstOrNull()?.uppercaseChar() }
            .filter { it.isLetterOrDigit() }
            .distinct()
            .sorted()
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalIconShape provides state.prefs.iconShape,
        LocalIconRadius provides state.prefs.iconRadius,
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // The wallpaper, blurred, sits on the solid floor. Null on a live wallpaper, in which
        // case the theme's own background is what shows.
        if (state.prefs.blurEnabled) {
            val blurred = remember(state.prefs.blurRadius) {
                com.nijatva.launcher.helper.WallpaperBlur.bitmap(context, state.prefs.blurRadius)
            }
            if (blurred != null) {
                androidx.compose.foundation.Image(
                    bitmap = blurred,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f)),
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // ---------------------------------------------------------------- header
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.nj_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = "${tabName(filter)} (${shown.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // ---------------------------------------------------------------- search
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Search apps",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // ---------------------------------------------------------------- tabs
            // A segmented pill, the way Lawnchair draws profile tabs: one rounded track with
            // the chosen label filled in, rather than three separate chips.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val tabs = listOf(
                    FILTER_PERSONAL to stringResource(R.string.drawer_personal),
                    FILTER_NIJATVA to "Nijatva",
                    FILTER_WORK to stringResource(R.string.drawer_work),
                )
                for ((id, label) in tabs) {
                    val selected = filter == id
                    val enabled = id != FILTER_WORK || work != null
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    androidx.compose.ui.graphics.Color.Transparent
                                }
                            )
                            .clickable(enabled = enabled) { filter = id }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                selected -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }

            // ---------------------------------------------------------------- the suite
            if (nijatva.isNotEmpty() && filter == FILTER_PERSONAL) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { suiteOpen = true }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (entry in nijatva.take(4)) {
                        Box(modifier = Modifier.padding(end = 6.dp)) {
                            AppIcon(entry = entry, size = 26.dp)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Nijatva (${nijatva.size})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            // ---------------------------------------------------------------- frequent
            val frequent = if (state.prefs.frequentlyUsed) state.suggestions(6) else emptyList()
            if (frequent.isNotEmpty() && filter != FILTER_NIJATVA) {
                Text(
                    text = stringResource(R.string.drawer_frequent),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 2.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (entry in frequent) {
                        CompactTile(
                            entry = entry,
                            onClick = { openApp(context, state, entry) },
                            onLongClick = { actionTarget = entry },
                        )
                    }
                }
            }

            // ---------------------------------------------------------------- categories
            if (state.prefs.smartFolders) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for ((index, name) in SMART_CATEGORIES.withIndex()) {
                        val selected = smartCategory == index
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .clickable { smartCategory = index }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // ---------------------------------------------------------------- the list
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (shown.isEmpty()) {
                    Text(
                        text = "No apps here",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else if (state.prefs.drawerGrid) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(state.prefs.drawerColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 30.dp, top = 8.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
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
                        contentPadding = PaddingValues(start = 12.dp, end = 30.dp, top = 8.dp, bottom = 8.dp),
                    ) {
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

                // The letter strip overlays the list instead of taking a column of its own.
                if (letters.size > 1) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        for (letter in letters) {
                            Text(
                                text = letter.toString(),
                                fontSize = 10.sp,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .width(20.dp)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val index = shown.indexOfFirst {
                                            it.label.firstOrNull()?.uppercaseChar() == letter
                                        }
                                        if (index >= 0) {
                                            scope.launch {
                                                if (state.prefs.drawerGrid) {
                                                    gridState.scrollToItem(index)
                                                } else {
                                                    listState.scrollToItem(index)
                                                }
                                            }
                                        }
                                    }
                                    .padding(vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    }

    val target = actionTarget
    if (target != null) {
        if (suiteOpen) {
            ModalBottomSheet(
                onDismissRequest = { suiteOpen = false },
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
                    Text(
                        text = stringResource(R.string.drawer_suite_folder, nijatva.size),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                    for (entry in nijatva) {
                        AppRow(
                            entry = entry,
                            onClick = {
                                suiteOpen = false
                                openApp(context, state, entry)
                            },
                            onLongClick = {
                                suiteOpen = false
                                actionTarget = entry
                            },
                        )
                    }
                }
            }
        }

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

/** The tab's own name, for the header count. */
private fun tabName(filter: Int): String = when (filter) {
    FILTER_NIJATVA -> "Nijatva"
    FILTER_WORK -> "Work"
    else -> "Personal"
}

/**
 * A tile for the "Frequently used" strip: icon over a one-line label, sized so six fit a
 * phone width without the strip looking like a second grid.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CompactTile(
    entry: AppEntry,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 2.dp),
    ) {
        AppIcon(entry = entry, size = 46.dp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = entry.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
