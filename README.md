# Buscador 🔎

**Desliza hacia arriba en la pantalla de inicio y busca entre tus apps instaladas al instante.**

Buscador es una app Android pequeña y sin conexión a internet que sustituye la "búsqueda global" del sistema por un buscador de **apps instaladas**. En lanzadores como el de Xiaomi (HyperOS / MIUI), el gesto nativo de *deslizar hacia arriba en la pantalla de inicio* abre la búsqueda global. Con Buscador, ese mismo gesto abre una lista de tus apps con el teclado ya abierto. Escribes tres letras y la abres.

No sustituye tu lanzador ni usa servicios de accesibilidad. Tampoco toca los gestos de navegación de Android: deslizar desde el borde inferior sigue llevándote a inicio y a las apps recientes.

---

## Índice

1. [Qué hace](#qué-hace)
2. [Por qué existe](#por-qué-existe)
3. [Cómo funciona por dentro](#cómo-funciona-por-dentro)
4. [Requisitos](#requisitos)
5. [Instalación paso a paso](#instalación-paso-a-paso)
6. [Uso](#uso)
7. [Compilar desde el código fuente](#compilar-desde-el-código-fuente)
8. [Estructura del proyecto](#estructura-del-proyecto)
9. [Pruebas](#pruebas)
10. [Privacidad y permisos](#privacidad-y-permisos)
11. [Compatibilidad](#compatibilidad)
12. [Desinstalar y volver a como estaba](#desinstalar-y-volver-a-como-estaba)
13. [Solución de problemas](#solución-de-problemas)
14. [Limitaciones conocidas](#limitaciones-conocidas)
15. [Proyectos parecidos](#proyectos-parecidos)
16. [Licencia](#licencia)

---

## Qué hace

| Acción | Resultado |
|---|---|
| Deslizar hacia arriba **a media pantalla** en la pantalla de inicio | Se abre el buscador encima, con el teclado listo para escribir |
| Escribir parte del nombre (`tradu`, `camara`, `WHATS`…) | La lista se filtra al momento, sin distinguir **mayúsculas ni tildes** |
| Tocar una app de la lista | Se abre la app y el buscador se cierra |
| Pulsar **Intro / →** en el teclado con un solo resultado | Se abre esa app directamente |
| Mantener pulsada una app | La marca o desmarca como **favorita ★** (máximo 5) |
| Abrir el buscador sin escribir nada | Salen primero tus favoritas y después todas las apps en orden alfabético |
| Pulsar **Atrás**, tirar de la lista hacia abajo o salir a otra app | El buscador se cierra |
| Deslizar desde el **borde inferior** (gestos de Android) | Sigue funcionando como siempre: inicio / apps recientes |

Más detalles del buscador:

- **Orden de los resultados.** Primero las apps cuyo nombre *empieza* por lo que escribes, luego las que tienen una *palabra* que empieza por ello y al final las que simplemente lo *contienen*. Por ejemplo, con `cam` sale "Cámara" antes que "Google Cámara".
- **Siempre al día.** La lista se actualiza sola cuando instalas, actualizas o desinstalas una app.
- **Favoritos fantasma.** Si desinstalas una app favorita, desaparece de la lista y deja libre su hueco.
- **Sin resultados.** Si no hay coincidencias se muestra "Sin resultados" e Intro no hace nada.

---

## Por qué existe

En muchos móviles Xiaomi con HyperOS, el lanzador permite elegir qué pasa al deslizar hacia arriba en la pantalla de inicio. Las únicas opciones son:

- **Buscar**: abre la búsqueda global del sistema, que en la práctica es la búsqueda web de Google y **no muestra tus apps instaladas**.
- **Centro de contenido.**
- **Nada.**

No hay opción para "buscar mis apps", y el modo con cajón de aplicaciones no siempre está disponible. Las alternativas habituales tienen pegas:

| Alternativa | Problema |
|---|---|
| Cambiar de lanzador (Nova, Niagara, Kvaesitso…) | Pierdes el lanzador de Xiaomi y HyperOS puede limitar los gestos de navegación con lanzadores de terceros |
| Apps con franjas o paneles laterales (servicio de accesibilidad) | Ocupan un trozo de pantalla, piden permisos delicados y chocan con los gestos del sistema |
| Gesto en mitad de cualquier app | Imposible sin interceptar todos los toques: deslizar hacia arriba dentro de una app es hacer *scroll* |

Buscador aprovecha que **el gesto nativo "Buscar" del lanzador pide al sistema "abre la búsqueda global"**. Android tiene un ajuste para elegir qué app hace ese papel. Basta con decirle que sea Buscador.

---

## Cómo funciona por dentro

```
 Tú deslizas hacia arriba            Lanzador de Xiaomi
 a media pantalla en el inicio  ───▶ (ajuste "Buscar")
                                          │
                                          │  Intent android.search.action.GLOBAL_SEARCH
                                          ▼
                                 Android (SearchManager)
                                 ¿Quién es la búsqueda global?
                                 → lee el ajuste seguro
                                   search_global_search_activity
                                          │
                                          ▼
                              Buscador · SearchActivity
                              (ventana transparente encima del inicio)
                                          │
                     LauncherApps ◀───────┤ lista de apps + iconos
                                          │
                                          ▼
                          Tocas una app → LauncherApps.startMainActivity
```

Paso a paso:

1. **El gesto lo detecta el lanzador**, no Buscador. Por eso no hace falta ningún permiso especial ni ninguna capa invisible sobre la pantalla.
2. **El lanzador lanza el intent `android.search.action.GLOBAL_SEARCH`.** Android decide qué actividad lo atiende con `SearchManager.getGlobalSearchActivity()`, que mira primero el ajuste seguro `search_global_search_activity`.
3. **Buscador declara que sabe atender `GLOBAL_SEARCH`** (en `AndroidManifest.xml`). Si el ajuste apunta a `com.octavio.buscador/com.octavio.buscador.SearchActivity`, Android abre Buscador en lugar de Google.
4. **Ese ajuste solo se puede cambiar por ADB** (desde un ordenador, una única vez). Se mantiene tras reiniciar. Si desinstalas Buscador, Android vuelve automáticamente a la búsqueda por defecto.
5. **La lista de apps sale de `LauncherApps`** (la misma API que usan los lanzadores). Gracias a una consulta `<queries>` limitada a apps con icono, **no necesita el permiso `QUERY_ALL_PACKAGES`**.
6. **La búsqueda es local y pura.** Los nombres se normalizan (minúsculas + Unicode NFD + quitar diacríticos) y se ordenan por relevancia. Esta lógica no depende de Android y está cubierta por pruebas unitarias.

---

## Requisitos

| Requisito | Detalle |
|---|---|
| Android | 10 o superior (`minSdk 29`) |
| Lanzador | Uno cuyo gesto de deslizar hacia arriba abra la **búsqueda global**. Probado con el lanzador de Xiaomi (HyperOS) |
| Ordenador | Linux, macOS o Windows con [ADB (Android Platform Tools)](https://developer.android.com/tools/releases/platform-tools) |
| Cable USB | Para instalar la app y aplicar el ajuste una única vez |

---

## Instalación paso a paso

### 1. Activar las opciones de desarrollador en el móvil

1. **Ajustes → Sobre el teléfono.**
2. Pulsa **7 veces** sobre "Versión de HyperOS" (o "Versión de MIUI") hasta que aparezca *"Ahora eres desarrollador"*.
3. Ve a **Ajustes → Ajustes adicionales → Opciones de desarrollador** y activa:
   - **Depuración USB**
   - **Instalar vía USB** (en Xiaomi: requiere cuenta Mi y SIM insertada)
   - **Depuración USB (ajustes de seguridad)**: recomendado en Xiaomi para que el paso 4 funcione

### 2. Conectar el móvil al ordenador

```bash
adb devices
```

Debe aparecer tu móvil con el estado `device`. Si pone `unauthorized`, acepta en el móvil el aviso *"¿Permitir depuración USB?"*.

### 3. Instalar la app

Descarga el APK desde la sección *Releases* o compílalo tú mismo (ver [Compilar desde el código fuente](#compilar-desde-el-código-fuente)) e instálalo:

```bash
adb install app-debug.apk
```

> **En Xiaomi:** aparecerá en el móvil un aviso *"¿Instalar esta app vía USB?"* con una cuenta atrás. **Tienes que pulsar Instalar en el móvil.** Si no, la instalación falla con `INSTALL_FAILED_USER_RESTRICTED`.

### 4. Convertir Buscador en la búsqueda global

```bash
adb shell settings put secure search_global_search_activity com.octavio.buscador/com.octavio.buscador.SearchActivity
```

Comprueba que se ha guardado:

```bash
adb shell settings get secure search_global_search_activity
# com.octavio.buscador/com.octavio.buscador.SearchActivity
```

### 5. Configurar el gesto del lanzador

En el lanzador de Xiaomi: **Ajustes → Pantalla de inicio → Deslizar hacia arriba** (el nombre puede variar según la versión) → **Buscar**.

> Si está en "Nada" o "Centro de contenido", el gesto no llegará a Buscador.

### 6. (Opcional) Navegación por gestos

Buscador **no depende** del modo de navegación, pero está pensado para convivir con los gestos de Android:
**Ajustes → Pantalla de inicio → Navegación del sistema → Gestos.**

### 7. Probar

Ve a la pantalla de inicio y desliza hacia arriba **empezando a media pantalla**, no desde el borde inferior. Debe aparecer *"Buscar apps"* con el teclado abierto.

---

## Uso

- **Buscar:** escribe cualquier parte del nombre. `whats` → WhatsApp, `ajus` → Ajustes, `camara` → Cámara.
- **Abrir rápido:** si solo queda un resultado, pulsa la tecla **→ / Intro** del teclado.
- **Favoritos:** mantén pulsada una app para añadirla o quitarla (aparece una ★). Con el buscador vacío, tus favoritas salen arriba. El máximo es 5; si intentas añadir una sexta verás el aviso *"Máximo 5 favoritos"*.
- **Cerrar:** botón o gesto **Atrás**, o tirar de la lista hacia abajo cuando está arriba del todo.
- **Desde el icono:** Buscador también aparece como app normal en tu lanzador, por si quieres abrirlo tocando su icono.

---

## Compilar desde el código fuente

### Herramientas

| Herramienta | Versión usada |
|---|---|
| JDK | 17–21 **completo** (con `javac`; un JRE no sirve) |
| Android SDK | Plataforma 36 (`compileSdk 36`) |
| Gradle | 8.14.3 (incluido mediante el *wrapper* `./gradlew`) |
| Android Gradle Plugin | 8.13.0 |
| Kotlin | 2.2.20 |
| UI | Jetpack Compose (BOM 2025.10.00), Material 3 |

### Pasos

```bash
git clone https://github.com/sergio-octavio/launcher-buscador.git
cd launcher-buscador

# Dile a Gradle dónde está tu Android SDK (este archivo no se sube al repositorio)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# Si tu Java por defecto no trae javac, apunta a un JDK completo, por ejemplo el de Android Studio:
# export JAVA_HOME=/ruta/a/android-studio/jbr

./gradlew :app:assembleDebug
```

El APK queda en:

```
app/build/outputs/apk/debug/app-debug.apk
```

Para compilar e instalar en el móvil conectado en un solo paso:

```bash
./gradlew :app:installDebug
```

> **Nota sobre versiones de Java:** Gradle 8.14 no funciona con Java 25. Si tu Android Studio trae un JBR 25, usa un JDK 17 o 21.

---

## Estructura del proyecto

```
launcher-buscador/
├── app/
│   ├── build.gradle.kts                      # Configuración del módulo (SDK, Compose, dependencias)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml           # SearchActivity + intent GLOBAL_SEARCH + <queries>
│       │   ├── java/com/octavio/buscador/
│       │   │   ├── SearchActivity.kt         # Pantalla flotante: estado, abrir apps, favoritos
│       │   │   ├── AppRepository.kt          # Lista de apps e iconos (LauncherApps), siempre actualizada
│       │   │   ├── AppSearch.kt              # AppEntry, normalize() y filterApps(): búsqueda pura
│       │   │   ├── Favorites.kt              # Lógica de favoritos (máx. 5) y su guardado
│       │   │   └── ui/SearchPanel.kt         # Interfaz Compose: campo, lista, gestos de cierre
│       │   └── res/                          # Textos y tema transparente
│       └── test/java/com/octavio/buscador/
│           ├── AppSearchTest.kt              # Pruebas de búsqueda y orden
│           └── FavoritesTest.kt              # Pruebas de favoritos
├── docs/superpowers/                         # Diseño y plan de implementación del proyecto
├── build.gradle.kts, settings.gradle.kts     # Configuración de Gradle
└── gradlew, gradle/                          # Gradle wrapper
```

### Responsabilidades

- **`AppSearch.kt`.** Sin dependencias de Android.
  - `normalize("  Cámara ")` devuelve `"camara"`.
  - `filterApps(apps, query)` devuelve las apps que coinciden, ordenadas por relevancia: empieza por → palabra que empieza por → contiene, y luego alfabético.
- **`Favorites.kt`.**
  - `toggleFavorite` añade o quita respetando el máximo.
  - `editFavorites` descarta antes las apps desinstaladas, para que no ocupen hueco.
  - `resolveFavorites` convierte las claves guardadas en apps instaladas.
  - `favoritesFirst` pone las favoritas arriba cuando la búsqueda está vacía.
  - `FavoritesStore` las guarda en `SharedPreferences`.
- **`AppRepository.kt`.** Es único para todo el proceso.
  - Carga las apps en un hilo de fondo y escucha instalaciones y desinstalaciones con `LauncherApps.Callback`.
  - Guarda los iconos en caché.
  - Abre apps con `LauncherApps.startMainActivity`. Si la app ya no existe, avisa con un *toast* en lugar de fallar.
- **`SearchActivity.kt`.**
  - Es una ventana transparente que se abre encima de lo que haya.
  - Se cierra sola al abrir una app o al salir a otra cosa, así la próxima vez empieza limpia.
- **`SearchPanel.kt`.**
  - El teclado se abre automáticamente al aparecer.
  - Intro abre la app si solo hay un resultado.
  - La pulsación larga gestiona los favoritos.
  - Atrás o tirar hacia abajo cierran el panel.
  - El panel se traga los toques para que no lleguen a lo que hay debajo.

---

## Pruebas

```bash
./gradlew :app:testDebugUnitTest
```

Son pruebas unitarias JVM (JUnit 4) de toda la lógica que no depende de la pantalla:

| Prueba | Qué garantiza |
|---|---|
| `emptyQueryReturnsAllSortedByLabel` | Sin texto, todas las apps en orden alfabético (con tildes bien ordenadas) |
| `ignoresCaseAccentsAndSurroundingSpaces` | `"  CAMARA "` encuentra "Cámara" |
| `prefixMatchesBeforeWordStartBeforeContains` | "Cámara" sale antes que "Google Cámara" al buscar `cam` |
| `containsMatchesComeLast` | Las coincidencias en mitad del nombre van al final |
| `noMatchesReturnsEmpty` | Sin coincidencias, lista vacía |
| `sameLabelAppsAreBothKept` / `distinctKeysForSameLabel` | Dos apps con el mismo nombre aparecen las dos |
| `addsWhenAbsent` / `removesWhenPresent` / `ignoresAddBeyondMax` | Añadir, quitar y límite de 5 favoritos |
| `uninstalledFavoritesAreDropped` | Un favorito desinstalado no aparece |
| `uninstalledFavoritesFreeTheirSlotWhenEditing` | Un favorito desinstalado no ocupa hueco |
| `favoritesComeFirstWhenQueryIsEmpty` / `favoritesDoNotReorderARealSearch` | Favoritos arriba solo con la búsqueda vacía |

El comportamiento en pantalla (gesto, teclado, abrir apps, Atrás) se ha comprobado a mano en un móvil real y en un emulador.

---

## Privacidad y permisos

- **Sin permiso de internet.** La app no puede enviar nada a ningún sitio.
- **Sin servicio de accesibilidad** y sin dibujar sobre otras apps.
- **Sin `QUERY_ALL_PACKAGES`.** Solo ve las apps que tienen icono en el lanzador, que son las mismas que ves tú.
- **Lo único que guarda** son las claves de tus favoritos (`paquete/actividad`), en el almacenamiento privado de la app.

---

## Compatibilidad

| Dispositivo | Sistema | Estado |
|---|---|---|
| Xiaomi Redmi Note 13 Pro+ 5G (23090RA98G) | HyperOS 3 · Android 16 | ✅ Probado: gesto del inicio, búsqueda, abrir apps, gestos de navegación intactos |
| Emulador Pixel 7 | Android 14 | ✅ Búsqueda, favoritos y apertura de apps |
| Otros Xiaomi / Redmi / POCO con HyperOS o MIUI | — | Probablemente funcione si el gesto "Buscar" del inicio está disponible. Sin probar |
| Otros lanzadores | — | Funciona si su gesto o barra de búsqueda lanza la **búsqueda global** del sistema. Sin probar |

Si lo pruebas en otro móvil, abre un *issue* contando el modelo y el resultado.

---

## Desinstalar y volver a como estaba

```bash
adb uninstall com.octavio.buscador
adb shell settings delete secure search_global_search_activity
```

Basta con desinstalar: Android vuelve solo a la búsqueda por defecto (Google) porque Buscador ya no está instalado. El segundo comando simplemente deja el ajuste limpio.

También puedes desinstalarlo desde el móvil como cualquier otra app y, si quieres, ejecutar después el segundo comando.

---

## Solución de problemas

| Síntoma | Causa probable | Solución |
|---|---|---|
| `INSTALL_FAILED_USER_RESTRICTED` al instalar | Xiaomi pide confirmar en pantalla y no se aceptó a tiempo | Repite `adb install` con el móvil desbloqueado delante y pulsa **Instalar** |
| `adb devices` muestra `unauthorized` | No se aceptó la depuración USB | Desbloquea el móvil y acepta el aviso; si no aparece, desconecta y vuelve a conectar |
| Al deslizar se sigue abriendo Google | El ajuste no se guardó o se borró | Ejecuta de nuevo el paso 4 y comprueba con `settings get`. En Xiaomi activa *Depuración USB (ajustes de seguridad)* |
| Al deslizar no pasa nada | El gesto del lanzador está en "Nada" o "Centro de contenido" | Ponlo en **Buscar** (paso 5) |
| Se abren las apps recientes en vez del buscador | Empezaste el gesto en el borde inferior | Empieza a **media pantalla** |
| Dejó de funcionar tras una actualización del sistema | Algunas actualizaciones restauran ajustes | Repite el paso 4 |
| Error de compilación sobre `javac` o *toolchain* | Tu Java es un JRE o es Java 25 | Usa un JDK 17 o 21 completo (`export JAVA_HOME=...`) |

---

## Limitaciones conocidas

- **Solo desde la pantalla de inicio.** Dentro de otras apps, deslizar hacia arriba es hacer *scroll*, y capturarlo rompería el uso normal del móvil.
- **Requiere ADB una vez** para el ajuste de búsqueda global: Android no permite cambiarlo desde el propio móvil.
- **Apps clonadas** (Dual apps de Xiaomi), **perfil de trabajo** y **espacio privado** no aparecen: solo se listan las apps del usuario principal.
- Detalles menores pendientes:
  - la primera apertura tras reiniciar el móvil puede ir algo más lenta mientras se dibujan los iconos;
  - si una actualización cambia solo el icono de una app, puede verse el anterior hasta reiniciar el móvil.

---

## Proyectos parecidos

- [Quick Search](https://f-droid.org/en/packages/com.tk.quicksearch/): buscador de código abierto de apps, contactos, ajustes y archivos, con barra flotante.
- [Smart Edge: Sidebar & Gestures](https://apt.izzysoft.de/fdroid/index/apk/com.imi.smartedge.sidebar.panel?repo=main): panel lateral que se abre deslizando desde el borde.
- [Kvaesitso](https://github.com/Ed9en/Kvaesitso) y [µLauncher](https://github.com/jrpie/launcher): lanzadores completos centrados en la búsqueda (sustituyen al lanzador del sistema).
- [Key Mapper](https://f-droid.org/en/packages/io.github.sds100.keymapper/): asigna gestos y botones a acciones.

La diferencia de Buscador es que **reutiliza el gesto nativo del lanzador**, sin sustituirlo y sin permisos especiales.

---

## Licencia

Publicado bajo la [licencia MIT](LICENSE): puedes usar, copiar, modificar y distribuir el código libremente, siempre que mantengas el aviso de copyright y de licencia.
