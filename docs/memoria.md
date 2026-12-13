<div class="portada" markdown="1">

# Pitch Vision

**Análisis de partidos de fútbol con minimapa y estadísticas a partir de un vídeo**

Programación de Aplicaciones Móviles Nativas · Trabajo final · 4.º Ingeniería Informática (ULPGC)

**Grupo:** ⚠ COMPLETAR (número de grupo) 

**Repositorio:** <https://github.com/eeriick-j/PitchVision-PAMN>

**Versión entregada:** etiqueta `v1.0.0` ⚠ COMPLETAR (commit: ______)

</div>

<div class="aviso" markdown="1">

**Cómo leer esta memoria.** Los textos marcados con ⚠ COMPLETAR son datos que solo el equipo puede aportar (número de grupo, capturas del emulador, dispositivos probados, enlaces a issues y PR, reparto real del trabajo). Las figuras 4 y 5 se han generado con los datos del motor de demostración para ilustrar el resultado; sustitúyelas o acompáñalas con capturas reales de la app.

</div>

<div class="pb"></div>

## 1 Introducción y objetivos

**Pitch Vision** es una aplicación Android nativa que convierte un vídeo de fútbol en información táctica y física: un **minimapa** animado con la posición de los jugadores (anónimos), **estadísticas por equipo** (distancia, posesión cuando se detecta el balón, compacidad) y **mapas de calor por equipo**. El servidor calcula además velocidad y sprints por jugador, pero la app no los muestra (véase el apartado 6).

**Necesidad.** El análisis de rendimiento con datos de posición está reservado a clubes con sistemas ópticos o GPS costosos. Un entrenador de base, un analista aficionado o un jugador solo disponen de un vídeo. La aplicación acerca esa información usando modelos de visión por computador públicos del ecosistema **SoccerNet** (reconstrucción del estado de juego en retransmisiones) y un enfoque cenital tipo **SoccerTrack** (vídeo de dron u ojo de pez).

**Público objetivo.** Entrenadores y analistas de fútbol base y amateur, y estudiantes de ciencia de datos deportiva.

**Objetivos.**

1. Ofrecer un recorrido completo: registrarse → subir un vídeo → seguir el procesamiento → explorar el resultado → consultarlo después sin conexión.
2. Separar responsabilidades con una arquitectura en capas (MVVM + repositorio) y justificarla.
3. Mantener los modelos pesados fuera del móvil, en un servicio propio, sin bloquear nunca la interfaz.
4. Verificar la lógica de estadísticas y los errores relevantes con pruebas automatizadas.

**Alcance.** Incluido: cuentas locales y con Google/Microsoft, historial de análisis, subida de vídeo, minimapa con reproducción, estadísticas, mapas de calor, ajustes del servidor y persistencia offline del resultado. **Fuera de alcance:** reconocimiento de dorsales e identidad de jugadores, detección de eventos (goles, pases), streaming en directo, versión iOS y publicación en tiendas.

## 2 Análisis de requisitos

**Actores.** Usuario autenticado (único actor humano) y Servidor de análisis (sistema externo propio).

### Requisitos funcionales

| Id | Requisito | Verificación |
| --- | --- | --- |
| RF1 | El usuario puede crear una cuenta, iniciar sesión (local, Google, Microsoft) y cerrar sesión; la sesión persiste. | Manual A1, A10; tests de validación y hash |
| RF2 | El usuario puede elegir un vídeo del dispositivo y analizarlo (cámara fija con el campo entero visible), o abrir un resultado de ejemplo incluido en la app sin vídeo ni servidor. | Manual A3 |
| RF3 | La app sube el vídeo al servidor y muestra el progreso del procesamiento. | Manual A3; API B1 |
| RF4 | El procesamiento continúa aunque se salga de la pantalla o se cierre la app, y se reanuda al volver. | Manual A4 |
| RF5 | El resultado muestra un minimapa con reproducción (play/pausa/deslizador). | Manual A3 |
| RF6 | El resultado muestra estadísticas por equipo (distancia, posesión si hay balón, anchura/longitud del bloque) y mapas de calor por equipo. La app **no muestra estadísticas por jugador**: el servidor las calcula, pero desde un dron el seguimiento individual no es fiable (cruces de identidad). | Tests B7 |
| RF7 | El resultado muestra mapas de calor por equipo (la vista por jugador se retiró; véase RF6). | Manual A3 |
| RF8 | Los análisis terminados se guardan y se consultan sin conexión; se pueden eliminar. | Manual A5, A8 |
| RF9 | El usuario configura la dirección del servidor y puede probar la conexión. | Manual A7; test `ServerUrlTest` |

