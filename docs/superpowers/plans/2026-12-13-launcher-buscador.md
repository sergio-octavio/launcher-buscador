# Launcher "Buscador" Implementation Plan

> **Historical document.** This is the plan for **version 1**: a full home-screen launcher.
> It was implemented and then replaced by the current design, where the app acts as the
> system's global search. See the "Final design" section of
> `docs/superpowers/specs/2026-12-13-launcher-buscador-design.md`. The search and favorites
> logic (Tasks 1–2) carried over unchanged. The launcher screen (Task 3) did not.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A minimal Android launcher where swiping up on the home screen opens a search over the installed apps with the keyboard already open.

**Architecture:**
- A single Kotlin app with a `MainActivity` declared as HOME.
- The pure logic (filtering and favorites) lives in files with no Android dependencies and is tested with JUnit on the JVM.
- The UI is Jetpack Compose: a home screen plus a search panel that slides up with a vertical gesture.

**Tech Stack:** Kotlin 2.2.20, AGP 8.13.0, Gradle 8.14.3, Jetpack Compose (BOM), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-13-launcher-buscador-design.md`

## Global Constraints

- Package `com.octavio.buscador`, visible name "Buscador".
- `compileSdk = 36`, `targetSdk = 35`, `minSdk = 29`. SDK path in `local.properties` (`sdk.dir=...`).
- List apps with `LauncherApps` + `<queries>` on `MAIN/LAUNCHER`; never `QUERY_ALL_PACKAGES`.
- Favorites: at most 5, stored in `SharedPreferences` (`"buscador"`, key `"favorites"`).
- Search ignores case and accents; Enter opens the app only when exactly one is left.

## Review Focus

1. Query with uppercase, accents or surrounding spaces (`"  CAMARA "`) → finds "Cámara" (test in Task 1).
2. Query with no results → "No results" is shown and Enter does nothing (tests in Task 1 + manual check in Task 4).
3. Uninstalled favorite app → disappears from the home screen without errors (test in Task 2).
4. Pressing Home with the panel open → the panel closes and the query is cleared (Task 3, `onNewIntent`; manual check in Task 4).
5. Two apps with the same visible label → both appear, told apart by component (test in Task 1).

---

### Task 1: Gradle project + search logic

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties`, `.gitignore`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml` (empty `<application>` for now)
- Create: `app/src/main/java/com/octavio/buscador/AppSearch.kt`
- Test: `app/src/test/java/com/octavio/buscador/AppSearchTest.kt`

**Interfaces:**
- Produces:
  - `data class AppEntry(val label: String, val packageName: String, val activityName: String) { val key: String get() = "$packageName/$activityName" }`
  - `fun normalize(text: String): String` (lowercase, no diacritics via `java.text.Normalizer` NFD + strip `\p{Mn}`, `trim`)
  - `fun filterApps(apps: List<AppEntry>, query: String): List<AppEntry>`

- [ ] **Step 1: Initialize git and the wrapper.** `git init`; generate the wrapper with `gradle wrapper --gradle-version 8.14.3` after creating `settings.gradle.kts`. Plugins: `com.android.application` 8.13.0, `org.jetbrains.kotlin.android` 2.2.20, `org.jetbrains.kotlin.plugin.compose` 2.2.20.

- [ ] **Step 2: Write the failing tests** in `AppSearchTest.kt`:

```kotlin
private val camara = AppEntry("Cámara", "com.android.camera", "Camera")
private val calc = AppEntry("Calculadora", "com.miui.calculator", "Calc")
private val gcam = AppEntry("Google Cámara", "com.google.camera", "Main")
private val notas = AppEntry("Notas", "com.miui.notes", "Notes")
private val notas2 = AppEntry("Notas", "com.other.notes", "Main")
private val all = listOf(notas, gcam, calc, camara, notas2)

@Test fun emptyQueryReturnsAllSortedByLabel() =
    assertEquals(listOf("Calculadora", "Cámara", "Google Cámara", "Notas", "Notas"),
        filterApps(all, "").map { it.label })
