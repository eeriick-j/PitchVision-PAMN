# Pitch Vision · Análisis de fútbol a partir de vídeo

**Aplicación Android nativa** que convierte un vídeo de un partido en un **minimapa animado**, **estadísticas por equipo** y **mapas de calor**.

Proyecto final de *Programación de Aplicaciones Móviles Nativas* · 4.º Ingeniería Informática · ULPGC · **Grupo 17**

<p align="center">
  <img src="docs/img/demo_minimapa.gif" width="640" alt="Minimapa animado de un partido analizado">
</p>

*Figura 1 · Minimapa de un partido real analizado con la app ([ver vídeo MP4](docs/demo/minimapa.mp4)).*

## 1 · Resumen

- **Qué hace:** a partir de un vídeo grabado desde un dron cenital quieto, sitúa a cada jugador en un campo de 105 × 68 m y calcula cómo se mueve cada equipo.
- **Cómo:** el móvil sube el vídeo a un **servicio Python propio** (`backend/`), que detecta a los jugadores con un modelo preentrenado (**YOLO26s‑VisDrone** en ONNX), calibra el campo por sus líneas blancas y los sigue. **Funciona en CPU, sin GPU ni PyTorch.**
- **Resultado:** el móvil sigue el progreso, guarda el resultado en **Room** y lo muestra en tres pestañas: **minimapa**, **comparativa de equipos** y **mapas de calor**. Se puede **consultar sin conexión**.
- **Sin vídeo ni servidor:** el botón *«¿No tienes un vídeo? Ver un ejemplo»* abre un resultado incluido en la app, marcado como datos simulados.
- **Calidad:** arquitectura en capas (MVVM + repositorio), corrutinas sin bloquear la interfaz, **52 tests unitarios** en la app y **49 tests** en el backend.

## 2 · Autores


| Aridane Miranda Domínguez
| Erick Justo Sosa

  Grupo 17


## 3 · Funcionalidades

| Pantalla | Qué permite |
|:--|:--|
| Acceso y registro | Cuentas locales con validación en vivo, y acceso con **Google** y **Microsoft**. La sesión se mantiene al cerrar la app. |
| Historial | Lista de análisis con su estado (en curso con progreso, listo o error), borrado y consulta **sin conexión**. |
| Nuevo análisis | Selector de vídeo del sistema (**sin permisos**), nombre editable y consejos para grabar el vídeo. |
| Resultado | **Minimapa** con reproducción, **comparativa de equipos** y **mapas de calor** por equipo. |
| Ajustes | Dirección del servidor con botón **«Probar conexión»**, que indica el motivo si falla. |
| Cuenta | Perfil, método de acceso y cierre de sesión con confirmación. |

| Modo de uso | Entrada | Qué hace |
|:--|:--|:--|
| **Análisis de vídeo** | Vídeo real de **dron cenital quieto** con el campo entero visible | El servidor detecta y sigue a los jugadores y devuelve posiciones en metros. No detecta el balón, así que no hay posesión. |
| **Ver un ejemplo** | Ninguna | Abre un resultado ya calculado e incluido en la app. No necesita servidor ni internet. |

El análisis **continúa en segundo plano** y se reanuda al volver a abrir la app. No hay estadísticas por jugador: desde un dron el seguimiento individual no es fiable, así que los puntos del minimapa son anónimos.

## 4 · Capturas

<p align="center">
  <img src="docs/img/capturas/01_inicio_sesion.png" width="260" alt="Inicio de sesión">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/02_registro.png" width="260" alt="Registro">
</p>

*Figura 2 y 3 · Inicio de sesión y registro, con acceso local, Google y Microsoft.*

<p align="center">
  <img src="docs/img/capturas/03_historial.png" width="260" alt="Historial de análisis">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/04_nuevo_analisis.png" width="260" alt="Nuevo análisis">
</p>

*Figura 4 y 5 · Historial de análisis y pantalla de nuevo análisis, con las indicaciones para grabar el vídeo.*

<p align="center">
  <img src="docs/img/capturas/05_minimapa.png" width="260" alt="Pestaña Minimapa">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/06_equipos.png" width="260" alt="Pestaña Equipos">
</p>

*Figura 6 y 7 · Resultado de un análisis real: minimapa con reproducción y comparativa de equipos.*

