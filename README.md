# Pitch Vision · Análisis de fútbol a partir de vídeo

**Aplicación Android nativa** que convierte un vídeo de un partido en un **minimapa animado**, **estadísticas por equipo** y **mapas de calor**.

Proyecto final de *Programación de Aplicaciones Móviles Nativas* · 4.º Ingeniería Informática · ULPGC · **Grupo 17**

<p align="center">
  <img src="docs/img/demo_minimapa.gif" width="640" alt="Minimapa animado de un partido analizado">
</p>

*Figura 1 · Minimapa de un partido real analizado con la app ([ver vídeo MP4](docs/demo/minimapa.mp4)).*

## 1 · Descripción y objetivos

- **Qué hace:** a partir de un vídeo grabado desde un dron cenital quieto, sitúa a cada jugador en un campo de 105 × 68 m y calcula cómo se mueve cada equipo.
- **Cómo:** el móvil sube el vídeo a un **servicio Python propio** (`backend/`), que detecta a los jugadores con un modelo preentrenado (**YOLO26s‑VisDrone** en ONNX), calibra el campo por sus líneas blancas y los sigue. **Funciona en CPU.**
- **Resultado:** la app sigue el progreso, guarda el resultado en **Room** y lo muestra en tres pestañas: **minimapa**, **equipos** y **mapas de calor**. Se puede consultar **sin conexión**.
- **Partidos:** próximos partidos y resultados de seis competiciones (LaLiga, Premier League, Serie A, Bundesliga, Ligue 1 y Champions League), con datos de **football-data.org** guardados en Room para verlos sin conexión.
- **Objetivo:** acercar a entrenadores y analistas de fútbol base un análisis de posiciones que normalmente requiere sistemas ópticos o GPS costosos.

## 2 · Autores y aportaciones individuales

**Grupo 17**

| Integrante | Aportaciones principales | Commits |
|:--|:--|--:|
| **Erick Justo Sosa** | Proyecto Android y módulo de autenticación (cuentas locales, Google y Microsoft); backend completo (API, estadísticas, seguimiento, calibración, motor cenital y detectores) con sus tests; capas de dominio y datos de los análisis; ViewModels y pantallas de historial, nuevo análisis, resultado y ajustes; corrección de la conexión con el servidor; primera versión de la documentación. | 42 |
| **Aridane Miranda Domínguez** | Funcionalidad de **partidos** (cliente de football-data.org, tabla en Room con la migración 2 → 3, repositorio, ViewModel, pantalla y 26 tests), desarrollada en la rama `feature/17-partidos` con su issue y su pull request; tests de ViewModel (31) con repositorios falsos; corrección de la configuración de Java de Gradle; capturas, bocetos y README; revisión de la memoria. | 13 |

