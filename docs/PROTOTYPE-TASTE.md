# The prototype's two palettes

`Nijatva_Launcher_•_Pixel_A–Z_Prototype.html` carries a `nijatvaTaste` flag, and a
`getTheme()` that returns one of two palettes depending on it. That flag is now a real
setting in the launcher.

## What the prototype specifies

With the taste **on**:

| Token | Value |
|---|---|
| background | `#000000` |
| surface | `#0b110e` |
| surfaceAlt | `#121b16` |
| glass | `rgba(14, 22, 18, 0.86)` |
| border | `rgba(60, 179, 113, 0.32)` |
| accent | `#2e8b57` |
| accentLight | `#5ce096` |
| textPrimary | `#f4f7f5` |
| textSecondary | `#9fb3a8` |
| textMuted | `#687c71` |

With it **off**, the surface is the cool blue-grey `#151922` / `#1e2430` with a white 11%
hairline and whatever accent the user picked — the Pixel-style look.

## What the launcher does with it

`ui/Theme.kt` takes a `taste: Boolean`. When it is on and the theme is dark, the background,
surface, surfaceAlt, text, hairline and accent all come from the table above; when it is off
they come from `SignatureTheme` as before. Light mode is untouched by the taste — the table
describes a dark palette only, and inventing a light one would be guessing.

The setting lives in **Style → Nijatva taste**, default **on**: this is Nijatva's launcher,
and the taste is the reason it exists.

## What the prototype has that is not built yet

| Prototype | Status |
|---|---|
| Minus-One feed page | not built — needs a feed source, which is the one thing a privacy-first launcher cannot host |
| Widgets page (page 2) | not built — our widgets live in a strip |
| Recents screen | not built — needs the system's recents contract |
| Sleep screen | not built |
| Universal search screen | partly — `SearchScreen` has apps, settings, contacts, files and the hub |
| Widget catalog with types | not built — we list real providers instead of a fixed catalogue |
| Letter scrubber | built |
| Folder modal | built |

The prototype is a design target, not a specification of what is possible: a Minus-One feed
and a Recents screen both need data or contracts an ordinary app does not get.
