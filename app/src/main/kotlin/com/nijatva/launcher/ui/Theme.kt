package com.nijatva.launcher.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import com.nijatva.launcher.R

/**
 * Material3 scheme built from the nijatva-design tokens (res/values/colors.xml and
 * values-night/colors.xml, both copied from nijatva-design). No colour is written here:
 * the suite's look is one file upstream, and tools/check-design-sync.py keeps it that way.
 */
@Composable
fun NijatvaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // Both resource files define the same nj_ names; Android picks the night variant.
    val scheme = darkColorScheme(
        primary = colorResource(R.color.nj_accent),
        secondary = colorResource(R.color.nj_accent_alt),
        tertiary = colorResource(R.color.nj_accent_deep),
        background = colorResource(R.color.nj_bg),
        surface = colorResource(R.color.nj_surface),
        surfaceVariant = colorResource(R.color.nj_surface_alt),
        onBackground = colorResource(R.color.nj_text),
        onSurface = colorResource(R.color.nj_text),
        onSurfaceVariant = colorResource(R.color.nj_text_muted),
        outline = colorResource(R.color.nj_border),
        error = colorResource(R.color.nj_danger),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

/** Accent the user picked in the signature Appearance screen, if they picked one. */
fun accentColor(context: android.content.Context): Color =
    Color(com.nijatva.signature.SignatureTheme.accent(context))
