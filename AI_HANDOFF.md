# Nijatva Launcher: AI ke liye handoff

## Project
- Package `com.nijatva.launcher`, Kotlin + Jetpack Compose, scratch se bana hai (Launcher3 fork nahi). minSdk 26, targetSdk 35.
- Goal: Lawnchair jaisa launcher, phir naye features.
- Pehle padhein: `docs/AUDIT.md`, `docs/LAWNCHAIR-MAPPING.md`.

## Is round mein kiye gaye fixes (abhi compile aur phone par test NAHI hue)
1. Dono backup formats ab `restore`/`importJson` dono se khulte hain; galat type wali `dock` se crash nahi hoga.
2. Khali home page ab delete nahi hota, isliye "Add page" kaam karega. Aakhri app hatane par page rehta hai; Settings se hata sakte hain.
3. Drawer/search se lautne par wahi home page rehta hai.
4. Search mein zyada-use bonus ki seema lagai gayi.
5. Apps aur icons background thread par load hote hain.
6. `LauncherApps.Callback` se work profile ke package changes bhi milte hain.
7. Launch count ki limit 20 se 200.

## Home screen (screenshot jaisa layout, untested)
Glance header, upar page dots, neeche icons, bina background dock, sabse neeche search bar, wallpaper. Icons ke beech khali cell abhi nahi (item 2).

## App drawer (Lawnchair jaisa, untested)
Sheet, search, suggestions, Personal/Work tabs, work notice, pause work apps, scroll thumb. Nijatva tab aur A-Z strip hataye gaye.

## Menu, widget picker, settings hub (Lawnchair jaisa, untested)
Picker mein Essentials aur shortcuts abhi nahi. Placed widgets hatane ke liye home par long-press.

## Baaki kaam (priority order)
1. Build aur test: `./gradlew :app:testDebugUnitTest :app:assembleDebug`. `com.nijatva:signature` ke liye GITHUB_ACTOR aur GITHUB_TOKEN (read:packages) chahiye.
2. Cell grid: `HomeLayout` mein har item ki cellX, cellY, spanX, spanY rakhein; purane layout ka migration aur tests likhein; `data/CellGrid.kt` ko UI se jodein.
3. Cell grid ke baad: drag preview, home aur dock ke beech drag, widget ko kahin bhi rakhna aur resize karna.
4. Folder wahi bane jahan app tha (abhi page ke end mein banta hai).
5. Undo se app apni purani jagah aur page par lautey (abhi page 1 ke end mein).
6. Work aur personal copy ke custom name aur launch count alag rakhein (abhi package name se jude hain).
7. `HomeScreen.kt` aur `SettingsPages.kt` bahut badi hain; chhoti files mein todein.
8. README purana hai (version, permissions, features); code se milayein.

## AI ke liye niyam
- Ek baar mein ek kaam karo, phir build aur tests chalao.
- Purane users ka layout aur backup kabhi mat todo.
- Nayi permission bina pooche mat jodo; `policy/` checks pass hone chahiye.
- Jo test nahi kiya, use "tested" mat likho.
