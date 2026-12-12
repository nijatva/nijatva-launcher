package com.nijatva.launcher.ui

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.nijatva.launcher.data.LauncherState

/**
 * The quick panel, wired to the three things a launcher may actually change.
 *
 * Torch, theme and this window's brightness. Nothing here pretends to be the system shade:
 * Wi-Fi and mobile data cannot be toggled by an ordinary app, so they are not offered at
 * all rather than shown dead.
 */
@Composable
fun QuickPanelHost(
    state: LauncherState,
    onDismiss: () -> Unit,
    onOpenAppearance: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var torchOn by remember { mutableStateOf(Torch.isOn(context)) }
    var brightness by remember { mutableFloatStateOf(0.6f) }

    val clock = remember {
        java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
    }
    val date = remember {
        java.text.SimpleDateFormat("EEE, d MMM", java.util.Locale.getDefault()).format(java.util.Date())
    }

    val tiles = listOf(
        QuickTileState(
            id = "torch",
            label = "Torch",
            icon = Icons.Default.PlayArrow,
            active = torchOn,
        ),
        QuickTileState(
            id = "appearance",
            label = "Appearance",
            icon = Icons.Default.Home,
            active = false,
        ),
        QuickTileState(
            id = "settings",
            label = "Settings",
            icon = Icons.Default.Settings,
            active = false,
        ),
    )

    QuickShade(
        visible = true,
        onDismiss = onDismiss,
        tiles = tiles,
        onToggle = { tile ->
            when (tile.id) {
                "torch" -> {
                    torchOn = Torch.toggle(context)
                }
                "appearance" -> {
                    onDismiss()
                    onOpenAppearance()
                }
                "settings" -> {
                    onDismiss()
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
            }
        },
        brightness = brightness,
        onBrightness = { brightness = it },
        themeName = "Nijatva",
        onCycleTheme = {
            onDismiss()
            onOpenAppearance()
        },
        clock = clock,
        date = date,
    )
}

/**
 * The torch, through the camera service.
 *
 * `setTorchMode` needs no permission and works while the camera is off, which is why it is
 * the one system switch a launcher can honestly own.
 */
object Torch {

    private var cameraId: String? = null
    private var on = false

    fun isOn(context: Context): Boolean = on

    fun toggle(context: Context): Boolean {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return false
        val id = cameraId ?: runCatching {
            manager.cameraIdList.firstOrNull { candidate ->
                manager.getCameraCharacteristics(candidate)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull() ?: return false

        cameraId = id
        val next = !on
        val changed = runCatching { manager.setTorchMode(id, next) }.isSuccess
        if (changed) on = next
        return on
    }
}