### Requisitos no funcionales

| Id | Requisito | Verificación |
| --- | --- | --- |
| RNF1 | La interfaz no se bloquea durante subida, sondeo o análisis del JSON (corrutinas, `Dispatchers.IO/Default`). | Revisión de código; Manual A3 |
| RNF2 | Errores esperados (servidor caído, formato, tamaño, JSON dañado) se muestran con un mensaje comprensible, sin cierres. | Manual A2, A6; tests B2–B6 |
| RNF3 | Privacidad: el vídeo se borra del servidor al terminar; en el móvil solo se guarda el resultado. | Test B1 |
| RNF4 | Contraseñas con PBKDF2-HMAC-SHA256 y sal; claves OAuth fuera del repositorio. | Tests `PasswordHasherTest` |
| RNF5 | Accesibilidad básica: descripciones de contenido en iconos y lienzos, texto escalable, contraste del tema. | Revisión manual |
| RNF6 | `minSdk` 24; tema claro/oscuro; adaptación a pantallas anchas (ancho máximo del contenido). | Manual A9 |

### Historias de usuario (resumen)

- *Como entrenador quiero subir el vídeo de mi partido para ver cuánto corrió cada equipo.*
- *Como analista quiero ver el mapa de calor de un equipo para comprobar si jugó abierto por bandas.*
- *Como usuario quiero que el análisis siga aunque cierre la app, porque tarda minutos.*

## 3 Diseño de la interfaz y experiencia de usuario

**Navegación.** Un único `NavHost` con seis destinos:

```
Splash ─► Auth ──(sesión)──► Historial ──► Nuevo análisis ──► Resultado
                                 │  ▲                            ▲
                                 │  └── Volver ◄─────────────────┘
                                 ├──► Ajustes (servidor)
                                 └──► Cuenta ──► Cerrar sesión ──► Auth
```

| Pantalla | Contenido |
| --- | --- |
| Acceso / Registro | Formularios con validación en vivo y botones de Google y Microsoft. |
| Historial | Lista de análisis con fecha, modo y estado (barra de progreso, «Listo» o error). Botón flotante «Nuevo análisis». Estado vacío y de carga. |
| Nuevo análisis | Selector de vídeo (selector de fotos del sistema, sin permisos), nombre editable, consejos para grabar el vídeo (cámara quieta, campo entero visible, buena resolución), botón con indicador de subida, errores en línea y el enlace «¿No tienes un vídeo? Ver un ejemplo». Se eliminó el selector de modos: elegir un motor es una decisión técnica que el usuario no debe tomar. |
| Resultado | Tres pestañas: **Minimapa** (campo a escala, reproducción), **Equipos** (barras comparativas) y **Calor** (por equipo). No hay pestaña de jugadores. Insignia «Datos simulados» en modo demo. |
| Ajustes | Dirección del servidor (por defecto `http://localhost:8000`; se descarta cualquier ruta que se pegue), «Probar conexión» (si falla, muestra el motivo) y «Guardar». |
| Cuenta | Perfil, método de acceso y cierre de sesión con confirmación. |

**Decisiones de interacción.**

- *Selector de fotos del sistema* en lugar de permisos de almacenamiento: menos fricción y menos superficie de privacidad.
- *Procesamiento desacoplado de la pantalla:* al enviar el vídeo se navega directamente a la pantalla de resultado, que muestra el progreso; se puede volver al historial sin perder nada.
- *Colores de equipo fijos* (azul y coral) sobre un campo verde, para que se distingan con cualquier tema; el resto de la UI sigue el tema Material 3 verde esmeralda existente.
- *Datos simulados siempre señalados*, para que nadie confunda la demo con un análisis real.

**Accesibilidad y adaptación.** Los lienzos del campo exponen `contentDescription`; los iconos de acción tienen etiqueta; el contenido usa `safeDrawing` y un ancho máximo de 720 dp para tabletas y horizontal. El campo conserva la proporción 105 × 68 con `aspectRatio`.

**Cambios respecto al diseño inicial.** La pantalla de inicio previa (perfil con un aviso «próximamente») pasó a ser la pantalla *Cuenta*, accesible desde el avatar; el historial ocupa su lugar. ⚠ COMPLETAR: añadir los bocetos iniciales y las capturas finales (Figuras 1 y 2).

*Figuras 1 y 2 — Capturas del historial y del resultado: ⚠ COMPLETAR.*

![](img/minimapa.png){: style="max-height:7.2cm" }

<p class="cap">Figura 4 — Render del minimapa a partir de un resultado del motor demo (equivalente a la pestaña Minimapa)</p>

