package com.nijatva.launcher.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * The mask an icon is drawn through.
 *
 * The rounded and circular ones are plain Compose shapes. The rest are drawn as paths,
 * because "cylinder" and "egg" are not corner radii — they are different outlines, and a
 * launcher that offers them has to actually cut them.
 */
object IconShapes {

    /** Every shape the picker offers, in the order it shows them. */
    val names: List<String> = listOf(
        "Rounded", "Circle", "Squircle", "Cylinder", "Diamond", "Egg", "Hexagon",
    )

    fun shapeFor(name: String, size: androidx.compose.ui.unit.Dp): Shape = when (name) {
        "Circle" -> CircleShape
        "Squircle" -> RoundedCornerShape(percent = 34)
        "Cylinder" -> CylinderShape
        "Diamond" -> DiamondShape
        "Egg" -> EggShape
        "Hexagon" -> HexagonShape
        else -> RoundedCornerShape(percent = 22)
    }

    /** Corner radius the old slider still writes, mapped onto a name. */
    fun nameForRadius(radius: Int): String = when {
        radius >= 50 -> "Circle"
        radius >= 34 -> "Squircle"
        radius >= 20 -> "Rounded"
        else -> "Rounded"
    }
}

/** A rectangle whose top and bottom are arcs, like a battery cell seen from the side. */
private object CylinderShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            val r = size.height / 2f
            moveTo(0f, r)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            lineTo(size.width, r)
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            close()
        }
        return Outline.Generic(path)
    }
}

/** A square stood on one corner. */
private object DiamondShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            moveTo(size.width / 2f, 0f)
            lineTo(size.width, size.height / 2f)
            lineTo(size.width / 2f, size.height)
            lineTo(0f, size.height / 2f)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Wider at the bottom than the top, with a flat base — an egg, not an oval. */
private object EggShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            val w = size.width
            val h = size.height
            moveTo(w / 2f, 0f)
            cubicTo(w * 0.82f, 0f, w, h * 0.34f, w, h * 0.62f)
            cubicTo(w, h * 0.9f, w * 0.78f, h, w / 2f, h)
            cubicTo(w * 0.22f, h, 0f, h * 0.9f, 0f, h * 0.62f)
            cubicTo(0f, h * 0.34f, w * 0.18f, 0f, w / 2f, 0f)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Six sides, flat top and bottom. */
private object HexagonShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            val w = size.width
            val h = size.height
            val inset = w * 0.22f
            moveTo(inset, 0f)
            lineTo(w - inset, 0f)
            lineTo(w, h / 2f)
            lineTo(w - inset, h)
            lineTo(inset, h)
            lineTo(0f, h / 2f)
            close()
        }
        return Outline.Generic(path)
    }
}