<p align="center">
  <img src="docs/img/capturas/07_calor_equipo_a.png" width="260" alt="Mapa de calor del Equipo A">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/08_calor_equipo_b.png" width="260" alt="Mapa de calor del Equipo B">
</p>

*Figura 8 y 9 · Mapas de calor de cada equipo.*

<p align="center">
  <img src="docs/img/capturas/09_cuenta_tema_claro.png" width="260" alt="Cuenta con tema claro">
  &nbsp;&nbsp;
  <img src="docs/img/capturas/10_cuenta_tema_oscuro.png" width="260" alt="Cuenta con tema oscuro">
</p>

*Figura 10 y 11 · Pantalla de cuenta con el tema claro y el oscuro del sistema.*

## 5 · Resultado de ejemplo

Valores de la pestaña *Equipos* para el análisis de la Figura 4, un clip de 8 s grabado con dron cenital:

| Métrica | Equipo A | Equipo B |
|:--|--:|--:|
| Distancia recorrida | 0,21 km | 0,12 km |
| Posesión | — | — |
| Anchura media del bloque | 64,7 m | 38,5 m |
| Longitud media del bloque | 57,1 m | 53,4 m |

La posesión aparece como «—» porque el detector cenital no detecta el balón: la app lo indica en lugar de inventar el dato. Son valores de un clip corto de prueba; su precisión con partidos completos aún no se ha medido frente a una verdad terreno.

## 6 · Tecnologías

| Capa | Tecnologías |
|:--|:--|
| Interfaz | Kotlin 2.2 · Jetpack Compose · Material 3 · Navigation Compose |
| Estado y asincronía | MVVM · `StateFlow` · corrutinas y `Flow` |
| Datos | Room 2.8 (esquema v2 con migración) · DataStore Preferences |
| Red | OkHttp 4.12 · `org.json` |
| Autenticación | Credential Manager (Google) · MSAL (Microsoft) · PBKDF2‑HMAC‑SHA256 |
| Pruebas | JUnit 4 · `kotlinx-coroutines-test` · pytest |
| Backend | Python · FastAPI · OpenCV · onnxruntime · YOLO26s‑VisDrone y YOLOX‑s (ONNX) |

## 7 · Arquitectura


| Capa | Responsabilidad |
|:--|:--|
| `ui` | Pinta el estado y emite eventos; sin lógica de negocio. |
| `viewmodel` | Mantiene el estado de cada pantalla como `StateFlow` y sobrevive a las rotaciones. |
| `domain` | Modelos, contratos y reglas puras, sin dependencias de Android. |
| `data` | Orquesta Room, red y preferencias. **Room es la única fuente de verdad**: la interfaz observa la base de datos y la red solo la escribe. |
| `backend` | Ejecuta los modelos y calcula las estadísticas como funciones puras. |

La inyección de dependencias es manual (`AppContainer`): el grafo es pequeño y un framework añadiría configuración sin beneficio.

## 8 · Requisitos y versiones

| Herramienta | Versión |
|:--|:--|
| Android Studio | Con soporte para AGP 9.5.3 (probado con 2026.2.3) |
| Android Gradle Plugin | 9.5.3 |
| Kotlin | 2.2.10 |
| Gradle Wrapper | 9.7.1 (incluido) |
| JDK para Gradle | 25, con `jlink` (Gradle lo descarga si hace falta) |
| Android SDK | `compileSdk` y `targetSdk` 37 · `minSdk` 24 (Android 7.0) |
| Python (backend) | 3.10 o superior (probado con 3.13) |

## 9 · Compilación y ejecución

**1. Backend (sin GPU)**

```bash
cd backend
python -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python -m app.tools.descargar_modelo                # modelo de detección (36 MB, una vez)
python -m pytest                                    # 49 tests
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

En Windows basta con hacer doble clic en `backend/iniciar_backend.bat`, que crea el entorno e instala lo necesario.

**2. App**

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

También se puede abrir el proyecto en Android Studio y ejecutar `app` en un emulador o dispositivo con Android 7.0 o superior.

**3. Conectar la app con el servidor**

| Dispositivo | Dirección en Ajustes | Requisito |
|:--|:--|:--|
| Emulador (recomendado) | `http://localhost:8000` (por defecto) | `adb reverse tcp:8000 tcp:8000` una vez por sesión del emulador |
| Emulador sin `adb` | `http://10.0.2.2:8000` | El firewall del PC debe permitir el puerto 8000 |
| Móvil físico | IP del PC en la red local | Misma red Wi‑Fi y puerto 8000 abierto en el firewall |

