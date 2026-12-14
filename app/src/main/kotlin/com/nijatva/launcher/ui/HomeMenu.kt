package com.nijatva.launcher.ui

import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Menu
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * What a long press on the home screen offers.
 *
 * Four things, in the order the reference launcher puts them: change the wallpaper, add a
 * widget, see the whole app list, or open the launcher's own settings. A tap outside closes
 * it, which is why the scrim is part of this composable and not the caller's problem.
 */
@Composable
fun HomeMenu(
    onDismiss: () -> Unit,
    onWallpapers: () -> Unit,
    onWidgets: () -> Unit,
    onEditHome: () -> Unit,
    onAppsList: () -> Unit,
    onHomeSettings: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 56.dp)
                .clip(RoundedCornerShape(28.dp))
                // A tap on the card must not fall through to the scrim behind it.
                .clickable(enabled = false) {},
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MenuRow(Icons.Default.Face, "Wallpapers", onWallpapers)
            MenuRow(Icons.Default.Add, "Widgets", onWidgets)
            MenuRow(Icons.Default.Menu, "Apps list", onAppsList)
            MenuRow(Icons.Default.Edit, "Edit home screen", onEditHome)
            MenuRow(Icons.Default.Home, "Home settings", onHomeSettings)
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
