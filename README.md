# Pitch Vision

Aplicación Android nativa que analiza **vídeos de fútbol**: a partir de un vídeo obtiene un
**minimapa** animado con la posición de los jugadores, **estadísticas** (distancia, velocidad,
sprints, posesión, compacidad) y **mapas de calor**. Proyecto final de *Programación de
Aplicaciones Móviles Nativas* (4.º Ingeniería Informática, ULPGC).

El análisis de vídeo se ejecuta en un **servicio Python** con modelos preentrenados (el móvil no entrena ni ejecuta modelos)
incluido en `backend/`; el móvil sube el vídeo, sigue el progreso y guarda el resultado para
consultarlo sin conexión.

## Autores

Aridane Miranda Domínguez · Erick Justo Sosa — **Grupo 17** (reparto de tareas en la memoria, apartado 8).

## Funcionalidad

- Cuentas locales (registro e inicio de sesión) y acceso con **Google** y **Microsoft**; sesión persistente.
- **Historial** de análisis con estado (progreso, listo, error), borrado y consulta **sin conexión**.
- **Nuevo análisis**: selector de vídeo del sistema (sin permisos) y nombre. Un único tipo de análisis: vídeo de cámara fija con el campo entero visible (la pantalla explica cómo grabarlo).
- **Resultado** con tres pestañas: minimapa con reproducción, comparativa de equipos y mapas de calor por equipo. No hay estadísticas por jugador: desde un dron el seguimiento individual no es fiable (los puntos del minimapa son anónimos).
- El análisis **continúa en segundo plano** y se reanuda al reabrir la app.
- **Ajustes** para configurar y probar la dirección del servidor.

| Uso | Entrada | Qué hace |
| --- | --- | --- |
| **Análisis de vídeo** | Vídeo real de **dron cenital quieto** con el campo entero visible | El servidor detecta a los jugadores con un **YOLO26s preentrenado con VisDrone (ONNX)**, calibra el campo por sus líneas blancas, los proyecta con una homografía y los sigue. **Funciona en CPU, sin PyTorch.** No detecta el balón (sin posesión). Hay también un modo de cámara lateral con YOLOX-s |
| **Ver un ejemplo** | Ninguna | Botón «¿No tienes un vídeo? Ver un ejemplo» en *Nuevo análisis*: abre un resultado ya calculado e incluido en la app (datos simulados, se marca como tal). No necesita servidor ni internet |

El backend conserva además un adaptador experimental `gamestate` (retransmisión de TV con SoccerNet, requiere GPU) y un
motor `demo` que usan las pruebas; la app no los ofrece.
## Capturas

⚠ COMPLETAR: añade capturas reales en `docs/img/` (historial, nuevo análisis, minimapa, equipos, calor).
Ilustración del resultado (render del motor demo):

![Minimapa](docs/img/minimapa.png)

## Tecnologías

Kotlin 2.2 · Jetpack Compose · Material 3 · MVVM · Navigation Compose · Room 2.8 (v2 con migración) ·
DataStore · Corrutinas y Flow · OkHttp 4.12 · Credential Manager y MSAL (acceso social) ·
Backend: Python · FastAPI · OpenCV · onnxruntime · modelos preentrenados YOLO26s‑VisDrone y YOLOX‑s (ONNX).

## Arquitectura

```
ui (Compose) → viewmodel (StateFlow) → domain (modelos, AnalysisRepository, errores)
                                              ↑
              data (Room · DataStore · OkHttp) ──HTTP/JSON──► backend (FastAPI + motores)
```

```
app/src/main/java/com/example/pitchvision
├── data       analysis/ auth/ local/ remote/
├── di         AppContainer (inyección manual)
├── domain     analysis/ auth/ model/
├── navigation PitchVisionNavHost
├── ui         account/ analysis/ auth/ components/ settings/ theme/
└── viewmodel
backend/       app/main.py · app/stats.py · app/engines/ · tests/
docs/          memoria.md · Memoria_PitchVision.pdf · DEMO.md · PLANIFICACION.md
```

