package com.nijatva.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.R
import com.nijatva.launcher.data.LauncherState

/**
 * What a long press on a folder offers.
 *
 * The three preview buttons are the point of this menu: a folder can show one icon, four or
 * nine, and the choice is the same setting the folder tile reads, so the change is visible
 * the moment the sheet closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderMenuSheet(
    state: LauncherState,
    folderId: String,
    onDismiss: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    val folder = state.folder(folderId) ?: return
    var renaming by remember(folderId) { mutableStateOf(false) }
    val preview = state.prefs.folderPreview

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (size in 1..3) {
                    FilterChip(
                        selected = preview == size,
                        onClick = { state.prefs.setPreviewSize(size) },
                        label = { Text(text = "$size\u00D7$size") },
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            SheetAction(
                icon = if (preview > 1) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                label = stringResource(
                    if (preview > 1) R.string.folder_shrink else R.string.folder_grow,
                ),
                onClick = {
                    state.prefs.setPreviewSize(if (preview > 1) preview - 1 else preview + 1)
                },
            )
            SheetAction(
                icon = Icons.AutoMirrored.Filled.List,
                label = stringResource(R.string.folder_open),
                onClick = {
                    onDismiss()
                    onOpenFolder()
                },
            )
            SheetAction(
                icon = Icons.Default.Edit,
                label = stringResource(R.string.folder_rename),
                onClick = { renaming = true },
            )
            SheetAction(
                icon = Icons.Default.Clear,
                label = stringResource(R.string.folder_ungroup),
                onClick = {
                    state.prefs.updateLayout(state.prefs.layout.withFolderRemoved(folderId, 0))
                    onDismiss()
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (renaming) {
        var text by remember(folderId) { mutableStateOf(folder.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(text = stringResource(R.string.folder_rename)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    state.prefs.updateLayout(state.prefs.layout.withFolderRenamed(folderId, text))
                    renaming = false
                }) {
                    Text(text = stringResource(R.string.rename_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renaming = false }) {
                    Text(text = stringResource(R.string.nj_cancel))
                }
            },
        )
    }
}
