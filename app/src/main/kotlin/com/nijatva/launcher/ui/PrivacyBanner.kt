package com.nijatva.launcher.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R

/**
 * The banner SECURITY-POLICY.md 2.4 requires: the app's own permission truth, on screen.
 * Two facts, both read from the system, never hardcoded:
 *   - whether a storage folder has been granted through SAF
 *   - whether the INTERNET permission is held
 */
@Composable
fun PrivacyBanner(modifier: Modifier = Modifier, safFolderGranted: Boolean = false) {
    val context = LocalContext.current
    val holdsInternet = context.checkSelfPermission(Manifest.permission.INTERNET) ==
        PackageManager.PERMISSION_GRANTED

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.privacy_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.privacy_saf_state,
                    stringResource(if (safFolderGranted) R.string.privacy_saf_on else R.string.privacy_saf_off),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.privacy_internet_held,
                    stringResource(if (holdsInternet) R.string.privacy_internet_yes else R.string.privacy_internet_no),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
