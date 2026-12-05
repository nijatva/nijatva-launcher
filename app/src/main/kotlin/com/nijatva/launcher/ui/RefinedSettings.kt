package com.nijatva.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nijatva.launcher.data.LauncherState

/**
 * The pages the prototype asks for that the launcher did not have yet.
 *
 * Each one follows the same shape as the rest of settings — a card of rows, a live preview
 * where the choice is visual — so nothing here invents a new interaction.
 */

/** Icon shape, as four presets rather than a bare number. */
@Composable
fun IconShapePage(state: LauncherState, onBack: () -> Unit) {
    // Corner radius, as a percentage of the icon's half-width.
    val shapes = listOf(
        Triple("Square", 0, 0f),
        Triple("Rounded", 22, 0.22f),
        Triple("Squircle", 35, 0.35f),
        Triple("Circle", 50, 0.5f),
    )

    SettingsPage(title = "Icon shape", onBack = onBack) {
        HomePreview(prefs = state.prefs, modifier = Modifier.padding(bottom = 12.dp))

        SettingCard {
            Text(
                text = "Shape",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                shapes.forEach { (name, radius, fraction) ->
                    val selected = state.prefs.iconRadius == radius
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(if (fraction >= 0.5f) CircleShape else RoundedCornerShape((54 * fraction).dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            2.dp,
                                            MaterialTheme.colorScheme.primary,
                                            if (fraction >= 0.5f) CircleShape else RoundedCornerShape((54 * fraction).dp),
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { state.prefs.setCornerRadius(radius) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            CardDivider()
            Stepper(
                title = "Corner radius",
                value = state.prefs.iconRadius,
                min = 0,
                max = 50,
                suffix = "%",
                onChange = { state.prefs.setCornerRadius(it) },
            )
        }
    }
}

/** Accent colour, as swatches. Index 0 follows the system. */
@Composable
fun AccentColourPage(state: LauncherState, onBack: () -> Unit) {
    SettingsPage(title = "Accent colour", onBack = onBack) {
        SettingCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AccentSwatch(
                    colour = null,
                    selected = state.prefs.accentPalette == 0,
                    onClick = { state.prefs.setPalette(0) },
                )
                AccentPalettes.entries.forEachIndexed { index, entry ->
                    AccentSwatch(
                        colour = Color(entry.second),
                        selected = state.prefs.accentPalette == index + 1,
                        onClick = { state.prefs.setPalette(index + 1) },
                    )
                }
            }
        }
        Text(
            text = "System follows the phone's wallpaper colours. Every other preset stays the same on every device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun AccentSwatch(colour: Color?, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colour ?: MaterialTheme.colorScheme.surfaceVariant)
            .then(
                if (selected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                } else {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (colour == null) {
            Text(
                text = "A",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** What sits above the icons on the home screen. */
@Composable
fun AtAGlancePage(state: LauncherState, onBack: () -> Unit) {
    SettingsPage(title = "At a Glance", onBack = onBack) {
        HomePreview(prefs = state.prefs, modifier = Modifier.padding(bottom = 12.dp))

        SettingCard {
            ToggleRow(
                title = "Show At a Glance",
                caption = "The line above the icons",
                checked = state.prefs.showGlance,
                onChange = { state.prefs.setGlance(it) },
            )
            CardDivider()
            ToggleRow(
                title = "Date",
                caption = "Today's date",
                checked = state.prefs.glanceDate,
                onChange = { state.prefs.setCardDate(it) },
            )
            CardDivider()
            ToggleRow(
                title = "Time",
                caption = "The current time, right aligned",
                checked = state.prefs.glanceTime,
                onChange = { state.prefs.setCardTime(it) },
            )
            CardDivider()
            ToggleRow(
                title = "Card style",
                caption = "Draw it on a surface instead of the wallpaper",
                checked = state.prefs.glanceCard,
                onChange = { state.prefs.setCardGlance(it) },
            )
        }
    }
}

/** The search bar's shape and behaviour. */
@Composable
fun SearchBarPage(state: LauncherState, onBack: () -> Unit) {
    SettingsPage(title = "Search bar", onBack = onBack) {
        HomePreview(prefs = state.prefs, modifier = Modifier.padding(bottom = 12.dp))

        SettingCard {
            Stepper(
                title = "Corner radius",
                value = state.prefs.searchBarRadius,
                min = 0,
                max = 26,
                suffix = "",
                onChange = { state.prefs.setSearchRadius(it) },
            )
            CardDivider()
            Stepper(
                title = "Opacity",
                value = state.prefs.searchBarOpacity,
                min = 0,
                max = 100,
                suffix = "%",
                onChange = { state.prefs.setSearchOpacity(it) },
            )
            CardDivider()
            ToggleRow(
                title = "Search suggestions",
                caption = "Web suggestions while typing",
                checked = state.prefs.showSuggestions,
                onChange = { state.prefs.setSuggestions(it) },
            )
        }
    }
}

/** Version, and the two places the project lives. */
@Composable
fun AboutPage(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0.4"
    }
    val open: (String) -> Unit = { url ->
        runCatching {
            context.startActivity(
                android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(url),
                )
            )
        }
    }
    SettingsPage(title = "About", onBack = onBack) {
        SettingCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nijatva Launcher",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Version $versionName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        SettingCard {
            ActionRow(
                title = "Website",
                caption = "nijatva.github.io",
                onClick = { open("https://nijatva.github.io") },
            )
            CardDivider()
            ActionRow(
                title = "Source code",
                caption = "github.com/nijatva",
                onClick = { open("https://github.com/nijatva") },
            )
        }
        Text(
            text = "No analytics, no accounts, no network calls. Everything the launcher knows stays on this phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Start,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
    }
}