@Test fun ignoresCaseAccentsAndSurroundingSpaces() =
    assertEquals(listOf(camara, gcam), filterApps(all, "  CAMARA "))
@Test fun prefixMatchesBeforeWordStartBeforeContains() =
    assertEquals(listOf(camara, gcam), filterApps(all, "cam"))   // "Cámara" starts; "Google Cámara" word
@Test fun noMatchesReturnsEmpty() = assertEquals(emptyList<AppEntry>(), filterApps(all, "zzz"))
@Test fun sameLabelAppsAreBothKept() = assertEquals(2, filterApps(all, "notas").size)
@Test fun distinctKeysForSameLabel() = assertNotEquals(notas.key, notas2.key)
```

- [ ] **Step 3: Run and watch it fail.** `./gradlew :app:testDebugUnitTest` → FAIL (unresolved `filterApps`/`AppEntry`).

- [ ] **Step 4: Implement `AppSearch.kt`.**
  - Ranking:
    - rank 0 if the normalized label starts with the query;
    - rank 1 if any word starts with it;
    - rank 2 if it contains it;
    - drop the rest.
  - Within a rank, sort by `normalize(label)`, then by `key`.
  - An empty query after normalizing returns every app, sorted the same way.

- [ ] **Step 5: Run** `./gradlew :app:testDebugUnitTest` → PASS (6 tests).

- [ ] **Step 6: Commit** `git add -A && git commit -m "Base project and app search logic"`

---

### Task 2: Favorites

**Files:**
- Create: `app/src/main/java/com/octavio/buscador/Favorites.kt`
- Test: `app/src/test/java/com/octavio/buscador/FavoritesTest.kt`

**Interfaces:**
- Consumes: `AppEntry.key`
- Produces:
  - `const val MAX_FAVORITES = 5`
  - `fun toggleFavorite(current: List<String>, key: String): List<String>` (removes if present; otherwise appends only if `size < MAX_FAVORITES`)
  - `fun resolveFavorites(keys: List<String>, installed: List<AppEntry>): List<AppEntry>` (in `keys` order, skipping apps that are not installed)
  - `class FavoritesStore(context: Context) { fun load(): List<String>; fun save(keys: List<String>) }` (prefs `"buscador"`, key `"favorites"`, stored as a `\n`-separated string)

- [ ] **Step 1: Failing tests:**

```kotlin
@Test fun addsWhenAbsent() = assertEquals(listOf("a", "b"), toggleFavorite(listOf("a"), "b"))
@Test fun removesWhenPresent() = assertEquals(listOf("b"), toggleFavorite(listOf("a", "b"), "a"))
@Test fun ignoresAddBeyondMax() =
    assertEquals(listOf("1","2","3","4","5"), toggleFavorite(listOf("1","2","3","4","5"), "6"))
@Test fun uninstalledFavoritesAreDropped() {
    val a = AppEntry("A", "p.a", "M"); val b = AppEntry("B", "p.b", "M")
    assertEquals(listOf(b, a), resolveFavorites(listOf(b.key, "gone/X", a.key), listOf(a, b)))
}
```

- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest` → FAIL (unresolved symbols).
- [ ] **Step 3: Implement `Favorites.kt`** with the signatures above.
- [ ] **Step 4: Run** `./gradlew :app:testDebugUnitTest` → PASS (10 tests).
- [ ] **Step 5: Commit** `git add -A && git commit -m "Favorites"`

---

### Task 3: Launcher (HOME activity, app list and UI)

