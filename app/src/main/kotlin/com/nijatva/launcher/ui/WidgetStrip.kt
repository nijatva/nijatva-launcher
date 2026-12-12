package com.nijatva.launcher.ui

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

/**
 * Real widgets, hosted through AppWidgetHost — not a drawing that looks like one.
 *
 * The strip only draws; adding and removing live in Settings, so a long press on a
 * widget reaches the widget itself instead of a menu this launcher stole from it.
 */
@Composable
fun WidgetStrip(host: AppWidgetHost, ids: List<Int>, cornerRadius: Int = 16) {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (id in ids) {
            key(id) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .clip(RoundedCornerShape(cornerRadius.dp)),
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
    val providers = remember(context) {
        runCatching { manager.installedProviders }.getOrDefault(emptyList())
    }
    var query by remember { mutableStateOf("") }
    var pendingId by remember { mutableStateOf<Int?>(null) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }

    val binder = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val id = pendingId
        pendingId = null
        if (id == null) {
            onDismiss()
            return@rememberLauncherForActivityResult
        }
        if (result.resultCode == Activity.RESULT_OK) onBound(id) else host.deleteAppWidgetId(id)
        onDismiss()
    }

    fun choose(provider: AppWidgetProviderInfo) {
        val id = host.allocateAppWidgetId()
        if (manager.bindAppWidgetIdIfAllowed(id, provider.provider)) {
            onBound(id)
            onDismiss()
        } else {
            pendingId = id
            binder.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider),
            )
        }
    }

    val pm = context.packageManager
    val needle = query.trim().lowercase()
    val grouped = remember(providers, needle) {
        providers
            .map { provider ->
                val pkg = provider.provider.packageName
                val appLabel = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrNull() ?: pkg
                Triple(provider, pkg, appLabel)
            }
            .filter { (_, _, appLabel) ->
                needle.isEmpty() || appLabel.lowercase().contains(needle)
            }
            .groupBy { it.second }
            .toList()
            .sortedBy { it.second.first().third.lowercase() }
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
            modifier = Modifier.padding(start = 24.dp, bottom = 12.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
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

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            items(items = grouped, key = { it.first }) { (pkg, entries) ->
                val appLabel = entries.first().third
                val open = expanded[pkg] == true

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded[pkg] = !open }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    runCatching { pm.getApplicationIcon(pkg) }.getOrNull()?.let { drawable ->
                        val bitmap = remember(drawable) {
                            runCatching {
                                drawable.toBitmap(width = 84, height = 84).asImageBitmap()
                            }.getOrNull()
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp),
                    ) {
                        Text(
                            text = appLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${entries.size} widget" + if (entries.size == 1) "" else "s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (open) {
                    for ((provider, _, _) in entries) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { choose(provider) }
                                .padding(start = 80.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = provider.loadLabel(pm),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
            }
        }
    }
}

@Composable
fun WidgetStrip(host: AppWidgetHost, ids: List<Int>, cornerRadius: Int = 16) {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (id in ids) {
            key(id) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .clip(RoundedCornerShape(cornerRadius.dp)),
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

/** Lists every widget provider on the device and binds the one the user taps. */
@Composable
fun WidgetPickerDialog(
    host: AppWidgetHost,
    onDismiss: () -> Unit,
    onBound: (Int) -> Unit,
) {
    val context = LocalContext.current
    val manager = remember(context) { AppWidgetManager.getInstance(context) }
    val providers = remember(context) {
        runCatching { manager.installedProviders }.getOrDefault(emptyList())
    }
    var pendingId by remember { mutableStateOf<Int?>(null) }

    val binder = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val id = pendingId
        pendingId = null
        if (id == null) {
            onDismiss()
            return@rememberLauncherForActivityResult
        }
        if (result.resultCode == Activity.RESULT_OK) {
            onBound(id)
        } else {
            // The system refused the bind: give the ID back rather than leak it.
            host.deleteAppWidgetId(id)
        }
        onDismiss()
    }

    fun choose(provider: AppWidgetProviderInfo) {
        val id = host.allocateAppWidgetId()
        if (manager.bindAppWidgetIdIfAllowed(id, provider.provider)) {
            onBound(id)
            onDismiss()
        } else {
            pendingId = id
            binder.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider),
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.widget_picker_title)) },
        text = {
            if (providers.isEmpty()) {
                Text(
                    text = stringResource(R.string.widget_picker_empty),
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                val pm = context.packageManager
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(items = providers) { provider ->
                        val appLabel = runCatching {
                            pm.getApplicationLabel(pm.getApplicationInfo(provider.provider.packageName, 0))
                                .toString()
                        }.getOrNull() ?: provider.provider.packageName
                        val widgetLabel = provider.loadLabel(pm)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { choose(provider) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            runCatching { pm.getApplicationIcon(provider.provider.packageName) }
                                .getOrNull()
                                ?.let { drawable ->
                                    val bitmap = remember(drawable) {
                                        runCatching {
                                            drawable.toBitmap(width = 72, height = 72).asImageBitmap()
                                        }.getOrNull()
                                    }
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .padding(end = 14.dp)
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                        )
                                    }
                                }
                            Column {
                                Text(
                                    text = appLabel,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = widgetLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.nj_cancel))
            }
        },
    )
}