![](img/heatmap.png){: style="max-height:7.2cm" }

<p class="cap">Figura 5 — Render del mapa de calor del Equipo A (equivalente a la pestaña Calor)</p>

## 4 Arquitectura de la aplicación

Se adopta **MVVM con patrón repositorio** sobre una arquitectura **cliente–servidor**:

![](img/arquitectura.png){: style="max-height:11cm" }

<p class="cap">Figura 3 — Componentes y capas</p>

| Capa | Responsabilidad | Implementación |
| --- | --- | --- |
| UI | Pintar el estado y emitir eventos; sin lógica de negocio. | Pantallas Compose en `ui/` |
| ViewModel | Mantener el estado de pantalla (`StateFlow` de `UiState`), sobrevivir a rotaciones. | `viewmodel/` |
| Dominio | Modelos, contratos y reglas puras (`AnalysisRepository`, `ServerUrl`, errores tipados). Sin dependencias de Android. | `domain/` |
| Datos | Orquestar Room, red y preferencias; única fuente de verdad. | `data/` |
| Servidor | Ejecutar modelos y calcular estadísticas. | `backend/` |

**Por qué un servidor.** SoccerNet-GSR y los detectores YOLO están en PyTorch y necesitan GPU; ejecutarlos en el móvil exigiría convertir y cuantizar varios modelos y degradaría la precisión. Con un servicio propio, el móvil solo sube un vídeo y descarga un JSON de ~100 KB.

**Por qué una sola fuente de verdad (Room).** La UI observa la base de datos; la red solo la escribe. Así el historial y los resultados funcionan sin conexión y el estado es coherente tras rotar, volver atrás o reiniciar.

**Inyección de dependencias manual** (`AppContainer`): el grafo es pequeño y un framework añadiría configuración sin beneficio.

**Backend:** `main.py` (API y trabajos), `engines/` (estrategia intercambiable por modo) y `stats.py` (funciones puras). La separación permite probar las estadísticas sin vídeo, modelos ni red.

## 5 Gestión y persistencia de datos

| Dato | Almacén | Justificación |
| --- | --- | --- |
| Cuentas de usuario | Room, tabla `users` | Existente: perfiles locales, correo único, hash+sal. |
| Historial de análisis | Room, tabla `analyses` | Consulta ordenada por usuario/fecha, borrado y actualización de progreso. |
| Resultado completo | Columna `result_json` (documento) | Siempre se lee entero; modelarlo en tablas (equipos, jugadores, cuadros, celdas) multiplicaría entidades sin ninguna consulta que lo aproveche. |
| Sesión y URL del servidor | DataStore Preferences | Pares clave–valor pequeños. |
| Vídeo | No se guarda | Privacidad y espacio; el servidor lo elimina al terminar. |

**Tabla `analyses`:** `id` (PK, el del servidor), `user_id`, `title`, `created_at`, `engine`, `status` (`PROCESSING|DONE|FAILED`), `progress`, `error`, `result_json`.

**Decisiones de diseño de datos.**

- La lista usa una *proyección* (`AnalysisRow`) que omite `result_json`, para no cargar ~100 KB por fila.
- **Migración 1→2** escrita a mano (`CREATE TABLE`), de modo que actualizar la app conserva las cuentas ya creadas.
- No se usa clave foránea hacia `users` para mantener simple la migración; el aislamiento por usuario se garantiza filtrando por `user_id`.

**Modelo del resultado (JSON de la API).** Coordenadas en metros con origen en la esquina superior izquierda (105 × 68). Equipos: distancia, posesión (`null` si no hay balón), anchura/longitud media, rejilla de calor 14 × 21 (celdas de 5 m, normalizada 0–1). Jugadores: distancia, velocidades, sprints y rejilla propia (el servidor los calcula, pero la app no los muestra). Cuadros: `{t, p:[[id,equipo,x,y]], b:[x,y]|null}` a 5 fps.

**Estadísticas** (`backend/app/stats.py`): media móvil de 3 muestras para suavizar la detección; velocidades superiores a 12 m/s se descartan como saltos de identidad; sprint = tramo continuo ≥ 25 km/h; posesión = porcentaje de muestras con balón en que el jugador más cercano (≤ 3 m) es de cada equipo.

## 6 Desarrollo e implementación

### Estructura

