package com.nijatva.launcher.ui

import android.os.Process
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.AppEntry
import com.nijatva.launcher.data.LauncherState
import kotlinx.coroutines.launch

private const val FILTER_ALL = 0
private const val FILTER_NIJATVA = 1

/**
 * Every installed app, alphabetical, with the suite's own apps one chip away.
 *
 * When the device has a work profile, the drawer splits into Personal and Work, and a
 * letter strip on the right jumps through a long list.
 */
@Composable
fun AppDrawer(
    state: LauncherState,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val context = LocalContext.current
    var filter by remember { mutableIntStateOf(FILTER_ALL) }
    var profileIndex by remember { mutableIntStateOf(0) }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }

    val profiles = remember(state.apps) { state.profiles() }
    val activeProfile = profiles.getOrNull(profileIndex) ?: Process.myUserHandle()
    val base = if (profiles.size > 1) state.appsForProfile(activeProfile) else state.visibleApps()
    val nijatva = base.filter { it.isNijatva }
    val shown = if (filter == FILTER_NIJATVA) nijatva else base

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val letters = remember(shown) {
        shown.mapNotNull { it.label.firstOrNull()?.uppercaseChar() }
            .filter { it.isLetterOrDigit() }
            .distinct()
            .sorted()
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
                text = stringResource(R.string.drawer_title, base.size),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.launcher_search_hint),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (profiles.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = profileIndex == 0,
                    onClick = { profileIndex = 0 },
                    label = { Text(text = stringResource(R.string.drawer_personal)) },
                )
                FilterChip(
                    selected = profileIndex == 1,
                    onClick = { profileIndex = 1 },
                    label = { Text(text = stringResource(R.string.drawer_work)) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = filter == FILTER_ALL,
                onClick = { filter = FILTER_ALL },
                label = { Text(text = stringResource(R.string.drawer_all, base.size)) },
            )
            FilterChip(
                selected = filter == FILTER_NIJATVA,
                onClick = { filter = FILTER_NIJATVA },
                label = { Text(text = stringResource(R.string.drawer_nijatva, nijatva.size)) },
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (shown.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.launcher_no_apps),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 34.dp, top = 8.dp, bottom = 8.dp),
                ) {
                    listItems(items = shown, key = { it.key }) { entry ->
                        AppRow(
                            entry = entry,
                            onClick = { openApp(context, state, entry) },
                            onLongClick = { actionTarget = entry },
                            showPackageName = state.prefs.showPackageNames,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    for (letter in letters) {
                        Text(
                            text = letter.toString(),
                            fontSize = 11.sp,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .width(22.dp)
                                .clickable {
                                    val index = shown.indexOfFirst {
                                        it.label.firstOrNull()?.uppercaseChar() == letter
                                    }
                                    if (index >= 0) {
                                        scope.launch { listState.scrollToItem(index) }
                                    }
                                }
                                .padding(vertical = 2.dp),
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
            source = AppSource.DRAWER,
            onOpen = { openApp(context, state, target) },
            onDismiss = { actionTarget = null },
        )
    }
}
