# Patterns

Every rule here exists because the same mistake shipped more than once. The check in
`tools/check-sources.py` enforces the mechanical ones before Gradle runs.

## 1. A preference is one declaration, not two

This is now enforced by the code, not just written down: `Pref.kt` holds `BoolPref`,
`IntPref`, `FloatPref` and `StringPref`. A setting is one object with its key, default,
range, current value and side effect; reading is `get()` and writing is `set()`.

```kotlin
private val blurRadiusPref = IntPref(
    key = "blur_radius",
    defaultValue = 12,
    prefs = prefs,
    range = 1..25,
    onChange = { WallpaperBlur.clear() },
)

val blurRadius: Int get() = blurRadiusPref.get()
fun changeBlurRadius(value: Int) = blurRadiusPref.set(value)
```

The public name stays a `val` with a getter, so every call site keeps working, and there is
no second declaration that can collide. New settings use this shape.

The long version, for the settings not yet migrated:

Lawnchair writes a preference as a single object:

```kotlin
val iconPackPackage = StringPref("pref_iconPackPackage", "", reloadIcons)
```

The key, the default and the side effect live together, and the value is read with
`get()` and written with `set()`. There is no second declaration that can collide.

We wrote it as a pair — a property plus a function:

```kotlin
var blurRadius by mutableIntStateOf(...)
fun changeBlurRadius(value: Int) { ... }      // had to be renamed from setBlurRadius
```

Kotlin already generates `setBlurRadius(Int)` for the property, so the function had the
same JVM signature and the build failed. This happened twice, eleven setters in total.

**Rule:** if a setting needs a side effect, put it in one function and call it from the
UI; never name that function `set<Property>`. Better: copy the `Pref` shape and stop
writing the pair at all.

## 2. A setting is not done until something reads it

`drawerRows` was declared, written by a stepper and read by nothing: the drawer scrolls,
so it has no row count. It was caught only when the guard started looking for properties
that no other file mentions.

**Rule:** add the reader in the same change as the writer. If nothing reads it, delete it.

## 3. Scripted edits assert

Edits applied by a script fail silently when the pattern does not match. Three incidents
came from this: five preference keys that were never added, a workflow file replaced with
the wrong one, and a drawer body inserted twice.

**Rule:** every scripted replace either asserts the pattern was found, or prints what it
changed. A replace that matched nothing is a failure, not a no-op.

## 4. A scrolling list gets `weight(1f)`

The drawer list was placed in a `Column` with `fillMaxSize()`, so it took the whole height
and pushed everything else off-screen; only six apps were reachable. The letter strip was
a sibling instead of an overlay.

**Rule:** inside a `Column`, the scrolling child takes `Modifier.weight(1f)`; anything
drawn on top of it goes in a `Box` with `align()`.

## 4b. Wrap the UI, not the state

A `CompositionLocalProvider` around a screen's state declarations hides them from everything
below it: the sheets that read `actionTarget` then fail with "unresolved reference" three
hundred lines from the edit. Wrap only the part that draws.

```kotlin
var actionTarget by remember { ... }        // function scope

CompositionLocalProvider(LocalIconShape provides ...) {
    Box { ... }                             // UI only
}

if (actionTarget != null) { ... }           // still in function scope
```

## 5. Imports are read, not guessed

`listItems` was already aliased at the top of the file. `requestWidgetUpdate` does not
exist on `AppWidgetManager`. A `when` over `Color` and `Brush` cannot unify.

**Rule:** before using a symbol, grep the file for it. Before adding an import, check the
file's existing imports — an alias may already be there.

## 6. Resources exist before they are referenced

`role_home`, `widget_description` and `drawer_frequent` were all referenced from code
before the string existed. The guard now checks every `R.string.` against every
`values/*.xml`.

**Rule:** add the string in the same commit as the row that shows it, in both `values`
and `values-hi`.

## 7. The repository is the source of truth

Extracting a zip over a checkout leaves every file the zip does not contain, and those
files still compile. Seventy-four stale sources from an abandoned Views version broke a
build that was otherwise correct.

**Rule:** never extract over a checkout. Clone, then extract, then `git status` — or push
a tree built with `git archive`, which contains exactly the tracked files.