El detalle está en el historial de commits, las [issues](https://github.com/eeriick-j/PitchVision-PAMN/issues) y los [pull requests](https://github.com/eeriick-j/PitchVision-PAMN/pulls) del repositorio.

## 3 · Funcionalidades

| Pantalla | Qué permite |
|:--|:--|
| Acceso y registro | Cuentas locales con validación en vivo, y acceso con **Google** y **Microsoft**. La sesión se mantiene al cerrar la app. |
| Historial | Lista de análisis con su estado (en curso, listo o error), borrado y consulta **sin conexión**. |
| Nuevo análisis | Selector de vídeo del sistema (**sin permisos**), nombre editable y consejos para grabar. Botón **«Ver un ejemplo»**, que no necesita servidor. |
| Resultado | **Minimapa** con reproducción, **comparativa de equipos** y **mapas de calor** por equipo. |
| Ajustes | Dirección del servidor con **«Probar conexión»**, que indica el motivo si falla. |
| Cuenta | Perfil, método de acceso y cierre de sesión. |
| Partidos | Próximos partidos y resultados por liga, con fecha, jornada, estado, marcador y estadio. Deslizar para actualizar; se ven sin conexión. |

El análisis **continúa en segundo plano** y se reanuda al volver a abrir la app.

## 4 · Capturas

<p align="center">
  <img src="docs/img/capturas/01_inicio_sesion.png" width="240" alt="Inicio de sesión">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/02_registro.png" width="240" alt="Registro">
</p>

*Figuras 2 y 3 · Inicio de sesión y registro.*

<p align="center">
  <img src="docs/img/capturas/03_historial.png" width="240" alt="Historial de análisis">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/04_nuevo_analisis.png" width="240" alt="Nuevo análisis">
</p>

*Figuras 4 y 5 · Historial y nuevo análisis.*

<p align="center">
  <img src="docs/img/capturas/05_minimapa.png" width="240" alt="Pestaña Minimapa">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/06_equipos.png" width="240" alt="Pestaña Equipos">
</p>

*Figuras 6 y 7 · Resultado de un análisis real: minimapa y comparativa de equipos.*

<p align="center">
  <img src="docs/img/capturas/07_calor_equipo_a.png" width="240" alt="Mapa de calor del Equipo A">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/08_calor_equipo_b.png" width="240" alt="Mapa de calor del Equipo B">
</p>

*Figuras 8 y 9 · Mapas de calor del Equipo A y del Equipo B.*

<p align="center">
  <img src="docs/img/capturas/09_cuenta_tema_claro.png" width="240" alt="Sesión iniciada con el tema claro">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/10_cuenta_tema_oscuro.png" width="240" alt="Sesión iniciada con el tema oscuro">
</p>

*Figuras 10 y 11 · Sesión iniciada en la pantalla Cuenta, con el tema claro y el oscuro del sistema.*

<p align="center">
  <img src="docs/img/capturas/11_historial_con_partidos.png" width="200" alt="Historial con el acceso a Partidos">
  &nbsp;
  <img src="docs/img/capturas/12_partidos_proximos.png" width="200" alt="Partidos: próximos">
  &nbsp;
  <img src="docs/img/capturas/13_partidos_resultados.png" width="200" alt="Partidos: resultados">
</p>

*Figuras 12 a 14 · Acceso a «Partidos» desde el historial (icono del balón) y pestañas de próximos partidos y resultados de LaLiga.*

**Bocetos del diseño inicial**

<p align="center">
  <img src="docs/img/bocetos/04_nuevo_analisis_diseno_inicial.png" width="240" alt="Boceto de Nuevo análisis con selector de modos">
  &nbsp;&nbsp;
  <img src="docs/img/bocetos/05_resultado_diseno_inicial.png" width="240" alt="Boceto de Resultado con pestaña Jugadores">
</p>

*Figuras 15 y 16 · Bocetos de baja fidelidad que reconstruyen el diseño inicial: el selector de tres modos de análisis y la pestaña «Jugadores», que se retiraron en la versión final.*

## 5 · Tecnologías

| Capa | Tecnologías |
|:--|:--|
| Interfaz | Kotlin 2.2 · Jetpack Compose · Material 3 · Navigation Compose |
| Estado y asincronía | MVVM · `StateFlow` · corrutinas y `Flow` |
| Datos | Room 2.8 (esquema v3 con migraciones) · DataStore Preferences |
| Red | OkHttp 4.12 · `org.json` |
| Autenticación | Credential Manager (Google) · MSAL (Microsoft) · PBKDF2‑HMAC‑SHA256 |
| Pruebas | JUnit 4 · `kotlinx-coroutines-test` · pytest |
| Datos de fútbol | API REST de football-data.org (v4) |
| Backend | Python · FastAPI · OpenCV · onnxruntime · YOLO26s‑VisDrone y YOLOX‑s (ONNX) |

## 6 · Arquitectura

| Capa | Responsabilidad |
|:--|:--|
| `ui` | Pinta el estado y emite eventos; sin lógica de negocio. |
| `viewmodel` | Mantiene el estado de cada pantalla como `StateFlow`. |
| `domain` | Modelos, contratos y reglas puras, sin dependencias de Android. |
| `data` | Room, red y preferencias. **Room es la única fuente de verdad**: la interfaz observa la base de datos y la red solo la escribe. |
| `backend` | Procesa el vídeo y calcula las estadísticas. |

```text
app/src/main/java/com/example/pitchvision
├── data        analysis/ auth/ local/ remote/
├── di          AppContainer (inyección manual)
├── domain      analysis/ auth/ model/
├── navigation  PitchVisionNavHost
├── ui          account/ analysis/ auth/ components/ settings/ theme/
└── viewmodel
backend/        app/main.py · app/stats.py · app/engines/ · tests/
```

## 7 · Requisitos y versiones

| Herramienta | Versión |
|:--|:--|
| Android Studio | Con soporte para AGP 9.5.3 (probado con 2026.2.3) |
| Android Gradle Plugin · Kotlin · Gradle Wrapper | 9.5.3 · 2.2.10 · 9.7.1 (incluido) |
| JDK para Gradle | 25, con `jlink` (Gradle lo descarga si hace falta) |
| Android SDK | `compileSdk` y `targetSdk` 37 · `minSdk` 24 (Android 7.0) |
| Python (backend) | 3.10 o superior (probado con 3.13) |

Las dependencias de la app están en `gradle/libs.versions.toml` y las del backend en `backend/requirements.txt`.

## 8 · Compilación y ejecución

**1. Backend**

```bash
cd backend
python -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python -m app.tools.descargar_modelo                # modelo de detección (36 MB, una vez)
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

En Windows basta con hacer doble clic en `backend/iniciar_backend.bat`.

**2. App**

Abre el proyecto en Android Studio y ejecuta `app` en un emulador o dispositivo con Android 7.0 o superior, o desde la terminal:

```bash
./gradlew :app:installDebug
```

**3. Conectar la app con el servidor**

| Dispositivo | Dirección en Ajustes | Requisito |
|:--|:--|:--|
| Emulador | `http://localhost:8000` (por defecto) | `adb reverse tcp:8000 tcp:8000` una vez por sesión del emulador |
| Móvil físico | IP del PC en la red local | Misma red Wi‑Fi y puerto 8000 abierto en el firewall |

Sin servidor también se puede probar la app con **«Ver un ejemplo»**. El vídeo real debe tener la cámara quieta y el campo completo visible; la guía de demostración está en [`docs/DEMO.md`](docs/DEMO.md).

**Solución de problemas**

| Síntoma | Solución |
|:--|:--|
| `jlink executable … does not exist` | Gradle está usando un Java incompleto (por ejemplo, el de VS Code). Ejecuta `./gradlew --stop` y vuelve a sincronizar; `gradle.properties` ya obliga a Gradle a usar su propio JDK. |
| La app se queda en el icono o el emulador en negro | Pon los gráficos del emulador en **Software**, o arráncalo con `emulator -avd <nombre> -gpu swiftshader_indirect`. |
| «Probar conexión» falla | Comprueba que `http://localhost:8000/api/health` responde en el PC y que `adb reverse --list` muestra `tcp:8000`. |

## 9 · Pruebas

| Parte | Tests | Comando |
|:--|--:|:--|
| App (validación, hash, lectores de JSON, URL del servidor, partidos y ViewModels) | 78 | `./gradlew :app:testDebugUnitTest` |
| Backend (estadísticas, API, seguimiento, calibración y motor cenital) | 49 | `cd backend && python -m pytest` |

## 10 · Configuración de Google y Microsoft

Los identificadores OAuth **no se versionan**. Se leen desde `local.properties`, que Git ignora:

```properties
sdk.dir=...
GOOGLE_WEB_CLIENT_ID=1234567890-abc...apps.googleusercontent.com
MICROSOFT_CLIENT_ID=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
FOOTBALL_DATA_API_KEY=tu_token_de_football_data
```

Sin las claves de Google y Microsoft la app funciona con cuentas locales; sin `FOOTBALL_DATA_API_KEY`, la pantalla de partidos muestra un aviso explicativo.

- **Google:** en [Google Cloud Console](https://console.cloud.google.com/apis/credentials), crea un ID de cliente OAuth de tipo **«Aplicación web»** (su identificador va en `GOOGLE_WEB_CLIENT_ID`) y un **cliente de Android** con el paquete `com.example.pitchvision` y la SHA‑1 de depuración (`./gradlew signingReport`).
- **football-data.org:** regístrate gratis en [football-data.org](https://www.football-data.org); el token llega por correo y va en `FOOTBALL_DATA_API_KEY`. El plan gratuito permite 10 peticiones por minuto, así que la app descarga una temporada por petición y la guarda en caché 10 minutos.
- **Microsoft:** registra una aplicación en [Azure Portal](https://portal.azure.com) → *Microsoft Entra ID*, añade la plataforma **Android** con el mismo paquete, la SHA‑1 y la URI `msal<client-id>://auth`, y copia el *Application (client) ID* en `MICROSOFT_CLIENT_ID`.

## 11 · Servicios, recursos y licencias

| Servicio o recurso | Uso | Licencia o condiciones |
|:--|:--|:--|
| Servicio de análisis propio (`backend/`) | Procesar los vídeos | Propio |
| Google Identity · Microsoft Entra | Acceso social | Condiciones de cada proveedor |
| **YOLO26s‑VisDrone** (Ultralytics; pesos de `betty0/uav-traffic-vision` en Hugging Face) | Detección de jugadores desde dron | Solo uso académico |
| **YOLOX‑s** (Megvii) | Modo de cámara lateral | Apache 2.0; pesos COCO (CC BY 4.0) |
| **football-data.org** | Próximos partidos y resultados | Plan gratuito; resultados con algo de retraso; se cita la fuente en la app |
| OpenCV · Jetpack · OkHttp · Material Icons | Vídeo y geometría · app · red · iconos | Apache 2.0 |

Ningún secreto se versiona. Las capturas y figuras de `docs/img` son propias.

**Notas de compilación.** `gradle.properties` define `android.overridePathCheck=true` (AGP 9 bloquea las rutas con caracteres no ASCII, como «4º») y `android.disallowKotlinSourceSets=false` (necesario para que KSP genere el código de Room).
