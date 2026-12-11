package com.nijatva.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The Quick Settings shade: a panel that drops from the top, not a screen.
 *
 * It is a simulation in the honest sense — it toggles the things an app *can* toggle
 * (our own theme, a torch, DND through the system API where the platform allows it)
 * and it says so on the tiles it cannot. It never claims to be the system shade.
 */
@Composable
fun QuickShade(
    visible: Boolean,
    onDismiss: () -> Unit,
    tiles: List<QuickTileState>,
    onToggle: (QuickTileState) -> Unit,
    brightness: Float,
    onBrightness: (Float) -> Unit,
    themeName: String,
    onCycleTheme: () -> Unit,
    clock: String,
    date: String,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(220)) { -it } + fadeIn(tween(160)),
        exit = slideOutVertically(tween(180)) { -it } + fadeOut(tween(140)),
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxSize()) {
            // scrim: tap anywhere outside the panel to close
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clip(RoundedCornerShape(0.dp)),
            )

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                    // header
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(clock, fontSize = 30.sp, fontWeight = FontWeight.Light,
                                color = MaterialTheme.colorScheme.onSurface)
                            Text(date, fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                themeName,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .clip(CircleShape)
                                    .then(Modifier),
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // tiles: two rows of four
                    tiles.chunked(4).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { tile ->
                                QuickTile(tile, Modifier.weight(1f)) { onToggle(tile) }
                            }
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    Spacer(Modifier.height(8.dp))

                    // brightness
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("☀", fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        Slider(
                            value = brightness,
                            onValueChange = onBrightness,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Theme: $themeName",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp),
                            onClick = onCycleTheme,
                        ) {
                            Text(
                                "Change",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Simulation: ye system shade nahi hai. Jo tile kaam nahi karti, wo 'system' likhti hai.",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickTile(tile: QuickTileState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val active = tile.active
    val bg = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (active) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        color = bg,
        shape = RoundedCornerShape(18.dp),
        onClick = onClick,
        modifier = modifier.aspectRatio(1.35f),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = tile.icon,
                contentDescription = tile.label,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            Column {
                Text(tile.label, fontSize = 11.5.sp, color = fg,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal)
                if (tile.systemOnly) {
                    Text("system", fontSize = 9.sp, color = fg.copy(alpha = 0.65f))
                }
            }
        }
    }
}

/** One tile's state. `systemOnly` is the honest flag: this app cannot toggle it. */
data class QuickTileState(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val systemOnly: Boolean = false,
)