```
app/src/main/java/com/example/pitchvision
├── data
│   ├── analysis   AnalysisRepositoryImpl, SettingsStore
│   ├── auth       (módulo de autenticación previo)
│   ├── local      Room: UserEntity/Dao, AnalysisEntity/Dao, PitchVisionDatabase (v2)
│   └── remote     AnalysisApi (OkHttp), ResultParser (org.json)
├── di             AppContainer
├── domain         analysis/ (modelos, repositorio, errores, ServerUrl), auth/, model/
├── navigation     PitchVisionNavHost
├── ui             account/, analysis/ (lista, nuevo, resultado), auth/, components/, settings/, theme/
└── viewmodel      Auth, AnalysisList, NewAnalysis, Result, Settings
backend/           app/main.py, app/stats.py, app/engines/{demo,gamestate,topview}.py, tests/
```

### Estado

Cada pantalla tiene un `UiState` inmutable expuesto como `StateFlow` y recogido con `collectAsStateWithLifecycle`. El resultado usa una `sealed interface` (`Loading`, `NotFound`, `Processing`, `Failed`, `Ready`) que obliga a tratar todos los casos, incluidos los estados de carga y error.

### Programación asíncrona

- **Corrutinas y Flow.** Room devuelve `Flow`; el repositorio los transforma con `map` y `flowOn(Dispatchers.Default)` para analizar el JSON fuera del hilo principal.
- **Red.** `Call.await()` envuelve `enqueue` en `suspendCancellableCoroutine` y cancela la llamada si se cancela la corrutina. La subida se hace en *streaming* desde el `ContentResolver`, sin cargar el vídeo en memoria. La lectura del cuerpo de la respuesta se hace dentro de `withContext(Dispatchers.IO)`: la corrutina puede reanudarse en el hilo principal y leer ahí lanzaba `NetworkOnMainThreadException`.
- **Seguimiento en segundo plano.** El repositorio lanza el sondeo (cada 1,5 s) en un `CoroutineScope(SupervisorJob() + Dispatchers.IO)` de ámbito de aplicación, de modo que sobrevive a las pantallas. Un conjunto concurrente evita sondeos duplicados; los fallos de red se reintentan 5 veces antes de marcar el análisis como fallido; `resumePending()` retoma al arrancar los análisis que seguían en curso (el servidor conserva el resultado).
- **Reproducción del minimapa.** Un `LaunchedEffect(playing)` avanza el índice de cuadro con `delay`, y se detiene solo al final.
- **Backend.** FastAPI ejecuta cada trabajo con `BackgroundTasks`; el estado se comparte con un cerrojo y el resultado se guarda en disco para sobrevivir a reinicios.

### Servicios y modelos

| Elemento | Uso |
| --- | --- |
| **SoccerNet sn-gamestate (TrackLab)** | Motor `gamestate`: detección (YOLOv8), ReID, seguimiento, afiliación a equipo y calibración de campo preentrenados → posiciones en el campo. |
| **YOLO26s‑VisDrone** (Ultralytics; pesos de `betty0/uav-traffic-vision` en Hugging Face, entrenados con VisDrone, uso académico) en ONNX | Motor `topview`, vista cenital (por defecto): detección de jugadores desde un dron, **sin reentrenar**, con onnxruntime en CPU | Se descarga con `python -m app.tools.descargar_modelo` (SHA-256 verificado) |
| **YOLOX-s** (Megvii; pesos preentrenados en COCO, formato ONNX) | Motor `topview`, vista lateral (`VIEW=side`): detección de jugadores («person») y balón («sports ball») **sin reentrenar**, ejecutada con OpenCV DNN en CPU (sin PyTorch). Las fotografías grandes se trocean en teselas de 640 px y se amplían o reducen según el tamaño esperado de un jugador, que se deduce de la homografía. |
| **OpenCV** (motor `topview`) | Lectura de vídeo, calibración del campo (rectángulo de líneas blancas, o mayor polígono verde → 4 esquinas → homografía), seguimiento propio (`Tracker`, asociación voraz con predicción de velocidad) y equipo por color de camiseta (k-means en Lab). Es geometría y estadística, no aprendizaje; `PITCH_CORNERS` permite fijar el campo a mano. |
| Motor `demo` | Partido sintético determinista (4-4-2 vs 4-4-2) para ejecutar todo sin GPU. |
| Google (Credential Manager) y Microsoft (MSAL) | Acceso social (módulo previo). |
| OkHttp 4.12 | Cliente HTTP. |

### Decisiones técnicas relevantes y limitaciones conocidas

