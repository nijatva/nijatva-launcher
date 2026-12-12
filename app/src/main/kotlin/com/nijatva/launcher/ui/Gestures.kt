package com.nijatva.launcher.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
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
import com.nijatva.launcher.system.SleepAdmin

/** One thing a gesture can do. */
data class GestureAction(val id: Int, val labelRes: Int)

/** The actions offered for every gesture, in the order the sheet lists them. */
val gestureActions: List<GestureAction> = listOf(
    GestureAction(LauncherPrefs.ACTION_NOTHING, R.string.gesture_do_nothing),
    GestureAction(LauncherPrefs.ACTION_SEARCH, R.string.gesture_open_search),
    GestureAction(LauncherPrefs.ACTION_DRAWER, R.string.gesture_open_drawer),
    GestureAction(LauncherPrefs.ACTION_OPEN_APP, R.string.gesture_open_app),
    GestureAction(LauncherPrefs.ACTION_ASSISTANT, R.string.gesture_open_assistant),
    GestureAction(LauncherPrefs.ACTION_CAMERA, R.string.gesture_open_camera),
    GestureAction(LauncherPrefs.ACTION_SLEEP, R.string.gesture_sleep),
    GestureAction(LauncherPrefs.ACTION_QUICK_PANEL, R.string.gesture_quick_panel),
)

/** The label for an action id, for the subtitle under a gesture row. */
@Composable
fun gestureLabel(action: Int): String {
    val known = gestureActions.firstOrNull { it.id == action } ?: gestureActions.first()
    return stringResource(known.labelRes)
}

/**
 * Runs a gesture.
 *
 * Sleep is the only one that needs the user to have turned on the device administrator; if
 * they have not, the system dialog opens instead of the screen going off, which is the
 * honest behaviour — the gesture explains itself rather than failing silently.
 */
fun runGesture(
    context: Context,
    state: LauncherState,
    action: Int,
    onSearch: () -> Unit,
    onDrawer: () -> Unit,
    onQuickPanel: () -> Unit = {},
) {
    when (action) {
        LauncherPrefs.ACTION_SEARCH -> onSearch()
        LauncherPrefs.ACTION_QUICK_PANEL -> onQuickPanel()
        LauncherPrefs.ACTION_DRAWER -> onDrawer()
        LauncherPrefs.ACTION_OPEN_APP -> {
            val packageName = state.prefs.gestureApp
            if (packageName.isNotBlank()) {
                val intent = context.packageManager.getLaunchIntentForPackage(packageName)
                if (intent != null) {
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
        LauncherPrefs.ACTION_ASSISTANT -> {
            val assist = Intent("android.intent.action.ASSIST")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(assist) }
        }
        LauncherPrefs.ACTION_CAMERA -> {
            // The camera the user chose in Default apps, or the system's.
            val preferred = state.prefs.preferredFor("camera")
            runCatching {
                context.startActivity(com.nijatva.launcher.data.QuickActions.cameraIntent(context, preferred))
            }
        }
        LauncherPrefs.ACTION_SLEEP -> {
            if (!SleepAdmin.lock(context)) {
                runCatching {
                    context.startActivity(
                        SleepAdmin.requestIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }
    }
}

/** The radio list a gesture row opens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GesturePickerSheet(
    title: String,
    current: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            for (action in gestureActions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onPick(action.id)
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = current == action.id,
                        onClick = {
                            onPick(action.id)
                            onDismiss()
                        },
                    )
                    Text(
                        text = stringResource(action.labelRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.nj_cancel))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
