package com.nijatva.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.AppEntry
import com.nijatva.launcher.data.DefaultApps
import com.nijatva.launcher.data.LauncherState
import com.nijatva.launcher.data.PreferredApps
import com.nijatva.launcher.data.SuiteApps

/**
 * Default apps: the five system roles, and the launcher's own preferences.
 *
 * The order is deliberate. The suite comes first, because the question a user actually has
 * is "is my suite wired up?"; the system roles come next, because Android owns them and the
 * launcher can only ask; the rest is the list of things the launcher hands off.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefaultAppsPage(state: LauncherState, onBack: () -> Unit) {
    val context = LocalContext.current
    var picking by remember { mutableStateOf<PreferredApps.Category?>(null) }

    // Every installed suite app, so the first section can answer "what is wired to what".
    val suiteApps = remember(state.apps) {
        state.visibleApps().filter { SuiteApps.isSuite(it.packageName) }
    }

    SettingsPage(title = stringResource(R.string.settings_page_defaults), onBack = onBack) {
        // ---- 1. the suite
        SectionHeader(text = stringResource(R.string.defaults_suite))
        Text(
            text = stringResource(R.string.defaults_suite_note, suiteApps.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))

        if (suiteApps.isEmpty()) {
            Text(
                text = stringResource(R.string.defaults_suite_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            SettingCard {
                for ((index, entry) in suiteApps.withIndex()) {
                    if (index > 0) CardDivider()
                    val roles = rolesOf(context, entry.packageName)
                    AppRow(
                        entry = entry,
                        onClick = { openApp(context, state, entry) },
                        onLongClick = { openApp(context, state, entry) },
                        badge = 0,
                    )
                    if (roles.isNotEmpty()) {
                        Text(
                            text = roles,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 62.dp, bottom = 6.dp),
                        )
                    }
                }
            }
        }

        // ---- 2. system roles
        Spacer(modifier = Modifier.height(20.dp))
        SectionHeader(text = stringResource(R.string.defaults_roles))
        Text(
            text = stringResource(R.string.defaults_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))

        SettingCard {
            for ((index, role) in DefaultApps.roles.withIndex()) {
                if (index > 0) CardDivider()
                val holderPackage = DefaultApps.holder(context, role)
                val holder = holderPackage?.let { state.appByPackage(it) }
                RoleRow(
                    title = stringResource(role.labelRes),
                    caption = stringResource(role.noteRes),
                    holder = holder,
                    holderPackage = holderPackage,
                    onClick = { context.startActivity(DefaultApps.requestIntent(context, role)) },
                )
                // The assistant is the one role a separate app can take and a launcher
                // cannot, so the suite app that fills it gets its own row and its own
                // install path.
                if (role.id == android.app.role.RoleManager.ROLE_ASSISTANT) {
                    CardDivider()
                    val installed = SuiteApps.installedVariant(context, SuiteApps.UNISEARCH) != null
                    PreferenceRow(
                        title = stringResource(R.string.unisearch_title),
                        value = if (installed) {
                            stringResource(R.string.unisearch_set)
                        } else {
                            stringResource(R.string.unisearch_install)
                        },
                        appLabel = null,
                        icon = suiteApps.firstOrNull { SuiteApps.matches(it.packageName, SuiteApps.UNISEARCH) },
                        onClick = {
                            if (installed) {
                                context.startActivity(DefaultApps.requestIntent(context, role))
                            } else {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(SuiteApps.repo[SuiteApps.UNISEARCH]),
                                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }

        // ---- 3. launcher preferences
        Spacer(modifier = Modifier.height(20.dp))
        SectionHeader(text = stringResource(R.string.prefs_title))
        Text(
            text = stringResource(R.string.prefs_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val anyNotSuite = PreferredApps.categories.any { category ->
            val stored = state.prefs.preferredFor(category.key)
            PreferredApps.resolve(context, category, stored).source != PreferredApps.Source.SUITE
        }
        if (anyNotSuite) {
            ActionRow(
                title = stringResource(R.string.prefs_use_suite),
                caption = stringResource(R.string.prefs_use_suite_note),
                onClick = {
                    var set = 0
                    for (category in PreferredApps.categories) {
                        val suite = SuiteApps.forCategory[category.key] ?: continue
                        if (PreferredApps.isInstalled(context, suite)) {
                            state.prefs.setPreferred(category.key, suite)
                            set++
                        }
                    }
                },
            )
        }

        SettingCard {
            for ((index, category) in PreferredApps.categories.withIndex()) {
                if (index > 0) CardDivider()
                val stored = state.prefs.preferredFor(category.key)
                val resolution = remember(category.key, stored, state.apps) {
                    PreferredApps.resolve(context, category, stored)
                }
                val entry = remember(resolution.packageName) {
                    resolution.packageName?.let { packageName ->
                        state.appByPackage(packageName)
                            ?: PreferredApps.candidates(context, category)
                                .firstOrNull { it.packageName == packageName }
                    }
                }
                PreferenceRow(
                    title = stringResource(category.labelRes),
                    value = when (resolution.source) {
                        PreferredApps.Source.CHOICE -> stringResource(R.string.prefs_source_choice)
                        PreferredApps.Source.SUITE -> stringResource(R.string.prefs_source_suite)
                        PreferredApps.Source.NONE -> stringResource(R.string.prefs_system)
                    },
                    appLabel = entry?.label ?: resolution.packageName,
                    icon = entry,
                    onClick = { picking = category },
                )
            }
            CardDivider()
            PreferenceRow(
                title = stringResource(R.string.pref_keyboard),
                value = PreferredApps.currentKeyboard(context)
                    ?: stringResource(R.string.prefs_system),
                appLabel = null,
                icon = null,
                onClick = { context.startActivity(PreferredApps.keyboardSettings()) },
            )
        }
    }

    picking?.let { category ->
        PreferredPicker(
            state = state,
            category = category,
            onDismiss = { picking = null },
        )
    }
}

/** "Gallery, Camera" for the suite list, or an empty string when it holds nothing. */
private fun rolesOf(context: android.content.Context, packageName: String): String {
    val labels = mutableListOf<String>()
    for (category in PreferredApps.categories) {
        if (SuiteApps.matches(packageName, SuiteApps.forCategory[category.key] ?: "")) {
            labels.add(context.getString(category.labelRes))
        }
    }
    for ((role, pkg) in SuiteApps.forRole) {
        if (!SuiteApps.matches(packageName, pkg)) continue
        val label = when (role) {
            "dialer" -> R.string.role_dialer
            "sms" -> R.string.role_sms
            "browser" -> R.string.role_browser
            else -> continue
        }
        labels.add(context.getString(label))
    }
    return labels.joinToString(", ")
}