En Windows: `& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8000 tcp:8000`.

**4. Analizar un vídeo real**

El vídeo debe tener la cámara quieta y el campo completo visible. Antes de subirlo se puede comprobar la calibración:

```bash
cd backend
python -m app.tools.calibrar mi_partido.mp4     # genera calibracion.jpg (campo detectado + vista cenital)
```

Si las esquinas no son correctas, se pueden fijar a mano con `PITCH_CORNERS` (véase [`backend/README.md`](backend/README.md)). La guía completa de demostración está en [`docs/DEMO.md`](docs/DEMO.md).

**Solución de problemas**

| Síntoma | Causa y solución |
|:--|:--|
| «Probar conexión» falla | El mensaje indica el motivo. Comprueba que `http://localhost:8000/api/health` responde en el PC, que `adb reverse --list` muestra `tcp:8000` y que en Ajustes solo está `http://localhost:8000`. |
| `jlink executable … does not exist` | Gradle está usando un Java incompleto, por ejemplo el de la extensión de Java de VS Code. `gradle.properties` incluye `org.gradle.java.installations.auto-detect=false` para que Gradle use su propio JDK. Ejecuta `./gradlew --stop` y vuelve a sincronizar. |
| La app se queda en el icono o el emulador en negro | Fallo de la aceleración gráfica del emulador. En *Device Manager → Edit → Graphics*, elige **Software**, o arráncalo con `emulator -avd <nombre> -gpu swiftshader_indirect`. |

## 10 · Pruebas

| Suite | Tests | Qué cubre |
|:--|--:|:--|
| `AuthValidatorTest` | 8 | Validación de nombre, correo y contraseña |
| `PasswordHasherTest` | 7 | Hash PBKDF2 con sal y verificación |
| `ResultParserTest` | 4 | Lectura del JSON del resultado, valores nulos y JSON dañado |
| `ServerUrlTest` | 2 | Direcciones del servidor válidas e inválidas |
| `ResultViewModelTest` | 7 | Estados cargando, no encontrado, procesando, listo y fallido |
| `NewAnalysisViewModelTest` | 11 | Envío del vídeo, errores de conexión y formato, subida en curso y ejemplo |
| `AuthViewModelTest` | 9 | Sesión, validación, credenciales incorrectas, registro y cierre de sesión |
| `AnalysisListViewModelTest` | 4 | Historial, reanudación de análisis pendientes y borrado |
| **App (total)** | **52** | `./gradlew :app:testDebugUnitTest` |
| **Backend** | **49** | `cd backend && python -m pytest` |

Los tests de ViewModel usan repositorios falsos en memoria, sin red ni base de datos. Los del backend cubren estadísticas, API, seguimiento, calibración y el motor cenital, con un vídeo `.mp4` de extremo a extremo. Los casos manuales y los dispositivos probados están en la memoria (apartado 7).

## 11 · Configuración de Google y Microsoft

Los identificadores de cliente OAuth **no se versionan**. Se leen desde `local.properties`, que Git ignora:

```properties
sdk.dir=...
GOOGLE_WEB_CLIENT_ID=1234567890-abc...apps.googleusercontent.com
MICROSOFT_CLIENT_ID=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
```

Sin estas claves la app funciona con cuentas locales, y los botones de Google y Microsoft muestran un error explicativo.

**Google**

