package com.nijatva.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.data.LauncherPrefs

/**
 * A miniature of the home screen, drawn from the settings rather than a screenshot.
 *
 * Every layout page shows this: change the column count, the icon size or the dock and the
 * picture moves with it, so the user never has to leave settings to see the result.
 */
@Composable
fun HomePreview(
    prefs: LauncherPrefs,
    modifier: Modifier = Modifier,
) {
    val columns = prefs.columns.coerceIn(3, 6)
    val rows = 3
    val tile = (26 * prefs.iconSize / 100f).coerceIn(14f, 40f)
    val showLabels = prefs.showLabels
    val dockCount = prefs.dockCount.coerceIn(3, 6)  // the preview stays small on purpose
    val iconRadius = prefs.iconRadius

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialSurface())
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        // search bar
        if (prefs.searchBarOpacity > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.12f)),
            )
        }

        // grid
        Column(
            modifier = Modifier.padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    repeat(columns) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(tile.dp)
                                    .then(
                                        if (prefs.iconShadow) {
                                            Modifier.shadow(2.dp, shapeFor(iconRadius, tile))
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clip(shapeFor(iconRadius, tile))
                                    .background(Color.White.copy(alpha = 0.22f)),
                            )
                            if (showLabels) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .size(width = tile.dp * 0.7f, height = 3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White.copy(alpha = 0.16f)),
                                )
                            }
                        }
                    }
                }
            }
        }

        // dock
        if (prefs.showDock) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(dockCount) { index ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 5.dp)
                            .size((tile * 0.9f).dp)
                            .clip(shapeFor(iconRadius, tile * 0.9f))
                            .background(Color.White.copy(alpha = 0.3f)),
                    )
                }
            }
        }
    }
}

/** The corner radius the user picked, at preview scale. */
private fun shapeFor(radiusPercent: Int, size: Float): androidx.compose.ui.graphics.Shape {
    if (radiusPercent >= 50) return CircleShape
    val corner = (size * radiusPercent / 100f).coerceAtLeast(2f)
    return RoundedCornerShape(corner.dp)
}

@Composable
private fun MaterialSurface(): Color =
    androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