- **El motor `topview` exige cámara fija y el campo entero visible**: la homografía es única para todo el vídeo. Si más del 30 % del campo difiere del fondo de forma sostenida se rechaza el vídeo con un mensaje claro. El campo se detecta como el mayor polígono verde de un fotograma de fondo; si falla se indica con `PITCH_CORNERS`, y `python -m app.tools.calibrar` genera una imagen para comprobarlo.
- **Sin vista por jugador**: se retiró de la app la pestaña de jugadores (distancia, velocidad, sprints y mapa de calor individuales) porque los tracks se cruzan y las velocidades individuales no están validadas. Los datos siguen en el JSON del servidor; recuperar la vista es una mejora futura.
- **Límites del detector preentrenado**: el motor cenital usa YOLO26s‑VisDrone; el lateral, YOLOX‑s (COCO), que desde arriba detecta solo ≈40 % de los jugadores (medido en un recorte real). En vista cenital **no hay balón ni posesión** (VisDrone no tiene esa clase). El motor rechaza los vídeos donde los jugadores miden menos de ~9 px. El reparto de equipos se hace por color de camiseta, así que árbitros y porteros se asignan a un equipo. ⚠ COMPLETAR: comparar posiciones con las anotaciones del dataset para dar un error medido.
- El baseline de SoccerNet-GSR detecta personas, no el balón: con `gamestate` la posesión es `null` y la app lo indica en lugar de inventarla.
- El adaptador `gamestate` **no se ha ejecutado** en el entorno de desarrollo (sin GPU ni los pesos); su lectura del formato de salida de TrackLab es defensiva y falla con mensajes claros. Hay que validarlo en una máquina con GPU (véase apartado 7).
- `usesCleartextTraffic` está activo para hablar con un servidor en la red local durante el desarrollo; en producción debe usarse HTTPS. En el emulador la dirección por defecto es `http://localhost:8000` y requiere `adb reverse tcp:8000 tcp:8000` (la alternativa `10.0.2.2` depende del firewall del PC).
- El sondeo continúa con la app en memoria; para trabajos de horas sería más robusto `WorkManager`.

## 7 Pruebas y validación

### Pruebas automatizadas

| Suite | Casos | Ejecución | Resultado |
| --- | --- | --- | --- |
| `backend/tests/test_stats.py` | 6: velocidad constante, sprint contado una vez, salto de identidad ignorado, posesión nula sin balón, forma del mapa de calor, entrada vacía | `python -m pytest` | superados |
| `backend/tests/test_api.py` | 6: flujo demo completo, extensión inválida, archivo vacío, motor desconocido, id inexistente, fallo de motor | ídem | superados |
| `backend/tests/test_tracking.py` | 5: identidad en trayectorias paralelas, oclusión corta, identidad nueva tras un hueco largo, descarte de falsos positivos, duración mínima | ídem | superados |
| `backend/tests/test_calibration.py` | 7: orden de esquinas, validación de `PITCH_CORNERS`, orientación del lado largo, homografía y escala, detección automática del campo, error sin campo, herramienta de calibración | ídem | superados |
| `backend/tests/test_topview.py` | 5: sobre un vídeo `.mp4` sintético de 16 jugadores con perspectiva y ruido, y un detector que «ve» la verdad de terreno con ruido y pérdidas (sin descargar el modelo): recall ≥ 95 %, error medio < 1 m, equipos correctos y orientados; esquinas manuales; cámara en movimiento rechazada; vídeo sin campo; archivo corrupto | ídem | superados |
| `backend/tests/test_detector.py` | 7: rejilla de salida de YOLOX, verificación de la descarga del modelo (error legible, huella SHA-256), zoom automático, rechazo de jugadores demasiado pequeños y, si el modelo está descargado, ejecución real sobre un campo vacío | ídem | superados |
| `backend/tests/test_aerial.py` | 11: calibración por el rectángulo de líneas blancas (campo entero, no medio campo ni grada; sin líneas → polígono verde), teselado del detector aéreo, descarga verificada del modelo, ancla en el centro de la caja en vista cenital, `VIEW` inválida, modelo real sobre césped vacío y calibración del clip real de dron (se omiten si faltan modelo o clip) | `python -m pytest backend/tests/test_aerial.py` |
| `backend/tests/test_api_real.py` | 2: subida de un `.mp4` por la API con el motor `topview` hasta el JSON final (sin posesión inventada, vídeo borrado, coordenadas dentro del campo); error legible con un vídeo inservible | ídem | superados |
| `ResultParserTest` (app) | 4: equipos/jugadores/cuadros, `null` en posesión y balón, JSON mal formado y validez del resultado de ejemplo incluido en la app | `./gradlew :app:testDebugUnitTest` | ⚠ COMPLETAR (ejecutar y anotar) |
| `ServerUrlTest` (app) | 2: direcciones válidas (incluido el recorte de rutas como `/api/health`) e inválidas | ídem | ⚠ COMPLETAR |
| `AuthValidatorTest`, `PasswordHasherTest` (previos) | 8 y 7: validación y hash | ídem | ⚠ COMPLETAR |