1. En [Google Cloud Console](https://console.cloud.google.com/apis/credentials), crea un **ID de cliente OAuth de tipo «Aplicación web»**. Credential Manager devuelve un ID token cuyo `aud` debe ser ese cliente web, por eso se usa el identificador web y no el de Android.
2. Crea también un **cliente de Android** con el paquete `com.example.pitchvision` y la huella SHA‑1 de la firma de depuración, que se obtiene con `./gradlew signingReport`.
3. Copia el identificador del cliente **web** en `GOOGLE_WEB_CLIENT_ID`.

**Microsoft**

1. Registra una aplicación en [Azure Portal](https://portal.azure.com) → *Microsoft Entra ID* → *Registros de aplicaciones*.
2. En *Autenticación*, añade la plataforma **Android** con el paquete `com.example.pitchvision`, la SHA‑1 anterior y la URI de redirección `msal<client-id>://auth` (por ejemplo `msal00000000-0000-0000-0000-000000000000://auth`).
3. Copia el *Application (client) ID* en `MICROSOFT_CLIENT_ID`. La app usa la autoridad `https://login.microsoftonline.com/common` y el permiso `User.Read`.

La URI de redirección se inyecta en el manifiesto como `microsoftAuthScheme`, así que el esquema siempre coincide con el cliente configurado.

## 12 · Servicios, recursos y licencias

| Servicio o recurso | Uso | Configuración |
|:--|:--|:--|
| Servicio de análisis propio (`backend/`) | Procesar los vídeos | URL en Ajustes; sin credenciales |
| Google Identity · Microsoft Entra | Acceso social | `local.properties` (no versionado) |
| **YOLO26s‑VisDrone** (Ultralytics; pesos de `betty0/uav-traffic-vision` en Hugging Face, entrenados con VisDrone, solo uso académico) | Detección de jugadores desde dron, sin reentrenar | `python -m app.tools.descargar_modelo` (SHA‑256 verificado) |
| **YOLOX‑s** (Megvii, Apache 2.0; pesos COCO, CC BY 4.0) | Modo de cámara lateral (`VIEW=side`): jugadores y balón | Ídem |
| OpenCV (Apache 2.0) | Lectura de vídeo, geometría y calibración | `backend/requirements.txt` |
| SoccerNet `sn-gamestate` (opcional) | Motor experimental `gamestate` para retransmisiones; requiere GPU | Variables de entorno de `backend/README.md` |

Ningún secreto se versiona. Las librerías de Jetpack y OkHttp tienen licencia Apache 2.0, y los iconos son de Material Icons (Apache 2.0). Las capturas y figuras de `docs/img` son propias. Los datos de SoccerNet y SoccerTrack tienen sus propias condiciones de uso.

## 13 · Datos y privacidad

| Dato | Dónde se guarda |
|:--|:--|
| Cuentas de usuario | Room, tabla `users`. Contraseñas con PBKDF2‑HMAC‑SHA256, sal aleatoria de 16 bytes y 120 000 iteraciones. |
| Historial y resultados | Room, tabla `analyses`; el resultado completo se guarda como JSON. |
| Sesión y URL del servidor | DataStore Preferences |
| Vídeo | **No se conserva**: el servidor lo borra al terminar y el móvil solo guarda el resultado. |

## 14 · Limitaciones conocidas

1. **Cámara fija y campo completo.** El motor cenital usa una única homografía para todo el vídeo y rechaza los vídeos con la cámara en movimiento.
2. **Sin balón ni posesión** en vista cenital, porque el modelo no tiene esa clase.
3. **Jugadores anónimos.** No se identifican dorsales ni hay estadísticas por jugador.
4. **Tráfico HTTP sin cifrar** con el servidor durante el desarrollo; en producción haría falta HTTPS y autenticación del servidor.
5. **Rendimiento.** En CPU, un vídeo 4K tarda unos 6 s por muestra, así que se recomiendan clips de 10 a 20 s.

## Anexo · Estructura del repositorio

```text
app/src/main/java/com/example/pitchvision
├── data        analysis/ auth/ local/ remote/
├── di          AppContainer (inyección manual)
├── domain      analysis/ auth/ model/
├── navigation  PitchVisionNavHost
├── ui          account/ analysis/ auth/ components/ settings/ theme/
└── viewmodel
app/src/test    tests unitarios (validación, hash, parser, URL y ViewModels)
backend/        app/main.py · app/stats.py · app/engines/ · tests/
docs/           memoria · DEMO.md · PLANIFICACION.md · img/ · demo/
```

**Notas de compilación.** AGP 9 bloquea por defecto las rutas con caracteres no ASCII (por ejemplo «4º»), y el proyecto se ha desarrollado en una; por eso `gradle.properties` define `android.overridePathCheck=true`. `android.disallowKotlinSourceSets=false` es necesario para que KSP registre las fuentes generadas por Room con el soporte de Kotlin integrado de AGP 9.
