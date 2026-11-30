package com.nijatva.launcher.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.AppEntry
import com.nijatva.launcher.data.LauncherState

/**
 * Universal search: installed apps, the suite's apps, and — only when the user turned it
 * on in Settings — a web search they can tap.
 *
 * Nothing is sent anywhere until that last row is tapped, and the query travels in an
 * intent to whatever browser the user already chose.
 */
@Composable
fun SearchScreen(
    state: LauncherState,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }
    val focus = remember { FocusRequester() }

    val results = state.search(query)
    val nijatvaResults = results.filter { it.isNijatva }
    val showWeb = state.prefs.webSearch && query.isNotBlank() && state.canWebSearch()

    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.nj_back),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            SearchField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }

        when {
            query.isBlank() -> Hint(
                text = stringResource(R.string.search_hint_idle),
                icon = true,
            )

            results.isEmpty() && !showWeb -> Hint(
                text = stringResource(R.string.launcher_no_results, query.trim()),
                icon = false,
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (nijatvaResults.isNotEmpty()) {
                    item { GroupLabel(text = stringResource(R.string.search_group_nijatva)) }
                }
                listItems(items = nijatvaResults, key = { "nj-${it.key}" }) { entry ->
                    AppRow(
                        entry = entry,
                        onClick = { openApp(context, state, entry) },
                        onLongClick = { actionTarget = entry },
                    )
                }

                val others = results.filterNot { it.isNijatva }
                if (others.isNotEmpty()) {
                    item { GroupLabel(text = stringResource(R.string.search_group_apps)) }
                }
                listItems(items = others, key = { "app-${it.key}" }) { entry ->
                    AppRow(
                        entry = entry,
                        onClick = { openApp(context, state, entry) },
                        onLongClick = { actionTarget = entry },
                    )
                }

                if (showWeb) {
                    item {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        WebSearchRow(
                            query = query,
                            onClick = { context.startActivity(state.webSearchIntent(query)) },
                        )
                    }
                }
            }
        }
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
private fun GroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun WebSearchRow(query: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.search_web, query.trim()),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun Hint(text: String, icon: Boolean) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}
