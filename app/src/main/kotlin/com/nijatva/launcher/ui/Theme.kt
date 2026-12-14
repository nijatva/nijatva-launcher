package com.nijatva.launcher.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nijatva.launcher.R
import com.nijatva.signature.SignatureTheme

/**
 * The suite's surface, read from the shared signature store so the Appearance screen
 * actually changes this app: four surfaces (System, Dark, Light, Black) and three
 * accents, chosen once and used by every Nijatva app.
 *
 * Background, surface, text, muted and hairline come from [SignatureTheme]; the
 * accents and the semantic colours come from nijatva-design tokens in res/values.
 */
@Composable
fun NijatvaTheme(
    dark: Boolean,
    accent: Int,
    taste: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // The prototype's two palettes. With the taste on, the surface is AMOLED black and the
    // edges are emerald; with it off, the cool blue-grey a Pixel-style launcher uses.
    val background = if (taste && dark) Color(0xFF000000) else Color(SignatureTheme.background(context))
    val surface = if (taste && dark) Color(0xFF0B110E) else Color(SignatureTheme.surface(context))
    val onSurface = if (taste && dark) Color(0xFFF4F7F5) else Color(SignatureTheme.onSurface(context))
    val muted = if (taste && dark) Color(0xFF9FB3A8) else Color(SignatureTheme.muted(context))
    val hairline = if (taste && dark) Color(0x523CB371) else Color(SignatureTheme.hairline(context))
    val accentColour = if (taste && dark) Color(0xFF2E8B57) else Color(accent)
    // surfaceAlt has no light entry in the generated resources; the light value is
    // tokens.json surfaceAlt.light, kept here rather than invented.
    val surfaceAlt = when {
        taste && dark -> Color(0xFF121B16)
        dark -> colorResource(R.color.nj_surface_alt)
        else -> Color(0xFFF1F0EC)
    }

    val scheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Material You.
        //
        // The launcher is the app that should follow the wallpaper most closely, because it is
        // the first thing a person sees after changing it. Everything below this branch is the
        // fallback for Android 11 and older, where there is no system palette to read.
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) {
        darkColorScheme(
            primary = accentColour,
            onPrimary = Color(SignatureTheme.onAccent(accent)),
            // Without these two, a selected chip draws Material's default purple — which is
            // what every "selected" pill in this app was showing.
            primaryContainer = accentColour.copy(alpha = 0.22f),
            onPrimaryContainer = onSurface,
            secondary = colorResource(R.color.nj_accent_alt),
            onSecondary = Color(0xFF101820),
            secondaryContainer = accentColour.copy(alpha = 0.16f),
            onSecondaryContainer = onSurface,
            tertiary = colorResource(R.color.nj_accent_deep),
            background = background,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceAlt,
            onSurfaceVariant = muted,
            outline = hairline,
            error = colorResource(R.color.nj_danger),
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = accentColour,
            onPrimary = Color(SignatureTheme.onAccent(accent)),
            primaryContainer = accentColour.copy(alpha = 0.22f),
            onPrimaryContainer = onSurface,
            secondary = colorResource(R.color.nj_accent_alt),
            onSecondary = Color(0xFF101820),
            secondaryContainer = accentColour.copy(alpha = 0.16f),
            onSecondaryContainer = onSurface,
            tertiary = colorResource(R.color.nj_accent_deep),
            background = background,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceAlt,
            onSurfaceVariant = muted,
            outline = hairline,
            error = colorResource(R.color.nj_danger),
            onError = Color.White,
        )
    }

    MaterialTheme(colorScheme = scheme, typography = NijatvaTypography, shapes = NijatvaShapes, content = content)
}

/** Type scale straight from nijatva-design tokens/tokens.json. */
private val NijatvaTypography = Typography(
    displayLarge = TextStyle(fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.Light),
    headlineLarge = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Normal),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
)

/** Radius scale. large is 28dp: Material 3's container radius, and what a Pixel card uses. */
private val NijatvaShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
