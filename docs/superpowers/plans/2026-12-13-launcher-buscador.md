# Launcher "Buscador" Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Un lanzador Android mínimo donde deslizar hacia arriba en la pantalla de inicio abre un buscador de apps instaladas con el teclado ya abierto.

**Architecture:** Una sola app Kotlin con una `MainActivity` declarada como HOME. La lógica pura (filtrado y favoritos) vive en archivos sin dependencias de Android y se prueba con JUnit en la JVM. La UI es Jetpack Compose: pantalla de inicio + panel de búsqueda que sube con un gesto vertical.

**Tech Stack:** Kotlin 2.2.20, AGP 8.13.0, Gradle 8.14.3 (en caché en `~/.gradle/wrapper/dists/gradle-8.14.3-all`), Jetpack Compose (BOM), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-13-launcher-buscador-design.md`

## Global Constraints

- Paquete `com.octavio.buscador`, nombre visible "Buscador".
- `compileSdk = 36`, `targetSdk = 35`, `minSdk = 29`. SDK en `~/Android/Sdk` (`local.properties`: `sdk.dir=/home/octavio/Android/Sdk`).
- Listar apps con `LauncherApps` + `<queries>` sobre `MAIN/LAUNCHER`; nunca `QUERY_ALL_PACKAGES`.
- Favoritos: máximo 5, guardados en `SharedPreferences` (`"buscador"`, clave `"favorites"`).
- Búsqueda sin distinguir mayúsculas ni tildes; Enter abre la app solo si queda exactamente una.
- Textos de la UI en español.

## Review Focus

1. Consulta con mayúsculas, tildes o espacios alrededor (`"  CAMARA "`) → encuentra "Cámara" (test en Task 1).
2. Consulta sin resultados → se muestra "Sin resultados" y Enter no hace nada (tests en Task 1 + comprobación manual en Task 4).
3. App favorita desinstalada → desaparece de la pantalla de inicio sin errores (test en Task 2).
4. Pulsar Inicio con el panel abierto → el panel se cierra y la consulta se vacía (Task 3, `onNewIntent`; comprobación manual en Task 4).
5. Dos apps con el mismo nombre visible → aparecen las dos, distinguidas por componente (test en Task 1).

---

### Task 1: Proyecto Gradle + lógica de búsqueda

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties`, `.gitignore`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml` (solo `<application>` vacío por ahora)
- Create: `app/src/main/java/com/octavio/buscador/AppSearch.kt`
- Test: `app/src/test/java/com/octavio/buscador/AppSearchTest.kt`

**Interfaces:**
- Produces:
  - `data class AppEntry(val label: String, val packageName: String, val activityName: String) { val key: String get() = "$packageName/$activityName" }`
  - `fun normalize(text: String): String` (minúsculas, sin diacríticos vía `java.text.Normalizer` NFD + quitar `\p{Mn}`, `trim`)
  - `fun filterApps(apps: List<AppEntry>, query: String): List<AppEntry>`

- [ ] **Step 1: Inicializar git y el wrapper.** `git init` en `launcher-buscador/`; generar wrapper con `~/.gradle/wrapper/dists/gradle-8.14.3-all/*/gradle-8.14.3/bin/gradle wrapper --gradle-version 8.14.3` tras crear `settings.gradle.kts`. Plugins: `com.android.application` 8.13.0, `org.jetbrains.kotlin.android` 2.2.20, `org.jetbrains.kotlin.plugin.compose` 2.2.20.

- [ ] **Step 2: Escribir los tests que fallan** en `AppSearchTest.kt`:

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
    assertEquals(listOf(camara, gcam), filterApps(all, "cam"))   // "Cámara" empieza; "Google Cámara" palabra
@Test fun noMatchesReturnsEmpty() = assertEquals(emptyList<AppEntry>(), filterApps(all, "zzz"))
@Test fun sameLabelAppsAreBothKept() = assertEquals(2, filterApps(all, "notas").size)
@Test fun distinctKeysForSameLabel() = assertNotEquals(notas.key, notas2.key)
```

- [ ] **Step 3: Ejecutar y ver que falla.** `./gradlew :app:testDebugUnitTest` → FAIL (referencias sin resolver a `filterApps`/`AppEntry`).

- [ ] **Step 4: Implementar `AppSearch.kt`.** Orden: rango 0 si el label normalizado empieza por la consulta, 1 si alguna palabra empieza por ella, 2 si la contiene; descartar el resto. Dentro de cada rango, orden por `normalize(label)` y luego por `key`. Consulta vacía tras normalizar → todas, ordenadas igual.

- [ ] **Step 5: Ejecutar** `./gradlew :app:testDebugUnitTest` → PASS (6 tests).

- [ ] **Step 6: Commit** `git add -A && git commit -m "Proyecto base y lógica de búsqueda de apps"`

---

### Task 2: Favoritos

**Files:**
- Create: `app/src/main/java/com/octavio/buscador/Favorites.kt`
- Test: `app/src/test/java/com/octavio/buscador/FavoritesTest.kt`

**Interfaces:**
- Consumes: `AppEntry.key`
- Produces:
  - `const val MAX_FAVORITES = 5`
  - `fun toggleFavorite(current: List<String>, key: String): List<String>` (quita si está; si no, añade al final solo si `size < MAX_FAVORITES`)
  - `fun resolveFavorites(keys: List<String>, installed: List<AppEntry>): List<AppEntry>` (en el orden de `keys`, omitiendo las no instaladas)
  - `class FavoritesStore(context: Context) { fun load(): List<String>; fun save(keys: List<String>) }` (prefs `"buscador"`, clave `"favorites"`, guardado como cadena separada por `\n`)

- [ ] **Step 1: Tests que fallan:**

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

- [ ] **Step 2: Ejecutar** `./gradlew :app:testDebugUnitTest` → FAIL (símbolos sin resolver).
- [ ] **Step 3: Implementar `Favorites.kt`** con las firmas de arriba.
- [ ] **Step 4: Ejecutar** `./gradlew :app:testDebugUnitTest` → PASS (10 tests).
- [ ] **Step 5: Commit** `git add -A && git commit -m "Favoritos"`

---

### Task 3: Lanzador (actividad HOME, lista de apps y UI)

**Files:**
- Modify: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/octavio/buscador/AppRepository.kt`
- Create: `app/src/main/java/com/octavio/buscador/MainActivity.kt`
- Create: `app/src/main/java/com/octavio/buscador/ui/HomeScreen.kt`, `ui/SearchPanel.kt`
- Create: `app/src/main/res/values/strings.xml`, `res/values/themes.xml`

**Interfaces:**
- Consumes: `AppEntry`, `filterApps`, `toggleFavorite`, `resolveFavorites`, `FavoritesStore`, `MAX_FAVORITES`
- Produces:
  - `class AppRepository(context: Context) { val apps: StateFlow<List<AppEntry>>; fun refresh(); fun icon(entry: AppEntry): ImageBitmap; fun launch(entry: AppEntry); fun close() }` — usa `LauncherApps.getActivityList(null, Process.myUserHandle())`, se registra con `LauncherApps.Callback` (cualquier cambio → `refresh()`), iconos en caché por `key`, `launch` con `LauncherApps.startMainActivity`.
  - `@Composable fun HomeScreen(favorites: List<AppEntry>, icon: (AppEntry) -> ImageBitmap, onOpen: (AppEntry) -> Unit, onSwipeUp: () -> Unit)`
  - `@Composable fun SearchPanel(query: String, onQueryChange: (String) -> Unit, results: List<AppEntry>, favoriteKeys: Set<String>, icon: (AppEntry) -> ImageBitmap, onOpen: (AppEntry) -> Unit, onToggleFavorite: (AppEntry) -> Unit, onClose: () -> Unit)`

- [ ] **Step 1: Manifest.** `<queries><intent><action MAIN/><category LAUNCHER/></intent></queries>`; `MainActivity` con `launchMode="singleTask"`, `stateNotNeeded="true"`, `excludeFromRecents="true"`, `windowSoftInputMode="adjustResize"`, filtros `MAIN` + `HOME` + `DEFAULT` + `LAUNCHER`. Tema sin barra de acción, fondo de pantalla del sistema visible (`android:windowShowWallpaper="true"`, fondo translúcido).

- [ ] **Step 2: `AppRepository`** según la firma; excluir la propia app de la lista.

- [ ] **Step 3: `HomeScreen`.** Hora y fecha grandes arriba (formato local, se actualiza cada minuto), favoritos en columna abajo. Gesto: `detectVerticalDragGestures`; si el arrastre acumulado hacia arriba supera 80 dp → `onSwipeUp()`. Si no hay favoritos, texto "Desliza hacia arriba para buscar".

- [ ] **Step 4: `SearchPanel`.** Campo de texto arriba con `FocusRequester` que pide foco y muestra teclado al aparecer (`LaunchedEffect(Unit)`), `ImeAction.Go`: si `results.size == 1` → `onOpen(results[0])`, si no, nada. Lista `LazyColumn` (icono + nombre); toque → abrir; pulsación larga → `onToggleFavorite` (marca ★ en favoritos). Lista vacía → "Sin resultados". Arrastrar hacia abajo desde la parte superior de la lista o `BackHandler` → `onClose()`.

- [ ] **Step 5: `MainActivity`.** Estado: `searchOpen`, `query`. El panel entra con `AnimatedVisibility(slideInVertically { it })`. Abrir una app → cerrar panel y vaciar consulta. `onNewIntent` (Inicio pulsado con el lanzador delante) → cerrar panel y vaciar consulta. `onResume` → `repository.refresh()`. `onDestroy` → `repository.close()`.

- [ ] **Step 6: Compilar.** `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL, APK en `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 7: Commit** `git add -A && git commit -m "Lanzador con pantalla de inicio y panel de búsqueda"`

---

### Task 4: Instalar en el móvil y comprobar

- [ ] **Step 1:** Octavio activa *Opciones de desarrollador → Depuración USB* (y en Xiaomi *Instalar vía USB*), conecta el móvil; `adb devices` lista el dispositivo.
- [ ] **Step 2:** `adb install -r app/build/outputs/apk/debug/app-debug.apk` → `Success`.
- [ ] **Step 3:** En el móvil, *Ajustes → Aplicaciones → Aplicaciones predeterminadas → Pantalla de inicio → Buscador*.
- [ ] **Step 4: Comprobación manual** (anotar resultado de cada una):
  - Deslizar hacia arriba abre el panel con el teclado ya visible.
  - Escribir "camara" muestra "Cámara"; Enter la abre si es la única.
  - "zzz" muestra "Sin resultados"; Enter no hace nada.
  - Pulsación larga añade/quita favorito; aparece en la pantalla de inicio; el sexto no se añade.
  - Desinstalar una app favorita la quita de la pantalla de inicio.
  - Atrás y pulsar Inicio cierran el panel y vacían la consulta.
  - Volver al lanzador de Xiaomi desde Ajustes funciona.
