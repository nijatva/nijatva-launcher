package com.nijatva.launcher.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material.icons.filled.Check
import com.nijatva.launcher.data.IconPacks
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.nijatva.launcher.R
import kotlin.math.roundToInt
import com.nijatva.launcher.data.LauncherPrefs
import com.nijatva.launcher.data.LauncherState
import com.nijatva.signature.Signature

/** One settings page: a title, a back arrow and a scrolling body. */
@Composable
fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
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
                .padding(horizontal = 16.dp)
                // The gap belongs inside the scroll, not beside it: a Spacer after the
                // column cannot be scrolled to, so the last control sat under the gesture
                // bar and the chips at the bottom of Search were cut off.
                .padding(bottom = 48.dp)
                .navigationBarsPadding(),
            content = content,
        )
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
fun HomeScreenSettingsPage(
    state: LauncherState,
    onBack: () -> Unit,
    onOpenAdvancedIcons: () -> Unit = {},
) {
    var confirmClear by remember { mutableStateOf(false) }

    SettingsPage(title = stringResource(R.string.settings_page_home), onBack = onBack) {
        HomePreview(prefs = state.prefs, modifier = Modifier.padding(bottom = 12.dp))

        SectionHeader(text = stringResource(R.string.settings_group_layout))
        Stepper(
            title = stringResource(R.string.settings_columns_label),
            value = state.prefs.columns,
            min = LauncherPrefs.MIN_COLUMNS,
            max = LauncherPrefs.MAX_COLUMNS,
            suffix = "",
            onChange = { state.prefs.setColumnCount(it) },
        )
        ToggleRow(
            title = "Minimal home",
            caption = "One page, no dock, no app bar — only what you place here",
            checked = state.prefs.minimalMode,
            onChange = { state.prefs.toggleMinimalMode(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_rows_label),
            value = state.prefs.rows,
            min = LauncherPrefs.MIN_ROWS,
            max = LauncherPrefs.MAX_ROWS,
            suffix = "",
            onChange = { state.prefs.setRowCount(it) },
        )
        ToggleRow(
            title = "Infinite scroll",
            caption = "The last page leads back to the first",
            checked = state.prefs.infiniteScroll,
            onChange = { state.prefs.toggleInfiniteScroll(it) },
        )
        Stepper(
            title = "Padding",
            value = state.prefs.gridPadding,
            min = 0,
            max = 32,
            suffix = "dp",
            onChange = { state.prefs.changeGridPadding(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_icon_size),
            value = state.prefs.iconSize,
            min = LauncherPrefs.MIN_ICON_SIZE,
            max = LauncherPrefs.MAX_ICON_SIZE,
            suffix = "%",
            onChange = { state.prefs.setIconScale(it) },
        )

        IconPackRow(state = state)
        ActionRow(
            title = stringResource(R.string.settings_advanced_icons),
            caption = stringResource(R.string.advanced_always_reload_note),
            onClick = onOpenAdvancedIcons,
        )
        Stepper(
            title = stringResource(R.string.settings_label_size),
            value = state.prefs.labelSize,
            min = LauncherPrefs.MIN_LABEL_SIZE,
            max = LauncherPrefs.MAX_LABEL_SIZE,
            suffix = "%",
            onChange = { state.prefs.setLabelScale(it) },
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
            title = stringResource(R.string.settings_line_pagination),
            caption = stringResource(R.string.settings_line_pagination_note),
            checked = state.prefs.linePagination,
            onChange = { state.prefs.setPaginationStyle(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_hide_status),
            caption = stringResource(R.string.settings_hide_status_note),
            checked = state.prefs.hideStatusBar,
            onChange = { state.prefs.setStatusBarHidden(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_animations),
            caption = stringResource(R.string.settings_animations_note),
            checked = !state.prefs.disableAnimations,
            onChange = { state.prefs.setAnimationsEnabled(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_rotation),
            caption = stringResource(R.string.settings_rotation_note),
            checked = state.prefs.allowRotation,
            onChange = { state.prefs.setRotationAllowed(it) },
        )
        SliderRow(
            title = stringResource(R.string.settings_widget_radius),
            value = state.prefs.widgetRadius,
            min = 0,
            max = 40,
            suffix = "dp",
            onChange = { state.prefs.setWidgetCornerRadius(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_glance),
            caption = stringResource(R.string.settings_glance_note),
            checked = state.prefs.showGlance,
            onChange = { state.prefs.setGlance(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_glance_card),
            caption = stringResource(R.string.settings_glance_card_note),
            checked = state.prefs.glanceCard,
            onChange = { state.prefs.setCardGlance(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_glance_date),
            caption = stringResource(R.string.settings_glance_card_note),
            checked = state.prefs.glanceDate,
            onChange = { state.prefs.setCardDate(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_glance_time),
            caption = stringResource(R.string.settings_glance_card_note),
            checked = state.prefs.glanceTime,
            onChange = { state.prefs.setCardTime(it) },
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
        DrawerModeCards(
            withDrawer = state.prefs.separateDrawer,
            onSelect = { state.prefs.setSeparateDrawerMode(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_search_bottom),
            caption = stringResource(R.string.settings_search_bottom_note),
            checked = state.prefs.searchAtBottom,
            onChange = { state.prefs.setSearchPosition(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_add_new),
            caption = stringResource(R.string.settings_add_new_note),
            checked = state.prefs.addNewApps,
            onChange = { state.prefs.setAddNewToHome(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_suggestions),
            caption = stringResource(R.string.settings_suggestions_note),
            checked = state.prefs.showSuggestions,
            onChange = { state.prefs.setSuggestions(it) },
        )
        ActionRow(
            title = stringResource(R.string.settings_autofill),
            caption = stringResource(R.string.settings_autofill_note),
            onClick = { state.autofillHome() },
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
        SettingCard {
            Stepper(
                title = "Dock icons",
                value = state.prefs.dockCount,
                min = com.nijatva.launcher.data.LauncherPrefs.MIN_DOCK,
                max = com.nijatva.launcher.data.LauncherPrefs.DOCK_MAX,
                suffix = "",
                onChange = { state.prefs.setDockSize(it) },
            )
            CardDivider()
            ToggleRow(
                title = "Show labels",
                caption = "Names under the dock icons",
                checked = state.prefs.dockLabels,
                onChange = { state.prefs.toggleDockLabels(it) },
            )
        }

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
        Stepper(
            title = stringResource(R.string.settings_dock_padding),
            value = state.prefs.dockPadding,
            min = 0,
            max = 200,
            suffix = "%",
            onChange = { state.prefs.setDockBottomPadding(it) },
        )
        SliderRow(
            title = stringResource(R.string.settings_dock_icon),
            value = state.prefs.dockIconSize,
            min = 70,
            max = 130,
            suffix = "%",
            onChange = { state.prefs.setDockIconScale(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_dock_background),
            caption = stringResource(R.string.settings_dock_background_note),
            checked = state.prefs.dockBackground,
            onChange = { state.prefs.setDockBackgroundVisible(it) },
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.dock_preview),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    if (state.prefs.dockBackground) {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    },
                )
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val sample = state.dockApps().take(state.prefs.dockCount)
            if (sample.isEmpty()) {
                Text(
                    text = stringResource(R.string.dock_preview_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                for (entry in sample) {
                    AppIcon(entry = entry, size = 40.dp)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SliderRow(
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
        SettingCard {
            ToggleRow(
                title = "Blurred wallpaper",
                caption = "A real blur behind the drawer, not a tint",
                checked = state.prefs.blurEnabled,
                onChange = { state.prefs.toggleBlur(it) },
            )
            CardDivider()
            Stepper(
                title = "Blur strength",
                value = state.prefs.blurRadius,
                min = 1,
                max = 25,
                suffix = "",
                onChange = { state.prefs.changeBlurRadius(it) },
            )
            CardDivider()
            ToggleRow(
                title = "Keep scroll position",
                caption = "Reopen the drawer where you left it",
                checked = state.prefs.keepScrollState,
                onChange = { state.prefs.toggleKeepScroll(it) },
            )
            CardDivider()
            ToggleRow(
                title = "Frequently used apps",
                caption = "A row of the apps you open most",
                checked = state.prefs.frequentlyUsed,
                onChange = { state.prefs.toggleFrequentlyUsed(it) },
            )
            CardDivider()
            ToggleRow(
                title = "Smart folders",
                caption = "Group apps by what they are for",
                checked = state.prefs.smartFolders,
                onChange = { state.prefs.toggleSmartFolders(it) },
            )
        }

        SectionHeader(text = "Suggestions")
        ToggleRow(
            title = stringResource(R.string.settings_drawer_grid),
            caption = stringResource(R.string.settings_drawer_grid_note),
            checked = state.prefs.drawerGrid,
            onChange = { state.prefs.setGridDrawer(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_drawer_columns),
            value = state.prefs.drawerColumns,
            min = 3,
            max = 6,
            suffix = "",
            onChange = { state.prefs.setGridColumns(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_show_package_names),
            caption = stringResource(R.string.settings_show_package_names_note),
            checked = state.prefs.showPackageNames,
            onChange = { state.prefs.setPackageNamesVisible(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_label_size),
            value = state.prefs.labelSize,
            min = LauncherPrefs.MIN_LABEL_SIZE,
            max = LauncherPrefs.MAX_LABEL_SIZE,
            suffix = "%",
            onChange = { state.prefs.setLabelScale(it) },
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
        SettingCard {
            Stepper(
                title = "Preview columns",
                value = state.prefs.folderColumns,
                min = 2,
                max = 4,
                suffix = "",
                onChange = { state.prefs.changeFolderColumns(it) },
            )
            CardDivider()
            Stepper(
                title = "Corner radius",
                value = state.prefs.folderRadius,
                min = 0,
                max = 32,
                suffix = "dp",
                onChange = { state.prefs.changeFolderRadius(it) },
            )
        }
        SectionHeader(text = "Colour")
        SettingCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val swatches = listOf(
                    0 to MaterialTheme.colorScheme.surfaceVariant,
                    0x33FFFFFF to androidx.compose.ui.graphics.Color(0x33FFFFFF),
                    0x332196F3 to androidx.compose.ui.graphics.Color(0x332196F3),
                    0x338E7CC3 to androidx.compose.ui.graphics.Color(0x338E7CC3),
                    0x332E9E4F to androidx.compose.ui.graphics.Color(0x332E9E4F),
                )
                for ((value, colour) in swatches) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(colour)
                            .clickable { state.prefs.changeFolderColour(value) }
                            .then(
                                if (state.prefs.folderColour == value) {
                                    Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.primary,
                                        androidx.compose.foundation.shape.CircleShape,
                                    )
                                } else {
                                    Modifier
                                }
                            ),
                    )
                }
            }
        }

        SectionHeader(text = stringResource(R.string.settings_page_folders))
        ToggleRow(
            title = stringResource(R.string.settings_enlarged_folders),
            caption = stringResource(R.string.settings_enlarged_folders_note),
            checked = state.prefs.enlargedFolders,
            onChange = { state.prefs.setLargeFolders(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_folder_preview),
            value = state.prefs.folderPreview,
            min = 1,
            max = 3,
            suffix = "\u00D7" + state.prefs.folderPreview,
            onChange = { state.prefs.setPreviewSize(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_frosted),
            caption = stringResource(R.string.settings_frosted_note),
            checked = state.prefs.frosted,
            onChange = { state.prefs.setFrostedLook(it) },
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
fun SearchSettingsPage(
    state: LauncherState,
    onBack: () -> Unit,
    onOpenSearchProvider: () -> Unit = {},
) {
    SettingsPage(title = stringResource(R.string.settings_page_search), onBack = onBack) {
        ActionRow(
            title = "Search provider",
            caption = com.nijatva.launcher.data.SearchProviders.byId(state.prefs.searchProvider).label,
            onClick = onOpenSearchProvider,
        )
        SectionHeader(text = stringResource(R.string.settings_page_search))
        ToggleRow(
            title = stringResource(R.string.settings_web_search),
            caption = stringResource(R.string.settings_web_search_note),
            checked = state.prefs.webSearch,
            onChange = { state.prefs.setWebSearchEnabled(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_search_radius),
            value = state.prefs.searchBarRadius,
            min = 0,
            max = 26,
            suffix = "dp",
            onChange = { state.prefs.setSearchRadius(it) },
        )
        Stepper(
            title = stringResource(R.string.settings_search_opacity),
            value = state.prefs.searchBarOpacity,
            min = 0,
            max = 100,
            suffix = "%",
            onChange = { state.prefs.setSearchOpacity(it) },
        )
        ToggleRow(
            title = stringResource(R.string.settings_limit_row),
            caption = stringResource(R.string.settings_limit_row_note),
            checked = state.prefs.limitSearchRow,
            onChange = { state.prefs.setOneRowLimit(it) },
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.search_sources),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.search_sources_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ToggleRow(
            title = stringResource(R.string.search_source_apps),
            caption = stringResource(R.string.search_source_apps_note),
            checked = state.prefs.searchApps,
            onChange = { state.prefs.setAppsInSearch(it) },
        )
        ToggleRow(
            title = stringResource(R.string.search_source_shortcuts),
            caption = stringResource(R.string.search_source_shortcuts_note),
            checked = state.prefs.searchShortcutsOn,
            onChange = { state.prefs.setSearchShortcuts(it) },
        )
        ToggleRow(
            title = stringResource(R.string.search_source_calc),
            caption = stringResource(R.string.search_source_calc_note),
            checked = state.prefs.searchCalc,
            onChange = { state.prefs.setSearchCalculator(it) },
        )
        ToggleRow(
            title = stringResource(R.string.search_source_history),
            caption = stringResource(R.string.search_source_history_note),
            checked = state.prefs.searchHistory,
            onChange = { state.prefs.setHistoryOn(it) },
        )
        if (state.prefs.recentQueries.isNotEmpty()) {
            ActionRow(
                title = stringResource(R.string.search_clear_history),
                caption = stringResource(R.string.search_clear_history_note),
                onClick = { state.prefs.clearRecentQueries() },
            )
        }
        ToggleRow(
            title = stringResource(R.string.settings_frosted),
            caption = stringResource(R.string.settings_frosted_note),
            checked = state.prefs.frosted,
            onChange = { state.prefs.setFrostedLook(it) },
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.settings_search_engine),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.settings_search_engine_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        // With web search off the engine has nothing to answer, so the chips say so instead
        // of staying tappable and doing nothing.
        val enginesEnabled = state.prefs.webSearch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .alpha(if (enginesEnabled) 1f else 0.45f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val engines = listOf(
                R.string.engine_system,
                R.string.engine_ddg,
                R.string.engine_startpage,
                R.string.engine_custom,
            )
            engines.forEachIndexed { index, label ->
                FilterChip(
                    selected = state.prefs.searchEngine == index,
                    enabled = enginesEnabled,
                    onClick = { state.prefs.setSearchEngineChoice(index) },
                    label = { Text(text = stringResource(label)) },
                )
            }
        }
        if (state.prefs.searchEngine == 3) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.prefs.customSearchUrl,
                onValueChange = { state.prefs.setSearchUrl(it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.settings_custom_url)) },
                placeholder = { Text(text = "https://example.com/search?q=%s") },
                singleLine = true,
            )
            Text(
                text = stringResource(R.string.settings_custom_url_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
    var picking by remember { mutableStateOf<String?>(null) }

    SettingsPage(title = stringResource(R.string.settings_page_gestures), onBack = onBack) {
        SectionHeader(text = stringResource(R.string.settings_page_gestures))
        GestureRow(
            title = stringResource(R.string.gesture_double_tap),
            value = state.prefs.doubleTapAction,
            onClick = { picking = "double" },
        )
        GestureRow(
            title = stringResource(R.string.gesture_swipe_up),
            value = state.prefs.swipeUpAction,
            onClick = { picking = "up" },
        )
        GestureRow(
            title = stringResource(R.string.gesture_swipe_down),
            value = state.prefs.swipeDownAction,
            onClick = { picking = "down" },
        )
        GestureRow(
            title = stringResource(R.string.gesture_swipe_left),
            value = state.prefs.swipeLeftAction,
            onClick = { picking = "left" },
        )
        GestureRow(
            title = stringResource(R.string.gesture_swipe_right),
            value = state.prefs.swipeRightAction,
            onClick = { picking = "right" },
        )
        GestureRow(
            title = stringResource(R.string.gesture_pinch_in),
            value = state.prefs.pinchInAction,
            onClick = { picking = "pinchin" },
        )
        GestureRow(
            title = stringResource(R.string.gesture_pinch_out),
            value = state.prefs.pinchOutAction,
            onClick = { picking = "pinchout" },
        )
        Text(
            text = stringResource(R.string.settings_gestures_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }

    when (picking) {
        "double" -> GesturePickerSheet(
            title = stringResource(R.string.gesture_double_tap),
            current = state.prefs.doubleTapAction,
            onPick = { state.prefs.setDoubleTap(it) },
            onDismiss = { picking = null },
        )
        "up" -> GesturePickerSheet(
            title = stringResource(R.string.gesture_swipe_up),
            current = state.prefs.swipeUpAction,
            onPick = { state.prefs.setSwipeUp(it) },
            onDismiss = { picking = null },
        )
        "down" -> GesturePickerSheet(
            title = stringResource(R.string.gesture_swipe_down),
            current = state.prefs.swipeDownAction,
            onPick = { state.prefs.setSwipeDown(it) },
            onDismiss = { picking = null },
        )
        "left" -> GesturePickerSheet(
            title = stringResource(R.string.gesture_swipe_left),
            current = state.prefs.swipeLeftAction,
            onPick = { state.prefs.setSwipeLeft(it) },
            onDismiss = { picking = null },
        )
        "right" -> GesturePickerSheet(
            title = stringResource(R.string.gesture_swipe_right),
            current = state.prefs.swipeRightAction,
            onPick = { state.prefs.setSwipeRight(it) },
            onDismiss = { picking = null },
        )
        "pinchin" -> GesturePickerSheet(
            title = stringResource(R.string.gesture_pinch_in),
            current = state.prefs.pinchInAction,
            onPick = { state.prefs.setPinchIn(it) },
            onDismiss = { picking = null },
        )
        "pinchout" -> GesturePickerSheet(
            title = stringResource(R.string.gesture_pinch_out),
            current = state.prefs.pinchOutAction,
            onPick = { state.prefs.setPinchOut(it) },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun GestureRow(title: String, value: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = gestureLabel(value),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------- optional features

/**
 * The one page where the launcher asks for anything beyond its own sandbox.
 *
 * Every switch here is off until the user turns it on, and the page says exactly what the
 * permission reads — so "private by design" stays a true sentence rather than a slogan.
 */
@Composable
fun OptionalFeaturesPage(state: LauncherState, onBack: () -> Unit) {
    val context = LocalContext.current
    val granted = NotificationManagerCompat.getEnabledListenerPackages(context)
        .contains(context.packageName)

    SettingsPage(title = stringResource(R.string.settings_optional), onBack = onBack) {
        SectionHeader(text = stringResource(R.string.settings_optional))
        Text(
            text = stringResource(R.string.settings_optional_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))

        ToggleRow(
            title = stringResource(R.string.settings_badges),
            caption = stringResource(R.string.settings_badges_note),
            checked = state.prefs.badgesEnabled,
            onChange = { enabled ->
                state.prefs.setBadges(enabled)
                if (enabled && !granted) {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                    )
                }
            },
        )

        if (state.prefs.badgesEnabled) {
            ActionRow(
                title = stringResource(R.string.settings_badges_access),
                caption = stringResource(
                    if (granted) R.string.settings_badges_granted else R.string.settings_badges_missing,
                ),
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
            )
        }

        val contactsGranted = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_CONTACTS,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val contactsLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
        ) { grantedNow ->
            state.prefs.setContactsInSearch(grantedNow)
        }

        ToggleRow(
            title = "Contacts in search",
            caption = if (contactsGranted) {
                "Names and numbers appear in search results"
            } else {
                "Off. Turning this on asks for the contacts permission."
            },
            checked = contactsGranted && state.prefs.contactsInSearch,
            onChange = { enabled ->
                if (enabled && !contactsGranted) {
                    contactsLauncher.launch(android.Manifest.permission.READ_CONTACTS)
                } else {
                    state.prefs.setContactsInSearch(enabled)
                }
            },
        )

        val mediaPermissions = com.nijatva.launcher.data.LocalSearch.mediaPermissions()
        val filesGranted = mediaPermissions.all {
            androidx.core.content.ContextCompat.checkSelfPermission(context, it) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        val filesLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
        ) { result ->
            state.prefs.setFilesInSearch(result.values.all { it })
        }

        ToggleRow(
            title = "Photos and video in search",
            caption = if (filesGranted) {
                "Pictures and clips appear in search results"
            } else {
                "Off. Turning this on asks for the media permission."
            },
            checked = filesGranted && state.prefs.filesInSearch,
            onChange = { enabled ->
                if (enabled && !filesGranted) {
                    filesLauncher.launch(mediaPermissions)
                } else {
                    state.prefs.setFilesInSearch(enabled)
                }
            },
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.settings_optional_what),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The Standard / With drawer pair, drawn as two little phones. */
@Composable
fun DrawerModeCards(withDrawer: Boolean, onSelect: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModeCard(
            label = stringResource(R.string.mode_standard),
            selected = !withDrawer,
            hasDrawer = false,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(false) },
        )
        ModeCard(
            label = stringResource(R.string.mode_with_drawer),
            selected = withDrawer,
            hasDrawer = true,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(true) },
        )
    }
}

@Composable
private fun ModeCard(
    label: String,
    selected: Boolean,
    hasDrawer: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                )
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)),
            )
            for (row in 0 until 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (column in 0 until 4) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (hasDrawer) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/** A label, a value and a slider: for the settings where a stepper feels clumsy. */
@Composable
fun SliderRow(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    suffix: String,
    onChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$value$suffix",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = (max - min - 1).coerceAtLeast(0),
        )
    }
}

// ---------------------------------------------------------------- style

/**
 * Everything that changes how the launcher looks, in one place.
 *
 * The Settings | Style pair at the top is the same switch the reference launchers use: the
 * first page is about behaviour, this one is about appearance.
 */
@Composable
fun StyleSettingsPage(
    state: LauncherState,
    onOpenPage: (Int) -> Unit,
    onBack: () -> Unit,
    onOpenBackup: () -> Unit = {},
    onOpenIconShape: () -> Unit = {},
    onOpenAccent: () -> Unit = {},
    onOpenGlance: () -> Unit = {},
    onOpenSearchBar: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
) {
    val context = LocalContext.current
    SettingsPage(title = stringResource(R.string.settings_style), onBack = onBack) {
        SettingsStyleSwitch(onStyle = true, onSettings = onBack, onStyleClick = { })

        SectionHeader(text = stringResource(R.string.settings_group_visuals))
        ActionRow(
            title = stringResource(R.string.settings_backup),
            caption = stringResource(R.string.backup_create_note),
            onClick = onOpenBackup,
        )
        ActionRow(
            title = "Icon shape",
            caption = "Square, rounded, squircle or circle",
            onClick = onOpenIconShape,
        )
        ActionRow(
            title = "Accent colour",
            caption = "Eight presets, or the system's own",
            onClick = onOpenAccent,
        )
        ActionRow(
            title = "At a Glance",
            caption = "Date, time and card style",
            onClick = onOpenGlance,
        )
        ActionRow(
            title = "Search bar",
            caption = "Radius, opacity and suggestions",
            onClick = onOpenSearchBar,
        )
        ActionRow(
            title = "About",
            caption = "Version and links",
            onClick = onOpenAbout,
        )
        NavRow(
            title = stringResource(R.string.settings_appearance),
            caption = stringResource(R.string.settings_appearance_note),
            onClick = { context.startActivity(Signature.appearance(context)) },
        )

        Spacer(modifier = Modifier.height(12.dp))
        SettingCard {
        Text(
            text = stringResource(R.string.settings_display_size),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.settings_display_size_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val sizes = listOf(
                Triple(R.string.size_small, 85, 85),
                Triple(R.string.size_standard, 100, 100),
                Triple(R.string.size_large, 115, 115),
            )
            sizes.forEach { (label, icon, text) ->
                FilterChip(
                    selected = state.prefs.iconSize == icon && state.prefs.labelSize == text,
                    onClick = {
                        state.prefs.setIconScale(icon)
                        state.prefs.setLabelScale(text)
                    },
                    label = { Text(text = stringResource(label)) },
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SliderRow(
            title = stringResource(R.string.settings_icon_size),
            value = state.prefs.iconSize,
            min = LauncherPrefs.MIN_ICON_SIZE,
            max = LauncherPrefs.MAX_ICON_SIZE,
            suffix = "%",
            onChange = { state.prefs.setIconScale(it) },
        )
        SliderRow(
            title = stringResource(R.string.settings_label_size),
            value = state.prefs.labelSize,
            min = LauncherPrefs.MIN_LABEL_SIZE,
            max = LauncherPrefs.MAX_LABEL_SIZE,
            suffix = "%",
            onChange = { state.prefs.setLabelScale(it) },
        )

        }
        Spacer(modifier = Modifier.height(12.dp))
        SettingCard {
        Text(
            text = stringResource(R.string.settings_icon_shape),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.settings_icon_shape_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val radii = listOf(
                R.string.shape_square to 0,
                R.string.shape_rounded to 16,
                R.string.shape_squircle to 34,
                R.string.shape_teardrop to 42,
                R.string.shape_circle to 50,
            )
            radii.forEach { (label, radius) ->
                FilterChip(
                    selected = state.prefs.iconRadius == radius,
                    onClick = { state.prefs.setCornerRadius(radius) },
                    label = { Text(text = stringResource(label)) },
                )
            }
        }
        SliderRow(
            title = stringResource(R.string.settings_corner_radius),
            value = state.prefs.iconRadius,
            min = 0,
            max = 50,
            suffix = "%",
            onChange = { state.prefs.setCornerRadius(it) },
        )

        }
        Spacer(modifier = Modifier.height(12.dp))
        SettingCard {
        Text(
            text = stringResource(R.string.settings_palette),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.settings_palette_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = state.prefs.accentPalette == 0,
                onClick = { state.prefs.setPalette(0) },
                label = { Text(text = stringResource(R.string.palette_system)) },
            )
            AccentPalettes.entries.forEachIndexed { index, entry ->
                FilterChip(
                    selected = state.prefs.accentPalette == index + 1,
                    onClick = { state.prefs.setPalette(index + 1) },
                    label = { Text(text = entry.first) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(entry.second)),
                        )
                    },
                )
            }
        }
        }

        Spacer(modifier = Modifier.height(16.dp))
        SectionHeader(text = stringResource(R.string.settings_group_layout))
        NavRow(
            title = stringResource(R.string.settings_page_home),
            caption = stringResource(R.string.settings_page_home_note),
            onClick = { onOpenPage(1) },
        )
        NavRow(
            title = stringResource(R.string.settings_page_dock),
            caption = stringResource(R.string.settings_page_dock_note),
            onClick = { onOpenPage(2) },
        )
        NavRow(
            title = stringResource(R.string.settings_page_folders),
            caption = stringResource(R.string.settings_page_folders_note),
            onClick = { onOpenPage(4) },
        )
        NavRow(
            title = stringResource(R.string.settings_page_search),
            caption = stringResource(R.string.settings_page_search_note),
            onClick = { onOpenPage(5) },
        )
    }
}

/** The Settings | Style pair. Two chips, one of them always selected. */
@Composable
fun SettingsStyleSwitch(onStyle: Boolean, onSettings: () -> Unit, onStyleClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = !onStyle,
            onClick = onSettings,
            label = { Text(text = stringResource(R.string.settings_tab_settings)) },
            modifier = Modifier.weight(1f),
        )
        FilterChip(
            selected = onStyle,
            onClick = onStyleClick,
            label = { Text(text = stringResource(R.string.settings_tab_style)) },
            modifier = Modifier.weight(1f),
        )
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


/**
 * The icon pack picker.
 *
 * Packs are read from the device — every installed app that publishes an appfilter — so a
 * phone with none installed says so instead of offering a fake list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPackRow(state: LauncherState) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val packs = remember(open) { IconPacks.available(context) }
    val current = remember(state.prefs.iconPack, packs) {
        IconPacks.labelFor(context, state.prefs.iconPack)
    }

    ActionRow(
        title = stringResource(R.string.settings_icon_pack),
        caption = current,
        onClick = { open = true },
    )

    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = stringResource(R.string.settings_icon_pack),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                SheetRow(
                    title = "System",
                    selected = state.prefs.iconPack.isBlank(),
                ) {
                    state.chooseIconPack("")
                    open = false
                }
                packs.forEach { (packageName, label) ->
                    SheetRow(
                        title = label,
                        selected = state.prefs.iconPack == packageName,
                    ) {
                        state.chooseIconPack(packageName)
                        open = false
                    }
                }
                if (packs.isEmpty()) {
                    Text(
                        text = "No icon packs installed. Install one from the Play Store and reopen this.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetRow(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}


/**
 * Advanced icon settings.
 *
 * These four exist because an icon pack never covers every app: the ones it misses would
 * otherwise sit next to themed icons looking wrong.
 */
@Composable
fun AdvancedIconSettingsPage(state: LauncherState, onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.settings_advanced_icons), onBack = onBack) {
        SettingCard {
            ToggleRow(
                title = stringResource(R.string.advanced_always_reload),
                caption = stringResource(R.string.advanced_always_reload_note),
                checked = state.prefs.alwaysReloadIcons,
                onChange = { state.prefs.setAlwaysReload(it) },
            )
            CardDivider()
            ToggleRow(
                title = stringResource(R.string.advanced_icon_shadow),
                caption = stringResource(R.string.advanced_icon_shadow_note),
                checked = state.prefs.iconShadow,
                onChange = { state.prefs.toggleIconShadow(it) },
            )
        }

        SectionHeader(text = stringResource(R.string.advanced_adaptive))

        SettingCard {
            ToggleRow(
                title = stringResource(R.string.advanced_reshape),
                caption = stringResource(R.string.advanced_reshape_note),
                checked = state.prefs.reshapeUnthemed,
                onChange = { state.prefs.toggleReshapeUnthemed(it) },
            )
            CardDivider()
            Stepper(
                title = stringResource(R.string.advanced_background_light),
                value = state.prefs.unthemedLightness,
                min = 0,
                max = 100,
                suffix = "%",
                onChange = { state.prefs.changeUnthemedLightness(it) },
            )
        }

        HomePreview(prefs = state.prefs, modifier = Modifier.padding(top = 12.dp))
    }
}


/**
 * Backup and restore.
 *
 * The launcher's whole state is already one JSON object, so a backup is that object written
 * to a file the user picks, and a restore is reading it back. No cloud, no account.
 */
@Composable
fun BackupSettingsPage(state: LauncherState, onBack: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }

    val createFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(state.prefs.exportJson().toByteArray())
            }
        }.onSuccess { message = "Backup saved" }
            .onFailure { message = "Could not save the backup" }
    }

    val openFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val restored = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                state.prefs.importJson(stream.readBytes().decodeToString())
            }
        }.getOrNull() ?: false
        message = if (restored) "Backup restored" else "That file is not a Nijatva backup"
        if (restored) state.refresh()
    }

    SettingsPage(title = stringResource(R.string.settings_backup), onBack = onBack) {
        SettingCard {
            ActionRow(
                title = stringResource(R.string.backup_create),
                caption = stringResource(R.string.backup_create_note),
                onClick = { createFile.launch("nijatva-launcher-backup.json") },
            )
            CardDivider()
            ActionRow(
                title = stringResource(R.string.backup_restore),
                caption = stringResource(R.string.backup_restore_note),
                onClick = { openFile.launch(arrayOf("application/json", "*/*")) },
            )
        }
        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}
