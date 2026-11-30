package com.nijatva.launcher.ui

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.LauncherPrefs
import com.nijatva.launcher.data.LauncherState
import com.nijatva.signature.Signature

/**
 * The launcher's own settings: the home role, the grid, the apps it hides, and the two
 * screens every Nijatva app carries.
 */
@Composable
fun SettingsScreen(
    state: LauncherState,
    isDefaultHome: Boolean,
    onOpenHomeSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val hidden = state.hiddenApps()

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
            SectionHeader(text = stringResource(R.string.settings_home_section))
            NavRow(
                title = stringResource(R.string.settings_set_home),
                caption = stringResource(
                    if (isDefaultHome) R.string.settings_is_home else R.string.settings_not_home,
                ),
                onClick = onOpenHomeSettings,
            )

            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(text = stringResource(R.string.settings_grid))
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

            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(text = stringResource(R.string.settings_hidden))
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

            Spacer(modifier = Modifier.height(20.dp))
            NavRow(
                title = stringResource(R.string.settings_appearance),
                caption = stringResource(R.string.settings_appearance_note),
                onClick = { context.startActivity(Signature.appearance(context)) },
            )
            NavRow(
                title = stringResource(R.string.settings_developer),
                caption = stringResource(R.string.settings_developer_note),
                onClick = { context.startActivity(Signature.developer(context)) },
            )

            Spacer(modifier = Modifier.height(20.dp))
            PrivacyBanner()
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
