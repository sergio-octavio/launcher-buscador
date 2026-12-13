# App search for the home screen — design

> This document records how the design evolved. The **current design** is the last
> section, "Final design: the launcher's native gesture as the trigger". Earlier
> sections are kept as history; they describe versions that were built, tested and
> then replaced.

## Intent
On a Xiaomi Redmi Note 13 Pro+ running HyperOS, the user wants to swipe up and find any
installed app by typing part of its name.

## Goals
- Swiping up on the home screen opens a search panel with the keyboard already open and the
  list of apps.
- The list filters while typing, ignoring case and accents ("camara" finds "Cámara").
- If a single app is left, Enter opens it.
- Installs as an APK and can be removed at any time, leaving the phone as it was.

## Non-goals
- Widgets, folders, live wallpapers, themes.

## Anti-goals
- The search being slow to appear, or having to tap the field before typing.
- Getting stuck without a way back to Xiaomi's launcher.

## Constraints
- Android 14–16 (HyperOS). Apps are listed through `<queries>` on the `MAIN/LAUNCHER`
  intent; `QUERY_ALL_PACKAGES` is not needed.
- Built locally: full JDK 17–21, Android SDK platforms 35/36, `adb`.

## Approaches considered (technology)
1. **Native Kotlin + Jetpack Compose (chosen).** Fast startup, direct access to
   `PackageManager`/`LauncherApps`; the standard choice for launcher-like apps.
2. Flutter or React Native: a heavy engine that slows startup, and the launcher-specific
   parts (HOME intent, app list, icons) would be native code anyway.
3. Accessibility service with a touch zone over everything: rejected at first because it
   clashes with the system's home gesture and HyperOS kills background services.

## Builder decisions
- Package `com.octavio.buscador`, visible name "Buscador".
- Favorites: up to 5, toggled by long-pressing an app in the list, stored in
  `SharedPreferences`.
- The app list refreshes when the search opens and on install/uninstall
  (`LauncherApps.Callback`).
- Back, or pulling the list down, closes the search panel.
- Unit tests for the filtering logic (accent normalization, ordering).

## Version 1 (history): a full home-screen launcher
"Buscador" was declared as a `HOME` activity with a clean home screen (clock, date,
favorites). Swiping up anywhere on it opened the search panel.
**Replaced because** the user wanted to keep Xiaomi's launcher and the rest of the phone
unchanged.

## Version 2 (history): an add-on with a bottom edge strip
Xiaomi's launcher stays. On HyperOS 3 its home-screen swipe-up only offers "Search"
(Google, which does not find apps), "Content center" or "Nothing". The global search was
believed to be limited to system apps.
- An accessibility service placed an invisible 16 dp strip at the bottom edge, just above
  the 3-button navigation bar. Swiping up 40 dp from it opened the search from anywhere.
- Taps on the strip were replayed to the app underneath with `dispatchGesture`.
- The strip hid while the keyboard was visible and while the screen was locked.

**Replaced because** the user wanted Android's gesture navigation (bottom-edge swipe =
home / recents). That edge belongs to the system, and an accessibility service was a heavy
requirement.

## Final design: the launcher's native gesture as the trigger
The user keeps Android's gesture navigation and opens the search by swiping up from the
**middle** of the home screen.
- Xiaomi's launcher, with its swipe-up gesture set to "Search", fires
  `android.search.action.GLOBAL_SEARCH`.
- Android picks the handler through `SearchManager.getGlobalSearchActivity()`, which first
  reads the secure setting `search_global_search_activity`. Any *installed* component that
  handles `GLOBAL_SEARCH` is accepted there, not only system apps.
- `SearchActivity` declares `GLOBAL_SEARCH`, and the setting is set once over ADB.
  - Verified on a Redmi Note 13 Pro+ (HyperOS 3, Android 16): the gesture opens Buscador.
  - Navigation gestures are untouched.
- The edge strip and the accessibility service were removed. The app declares no
  permissions.
- It works from the home screen only: inside apps, swiping up is scrolling.
- UI strings are in English, with a Spanish translation (`values-es`).
- License: MIT.
