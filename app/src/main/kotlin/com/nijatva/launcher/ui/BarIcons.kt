package com.nijatva.launcher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The two marks on the search bar.
 *
 * `material-icons-core` carries no microphone and no camera, and pulling in the extended set
 * for two glyphs is not worth the size. These are drawn on a 24 unit grid, the same as the
 * Material icons, so they line up with everything else.
 */
object BarIcons {

    /** A microphone: capsule, yoke, stem. */
    val Mic: ImageVector by lazy {
        ImageVector.Builder(
            name = "Mic",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                pathBuilder = {
                    // capsule
                    moveTo(12f, 3f)
                    curveTo(10.6f, 3f, 9.5f, 4.1f, 9.5f, 5.5f)
                    lineTo(9.5f, 12f)
                    curveTo(9.5f, 13.4f, 10.6f, 14.5f, 12f, 14.5f)
                    curveTo(13.4f, 14.5f, 14.5f, 13.4f, 14.5f, 12f)
                    lineTo(14.5f, 5.5f)
                    curveTo(14.5f, 4.1f, 13.4f, 3f, 12f, 3f)
                    close()
                    // yoke
                    moveTo(6f, 11f)
                    curveTo(6f, 14.3f, 8.7f, 17f, 12f, 17f)
                    curveTo(15.3f, 17f, 18f, 14.3f, 18f, 11f)
                    // stem and base
                    moveTo(12f, 17f)
                    lineTo(12f, 21f)
                    moveTo(9f, 21f)
                    lineTo(15f, 21f)
                },
            )
        }.build()
    }

    /** A camera: body, lens, viewfinder bump. */
    val Camera: ImageVector by lazy {
        ImageVector.Builder(
            name = "Camera",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                pathBuilder = {
                    // body
                    moveTo(4f, 7f)
                    lineTo(17f, 7f)
                    curveTo(18.7f, 7f, 20f, 8.3f, 20f, 10f)
                    lineTo(20f, 17f)
                    curveTo(20f, 18.7f, 18.7f, 20f, 17f, 20f)
                    lineTo(4f, 20f)
                    curveTo(2.3f, 20f, 1f, 18.7f, 1f, 17f)
                    lineTo(1f, 10f)
                    curveTo(1f, 8.3f, 2.3f, 7f, 4f, 7f)
                    close()
                    // lens
                    moveTo(10.5f, 10.5f)
                    curveTo(8.6f, 10.5f, 7f, 12.1f, 7f, 14f)
                    curveTo(7f, 15.9f, 8.6f, 17.5f, 10.5f, 17.5f)
                    curveTo(12.4f, 17.5f, 14f, 15.9f, 14f, 14f)
                    curveTo(14f, 12.1f, 12.4f, 10.5f, 10.5f, 10.5f)
                    close()
                    // viewfinder
                    moveTo(18f, 7f)
                    lineTo(20.5f, 4f)
                    lineTo(23f, 4f)
                },
            )
        }.build()
    }
}