/**
 * The picker for one category: the suite first, then everything else, with a way back to
 * the system default at the top.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreferredPicker(
    state: LauncherState,
    category: PreferredApps.Category,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val options = remember(category.key) { PreferredApps.candidates(context, category) }
    val stored = state.prefs.preferredFor(category.key)
    val resolution = PreferredApps.resolve(context, category, stored)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(category.labelRes),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
            PreferenceRow(
                title = stringResource(R.string.prefs_reset),
                value = stringResource(R.string.prefs_reset_note),
                appLabel = null,
                icon = null,
                onClick = {
                    state.prefs.setPreferred(category.key, null)
                    onDismiss()
                },
            )
            if (options.isEmpty()) {
                Text(
                    text = stringResource(R.string.prefs_none),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
            for (option in options) {
                val selected = option.packageName == resolution.packageName
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            state.prefs.setPreferred(category.key, option.packageName)
                            onDismiss()
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AppIcon(entry = option, size = 36.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (option.isNijatva) {
                            Text(
                                text = stringResource(R.string.prefs_recommended),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (selected) {
                        Text(
                            text = stringResource(R.string.prefs_current),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** One role: what it is, and who holds it right now. Tapping asks the system to change it. */
@Composable
private fun RoleRow(
    title: String,
    caption: String,
    holder: AppEntry?,
    holderPackage: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (holder != null) {
            AppIcon(entry = holder, size = 40.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = holder?.label ?: holderPackage ?: caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One preferred-app row: the category, the app that answers it, and where that came from. */
@Composable
private fun PreferenceRow(
    title: String,
    value: String,
    appLabel: String?,
    icon: AppEntry?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) {
            AppIcon(entry = icon, size = 40.dp)
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = if (appLabel != null) "$appLabel · $value" else value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
