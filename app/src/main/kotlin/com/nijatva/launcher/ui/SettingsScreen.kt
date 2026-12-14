package com.nijatva.launcher.ui

import android.appwidget.AppWidgetHost
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.LauncherState
import com.nijatva.signature.Signature
import java.io.IOException

private const val PAGE_HUB = 0
private const val PAGE_HOME = 1
private const val PAGE_DOCK = 2
private const val PAGE_DRAWER = 3
private const val PAGE_FOLDERS = 4
private const val PAGE_SEARCH = 5
private const val PAGE_GESTURES = 6
private const val PAGE_OPTIONAL = 7
private const val PAGE_DEFAULTS = 8
private const val PAGE_STYLE = 9
private const val PAGE_ADVANCED_ICONS = 10
private const val PAGE_BACKUP = 11
private const val PAGE_SEARCH_PROVIDER = 17
private const val PAGE_ICON_SHAPE = 12
private const val PAGE_ACCENT = 13
private const val PAGE_GLANCE = 14
private const val PAGE_SEARCHBAR = 15
private const val PAGE_ABOUT = 16

/**
 * Settings: a hub, and one page per thing you can change.
 *
 * The hub is a plain scrolling Column, not a lazy list — every row here is a handful of
 * views, and a lazy list is what turns a re-composition into a duplicated section.
 */
@Composable
fun SettingsScreen(
    state: LauncherState,
    widgetHost: AppWidgetHost,
    isDefaultHome: Boolean,
    onOpenHomeSettings: () -> Unit,
    onBack: () -> Unit,
) {
    var page by remember { mutableIntStateOf(PAGE_HUB) }
    BackHandler(enabled = page != PAGE_HUB) { page = PAGE_HUB }

    when (page) {
        PAGE_HOME -> HomeScreenSettingsPage(state, onBack = { page = PAGE_HUB }, onOpenAdvancedIcons = { page = PAGE_ADVANCED_ICONS })
        PAGE_DOCK -> DockSettingsPage(state) { page = PAGE_HUB }
        PAGE_DRAWER -> DrawerSettingsPage(state) { page = PAGE_HUB }
        PAGE_FOLDERS -> FoldersSettingsPage(state) { page = PAGE_HUB }
        PAGE_SEARCH -> SearchSettingsPage(
            state = state,
            onBack = { page = PAGE_HUB },
            onOpenSearchProvider = { page = PAGE_SEARCH_PROVIDER },
        )
        PAGE_GESTURES -> GesturesSettingsPage(state) { page = PAGE_HUB }
        PAGE_OPTIONAL -> OptionalFeaturesPage(state) { page = PAGE_HUB }
        PAGE_DEFAULTS -> DefaultAppsPage(state) { page = PAGE_HUB }
        PAGE_ADVANCED_ICONS -> AdvancedIconSettingsPage(state) { page = PAGE_HUB }
        PAGE_BACKUP -> BackupSettingsPage(state) { page = PAGE_HUB }
        PAGE_SEARCH_PROVIDER -> SearchProviderPage(state) { page = PAGE_HUB }
        PAGE_ICON_SHAPE -> IconShapePage(state) { page = PAGE_HUB }
        PAGE_ACCENT -> AccentColourPage(state) { page = PAGE_HUB }
        PAGE_GLANCE -> AtAGlancePage(state) { page = PAGE_HUB }
        PAGE_SEARCHBAR -> SearchBarPage(state) { page = PAGE_HUB }
        PAGE_ABOUT -> AboutPage { page = PAGE_HUB }
        PAGE_STYLE -> StyleSettingsPage(
            state = state,
            onOpenPage = { page = it },
            onBack = { page = PAGE_HUB },
            onOpenBackup = { page = PAGE_BACKUP },
            onOpenIconShape = { page = PAGE_ICON_SHAPE },
            onOpenAccent = { page = PAGE_ACCENT },
            onOpenGlance = { page = PAGE_GLANCE },
            onOpenSearchBar = { page = PAGE_SEARCHBAR },
            onOpenAbout = { page = PAGE_ABOUT },
        )
        else -> SettingsHub(
            state = state,
            widgetHost = widgetHost,
            isDefaultHome = isDefaultHome,
            onOpenHomeSettings = onOpenHomeSettings,
            onBack = onBack,
            onOpenPage = { page = it },
        )
    }
}

