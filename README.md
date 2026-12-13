# Buscador 🔎

**Swipe up on your home screen and instantly search the apps installed on your phone.**

Buscador (Spanish for *"searcher"*) is a small, offline Android app that replaces the system's **global search** with a search over your **installed apps**.

On launchers such as Xiaomi's (HyperOS / MIUI), the native *swipe up on the home screen* gesture opens the global search. With Buscador installed, that same gesture opens a list of your apps with the keyboard already up: type three letters and tap.

It does **not** replace your launcher, uses **no** accessibility service and needs **no** permissions. It also leaves Android's navigation gestures alone: swiping up from the very bottom edge still takes you home or to recent apps.

---

## Table of contents

1. [What it does](#what-it-does)
2. [Why it exists](#why-it-exists)
3. [How it works](#how-it-works)
4. [Requirements](#requirements)
5. [Step-by-step installation](#step-by-step-installation)
6. [Usage](#usage)
7. [Building from source](#building-from-source)
8. [Project structure](#project-structure)
9. [Tests](#tests)
10. [Privacy and permissions](#privacy-and-permissions)
11. [Compatibility](#compatibility)
12. [Uninstalling and restoring the original behavior](#uninstalling-and-restoring-the-original-behavior)
13. [Troubleshooting](#troubleshooting)
14. [Known limitations](#known-limitations)
15. [Similar projects](#similar-projects)
16. [License](#license)

---

## What it does

| Action | Result |
|---|---|
| Swipe up **from the middle of the screen** on the home screen | The search panel opens on top, keyboard ready |
| Type part of a name (`tradu`, `camara`, `WHATS`…) | The list filters instantly, ignoring **case and accents** |
| Tap an app in the list | The app opens and the search closes |
| Press **Enter / →** on the keyboard when only one result is left | That app opens directly |
| Long-press an app | Marks or unmarks it as a **favorite ★** (up to 5) |
| Open the search without typing | Favorites first, then every app in alphabetical order |
| Press **Back**, pull the list down, or leave to another app | The search closes |
| Swipe up from the **bottom edge** (Android navigation gestures) | Unchanged: home / recent apps |

More about how results behave:

- **Ranking.** Apps whose name *starts with* your text come first, then apps with a *word* that starts with it, and finally apps that merely *contain* it. For example, `cam` shows "Camera" before "Google Camera".
- **Always up to date.** The list refreshes by itself when you install, update or remove an app.
- **Removed favorites.** If a favorite app is uninstalled, it disappears and frees its slot.
- **No matches.** "No results" is shown and Enter does nothing.
- **Language.** The interface is in English, with a Spanish translation used automatically on Spanish-language phones.

---

## Why it exists

On many Xiaomi phones running HyperOS, the launcher lets you choose what *swipe up on the home screen* does, but the only options are:

- **Search**: opens the system global search, which in practice is Google's **web** search. It does **not** show your installed apps.
- **Content center.**
- **Nothing.**

There is no "search my apps" option, and the app-drawer mode is not always available. The usual alternatives all have drawbacks:

| Alternative | Problem |
|---|---|
| Switch to another launcher (Nova, Niagara, Kvaesitso…) | You lose the Xiaomi launcher, and HyperOS may restrict navigation gestures with third-party launchers |
| Edge-bar / side-panel apps (accessibility service) | They occupy part of the screen, require sensitive permissions and clash with system gestures |
| A gesture inside any app | Impossible without intercepting every touch: swiping up inside an app *is* scrolling |

Buscador relies on one fact: **the launcher's native "Search" gesture asks the system to "open global search"**, and Android has a setting that chooses which app handles that. Buscador just becomes that app.

---

## How it works

```
 You swipe up from the                  Xiaomi launcher
 middle of the home screen   ───────▶   (gesture set to "Search")
                                              │
                                              │  Intent: android.search.action.GLOBAL_SEARCH
                                              ▼
                                     Android (SearchManager)
                                     "Who handles global search?"
                                     → reads the secure setting
                                       search_global_search_activity
                                              │
                                              ▼
                                  Buscador · SearchActivity
                                  (translucent window over the home screen)
                                              │
                         LauncherApps ◀───────┤  app list + icons
                                              │
                                              ▼
                        You tap an app → LauncherApps.startMainActivity
```

Step by step:

1. **The launcher detects the gesture**, not Buscador. That is why no special permission or invisible overlay is needed.
2. **The launcher fires the `android.search.action.GLOBAL_SEARCH` intent.** Android picks the activity that handles it through `SearchManager.getGlobalSearchActivity()`. That method first looks at the secure setting `search_global_search_activity`.
3. **Buscador declares that it can handle `GLOBAL_SEARCH`** (in `AndroidManifest.xml`). When the setting points to `com.octavio.buscador/com.octavio.buscador.SearchActivity`, Android opens Buscador instead of Google.
4. **That setting can only be changed over ADB** (from a computer, once).
   - It survives reboots.
   - If you uninstall Buscador, Android automatically falls back to the default search, because the setting is only honored while the target app is installed.
5. **The app list comes from `LauncherApps`**, the same API launchers use. A `<queries>` element limited to apps with a launcher icon means it **does not need the `QUERY_ALL_PACKAGES` permission**.
6. **Search is local and pure.**
   - Names are normalized: lowercase, Unicode NFD decomposition and removal of accents.
   - They are then ranked by relevance.
   - This logic has no Android dependencies and is covered by unit tests.

---

## Requirements

| Requirement | Details |
|---|---|
| Android | 10 or newer (`minSdk 29`) |
| Launcher | One whose swipe-up (or search bar) opens the **global search**. Tested with Xiaomi's launcher on HyperOS |
| Computer | Linux, macOS or Windows with [ADB (Android Platform Tools)](https://developer.android.com/tools/releases/platform-tools) |
| USB cable | To install the app and apply the setting, once |

---

## Step-by-step installation

### 1. Enable developer options on the phone

1. **Settings → About phone.**
2. Tap **"HyperOS version"** (or "MIUI version") **7 times**, until you see *"You are now a developer"*.
3. Go to **Settings → Additional settings → Developer options** and enable:
   - **USB debugging**
   - **Install via USB** (Xiaomi: requires a Mi account and a SIM card)
   - **USB debugging (Security settings)**: recommended on Xiaomi so that step 4 works

### 2. Connect the phone to the computer

```bash
adb devices
```

Your phone should be listed as `device`. If it says `unauthorized`, accept the *"Allow USB debugging?"* prompt on the phone.

### 3. Install the app

Download **`Buscador-vX.Y.Z.apk`** from the [latest release](https://github.com/sergio-octavio/launcher-buscador/releases/latest), or build it yourself (see [Building from source](#building-from-source)).

Optionally, check that the file is intact by comparing its SHA-256 with the `.sha256` file published next to it:

```bash
sha256sum Buscador-v1.0.0.apk
```

Then install it:

```bash
adb install Buscador-v1.0.0.apk
```

> You can also copy the APK to the phone and open it there (allowing "install unknown apps" for your file manager). ADB is still needed once for step 4.

> **On Xiaomi phones** a prompt *"Install this app via USB?"* appears on the phone with a countdown. **You must tap Install on the phone.** Otherwise installation fails with `INSTALL_FAILED_USER_RESTRICTED`.

### 4. Make Buscador the global search

```bash
adb shell settings put secure search_global_search_activity com.octavio.buscador/com.octavio.buscador.SearchActivity
```

Check that it was saved:

```bash
adb shell settings get secure search_global_search_activity
# com.octavio.buscador/com.octavio.buscador.SearchActivity
```

### 5. Configure the launcher gesture

In Xiaomi's launcher: **Settings → Home screen → Swipe up** (the exact name varies between versions) → **Search**.

> If it is set to "Nothing" or "Content center", the gesture will never reach Buscador.

### 6. (Optional) Gesture navigation

Buscador does **not** depend on the navigation mode, but it is designed to coexist with Android's gestures:
**Settings → Home screen → System navigation → Gestures.**

### 7. Try it

Go to the home screen and swipe up **starting from the middle of the screen** (not from the bottom edge). *"Search apps"* should appear with the keyboard open.

---

## Usage

- **Search:** type any part of the name. `whats` → WhatsApp, `sett` → Settings, `camara` → Cámara.
- **Quick open:** when a single result is left, press the keyboard's **→ / Enter** key.
- **Favorites:** long-press an app to add or remove it (a ★ appears).
  - With an empty search, favorites are listed first.
  - The limit is 5; trying to add a sixth shows *"You can have up to 5 favorites"*.
- **Close:** **Back** (button or gesture), or pull the list down when it is already at the top.
- **From its icon:** Buscador also appears as a regular app in your launcher, in case you want to open it by tapping.

---

## Building from source

### Toolchain

| Tool | Version used |
|---|---|
| JDK | 17–21, a **full JDK** (with `javac`; a JRE is not enough) |
| Android SDK | Platform 36 (`compileSdk 36`) |
| Gradle | 8.14.3 (bundled through the `./gradlew` wrapper) |
| Android Gradle Plugin | 8.13.0 |
| Kotlin | 2.2.20 |
| UI | Jetpack Compose (BOM 2025.10.00), Material 3 |

### Steps

```bash
git clone https://github.com/sergio-octavio/launcher-buscador.git
cd launcher-buscador

# Tell Gradle where your Android SDK is (this file is git-ignored)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# If your default Java has no javac, point to a full JDK, e.g. Android Studio's:
# export JAVA_HOME=/path/to/android-studio/jbr

./gradlew :app:assembleDebug
```

The APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

To build and install on the connected phone in one step:

```bash
./gradlew :app:installDebug
```

### Release build (signed and shrunk)

The APKs published in *Releases* are built with:

```bash
./gradlew :app:assembleRelease
# → app/build/outputs/apk/release/app-release.apk  (~2 MB)
```

- **Shrinking.** R8 removes unused code and resources, taking the APK from about 20 MB to about 2 MB.
- **Signing.**
  - The release is signed with a key that is **not** in this repository.
  - Gradle reads it from a git-ignored `keystore.properties` file at the project root, which holds `storeFile`, `storePassword`, `keyAlias` and `keyPassword`.
  - Without that file, the build still works but produces an **unsigned** APK, which you can sign with your own key using `apksigner`.

> An app signed with one key cannot be updated with an APK signed by another. If you installed a build you made yourself, uninstall it before installing an official release, and vice versa.

> **About Java versions:** Gradle 8.14 does not run on Java 25. If your Android Studio bundles a JBR 25, use a JDK 17 or 21 instead.

---

## Project structure

```
launcher-buscador/
├── app/
│   ├── build.gradle.kts                      # Module config: SDK levels, Compose, dependencies
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml           # SearchActivity, GLOBAL_SEARCH filter, <queries>; no permissions
│       │   ├── java/com/octavio/buscador/
│       │   │   ├── SearchActivity.kt         # Floating screen: state, opening apps, favorites
│       │   │   ├── AppRepository.kt          # App list and icons (LauncherApps), always current
│       │   │   ├── AppSearch.kt              # AppEntry, normalize(), filterApps(): pure search logic
│       │   │   ├── Favorites.kt              # Favorites rules (max 5) and their storage
│       │   │   └── ui/SearchPanel.kt         # Compose UI: field, list, close gestures
│       │   └── res/
│       │       ├── values/strings.xml        # English strings (default)
│       │       ├── values-es/strings.xml     # Spanish translation
│       │       └── values/themes.xml         # Translucent window theme
│       └── test/java/com/octavio/buscador/
│           ├── AppSearchTest.kt              # Search and ranking tests
│           └── FavoritesTest.kt              # Favorites tests
├── docs/superpowers/                         # Design notes and implementation plan (project history)
├── build.gradle.kts, settings.gradle.kts     # Gradle configuration
├── gradlew, gradle/                          # Gradle wrapper
└── LICENSE                                   # MIT
```

### Responsibilities

- **`AppSearch.kt`.** No Android dependencies.
  - `normalize("  Cámara ")` returns `"camara"`.
  - `filterApps(apps, query)` returns the matching apps ranked: starts with → a word starts with → contains, then alphabetical.
- **`Favorites.kt`.**
  - `toggleFavorite` adds or removes a favorite while respecting the limit.
  - `editFavorites` first drops uninstalled apps so they never take up a slot.
  - `resolveFavorites` turns stored keys into installed apps.
  - `favoritesFirst` puts favorites on top while the search is empty.
  - `FavoritesStore` persists them in `SharedPreferences`.
- **`AppRepository.kt`.** One instance per process.
  - Loads apps on a background thread and listens for installs and removals with `LauncherApps.Callback`.
  - Caches icons.
  - Launches apps through `LauncherApps.startMainActivity`. If an app is gone, the caller shows a toast instead of crashing.
- **`SearchActivity.kt`.**
  - A translucent window that opens over whatever is on screen.
  - It closes itself after opening an app or when you leave, so every opening starts fresh.
- **`SearchPanel.kt`.**
  - The keyboard opens automatically.
  - Enter opens the app when only one result is left.
  - Long press toggles favorites.
  - Back or pull-down closes the panel.
  - The panel swallows every touch, so nothing underneath is triggered by accident.

All public functions and classes carry KDoc comments that explain the *why*, not just the *what*.

---

## Tests

```bash
./gradlew :app:testDebugUnitTest
```

JVM unit tests (JUnit 4) cover all the logic that does not depend on the screen:

| Test | What it guarantees |
|---|---|
| `emptyQueryReturnsAllSortedByLabel` | With no text, every app in alphabetical order (accents sorted correctly) |
| `ignoresCaseAccentsAndSurroundingSpaces` | `"  CAMARA "` finds "Cámara" |
| `prefixMatchesBeforeWordStartBeforeContains` | "Cámara" ranks above "Google Cámara" for `cam` |
| `containsMatchesComeLast` | Matches in the middle of a name come last |
| `noMatchesReturnsEmpty` | No match, empty list |
| `sameLabelAppsAreBothKept` / `distinctKeysForSameLabel` | Two apps with the same name are both listed |
| `addsWhenAbsent` / `removesWhenPresent` / `ignoresAddBeyondMax` | Adding, removing and the 5-favorite limit |
| `uninstalledFavoritesAreDropped` | An uninstalled favorite is not shown |
| `uninstalledFavoritesFreeTheirSlotWhenEditing` | An uninstalled favorite does not take a slot |
| `favoritesComeFirstWhenQueryIsEmpty` / `favoritesDoNotReorderARealSearch` | Favorites on top only for an empty search |

On-screen behavior was verified by hand on a real phone and on an emulator: the gesture, the keyboard, opening apps and Back.

---

## Privacy and permissions

- **No internet permission.** The app cannot send anything anywhere.
- **No accessibility service** and no drawing over other apps.
- **No `QUERY_ALL_PACKAGES`.** It only sees apps that have a launcher icon, which are the same apps you see.
- **The only data stored** is the list of favorite keys (`package/activity`), in the app's private storage.

---

## Compatibility

| Device | System | Status |
|---|---|---|
| Xiaomi Redmi Note 13 Pro+ 5G (23090RA98G) | HyperOS 3 · Android 16 | ✅ Tested: home-screen gesture, search, opening apps, navigation gestures untouched |
| Pixel 7 emulator | Android 14 | ✅ Search, favorites and opening apps |
| Other Xiaomi / Redmi / POCO on HyperOS or MIUI | — | Likely works if the home-screen "Search" gesture is available. Untested |
| Other launchers | — | Works if their gesture or search bar fires the system **global search**. Untested |

If you try it on another phone, please open an issue with the model and the result.

---

## Uninstalling and restoring the original behavior

```bash
adb uninstall com.octavio.buscador
adb shell settings delete secure search_global_search_activity
```

Uninstalling is enough: Android goes back to the default search (Google) because Buscador is no longer installed. The second command just clears the leftover setting.

You can also uninstall it from the phone like any other app and optionally run the second command afterwards.

---

## Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| `INSTALL_FAILED_USER_RESTRICTED` when installing | Xiaomi asks for on-screen confirmation, which was not given in time | Run `adb install` again with the phone unlocked in front of you and tap **Install** |
| `adb devices` shows `unauthorized` | USB debugging was not accepted | Unlock the phone and accept the prompt; if it does not appear, unplug and replug |
| Swiping still opens Google | The setting was not saved, or was reset | Run step 4 again and check with `settings get`. On Xiaomi, enable *USB debugging (Security settings)* |
| Swiping does nothing | The launcher gesture is set to "Nothing" or "Content center" | Set it to **Search** (step 5) |
| Recent apps open instead of the search | The gesture started at the bottom edge | Start from the **middle** of the screen |
| Stopped working after a system update | Some updates reset settings | Repeat step 4 |
| Build error about `javac` or the toolchain | Your Java is a JRE, or Java 25 | Use a full JDK 17 or 21 (`export JAVA_HOME=...`) |

---

## Known limitations

- **Home screen only.** Inside other apps, swiping up is scrolling, and capturing it would break normal use of the phone.
- **ADB is needed once** for the global-search setting: Android does not let apps change it from the phone itself.
- **Not listed:** cloned apps (Xiaomi Dual apps), work-profile apps and private-space apps. Only the main user's apps are listed.
- Minor rough edges:
  - The first opening after a reboot can be slightly slower while icons are drawn.
  - If an update changes only an app's icon, the old icon may show until the phone restarts.

---

## Similar projects

- [Quick Search](https://f-droid.org/en/packages/com.tk.quicksearch/): open-source search for apps, contacts, settings and files, with a floating bar.
- [Smart Edge: Sidebar & Gestures](https://apt.izzysoft.de/fdroid/index/apk/com.imi.smartedge.sidebar.panel?repo=main): a side panel opened by swiping from the edge.
- [Kvaesitso](https://github.com/Ed9en/Kvaesitso) and [µLauncher](https://github.com/jrpie/launcher): full, search-focused launchers (they replace the system launcher).
- [Key Mapper](https://f-droid.org/en/packages/io.github.sds100.keymapper/): maps gestures and buttons to actions.

What sets Buscador apart is that it **reuses the launcher's own gesture**, without replacing the launcher and without special permissions.

---

## License

Released under the [MIT License](LICENSE). You may use, copy, modify and distribute the code freely, as long as the copyright and license notice are kept.
