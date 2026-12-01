package com.nijatva.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.LauncherPrefs
import com.nijatva.launcher.data.LauncherState

/** One settings page: a title, a back arrow and a scrolling body. */
@Composable
fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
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
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            content = content,
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}

/** A number with minus and plus, used for every "how many" setting. */
@Composable
fun Stepper(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    suffix: String,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { if (value > min) onChange(value - 1) }, enabled = value > min) {
            Text(text = "−", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            text = "$value$suffix",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(64.dp),
        )
        TextButton(onClick = { if (value < max) onChange(value + 1) }, enabled = value < max) {
            Text(text = "+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** Label, caption and a switch — the shape every on/off setting takes. */
@Composable
fun ToggleRow(
    title: String,
    caption: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** A row that opens something else, or acts immediately. */
@Composable
fun ActionRow(
    title: String,
    caption: String,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    danger -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onBackground
                },
            )
            if (caption.isNotEmpty()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- home screen

@Composable
fun HomeScreenSettingsPage(state: LauncherState, onBack: () -> Unit) {
    var confirmClear by remember { mutableStateOf(false) }

    SettingsPage(title = stringResource(R.string.settings_page_home), onBack = onBack) {
        SectionHeader(text = stringResource(R.string.settings_group_layout))
        Stepper(
            title = stringResource(R.string.settings_columns_label),
            value = state.prefs.columns,
            min = LauncherPrefs.MIN_COLUMNS,
            max = LauncherPrefs.MAX_COLUMNS,
            suffix = "",
            onChange = { state.prefs.setColumnCount(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_rows_label),
            value = state.prefs.rows,
            min = LauncherPrefs.MIN_ROWS,
            max = LauncherPrefs.MAX_ROWS,
            suffix = "",
            onChange = { state.prefs.setRowCount(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_icon_size),
            value = state.prefs.iconSize,
            min = LauncherPrefs.MIN_ICON_SIZE,
            max = LauncherPrefs.MAX_ICON_SIZE,
            suffix = "%",
            onChange = { state.prefs.setIconScale(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_labels),
            caption = stringResource(R.string.settings_labels_note),
            checked = state.prefs.showLabels,
            onChange = { state.prefs.setLabelsVisible(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_page_indicator),
            caption = stringResource(R.string.settings_page_indicator_note),
            checked = state.prefs.showPageIndicator,
            onChange = { state.prefs.setPageIndicator(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_lock_layout),
            caption = stringResource(R.string.settings_lock_layout_note),
            checked = state.prefs.lockLayout,
            onChange = { state.prefs.setLayoutLocked(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_separate_drawer),
            caption = stringResource(R.string.settings_separate_drawer_note),
            checked = state.prefs.separateDrawer,
            onChange = { state.prefs.setSeparateDrawerMode(it) },
        )

        Spacer(modifier = Modifier.height(20.dp))
        SectionHeader(text = stringResource(R.string.settings_group_actions))
        Text(
            text = stringResource(R.string.settings_pages_note, state.prefs.layout.pages.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                state.prefs.updateLayout(state.prefs.layout.withPageAdded())
            }) {
                Text(text = stringResource(R.string.page_add))
            }
            TextButton(
                onClick = {
                    val layout = state.prefs.layout
                    state.prefs.updateLayout(layout.withPageRemoved(layout.pages.size - 1))
                },
                enabled = state.prefs.layout.pages.size > 1,
            ) {
                Text(text = stringResource(R.string.page_remove))
            }
        }
        ActionRow(
            title = stringResource(R.string.settings_clear_home),
            caption = stringResource(R.string.settings_clear_home_note),
            danger = true,
            onClick = { confirmClear = true },
        )
    }

    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.settings_clear_home),
            message = stringResource(R.string.settings_clear_home_confirm),
            confirm = stringResource(R.string.nj_delete),
            onDismiss = { confirmClear = false },
            onConfirm = {
                state.prefs.updateLayout(com.nijatva.launcher.data.HomeLayout.empty)
                confirmClear = false
            },
        )
    }
}

// ---------------------------------------------------------------- dock

@Composable
fun DockSettingsPage(state: LauncherState, onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.settings_page_dock), onBack = onBack) {
        SectionHeader(text = stringResource(R.string.settings_page_dock))
        ToggleRow(
            title = stringResource(R.string.settings_show_dock),
            caption = stringResource(R.string.settings_show_dock_note),
            checked = state.prefs.showDock,
            onChange = { state.prefs.setDockVisible(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_dock_count),
            value = state.prefs.dockCount,
            min = LauncherPrefs.MIN_DOCK,
            max = LauncherPrefs.DOCK_MAX,
            suffix = "",
            onChange = { state.prefs.setDockSize(it) },
        )
        Text(
            text = stringResource(R.string.settings_dock_count_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------- drawer

@Composable
fun DrawerSettingsPage(state: LauncherState, onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.settings_page_drawer), onBack = onBack) {
        SectionHeader(text = stringResource(R.string.settings_page_drawer))
        ToggleRow(
            title = stringResource(R.string.settings_show_package_names),
            caption = stringResource(R.string.settings_show_package_names_note),
            checked = state.prefs.showPackageNames,
            onChange = { state.prefs.setPackageNamesVisible(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_separate_drawer),
            caption = stringResource(R.string.settings_separate_drawer_note),
            checked = state.prefs.separateDrawer,
            onChange = { state.prefs.setSeparateDrawerMode(it) },
        )
        Text(
            text = stringResource(R.string.settings_drawer_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

// ---------------------------------------------------------------- folders

@Composable
fun FoldersSettingsPage(state: LauncherState, onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.settings_page_folders), onBack = onBack) {
        SectionHeader(text = stringResource(R.string.settings_page_folders))
        ToggleRow(
            title = stringResource(R.string.settings_enlarged_folders),
            caption = stringResource(R.string.settings_enlarged_folders_note),
            checked = state.prefs.enlargedFolders,
            onChange = { state.prefs.setLargeFolders(it) },
        )
        Text(
            text = stringResource(R.string.settings_folders_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

// ---------------------------------------------------------------- search bar

@Composable
fun SearchSettingsPage(state: LauncherState, onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.settings_page_search), onBack = onBack) {
        SectionHeader(text = stringResource(R.string.settings_page_search))
        ToggleRow(
            title = stringResource(R.string.settings_web_search),
            caption = stringResource(R.string.settings_web_search_note),
            checked = state.prefs.webSearch,
            onChange = { state.prefs.setWebSearchEnabled(it) },
        )
        Text(
            text = stringResource(R.string.settings_search_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

// ---------------------------------------------------------------- gestures

@Composable
fun GesturesSettingsPage(state: LauncherState, onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.settings_page_gestures), onBack = onBack) {
        SectionHeader(text = stringResource(R.string.settings_page_gestures))
        GestureRow(
            title = stringResource(R.string.gesture_double_tap),
            value = state.prefs.doubleTapAction,
            onChange = { state.prefs.setDoubleTap(it) },
        )
        GestureRow(
            title = stringResource(R.string.gesture_swipe_up),
            value = state.prefs.swipeUpAction,
            onChange = { state.prefs.setSwipeUp(it) },
        )
        GestureRow(
            title = stringResource(R.string.gesture_swipe_down),
            value = state.prefs.swipeDownAction,
            onChange = { state.prefs.setSwipeDown(it) },
        )
        Text(
            text = stringResource(R.string.settings_gestures_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun GestureRow(title: String, value: Int, onChange: (Int) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = value == LauncherPrefs.ACTION_NOTHING,
                onClick = { onChange(LauncherPrefs.ACTION_NOTHING) },
                label = { Text(text = stringResource(R.string.gesture_nothing)) },
            )
            FilterChip(
                selected = value == LauncherPrefs.ACTION_SEARCH,
                onClick = { onChange(LauncherPrefs.ACTION_SEARCH) },
                label = { Text(text = stringResource(R.string.gesture_search)) },
            )
            FilterChip(
                selected = value == LauncherPrefs.ACTION_DRAWER,
                onClick = { onChange(LauncherPrefs.ACTION_DRAWER) },
                label = { Text(text = stringResource(R.string.gesture_drawer)) },
            )
        }
    }
}

/** A yes/no dialog for the one destructive action in settings. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = { Text(text = message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = confirm, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.nj_cancel))
            }
        },
    )
}

/** A one-line card used at the top of a page to say what the page is for. */
@Composable
fun InfoCard(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
        )
    }
}