@Composable
private fun SettingsHub(
    state: LauncherState,
    widgetHost: AppWidgetHost,
    isDefaultHome: Boolean,
    onOpenHomeSettings: () -> Unit,
    onBack: () -> Unit,
    onOpenPage: (Int) -> Unit,
) {
    val context = LocalContext.current
    val hidden = state.hiddenApps()
    var showWidgetPicker by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val needle = query.trim().lowercase()

    /** True when the row's title matches the settings search, or nothing is typed. */
    fun matches(title: String): Boolean =
        needle.isEmpty() || title.lowercase().contains(needle)

    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val wrote = try {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(state.prefs.exportJson().toByteArray())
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
        // Reload every cached preference from disk.
        if (restored) (context as? android.app.Activity)?.recreate()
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
            SettingsStyleSwitch(
                onStyle = false,
                onSettings = { },
                onStyleClick = { onOpenPage(PAGE_STYLE) },
            )

            // ---- default home
            SectionHeader(text = stringResource(R.string.settings_group_general))
            if (matches(stringResource(R.string.settings_set_home))) {
                NavRow(
                    title = stringResource(R.string.settings_set_home),
                    caption = stringResource(
                        if (isDefaultHome) R.string.settings_is_home else R.string.settings_not_home,
                    ),
                    onClick = onOpenHomeSettings,
                )

                // ---- one entry per page
                Spacer(modifier = Modifier.height(20.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    placeholder = { Text(text = stringResource(R.string.settings_search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    singleLine = true,
                )
                SectionHeader(text = stringResource(R.string.settings_group_customise))
                NavRow(
                    title = stringResource(R.string.settings_page_home),
                    caption = stringResource(R.string.settings_page_home_note),
                    onClick = { onOpenPage(PAGE_HOME) },
                )
            }
            if (matches(stringResource(R.string.settings_page_dock))) {
                NavRow(
                    title = stringResource(R.string.settings_page_dock),
                    caption = stringResource(R.string.settings_page_dock_note),
                    onClick = { onOpenPage(PAGE_DOCK) },
                )
            }
            if (matches(stringResource(R.string.settings_page_drawer))) {
                NavRow(
                    title = stringResource(R.string.settings_page_drawer),
                    caption = stringResource(R.string.settings_page_drawer_note),
                    onClick = { onOpenPage(PAGE_DRAWER) },
                )
            }
            if (matches(stringResource(R.string.settings_page_folders))) {
                NavRow(
                    title = stringResource(R.string.settings_page_folders),
                    caption = stringResource(R.string.settings_page_folders_note),
                    onClick = { onOpenPage(PAGE_FOLDERS) },
                )
            }
            if (matches(stringResource(R.string.settings_page_search))) {
                NavRow(
                    title = stringResource(R.string.settings_page_search),
                    caption = stringResource(R.string.settings_page_search_note),
                    onClick = { onOpenPage(PAGE_SEARCH) },
                )
            }
            if (matches(stringResource(R.string.settings_page_gestures))) {
                NavRow(
                    title = stringResource(R.string.settings_page_gestures),
                    caption = stringResource(R.string.settings_page_gestures_note),
                    onClick = { onOpenPage(PAGE_GESTURES) },
                )
            }
            if (matches(stringResource(R.string.settings_page_defaults))) {
                NavRow(
                    title = stringResource(R.string.settings_page_defaults),
                    caption = stringResource(R.string.settings_page_defaults_note),
                    onClick = { onOpenPage(PAGE_DEFAULTS) },
                )
            }
            if (matches(stringResource(R.string.settings_optional))) {
                NavRow(
                    title = stringResource(R.string.settings_optional),
                    caption = stringResource(R.string.settings_optional_hub_note),
                    onClick = { onOpenPage(PAGE_OPTIONAL) },
                )
            }

            // ---- widgets and appearance
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(text = stringResource(R.string.settings_group_search))
            NavRow(
                title = "At a Glance",
                caption = "What the clock area shows",
                onClick = { onOpenPage(PAGE_GLANCE) },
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
            NavRow(
                title = stringResource(R.string.settings_appearance),
                caption = stringResource(R.string.settings_appearance_note),
                onClick = { context.startActivity(Signature.appearance(context)) },
            )

            // ---- privacy and backup
            Spacer(modifier = Modifier.height(20.dp))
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
        WidgetPickerSheet(
            host = widgetHost,
            onDismiss = { showWidgetPicker = false },
            onBound = { id -> state.widgets.add(id) },
        )
    }
}