### Casos de prueba

| Id | Condiciones | Acción | Esperado | Obtenido |
| --- | --- | --- | --- | --- |
| B1 | Servidor con motor demo | `POST /api/analyses` con un `.mp4` y consulta del estado | 202; luego `done` con 22 jugadores y `simulated=true`; el vídeo se borra | Correcto (`test_demo_flow`) |
| B2 | — | Subir `.txt` | 415 | Correcto |
| B3 | — | Subir archivo vacío | 400 | Correcto |
| B4 | — | Motor `nope` | 422 | Correcto |
| B5 | — | Consultar id inexistente | 404 | Correcto |
| B6 | Sin `sn-gamestate` | Motor `gamestate` | Estado `failed` con mensaje explicativo, sin caída | Correcto |
| B7 | — | Estadísticas con trayectorias sintéticas | Distancia 40 m a 4 m/s; 1 sprint a 8 m/s; salto de 90 m ignorado | Correcto |
| A1 | App recién instalada | Registrarse, cerrar y reabrir | Entra directamente al historial | ⚠ COMPLETAR |
| A2 | Servidor apagado | Enviar un vídeo | Mensaje «No se pudo conectar…», sin cierre; botón vuelve a estar activo | ⚠ COMPLETAR |
| A3 | Servidor con el modelo descargado | Elegir un vídeo de cámara fija, Analizar | Pantalla de resultado con progreso; después minimapa, equipos y calor | ⚠ COMPLETAR |
| A3b | Sin servidor | «Ver un ejemplo» | Se abre al instante un resultado completo marcado como «Datos simulados» | ⚠ COMPLETAR |
| A4 | Análisis en curso | Cerrar la app del todo y reabrirla | El análisis aparece y termina | ⚠ COMPLETAR |
| A5 | Análisis terminado | Activar modo avión y abrirlo | Se muestra completo | ⚠ COMPLETAR |
| A6 | — | Enviar un archivo con extensión no admitida | Mensaje de formato no admitido | ⚠ COMPLETAR |
| A7 | — | Dirección `10.0.2.2` (sin `http://`) en Ajustes | Aviso de dirección inválida; no se guarda | ⚠ COMPLETAR |
| A7b | Servidor parado / en marcha | Ajustes → «Probar conexión» | Parado: «El servidor no responde.» con el motivo; en marcha: «Conexión correcta.»; en ambos casos sin cierre | ⚠ COMPLETAR |
| A8 | Historial con elementos | Eliminar uno y confirmar | Desaparece de la lista | ⚠ COMPLETAR |
| A9 | Resultado abierto | Girar el dispositivo | Se conserva pestaña y posición del minimapa | ⚠ COMPLETAR |
| A10 | Sesión iniciada | Cerrar sesión desde Cuenta | Vuelve a Acceso; el historial no es visible | ⚠ COMPLETAR |

**Dispositivos y versiones probados:** ⚠ COMPLETAR (emulador/dispositivo, versión de Android). Entorno de compilación de referencia: Android Studio con AGP 9.5.3, Kotlin 2.2.10, Gradle 9.7.1, Android SDK 37; backend con Python 3.10+ (pruebas ejecutadas con Python 3.13).

**Errores detectados y correcciones.** ⚠ COMPLETAR con los hallados al ejecutar A1–A10. Durante el desarrollo del backend, la ejecución de los tests no reveló fallos. Ya corregidos al probar la app con el servidor real: (1) la app se cerraba con `NetworkOnMainThreadException` al leer la respuesta HTTP en el hilo principal (afectaba a «Probar conexión» y a «Analizar»); (2) «Probar conexión» fallaba con un mensaje genérico, ahora indica el motivo y descarta rutas pegadas por error (`/api/health`); (3) la dirección por defecto `10.0.2.2` no llegaba al PC en algunos equipos (firewall), por lo que ahora es `localhost` con `adb reverse`.

**Evidencias:** salida de `pytest` (49 superados; los tests con los modelos reales se omiten si no están descargados) y capturas de A2, A3 y A6 ⚠ COMPLETAR.