**Files:**
- Modify: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/octavio/buscador/AppRepository.kt`
- Create: `app/src/main/java/com/octavio/buscador/MainActivity.kt`
- Create: `app/src/main/java/com/octavio/buscador/ui/HomeScreen.kt`, `ui/SearchPanel.kt`
- Create: `app/src/main/res/values/strings.xml`, `res/values/themes.xml`

**Interfaces:**
- Consumes: `AppEntry`, `filterApps`, `toggleFavorite`, `resolveFavorites`, `FavoritesStore`, `MAX_FAVORITES`
- Produces:
  - `class AppRepository(context: Context) { val apps: StateFlow<List<AppEntry>>; fun refresh(); fun icon(entry: AppEntry): ImageBitmap; fun launch(entry: AppEntry); fun close() }`
    - Uses `LauncherApps.getActivityList(null, Process.myUserHandle())`.
    - Registers a `LauncherApps.Callback`; any change triggers `refresh()`.
    - Caches icons by `key`.
    - `launch` goes through `LauncherApps.startMainActivity`.
  - `@Composable fun HomeScreen(favorites: List<AppEntry>, icon: (AppEntry) -> ImageBitmap, onOpen: (AppEntry) -> Unit, onSwipeUp: () -> Unit)`
  - `@Composable fun SearchPanel(query: String, onQueryChange: (String) -> Unit, results: List<AppEntry>, favoriteKeys: Set<String>, icon: (AppEntry) -> ImageBitmap, onOpen: (AppEntry) -> Unit, onToggleFavorite: (AppEntry) -> Unit, onClose: () -> Unit)`

- [ ] **Step 1: Manifest.**
  - `<queries><intent><action MAIN/><category LAUNCHER/></intent></queries>`.
  - `MainActivity` with `launchMode="singleTask"`, `stateNotNeeded="true"`, `excludeFromRecents="true"`, `windowSoftInputMode="adjustResize"`.
  - Filters `MAIN` + `HOME` + `DEFAULT` + `LAUNCHER`.
  - Theme without an action bar, with the system wallpaper visible (`android:windowShowWallpaper="true"`, translucent background).

- [ ] **Step 2: `AppRepository`** per the signature; exclude the app itself from the list.

- [ ] **Step 3: `HomeScreen`.**
  - Large time and date at the top, in the local format, updated every minute.
  - Favorites in a column at the bottom.
  - Gesture: `detectVerticalDragGestures`; once the accumulated upward drag exceeds 80 dp, call `onSwipeUp()`.
  - With no favorites, show "Swipe up to search".

- [ ] **Step 4: `SearchPanel`.**
  - Text field at the top with a `FocusRequester`. It takes focus and shows the keyboard when the panel appears (`LaunchedEffect(Unit)`).
  - `ImeAction.Go`: if `results.size == 1`, call `onOpen(results[0])`; otherwise do nothing.
  - `LazyColumn` list with icon and name. Tap opens the app; long press calls `onToggleFavorite` (★ on favorites).
  - Empty list shows "No results".
  - Pulling down from the top of the list, or `BackHandler`, calls `onClose()`.

- [ ] **Step 5: `MainActivity`.**
  - State: `searchOpen`, `query`. The panel enters with `AnimatedVisibility(slideInVertically { it })`.
  - Opening an app closes the panel and clears the query.
  - `onNewIntent` (Home pressed while the launcher is in front) closes the panel and clears the query.
  - `onResume` calls `repository.refresh()`; `onDestroy` calls `repository.close()`.

- [ ] **Step 6: Build.** `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL, APK at `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 7: Commit** `git add -A && git commit -m "Launcher with home screen and search panel"`

---

### Task 4: Install on the phone and check

- [ ] **Step 1:** Enable *Developer options → USB debugging* (and *Install via USB* on Xiaomi), connect the phone; `adb devices` lists it.
- [ ] **Step 2:** `adb install -r app/build/outputs/apk/debug/app-debug.apk` → `Success`.
- [ ] **Step 3:** On the phone, *Settings → Apps → Default apps → Home screen → Buscador*.
- [ ] **Step 4: Manual check** (record the result of each):
  - Swiping up opens the panel with the keyboard already visible.
  - Typing "camara" shows "Cámara"; Enter opens it when it is the only result.
  - "zzz" shows "No results"; Enter does nothing.
  - Long press adds/removes a favorite; it shows on the home screen; a sixth one is not added.
  - Uninstalling a favorite app removes it from the home screen.
  - Back and Home close the panel and clear the query.
  - Switching back to Xiaomi's launcher from Settings works.
