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