**Validación del motor `topview`.** Dos niveles. (1) Con un vídeo sintético de 16 jugadores y un detector simulado con ruido y pérdidas, el seguimiento, la calibración, el reparto de equipos y la API cumplen: recall ≥ 95 %, error medio < 1 m y equipos correctos. (2) Con el **modelo preentrenado real** sobre un `.mp4` de 1920×1080 en el que se pegaron 16 personas reales (recortes de una fotografía) moviéndose en perspectiva sobre el campo, con posiciones conocidas y jugadores de 24–35 px: 15 de 16 jugadores seguidos, error de posición medio 0,53 m (p95 0,72 m) y ~50 % de recall por muestra; con jugadores de ≥ 40 px el modelo detectó 3 de 3 personas, y a 24 px solo con ampliación ×2. El vídeo se subió también por HTTP a un servidor `uvicorn` real y devolvió el resultado con todos los campos que exige la app. No es un partido real (los recortes no llevan camiseta de equipo, así que el reparto por equipos solo se probó con detecciones simuladas): **la precisión con partidos reales aún debe medirse**. Procedimiento: `python -m app.tools.calibrar`, analizar un clip corto y contrastar a ojo el minimapa con el vídeo.

**Validación pendiente del motor `gamestate`.** Procedimiento: en un equipo con GPU, instalar `sn-gamestate`, arrancar el backend con `SN_GAMESTATE_DIR` y analizar un clip de 30 s de SoccerNet-GSR; comprobar que las posiciones caen dentro del campo y comparar la distancia recorrida con la verdad terreno del propio conjunto de datos.

## 8 Proceso de desarrollo y gestión del proyecto

**Etapas.**

1. *Análisis y diseño:* requisitos, elección de la arquitectura cliente–servidor y contrato JSON.
2. *Implementación:* módulo de autenticación (previo) → backend (API, estadísticas, motores) → capa de datos → pantallas.
3. *Pruebas:* tests unitarios y casos manuales (apartado 7).
4. *Entrega:* README, memoria, etiqueta de versión y APK de demostración.

**Organización del equipo.** ⚠ COMPLETAR: integrantes (sin nombres en esta memoria: «Integrante 1/2/3»), reparto inicial y cambios.

| Integrante | Tareas principales | Evidencias (issues/PR/commits) |
| --- | --- | --- |
| Integrante 1 | ⚠ COMPLETAR | ⚠ COMPLETAR |
| Integrante 2 | ⚠ COMPLETAR | ⚠ COMPLETAR |

**Historial representativo de commits** (mensajes descriptivos, estilo *conventional commits*):

- `feat(backend): add analysis API, demo engine and statistics with tests`
- `feat(backend): add SoccerNet game-state and top-view (SoccerTrack-style) engine adapters`
- `build: add OkHttp, org.json for tests and allow cleartext for the dev server`
- `feat(domain): add analysis models, repository contract and server URL validation`
- `feat(data): add Room analysis history (v2 migration), OkHttp API client, JSON parser and polling repository`
- `feat(viewmodel): add history, new-analysis, result and settings view models with Spanish strings`
- `feat(ui): add result screen with minimap playback, team comparison, player stats and heatmaps`
- `feat(ui): add history, new analysis and settings screens; move profile to an account screen and wire navigation`

**Issues, hitos, ramas y pull requests.** ⚠ COMPLETAR con los enlaces. En `docs/PLANIFICACION.md` hay una propuesta de hitos (Análisis y diseño, Implementación, Pruebas, Entrega) e issues, con los comandos `gh` para crearlos. Versión estable: etiqueta `v1.0.0`.

## 9 Uso de herramientas de IA generativa

**Declaración.** Sí se ha utilizado IA generativa.

| Herramienta | Finalidad | Partes afectadas |
| --- | --- | --- |
| Claude (Anthropic) | Generación de borradores de código, tests y documentación; búsqueda de las referencias de SoccerNet y SoccerTrack | Backend completo (`backend/`), capa de datos y dominio de análisis, view models, pantallas de historial/nuevo/resultado/ajustes, tests nuevos, README y borrador de esta memoria |

**Ejemplo de instrucción:** «Mi app va a ser de Programación de Aplicaciones Móviles Nativas […]. El núcleo del proyecto va a ser poder analizar estadísticas y minimapa mediante la adjuntación de un vídeo de fútbol con SoccerNet y SoccerTrack y sus modelos preentrenados […]. No hagas código excesivo, sino lo fundamental, pero cumpliendo todo lo que se pide. Ve haciendo commits razonables.»

**Ejemplo de resultado:** la propuesta de mover los modelos a un servicio Python con un contrato de motores intercambiables (`demo`, `gamestate`, `topview`), el cálculo de estadísticas como funciones puras y la persistencia del resultado como documento JSON en Room.

**Revisión, adaptación y comprobación.**

