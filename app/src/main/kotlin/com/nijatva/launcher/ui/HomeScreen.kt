package com.nijatva.launcher.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.AppEntry
import com.nijatva.launcher.data.LauncherState

/**
 * The home screen: search on top, the app grid in the middle, the dock at the bottom.
 *
 * A long press on any tile opens the same three actions everywhere — open, pin or hide,
 * app info — so the launcher never needs a second screen to do something simple.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: LauncherState,
    isDefaultHome: Boolean,
    onOpenHomeSettings: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }

    val visible = state.visibleApps()
    val results = if (query.isBlank()) emptyList() else state.search(query)

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SearchField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!isDefaultHome) {
            Spacer(modifier = Modifier.height(12.dp))
            DefaultHomeBanner(onClick = onOpenHomeSettings)
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                !state.loaded -> CentredNote(stringResource(R.string.launcher_loading))
                query.isBlank() && visible.isEmpty() -> CentredNote(stringResource(R.string.launcher_no_apps))
                query.isBlank() -> LazyVerticalGrid(
                    columns = GridCells.Fixed(state.prefs.columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    gridItems(items = visible, key = { it.key }) { entry ->
                        AppTile(
                            entry = entry,
                            onClick = { openApp(context, state, entry) },
                            onLongClick = { actionTarget = entry },
                        )
                    }
                }

                results.isEmpty() -> CentredNote(stringResource(R.string.launcher_no_results, query.trim()))
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    listItems(items = results, key = { it.key }) { entry ->
                        AppRow(
                            entry = entry,
                            onClick = { openApp(context, state, entry) },
                            onLongClick = { actionTarget = entry },
                        )
                    }
                }
            }
        }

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
}

@Composable
private fun CentredNote(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(24.dp),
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
private fun Dock(
    state: LauncherState,
    onOpen: (AppEntry) -> Unit,
    onLongClick: (AppEntry) -> Unit,
) {
    val pinned = state.pinnedApps()
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        if (pinned.isEmpty()) {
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
                pinned.forEach { entry ->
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppActionsSheet(
    app: AppEntry,
    state: LauncherState,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val pinned = state.prefs.isPinned(app.key)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AppIcon(entry = app, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            SheetAction(
                icon = Icons.Default.PlayArrow,
                label = stringResource(R.string.action_open),
                onClick = { onDismiss(); onOpen() },
            )
            SheetAction(
                icon = if (pinned) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                label = stringResource(if (pinned) R.string.action_unpin else R.string.action_pin),
                onClick = { state.prefs.togglePinned(app.key); onDismiss() },
            )
            SheetAction(
                icon = Icons.Default.Lock,
                label = stringResource(R.string.action_hide),
                onClick = { state.prefs.toggleHidden(app.key); onDismiss() },
            )
            SheetAction(
                icon = Icons.Default.Info,
                label = stringResource(R.string.action_app_info),
                onClick = {
                    onDismiss()
                    context.startActivity(state.appDetailsIntentFor(app.packageName))
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Starts an app, and says so when the system refuses — never a silent no-op. */
private fun openApp(context: Context, state: LauncherState, entry: AppEntry) {
    try {
        context.startActivity(state.launchIntentFor(entry))
    } catch (missing: ActivityNotFoundException) {
        Toast.makeText(
            context,
            context.getString(R.string.launcher_cannot_open, entry.label),
            Toast.LENGTH_SHORT,
        ).show()
    } catch (denied: SecurityException) {
        Toast.makeText(
            context,
            context.getString(R.string.launcher_cannot_open, entry.label),
            Toast.LENGTH_SHORT,
        ).show()
    }
}
