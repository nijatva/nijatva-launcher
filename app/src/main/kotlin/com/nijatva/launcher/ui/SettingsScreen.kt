package com.nijatva.launcher.ui

import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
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
private const val PAGE_HIDDEN = 17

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
        PAGE_HIDDEN -> HiddenAppsPage(state) { page = PAGE_HUB }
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

    var menuOpen by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 8.dp),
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
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.settings_appearance)) },
                        onClick = {
                            menuOpen = false
                            context.startActivity(Signature.appearance(context))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.settings_developer)) },
                        onClick = {
                            menuOpen = false
                            context.startActivity(Signature.developer(context))
                        },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!isDefaultHome) {
                HubRow(
                    Icons.Default.Info,
                    stringResource(R.string.settings_set_home),
                    stringResource(R.string.settings_not_home),
                    onOpenHomeSettings,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            val top = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
            val end = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
            HubRow(Icons.Default.Build, "General", "Colours, icon shape, style", { onOpenPage(PAGE_STYLE) }, top)
            HubRow(Icons.Default.Home, "Home screen", "Grid, icons", { onOpenPage(PAGE_HOME) })
            HubRow(Icons.Default.Face, "At a Glance", "What to show", { onOpenPage(PAGE_GLANCE) })
            HubRow(Icons.Default.Star, "Dock", "Icon count, background", { onOpenPage(PAGE_DOCK) })
            HubRow(Icons.Default.Menu, "App drawer", "Column count, icons", { onOpenPage(PAGE_DRAWER) })
            HubRow(Icons.Default.Search, "Search bar", "Search provider, web search", { onOpenPage(PAGE_SEARCH) })
            HubRow(Icons.AutoMirrored.Filled.List, "Folders", "Appearance and columns", { onOpenPage(PAGE_FOLDERS) })
            HubRow(Icons.Default.ThumbUp, "Gestures", "Taps and swipes", { onOpenPage(PAGE_GESTURES) })
            HubRow(Icons.Default.Lock, "Hidden apps", "${hidden.size} hidden", { onOpenPage(PAGE_HIDDEN) })
            HubRow(Icons.Default.Check, "Default apps", "Phone, browser, camera", { onOpenPage(PAGE_DEFAULTS) })
            HubRow(Icons.Default.Settings, "Optional features", "Contacts and files in search", { onOpenPage(PAGE_OPTIONAL) })
            HubRow(Icons.Default.Refresh, "Backup and restore", "Save current setup, restore backups", { onOpenPage(PAGE_BACKUP) })
            HubRow(Icons.Default.Info, "About", "Nijatva Launcher", { onOpenPage(PAGE_ABOUT) }, end)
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

@Composable
private fun HubRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    caption: String,
    onClick: () -> Unit,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(4.dp),
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HiddenAppsPage(state: LauncherState, onBack: () -> Unit) {
    val hidden = state.hiddenApps()
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding()
            .verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        TextButton(onClick = onBack) { Text(stringResource(R.string.nj_back)) }
        if (hidden.isEmpty()) {
            Text(stringResource(R.string.settings_hidden_empty), color = MaterialTheme.colorScheme.onBackground)
        }
        for (entry in hidden) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppIcon(entry = entry, size = 32.dp)
                Text(entry.label, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                TextButton(onClick = { state.prefs.show(entry.key) }) {
                    Text(stringResource(R.string.settings_show))
                }
            }
        }
    }
}