Detalle y justificación en la memoria (`docs/Memoria_PitchVision.pdf`).

## Requisitos y versiones

- Android Studio con AGP 9.5.3, Kotlin 2.2.10, Gradle Wrapper 9.7.1 (incluido), JDK del IDE.
- Android SDK 37, `minSdk` 24.
- Backend: Python 3.10 o superior.

## Compilación y ejecución

**1. Backend (sin GPU):**

```bash
cd backend
python -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python -m app.tools.descargar_modelo                # modelo preentrenado de detección (36 MB, una vez)
python -m pytest                                    # 49 tests (incluye un vídeo .mp4 de extremo a extremo)
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

**2. App:**

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

o abrir el proyecto en Android Studio y ejecutar `app` en un emulador/dispositivo con Android 7.0+.
En el emulador el servidor es `http://localhost:8000` (valor por defecto) y requiere redirigir el puerto una vez por
sesión del emulador: `adb reverse tcp:8000 tcp:8000` (en Windows,
`& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8000 tcp:8000`). Alternativa sin `adb`:
`http://10.0.2.2:8000`, que depende de que el firewall del PC permita el puerto 8000. En un móvil físico, la IP
del PC en la red local, configurada en **Ajustes**. Si «Probar conexión» falla, el mensaje indica el motivo (por ejemplo
`HTTP 404` o el error de red).

**Si la app no conecta con el servidor** (comprobaciones en orden):

1. La ventana de `iniciar_backend.bat` sigue abierta y `http://localhost:8000/api/health` responde en el navegador del PC.
2. En el emulador, `adb reverse --list` muestra `tcp:8000` (repite el `adb reverse` tras reiniciar el emulador) y
   Ajustes contiene solo `http://localhost:8000`, sin `/api/health` ni espacios.
3. Con `10.0.2.2` o con un móvil físico, el firewall de Windows debe permitir el puerto 8000:
   `netsh advfirewall firewall add rule name="PitchVision" dir=in action=allow protocol=TCP localport=8000`
   (PowerShell como administrador). El móvil y el PC deben estar en la misma red, sin aislamiento de clientes. Guía de demo y pruebas en [`docs/DEMO.md`](docs/DEMO.md).

En Windows basta con hacer doble clic en `backend/iniciar_backend.bat` (crea el entorno e instala lo necesario).

**Analizar un vídeo real:** el vídeo debe tener la cámara quieta y el campo completo visible.
Antes de subirlo puedes comprobar que el campo se calibra bien:

```bash
cd backend
python -m app.tools.calibrar mi_partido.mp4     # escribe calibracion.jpg (campo detectado + vista cenital)
```

Si las esquinas no son correctas, defínelas a mano con `PITCH_CORNERS` (véase [`backend/README.md`](backend/README.md)).
El motor `gamestate` (retransmisión de TV) requiere GPU y no se ha podido validar en el entorno de desarrollo.

## Configuración de Google y Microsoft

Los identificadores de cliente OAuth **no se versionan**. Se leen desde `local.properties`
(ignorado por Git, junto al archivo del SDK):

```properties
sdk.dir=...
GOOGLE_WEB_CLIENT_ID=1234567890-abc...apps.googleusercontent.com
MICROSOFT_CLIENT_ID=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
```

Sin estas claves la aplicación funciona con cuentas locales; los botones sociales muestran un
error explicativo hasta que se configuren.

### Google

