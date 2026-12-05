package com.nijatva.launcher.ui

import android.os.Process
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

private const val FILTER_ALL = 0
private const val FILTER_NIJATVA = 1

/**
 * Every installed app, alphabetical, with the suite's own apps one chip away.
 *
 * When the device has a work profile, the drawer splits into Personal and Work, and a
 * letter strip on the right jumps through a long list.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AppDrawer(
    state: LauncherState,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val context = LocalContext.current
    var filter by remember { mutableIntStateOf(FILTER_ALL) }
    var profileIndex by remember { mutableIntStateOf(0) }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }
    var suiteOpen by remember { mutableStateOf(false) }

    val profiles = remember(state.apps) { state.profiles() }
    val activeProfile = profiles.getOrNull(profileIndex) ?: Process.myUserHandle()
    val base = if (profiles.size > 1) state.appsForProfile(activeProfile) else state.visibleApps()
    val nijatva = base.filter { it.isNijatva }
    var smartCategory by remember { mutableIntStateOf(0) }
    val shown = (if (filter == FILTER_NIJATVA) nijatva else base)
        .filter { smartCategory == 0 || categoryOf(it) == smartCategory }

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

    val letters = remember(shown) {
        shown.mapNotNull { it.label.firstOrNull()?.uppercaseChar() }
            .filter { it.isLetterOrDigit() }
            .distinct()
            .sorted()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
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
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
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
                text = stringResource(R.string.drawer_title, base.size),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.launcher_search_hint),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // A search field that opens the real one: the drawer itself stays a list of apps.
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(26.dp))
                .clickable(onClick = onOpenSearch),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            shape = RoundedCornerShape(26.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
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

        if (profiles.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = profileIndex == 0,
                    onClick = { profileIndex = 0 },
                    label = { Text(text = stringResource(R.string.drawer_personal)) },
                )
                FilterChip(
                    selected = profileIndex == 1,
                    onClick = { profileIndex = 1 },
                    label = { Text(text = stringResource(R.string.drawer_work)) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = filter == FILTER_ALL,
                onClick = { filter = FILTER_ALL },
                label = { Text(text = stringResource(R.string.drawer_all, base.size)) },
            )
            FilterChip(
                selected = filter == FILTER_NIJATVA,
                onClick = { filter = FILTER_NIJATVA },
                label = { Text(text = stringResource(R.string.drawer_nijatva, nijatva.size)) },
            )
        }

        // The suite under one folder, so the Nijatva-first rule is visible in the drawer
        // too. Tapping opens the folder rather than filtering the list.
        if (nijatva.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { suiteOpen = true }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (entry in nijatva.take(4)) {
                    AppIcon(entry = entry, size = 26.dp)
                }
                Text(
                    text = stringResource(R.string.drawer_suite_folder, nijatva.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (shown.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.launcher_no_apps),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                val frequent = if (state.prefs.frequentlyUsed) state.suggestions(5) else emptyList()
                if (frequent.isNotEmpty()) {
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
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (entry in frequent) {
                            AppTile(
                                entry = entry,
                                onClick = { openApp(context, state, entry) },
                                onLongClick = { actionTarget = entry },
                                showLabel = state.prefs.showLabels,
                                labelScale = state.prefs.labelSize,
                                badge = 0,
                            )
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

                if (state.prefs.drawerGrid) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(state.prefs.drawerColumns),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(start = 8.dp, end = 30.dp, top = 8.dp, bottom = 16.dp),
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
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(start = 12.dp, end = 34.dp, top = 8.dp, bottom = 8.dp),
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

                Column(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    for (letter in letters) {
                        Text(
                            text = letter.toString(),
                            fontSize = 11.sp,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .width(22.dp)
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
                                .padding(vertical = 2.dp),
                        )
                    }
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
