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
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(items = providers) { provider ->
                        Text(
                            text = provider.loadLabel(context.packageManager),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { choose(provider) }
                                .padding(vertical = 14.dp, horizontal = 4.dp),
                        )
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