1. En [Google Cloud Console](https://console.cloud.google.com/apis/credentials) crea un
   **ID de cliente OAuth de tipo "Aplicación web"**. Credential Manager devuelve un ID token y
   el `aud` debe ser ese cliente web, por eso se usa el identificador web y no el de Android.
2. Crea también un **cliente de Android** con el nombre de paquete `com.example.pitchvision` y
   la huella SHA-1 de la firma de depuración:

   ```bash
   ./gradlew signingReport
   ```

   Copia la SHA-1 de la variante `debug` (y añade la de release si publicas la app).
3. Copia el identificador del cliente **web** en `GOOGLE_WEB_CLIENT_ID`.

### Microsoft

1. Registra una aplicación en [Azure Portal](https://portal.azure.com) → *Microsoft Entra ID*
   → *Registros de aplicaciones*.
2. En *Autenticación* añade la plataforma **Android** con el nombre de paquete
   `com.example.pitchvision`, la SHA-1 anterior y la URI de redirección
   `msal<client-id>://auth`, sustituyendo `<client-id>` por el identificador de la aplicación
   (por ejemplo `msal00000000-0000-0000-0000-000000000000://auth`).
3. Copia el *Application (client) ID* en `MICROSOFT_CLIENT_ID`. La aplicación usa la autoridad
   `https://login.microsoftonline.com/common` y el permiso `User.Read`.

La URI de redirección se inyecta en el manifiesto como `microsoftAuthScheme`, de modo que el
esquema siempre coincide con el cliente configurado.

## Servicios y recursos

| Servicio / recurso | Uso | Configuración |
| --- | --- | --- |
| Servicio de análisis propio (`backend/`) | Procesar vídeos | URL en Ajustes de la app; sin credenciales |
| Google Identity / Microsoft Entra | Acceso social | `local.properties` (no versionado) |
| **YOLO26s‑VisDrone** (Ultralytics, `betty0/uav-traffic-vision` en Hugging Face; pesos entrenados con VisDrone, solo uso académico) en ONNX | Motor `topview`, vista cenital (por defecto): detección de jugadores desde un dron (modelo preentrenado, sin reentrenar) | Se descarga con `python -m app.tools.descargar_modelo` (SHA-256 verificado) |
| **YOLOX-s** (Megvii, Apache 2.0), pesos COCO en ONNX | Motor `topview`, vista lateral (`VIEW=side`): jugadores y balón (modelo preentrenado, sin reentrenar) | Se descarga con `python -m app.tools.descargar_modelo` (SHA-256 verificado) |
| OpenCV (Apache 2.0) | Lectura de vídeo, ejecución del modelo ONNX (DNN) y geometría | `backend/requirements.txt` |
| SoccerNet `sn-gamestate` (opcional) | Motor `gamestate` (retransmisión, requiere GPU) | Variables de entorno de `backend/README.md` |

Ningún secreto se versiona. Los modelos y datasets tienen sus propias licencias (YOLOX: Apache 2.0; los pesos están entrenados con COCO, CC BY 4.0;
los datos de SoccerNet y SoccerTrack, sus condiciones de uso). Los iconos son de Material Icons (Apache 2.0)
y las ilustraciones de `docs/img` son propias.

## Cuentas locales y datos

- Room: `users` (un perfil por correo) y `analyses` (historial; el resultado completo como JSON).
- Contraseñas con `PBKDF2-HMAC-SHA256`, sal aleatoria de 16 bytes y 120 000 iteraciones.
- DataStore: identificador de sesión y dirección del servidor.
- El vídeo no se conserva: el servidor lo borra al terminar y el móvil solo guarda el resultado.

## Pruebas

```bash
./gradlew :app:testDebugUnitTest      # validación, hash, parser JSON, URL del servidor
cd backend && python -m pytest        # 49 tests: estadísticas, API, seguimiento, calibración y motor cenital
```

## Notas

- El proyecto vive en una ruta con caracteres no ASCII (`...\4º\PAMN`). AGP 9 lo bloquea por
  defecto y por eso `gradle.properties` define `android.overridePathCheck=true`. Además,
  Gradle 9.6 escribía el *classpath* de los procesos de test en UTF-8 mientras la JVM de
  Windows lo leía con la página de códigos ANSI, lo que rompía `testDebugUnitTest`; el wrapper
  usa **9.7.1**, que ya escribe ese archivo con la codificación nativa.
- `android.disallowKotlinSourceSets=false` es necesario para que KSP registre las fuentes
  generadas por Room con el soporte de Kotlin integrado de AGP 9.
