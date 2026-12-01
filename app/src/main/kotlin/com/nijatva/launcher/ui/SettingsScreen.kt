package com.nijatva.launcher.ui

import android.appwidget.AppWidgetHost
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.LauncherPrefs
import com.nijatva.launcher.data.LauncherState
import com.nijatva.signature.Signature
import java.io.IOException

/**
 * Settings, in five groups that each appear once:
 * General · Home screen and grid · Visuals · Search and widgets · Privacy and backup.
 *
 * The screen is one scrolling Column rather than a lazy list: every row here is a handful
 * of views, and a lazy list is what turns a re-composition into a duplicated section.
 */
@Composable
fun SettingsScreen(
    state: LauncherState,
    widgetHost: AppWidgetHost,
    isDefaultHome: Boolean,
    onOpenHomeSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val hidden = state.hiddenApps()
    var showWidgetPicker by remember { mutableStateOf(false) }

    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val wrote = try {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(state.prefs.toJson().toByteArray())
            }
            true
        } catch (failed: IOException) {
            false
        }
        Toast.makeText(
            context,
            context.getString(if (wrote) R.string.backup_saved else R.string.backup_failed),
            Toast.LENGTH_SHORT,
        ).show()
    }

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val restored = try {
            val text = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()
                ?.use { it.readText() }
            if (text == null) false else state.prefs.restore(text)
        } catch (failed: IOException) {
            false
        }
        Toast.makeText(
            context,
            context.getString(if (restored) R.string.backup_restored else R.string.backup_invalid),
            Toast.LENGTH_SHORT,
        ).show()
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
                text = stringResource(R.string.settings_title),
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
        ) {
            // ---- 1. General
            SectionHeader(text = stringResource(R.string.settings_group_general))
            NavRow(
                title = stringResource(R.string.settings_set_home),
                caption = stringResource(
                    if (isDefaultHome) R.string.settings_is_home else R.string.settings_not_home,
                ),
                onClick = onOpenHomeSettings,
            )

            // ---- 2. Home screen and grid
            Spacer(modifier = Modifier.height(24.dp))
            SectionHeader(text = stringResource(R.string.settings_group_home))
            Text(
                text = stringResource(R.string.settings_grid_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (value in LauncherPrefs.MIN_COLUMNS..LauncherPrefs.MAX_COLUMNS) {
                    FilterChip(
                        selected = state.prefs.columns == value,
                        onClick = { state.prefs.setColumnCount(value) },
                        label = { Text(text = value.toString()) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_columns, state.prefs.columns),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.settings_rows_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (value in LauncherPrefs.MIN_ROWS..LauncherPrefs.MAX_ROWS) {
                    FilterChip(
                        selected = state.prefs.rows == value,
                        onClick = { state.prefs.setRowCount(value) },
                        label = { Text(text = value.toString()) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_rows, state.prefs.rows),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))
            ToggleRow(
                title = stringResource(R.string.settings_separate_drawer),
                caption = stringResource(R.string.settings_separate_drawer_note),
                checked = state.prefs.separateDrawer,
                onChange = { state.prefs.setSeparateDrawerMode(it) },
            )
            ToggleRow(
                title = stringResource(R.string.settings_labels),
                caption = stringResource(R.string.settings_labels_note),
                checked = state.prefs.showLabels,
                onChange = { state.prefs.setLabelsVisible(it) },
            )
            ToggleRow(
                title = stringResource(R.string.settings_enlarged_folders),
                caption = stringResource(R.string.settings_enlarged_folders_note),
                checked = state.prefs.enlargedFolders,
                onChange = { state.prefs.setLargeFolders(it) },
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.settings_pages_note, state.prefs.layout.pages.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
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

            // ---- 3. Visuals
            Spacer(modifier = Modifier.height(24.dp))
            SectionHeader(text = stringResource(R.string.settings_group_visuals))
            Text(
                text = stringResource(R.string.settings_transition_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LauncherPrefs.TRANSITIONS.forEachIndexed { index, name ->
                    FilterChip(
                        selected = state.prefs.transition == index,
                        onClick = { state.prefs.setTransitionStyle(index) },
                        label = { Text(text = name) },
                    )
                }
            }
            NavRow(
                title = stringResource(R.string.settings_appearance),
                caption = stringResource(R.string.settings_appearance_note),
                onClick = { context.startActivity(Signature.appearance(context)) },
            )

            // ---- 4. Search and widgets
            Spacer(modifier = Modifier.height(24.dp))
            SectionHeader(text = stringResource(R.string.settings_group_search))
            NavRow(
                title = stringResource(R.string.widget_add),
                caption = stringResource(R.string.widget_add_note),
                onClick = { showWidgetPicker = true },
            )
            for (id in state.widgets.ids) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.widget_row, id),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        state.widgets.remove(id)
                        widgetHost.deleteAppWidgetId(id)
                    }) {
                        Text(text = stringResource(R.string.widget_remove))
                    }
                }
            }
            ToggleRow(
                title = stringResource(R.string.settings_web_search),
                caption = stringResource(R.string.settings_web_search_note),
                checked = state.prefs.webSearch,
                onChange = { state.prefs.setWebSearchEnabled(it) },
            )
            ToggleRow(
                title = stringResource(R.string.settings_show_package_names),
                caption = stringResource(R.string.settings_show_package_names_note),
                checked = state.prefs.showPackageNames,
                onChange = { state.prefs.setPackageNamesVisible(it) },
            )

            // ---- 5. Privacy and backup
            Spacer(modifier = Modifier.height(24.dp))
            SectionHeader(text = stringResource(R.string.settings_group_privacy))
            Text(
                text = stringResource(R.string.settings_hidden_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (hidden.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_hidden_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                for (entry in hidden) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppIcon(entry = entry, size = 32.dp)
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { state.prefs.show(entry.key) }) {
                            Text(text = stringResource(R.string.settings_show))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.settings_backup_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NavRow(
                title = stringResource(R.string.backup_export),
                caption = stringResource(R.string.backup_export_note),
                onClick = { exporter.launch("nijatva-launcher-backup.json") },
            )
            NavRow(
                title = stringResource(R.string.backup_import),
                caption = stringResource(R.string.backup_import_note),
                onClick = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) },
            )
            NavRow(
                title = stringResource(R.string.settings_developer),
                caption = stringResource(R.string.settings_developer_note),
                onClick = { context.startActivity(Signature.developer(context)) },
            )

            Spacer(modifier = Modifier.height(16.dp))
            PrivacyBanner()
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showWidgetPicker) {
        WidgetPickerDialog(
            host = widgetHost,
            onDismiss = { showWidgetPicker = false },
            onBound = { id -> state.widgets.add(id) },
        )
    }
}

/** Label, caption and a switch — the shape every on/off setting in this screen takes. */
@Composable
private fun ToggleRow(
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
