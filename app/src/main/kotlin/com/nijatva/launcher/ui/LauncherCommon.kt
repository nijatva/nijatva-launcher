package com.nijatva.launcher.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.AppEntry
import com.nijatva.launcher.data.AppShortcut
import com.nijatva.launcher.data.LauncherPrefs
import com.nijatva.launcher.data.LauncherState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Starts an app, and says so when the system refuses — never a silent no-op. */
fun openApp(context: Context, state: LauncherState, entry: AppEntry) {
    if (!state.launch(entry)) {
        toastCannotOpen(context, entry)
    }
}

private fun toastCannotOpen(context: Context, entry: AppEntry) {
    Toast.makeText(
        context,
        context.getString(R.string.launcher_cannot_open, entry.label),
        Toast.LENGTH_SHORT,
    ).show()
}

/** Where the long press came from, so the menu can show only what applies there. */
enum class AppSource { HOME, DRAWER, DOCK }

/**
 * The long-press menu, shared by the home grid, the dock and the drawer.
 *
 * Shortcuts are read off the main thread and appear above the standard actions, because a
 * shortcut is what the user was reaching for when they held the icon.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionsSheet(
    app: AppEntry,
    state: LauncherState,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    source: AppSource = AppSource.HOME,
) {
    val context = LocalContext.current
    val onHome = state.isOnHome(app.key)
    val hidden = state.prefs.isHidden(app.key)
    val pageCount = state.prefs.layout.pages.size
    val docked = state.prefs.isInDock(app.key)
    var shortcuts by remember(app.key) { mutableStateOf<List<AppShortcut>>(emptyList()) }

    LaunchedEffect(app.key) {
        shortcuts = withContext(Dispatchers.IO) { state.shortcutsFor(app) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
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

            if (shortcuts.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.action_shortcuts),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                )
                for (shortcut in shortcuts) {
                    SheetAction(
                        icon = Icons.Default.PlayArrow,
                        label = shortcut.label,
                        onClick = {
                            val started = state.startShortcut(app, shortcut)
                            onDismiss()
                            if (!started) toastCannotOpen(context, app)
                        },
                    )
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }

            SheetAction(
                icon = Icons.Default.PlayArrow,
                label = stringResource(R.string.action_open),
                onClick = { onDismiss(); onOpen() },
            )
            // Home actions, unless the press came from the dock.
            if (source != AppSource.DOCK) {
                SheetAction(
                    icon = if (onHome) Icons.Default.Close else Icons.Default.Add,
                    label = stringResource(
                        if (onHome) R.string.action_remove_home else R.string.action_add_home,
                    ),
                    onClick = {
                        if (onHome) {
                            state.prefs.removeFromHome(app.key)
                        } else {
                            state.prefs.addToHome(app.key, 0)
                        }
                        onDismiss()
                    },
                )
                if (onHome && pageCount > 1) {
                    for (page in 0 until pageCount) {
                        SheetAction(
                            icon = Icons.Default.Home,
                            label = stringResource(R.string.action_move_to_page, page + 1),
                            onClick = {
                                state.moveAppToPage(app.key, page)
                                onDismiss()
                            },
                        )
                    }
                }
                if (onHome) {
                    SheetAction(
                        icon = Icons.Default.Add,
                        label = stringResource(R.string.action_new_folder),
                        onClick = {
                            state.createFolderWith(app.key, context.getString(R.string.folder_default))
                            onDismiss()
                        },
                    )
                }
            } else if (!onHome) {
                // From the dock, the useful home action is putting it on the grid.
                SheetAction(
                    icon = Icons.Default.Add,
                    label = stringResource(R.string.action_add_home),
                    onClick = { state.prefs.addToHome(app.key, 0); onDismiss() },
                )
            }

            // Dock actions, unless the press came from the dock and it is already there.
            if (source != AppSource.DOCK || !docked) {
                SheetAction(
                    icon = Icons.Default.Home,
                    label = stringResource(if (docked) R.string.action_unpin_dock else R.string.action_pin_dock),
                    onClick = {
                        val added = state.prefs.toggleDock(app.key)
                        onDismiss()
                        if (!added) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.dock_full, LauncherPrefs.DOCK_MAX),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
            } else {
                SheetAction(
                    icon = Icons.Default.Home,
                    label = stringResource(R.string.action_unpin_dock),
                    onClick = { state.prefs.toggleDock(app.key); onDismiss() },
                )
            }

            SheetAction(
                icon = Icons.Default.Lock,
                label = stringResource(if (hidden) R.string.action_unhide else R.string.action_hide),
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
fun SheetAction(icon: ImageVector, label: String, onClick: () -> Unit) {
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
