package com.nijatva.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.AppEntry
import com.nijatva.launcher.data.LauncherState
import com.nijatva.launcher.data.Microresults
import com.nijatva.launcher.data.QuickActions

/**
 * Universal search: installed apps, the suite's apps, and — only when the user turned it
 * on in Settings — a web search they can tap.
 *
 * Nothing is sent anywhere until that last row is tapped, and the query travels in an
 * intent to whatever browser the user already chose.
 */
@Composable
fun SearchScreen(
    state: LauncherState,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }
    val focus = remember { FocusRequester() }

    val microresult = remember(query) {
        if (state.prefs.searchCalc) Microresults.evaluate(query) else null
    }
    var shortcutHits by remember(query) {
        mutableStateOf<List<Pair<com.nijatva.launcher.data.AppEntry, com.nijatva.launcher.data.AppShortcut>>>(emptyList())
    }
    var hubHits by remember(query) {
        mutableStateOf<List<com.nijatva.launcher.data.HubHit>>(emptyList())
    }
    var localHits by remember(query) {
        mutableStateOf<List<com.nijatva.launcher.data.LocalHit>>(emptyList())
    }
    LaunchedEffect(query) {
        shortcutHits = if (state.prefs.searchShortcutsOn && query.trim().length >= 2) {
            withContext(kotlinx.coroutines.Dispatchers.IO) { state.searchShortcuts(query) }
        } else {
            emptyList()
        }
    }

    // Settings and contacts, on the same background thread. Contacts return nothing unless
    // the permission was granted, which is the default.
    LaunchedEffect(query) {
        localHits = if (query.trim().length >= 2) {
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.nijatva.launcher.data.LocalSearch.search(
                    context,
                    query,
                    contactsOn = state.prefs.contactsInSearch,
                    filesOn = state.prefs.filesInSearch,
                )
            }
        } else {
            emptyList()
        }
    }

    // The hub answers on its own thread; an absent hub answers with nothing.
    LaunchedEffect(query) {
        hubHits = if (query.trim().length >= 2) {
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.nijatva.launcher.data.HubSearch.search(context, query, limit = 4)
            }
        } else {
            emptyList()
        }
    }
    val quick = remember(query) {
        QuickActions.match(context, query, state.prefs.preferredFor("camera"))
    }
    val allResults = if (state.prefs.searchApps) state.search(query) else emptyList()
    val results = if (state.prefs.limitSearchRow) allResults.take(5) else allResults
    val folders = remember(query) { state.searchFolders(query) }
    val nijatvaResults = results.filter { it.isNijatva }
    val showWeb = state.prefs.webSearch && query.isNotBlank() && state.canWebSearch()

    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.nj_back),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            SearchField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }

        when {
            query.isBlank() && state.prefs.recentQueries.isEmpty() -> Hint(
                text = stringResource(R.string.search_hint_idle),
                icon = true,
            )

            // Nothing typed yet: the last few things searched, newest first.
            query.isBlank() -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                item(key = "recent-header") {
                    GroupLabel(text = stringResource(R.string.search_recent))
                }
                for (recent in state.prefs.recentQueries) {
                    item(key = "recent-$recent") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { query = recent }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = recent,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }

            results.isEmpty() && folders.isEmpty() && !showWeb && microresult == null && quick == null -> Hint(
                text = stringResource(R.string.launcher_no_results, query.trim()),
                icon = false,
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                // Settings and contacts, above the suite's own results: a settings row
                // answers "wifi" faster than anything else can.
                if (localHits.isNotEmpty()) {
                    item(key = "local-header") {
                        Text(
                            text = "On this device",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                        )
                    }
                    for (hit in localHits) {
                        item(key = hit.id) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        runCatching { context.startActivity(hit.intent) }
                                    },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    Text(
                                        text = hit.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = hit.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Results from the suite's own apps: notes, files, photos. The hub is a
                // separate app, so an empty list is the ordinary case, not a failure.
                if (hubHits.isNotEmpty()) {
                    item(key = "hub-header") {
                        Text(
                            text = "From your apps",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                        )
                    }
                    for (hit in hubHits) {
                        item(key = "hub-${hit.uri}") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        runCatching {
                                            context.startActivity(
                                                android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse(hit.uri),
                                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }
                                    },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    Text(
                                        text = hit.title.ifBlank { hit.uri },
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val where = com.nijatva.launcher.data.HubSearch.appLabel(hit.app)
                                    if (hit.snippet.isNotBlank() || where.isNotBlank()) {
                                        Text(
                                            text = listOf(where, hit.snippet)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // A verb the query matched: "web", "call", "5 min".
                if (quick != null) {
                    item(key = "quick") {
                        AppRow(
                            entry = com.nijatva.launcher.data.AppEntry(
                                component = android.content.ComponentName(
                                    context.packageName,
                                    "quick",
                                ),
                                label = stringResource(quick.labelRes),
                                packageName = "",
                                icon = null,
                            ),
                            onClick = {
                                runCatching { context.startActivity(quick.intent) }
                            },
                            onLongClick = { },
                        )
                    }
                }

                // An answer, before any app: 2+2, or 5 km to mi.
                if (microresult != null) {
                    item(key = "microresult") {
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(
                                    text = microresult,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.search_microresult_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                for (folder in folders) {
                    item(key = "folder-${folder.id}") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onBack),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.search_folder, folder.name),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                // Hand off to Nijatva UniSearch when it is installed: one row, one tap,
                // never an automatic jump. This is the seam between the launcher's fast
                // app search and the search app's deeper one.
                if (com.nijatva.launcher.data.SuiteApps.installedVariant(
                        context,
                        com.nijatva.launcher.data.SuiteApps.UNISEARCH,
                    ) != null
                ) {
                    item(key = "handoff") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    state.prefs.rememberQuery(query)
                                    val intent = android.content.Intent("android.intent.action.ASSIST")
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.search_handoff, query.trim()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                if (shortcutHits.isNotEmpty()) {
                    item(key = "shortcut-header") {
                        GroupLabel(text = stringResource(R.string.search_group_shortcuts))
                    }
                    for ((owner, shortcut) in shortcutHits) {
                        item(key = "sc-${owner.key}-${shortcut.id}") {
                            AppRow(
                                entry = owner.copy(label = shortcut.label),
                                onClick = {
                                    state.prefs.rememberQuery(query)
                                    state.startShortcut(owner, shortcut)
                                },
                                onLongClick = { actionTarget = owner },
                            )
                        }
                    }
                    item(key = "shortcut-gap") { Spacer(modifier = Modifier.height(8.dp)) }
                }
                if (nijatvaResults.isNotEmpty()) {
                    item { GroupLabel(text = stringResource(R.string.search_group_nijatva)) }
                }
                listItems(items = nijatvaResults, key = { "nj-${it.key}" }) { entry ->
                    AppRow(
                        entry = entry,
                        onClick = { openApp(context, state, entry) },
                        onLongClick = { actionTarget = entry },
                    )
                }

                val others = results.filterNot { it.isNijatva }
                if (others.isNotEmpty()) {
                    item { GroupLabel(text = stringResource(R.string.search_group_apps)) }
                }
                listItems(items = others, key = { "app-${it.key}" }) { entry ->
                    AppRow(
                        entry = entry,
                        onClick = { openApp(context, state, entry) },
                        onLongClick = { actionTarget = entry },
                    )
                }

                if (showWeb) {
                    item {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        WebSearchRow(
                            query = query,
                            onClick = {
                                // The chosen provider decides: an app if one is set and
                                // installed, otherwise the launcher's own web search.
                                val intent = state.providerIntent(context, query)
                                    ?: state.webSearchIntent(query)
                                runCatching { context.startActivity(intent) }
                            },
                        )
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
            onOpen = { openApp(context, state, target) },
            onDismiss = { actionTarget = null },
        )
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun WebSearchRow(query: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.search_web, query.trim()),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun Hint(text: String, icon: Boolean) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}
