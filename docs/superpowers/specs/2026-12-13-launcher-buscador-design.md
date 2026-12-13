# Launcher con búsqueda de apps — diseño (corto)

## Intención
Octavio quiere, en su Xiaomi Redmi (Note) 13 Pro con HyperOS, deslizar de abajo
hacia arriba y buscar entre sus apps instaladas escribiendo el nombre. Eligió
construir un lanzador propio (opción 2) en lugar del cajón nativo de Xiaomi.

## Objetivos
- Pantalla de inicio limpia: hora, fecha y unas pocas apps favoritas.
- Deslizar hacia arriba en la pantalla de inicio abre un panel de búsqueda con el
  teclado ya abierto y la lista de apps.
- La lista se filtra al escribir, sin distinguir mayúsculas ni tildes
  ("camara" encuentra "Cámara").
- Si al escribir queda una sola app, Enter la abre.
- Se instala como APK y se elige como pantalla de inicio en Ajustes; se puede
  volver al lanzador de Xiaomi en cualquier momento.

## No objetivos
- Gesto global desde dentro de otras apps (Android reserva el deslizamiento
  inferior para el gesto de inicio; no se intercepta).
- Widgets, carpetas, fondos animados, temas.

## Anti-objetivos
- Que la búsqueda tarde en aparecer o que haya que tocar la barra para escribir.
- Que el lanzador quede atrapado sin forma de volver al de Xiaomi.

## Restricciones
- Android 14/15 (HyperOS). Para listar apps se usa `<queries>` con la intención
  `MAIN/LAUNCHER` (no hace falta `QUERY_ALL_PACKAGES`).
- La app debe declararse como `HOME` para poder ser pantalla de inicio.
- Se construye en esta máquina: JDK 21, Android SDK en `~/Android/Sdk`
  (plataformas 35/36), `adb` disponible.

## Enfoques considerados
1. **Kotlin nativo + Jetpack Compose (elegido).** Arranque rápido, acceso directo a
   `PackageManager`/`LauncherApps`, y es lo estándar para un lanzador.
2. Flutter o React Native: añaden un motor pesado que retrasa el arranque de la
   pantalla de inicio, y las partes propias del lanzador (intención HOME, lista
   de apps, iconos) serían código nativo igualmente.
3. Servicio de accesibilidad con zona táctil sobre todo: descartado por chocar con
   el gesto de inicio y porque HyperOS cierra servicios en segundo plano.

## Decisiones del constructor (llamadas mías)
- Nombre de paquete `com.octavio.buscador`, nombre visible "Buscador".
- Favoritos: hasta 5, se añaden/quitan con pulsación larga en la lista de búsqueda;
  se guardan en `SharedPreferences`.
- La lista de apps se refresca al volver al lanzador y al instalar/desinstalar
  (escucha de `LauncherApps.Callback`).
- Atrás o deslizar hacia abajo cierra el panel de búsqueda.
- Pruebas unitarias para la lógica de filtrado (normalización de tildes, orden).

## Cambio (2026-12-13, tras probar en el móvil): complemento en vez de lanzador
Octavio quiere seguir usando el lanzador de Xiaomi. En su HyperOS 3 el gesto de
deslizar hacia arriba en el inicio solo admite "Buscar" (Google, no encuentra apps),
"Centro de contenido" o "Nada", y la búsqueda global solo puede ser una app del sistema.
- "Buscador" deja de declararse HOME. Pasa a ser una pantalla de búsqueda flotante
  (`SearchActivity`) que se abre sobre lo que haya y se cierra al abrir una app o salir.
- Un servicio de accesibilidad pone una franja invisible de 16 dp en el borde inferior,
  encima de la barra de 3 botones. Deslizar hacia arriba desde ella (40 dp) abre el
  buscador, en el inicio o dentro de cualquier app.
- Los toques que no son deslizamiento se reenvían a lo que hay debajo (`dispatchGesture`),
  para no perder botones pegados abajo.
- La franja se oculta con el teclado visible y con la pantalla bloqueada.
- Favoritos: con la búsqueda vacía salen primero; se marcan con pulsación larga (máx. 5).
- Limitación aceptada: con navegación por gestos el borde inferior es del sistema.

## Cambio final (2026-12-13): gesto nativo del lanzador como disparador
Octavio quiere conservar la navegación por gestos de Android (deslizar desde el borde
inferior = inicio / recientes) y activar el buscador deslizando hacia arriba a media
pantalla en el inicio.
- El lanzador de Xiaomi, con el gesto en "Buscar", lanza `android.search.action.GLOBAL_SEARCH`.
  Android elige la actividad según el ajuste seguro `search_global_search_activity`.
- `SearchActivity` declara `GLOBAL_SEARCH`; el ajuste se fija una vez por ADB. Probado en
  Redmi Note 13 Pro+ (HyperOS 3, Android 16): el gesto abre el buscador y los gestos de
  navegación siguen intactos.
- Se eliminan la franja inferior y el servicio de accesibilidad (sustituyen a la sección
  anterior "complemento en vez de lanzador").
- Solo funciona desde la pantalla de inicio: dentro de las apps deslizar hacia arriba es scroll.
- Licencia MIT.
