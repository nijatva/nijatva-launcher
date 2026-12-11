# Launcher additions — Quick Settings shade + Nijatva accents

Two files to drop into `nijatva-launcher`. Both are Compose, matching `ui/Theme.kt`.

```
app/src/main/kotlin/com/nijatva/launcher/ui/QuickShade.kt
app/src/main/kotlin/com/nijatva/launcher/ui/NijatvaAccents.kt
```

## 1. Why these two

The launcher already has Home, Drawer, Search, Widgets, Folders, Vault, WallpaperBlur and
SleepAdmin. What it does not have is the thing that makes a launcher feel like an OS:

| Missing | Why it matters |
|---|---|
| **Quick Settings shade** | a panel that drops from the top — brightness, tiles, theme, date. Without it the home screen is just an app grid |
| **Nijatva accent names** | the current list is Coastal / Alpine / Trendy / Elegant / Fresh / Active / Bright / Mono — that is Google's palette by another name. Ours is Terracotta / Haldi / Indigo / Forest |

## 2. Wiring the shade

`QuickShade` is a composable, not a screen. It sits above the home content and is driven by
a boolean you already know how to hold:

```kotlin
var shadeOpen by remember { mutableStateOf(false) }

Box(Modifier.fillMaxSize()) {
    HomeScreen(...)                       // whatever the launcher already shows

    QuickShade(
        visible = shadeOpen,
        onDismiss = { shadeOpen = false },
        tiles = tiles,
        onToggle = { tile -> /* flip state, or toast "system only" */ },
        brightness = brightness,
        onBrightness = { brightness = it; applyBrightness(window, it) },
        themeName = themeLabel,
        onCycleTheme = { themeIndex = (themeIndex + 1) % 4; applyTheme() },
        clock = clockText,
        date = dateText,
    )
}
```

Open it from a swipe on the top edge:

```kotlin
Modifier.pointerInput(Unit) {
    detectVerticalDragGestures { _, drag ->
        if (drag > 24f) shadeOpen = true
    }
}
```

Close on back:

```kotlin
BackHandler(enabled = shadeOpen) { shadeOpen = false }
```

### Tiles

```kotlin
val tiles = listOf(
    QuickTileState("wifi",      "Wi-Fi",     Icons.Rounded.Wifi,      wifiOn),
    QuickTileState("bt",        "Bluetooth", Icons.Rounded.Bluetooth, btOn),
    QuickTileState("dnd",       "DND",       Icons.Rounded.Bedtime,   dndOn),
    QuickTileState("torch",     "Torch",     Icons.Rounded.FlashOn,   torchOn),
    QuickTileState("theme",     "Theme",     Icons.Rounded.DarkMode,  false),
    QuickTileState("airplane",  "Airplane",  Icons.Rounded.AirplanemodeActive, false, systemOnly = true),
    QuickTileState("battery",   "Battery",   Icons.Rounded.BatterySaver,       false, systemOnly = true),
    QuickTileState("cast",      "Cast",      Icons.Rounded.Cast,               false, systemOnly = true),
)
```

`systemOnly = true` renders a small "system" label. That flag is the whole point: an app
cannot toggle airplane mode, battery saver or cast on modern Android, and the shade should
say so rather than pretend.

### Brightness

```kotlin
private fun applyBrightness(window: Window, value: Float) {
    window.attributes = window.attributes.apply {
        screenBrightness = value.coerceIn(0.05f, 1f)
    }
}
```

`screenBrightness` only affects this app's window — a launcher is almost always the
foreground window, so it reads as a system change. It is not one.

## 3. Wiring the accents

Replace the palette list in `ui/AccentPalettes.kt` with:

```kotlin
val ACCENTS = NijatvaAccents.ALL
fun accentFor(id: String, dark: Boolean) = Color(NijatvaAccents.color(id, dark))
```

Contrast, measured:

| Accent | on AMOLED | on white |
|---|---|---|
| Terracotta | 6.13 | 5.74 |
| Haldi | 10.07 | 5.93 |
| Indigo | 6.49 | 6.46 |
| Forest | 7.96 | 5.32 |

Every pair clears 4.5:1, which is why the light twins are darker rather than the same hex.

## 4. What is not verified

This code was written without an Android SDK, so it has not been compiled. Check on the
first build:

1. `Icons.Rounded.*` needs `androidx.compose.material:material-icons-extended` — if the
   launcher does not already include it, either add it or pass your own `ImageVector`s.
2. `Surface(onClick = …)` is Material3; `ui/Theme.kt` already uses Material3, so it fits.
3. `BackHandler` is `androidx.activity.compose.BackHandler`.
4. `Slider` here is the Material3 one — already in use elsewhere in the suite.

## 5. Next

- Notification preview inside the shade (needs `NotificationListenerService` — user grants access)
- Media controls row
- Wallpaper picker screen, if `WallpaperBlur` does not already expose one
