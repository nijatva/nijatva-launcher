package com.nijatva.launcher.ui

import androidx.compose.material.icons.filled.KeyboardArrowUp
import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nijatva.launcher.R
import com.nijatva.launcher.helper.WidgetLabels

/**
 * Real widgets, hosted through AppWidgetHost — not a drawing that looks like one.
 *
 * The strip only draws; adding and removing live in Settings, so a long press on a
 * widget reaches the widget itself instead of a menu this launcher stole from it.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun WidgetStrip(
    host: AppWidgetHost,
    ids: List<Int>,
    cornerRadius: Int = 16,
    heights: Map<Int, Int> = emptyMap(),
    onLongPress: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (id in ids) {
            key(id) {
                // Three honest sizes, not a free drag: a stacked strip has one width and a
                // height the user picks.
                val level = (heights[id] ?: 1).coerceIn(1, 3)
                val height = when (level) {
                    3 -> 220.dp
                    2 -> 140.dp
                    else -> 76.dp
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height)
                        .clip(RoundedCornerShape(cornerRadius.dp))
                        .combinedClickable(
                            onClick = { },
                            onLongClick = { onLongPress(id) },
                        ),
                    factory = { ctx -> widgetView(ctx, host, manager, id) },
                )
            }
        }
    }
}

private fun widgetView(
    context: Context,
    host: AppWidgetHost,
    manager: AppWidgetManager,
    id: Int,
): View {
    val info: AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)
    val hosted = if (info != null) host.createView(context, id, info) else null
    if (hosted != null) return hosted

    // The provider was uninstalled while its ID stayed in our store. Say so instead of
    // drawing an empty box, and let Settings release the ID.
    return TextView(context).apply {
        text = context.getString(R.string.widget_unavailable)
        setTextColor(0xFF9A9CA1.toInt())
        setPadding(24, 24, 24, 24)
    }
}

/**
 * Every widget on the device, grouped by the app that makes it.
 *
 * The reference groups them the same way: one row per app with a count, opening to the
 * widgets themselves. A flat list of provider labels says "Search" six times and tells you
 * nothing about which app it came from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerSheet(
    host: AppWidgetHost,
    onDismiss: () -> Unit,
    onBound: (Int) -> Unit,
) {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }
    val launcherApps = remember(context) {
        context.getSystemService(android.content.pm.LauncherApps::class.java)
    }
    val profiles = remember(context) {
        runCatching { launcherApps?.profiles }.getOrNull().orEmpty()
            .ifEmpty { listOf(android.os.Process.myUserHandle()) }
    }
    var tab by remember { mutableStateOf(0) }
    val user = profiles.getOrNull(tab) ?: profiles.first()
    var query by remember { mutableStateOf("") }
    var pendingId by remember { mutableStateOf<Int?>(null) }
    var openPackage by remember { mutableStateOf<String?>(null) }

    val binder = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val id = pendingId
        pendingId = null
        if (id != null) {
            if (result.resultCode == Activity.RESULT_OK) onBound(id) else host.deleteAppWidgetId(id)
        }
        onDismiss()
    }

    fun choose(provider: AppWidgetProviderInfo) {
        val id = host.allocateAppWidgetId()
        if (manager.bindAppWidgetIdIfAllowed(id, provider.profile, provider.provider, null)) {
            onBound(id)
            onDismiss()
        } else {
            pendingId = id
            binder.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile),
            )
        }
    }

    val pm = context.packageManager
    val dpi = context.resources.displayMetrics.densityDpi
    val density = context.resources.displayMetrics.density
    val needle = query.trim().lowercase()
    val grouped = remember(user, needle) {
        runCatching { manager.getInstalledProvidersForProfile(user) }.getOrNull().orEmpty()
            .groupBy { it.provider.packageName }
            .map { (pkg, list) -> Triple(pkg, WidgetLabels.labelFor(context, pkg), list) }
            .filter { needle.isEmpty() || it.second.lowercase().contains(needle) }
            .sortedBy { it.second.lowercase() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Text(
            text = "Widgets",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(
                            text = "Search",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    inner()
                },
            )
        }

        if (profiles.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                listOf("Personal", "Work").forEachIndexed { index, label ->
                    val selected = tab == index
                    Text(
                        text = label,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            )
                            .clickable {
                                tab = index
                                openPackage = null
                            }
                            .padding(vertical = 14.dp),
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(12.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(items = grouped, key = { it.first }) { (pkg, appLabel, entries) ->
                val open = openPackage == pkg
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openPackage = if (open) null else pkg }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val icon = remember(pkg, user) {
                            runCatching {
                                val drawable = launcherApps?.getActivityList(pkg, user)
                                    ?.firstOrNull()?.getBadgedIcon(0)
                                    ?: pm.getApplicationIcon(pkg)
                                drawable.toBitmap(width = 96, height = 96).asImageBitmap()
                            }.getOrNull()
                        }
                        if (icon != null) {
                            Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(48.dp))
                        }
                        Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
                            Text(
                                text = appLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${entries.size} widget" + if (entries.size == 1) "" else "s",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = if (open) {
                                Icons.Default.KeyboardArrowUp
                            } else {
                                Icons.Default.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (open) {
                        for (pair in entries.chunked(2)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (provider in pair) {
                                    val preview = remember(provider) {
                                        runCatching {
                                            val drawable = provider.loadPreviewImage(context, dpi)
                                                ?: provider.loadIcon(context, dpi)
                                            drawable.toBitmap().asImageBitmap()
                                        }.getOrNull()
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { choose(provider) }
                                            .padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        if (preview != null) {
                                            Image(
                                                bitmap = preview,
                                                contentDescription = null,
                                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                                modifier = Modifier.fillMaxWidth().height(130.dp),
                                            )
                                        }
                                        Text(
                                            text = provider.loadLabel(pm),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        )
                                        Text(
                                            text = "${cells(provider.minWidth, density)} × ${cells(provider.minHeight, density)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Android's rule of thumb for how many cells a widget of this size needs. */
private fun cells(sizePx: Int, density: Float): Int =
    ((sizePx / density + 30) / 70).toInt().coerceAtLeast(1)