- El backend se ejecutó y sus 49 tests pasan; el resultado del motor demo se inspeccionó (tamaño del JSON ≈ 110 KB, posesión 60/40).
- El código Android fue **escrito sin poder compilarlo en el entorno de la IA**: la compilación, los tests de la app y las pruebas manuales A1–A10 los realiza el equipo. ⚠ COMPLETAR: anotar los ajustes hechos al compilar.
- Los adaptadores de los modelos reales no se han ejecutado (apartado 6); se declara explícitamente para no presentarlos como validados.
- Cada integrante debe poder explicar el código de las partes que defiende; el reparto se documenta en el apartado 8.

## 10 Conclusiones y trabajo futuro

**Cumplimiento de objetivos.** Se entrega un recorrido completo —acceso, subida, seguimiento, resultado con minimapa, estadísticas y mapas de calor, y consulta sin conexión— con una arquitectura en capas, trabajo asíncrono sin bloquear la UI, manejo de errores y estados de carga, y pruebas automatizadas de las estadísticas, el seguimiento, la calibración, el motor de vídeo y la API (49 superadas en el backend). El motor `topview` analiza vídeo real de cámara fija en CPU con modelos preentrenados (YOLO26s‑VisDrone en vista cenital, YOLOX‑s en vista lateral) y está validado con un vídeo de personas reales con posiciones conocidas; falta medir su precisión con partidos reales y su rendimiento en planos anchos de 1080p, donde es lento y detecta solo parte de los jugadores por muestra. El adaptador de SoccerNet (`gamestate`) está escrito pero **pendiente de validar** con GPU; el modo demo permite probar todo el flujo sin vídeo real.

**Dificultades y aprendizajes.** Elegir dónde ejecutar los modelos (móvil frente a servidor), diseñar un seguimiento robusto que sobreviva a cerrar la app, y modelar los datos para lectura offline sin sobreingeniería.

**Limitaciones (no funcionalidades entregadas).** Sin identidad de jugadores ni dorsales; posesión solo si el motor detecta balón; el motor `topview` exige cámara fija con el campo completo visible, pierde jugadores por debajo de ~30 px de alto y casi no detecta el balón; tráfico HTTP sin cifrar en desarrollo; sondeo en memoria en lugar de `WorkManager`; sin cuentas en el servidor (cualquiera con la URL puede usarlo).

**Mejoras futuras.** Autenticación del servidor (token), `WorkManager` y notificación al terminar, detector de balón, calibración de esquinas desde la app tocando el vídeo, exportación del informe en PDF, versión iOS.

## Fuentes consultadas

1. Somers, V. et al. *SoccerNet Game State Reconstruction: End-to-End Athlete Tracking and Identification on a Minimap.* CVPRW 2024. <https://arxiv.org/abs/2404.11335>
2. SoccerNet. Repositorio `sn-gamestate` (baseline GSR con TrackLab). <https://github.com/SoccerNet/sn-gamestate>
3. Cioppa, A. et al. *SoccerNet-Tracking: Multiple Object Tracking Dataset and Benchmark in Soccer Videos.* 2022. <https://arxiv.org/abs/2204.06918>
4. Cioppa, A. et al. *Camera Calibration and Player Localization in SoccerNet-v2…* CVPRW 2021. <https://arxiv.org/abs/2104.09333>
5. Scott, A., Uchida, I., Onishi, M. et al. *SoccerTrack: A Dataset and Tracking Algorithm for Soccer with Fish-eye and Drone Videos.* CVPRW 2022. <https://atomscott.github.io/SoccerTrack>
6. Android Developers. *Guía de arquitectura de apps*, *Room*, *Corrutinas de Kotlin*, *Jetpack Compose*. <https://developer.android.com>
7. FastAPI. Documentación. <https://fastapi.tiangolo.com>
8. Square. OkHttp. <https://square.github.io/okhttp/>
9. Ge, Z., Liu, S., Wang, F., Li, Z., Sun, J. *YOLOX: Exceeding YOLO Series in 2021.* arXiv:2107.08430, 2021. <https://github.com/Megvii-BaseDetection/YOLOX> (Apache 2.0). Pesos preentrenados en COCO (Lin et al., 2014, CC BY 4.0).

*Librerías y licencias:* Jetpack (Apache 2.0), OkHttp (Apache 2.0), MSAL, FastAPI y NumPy (licencias permisivas); YOLOX se distribuye con licencia Apache 2.0 y OpenCV con Apache 2.0; los datos de SoccerNet y SoccerTrack tienen sus propias condiciones de uso. No se incluyen imágenes de terceros: las figuras 3, 4 y 5 son propias.
