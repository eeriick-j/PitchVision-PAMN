# Pitch Vision · backend de análisis

Servicio FastAPI que recibe un vídeo de fútbol, lo procesa en segundo plano y devuelve
posiciones sobre un minimapa (metros) y estadísticas. La app Android solo se comunica con
esta API: así los modelos pesados (PyTorch, GPU) no se ejecutan en el móvil.

## Ejecución rápida (sin GPU)

```bash
cd backend
python -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python -m app.tools.descargar_modelo                # modelo preentrenado (36 MB, una vez)
python -m pytest                                    # 49 tests (incluye un vídeo .mp4 de extremo a extremo)
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

Desde el emulador Android el servidor es `http://localhost:8000` tras ejecutar
`adb reverse tcp:8000 tcp:8000` (alternativa: `http://10.0.2.2:8000`, si el firewall permite el puerto 8000);
desde un móvil físico, la IP del PC en la red local.

## API

| Método | Ruta | Descripción |
| --- | --- | --- |
| GET | `/api/health` | Estado y motores disponibles. |
| POST | `/api/analyses` | `multipart/form-data`: `video` + `engine` (`demo`, `gamestate`, `topview`). `202` con `{id}`. Errores: `415` formato, `400` vacío, `413` tamaño, `422` motor. |
| GET | `/api/analyses/{id}` | `status` (`queued`/`processing`/`done`/`failed`), `progress` 0‑1, `error`, y `result` cuando termina. |

El vídeo se borra del servidor al acabar el procesamiento; solo se conserva `result.json`.

## Motores

| Motor | Entrada | Modelos | Estado |
| --- | --- | --- | --- |
| `demo` | cualquier vídeo | ninguno (partido sintético, `simulated: true`) | probado |
| `gamestate` | retransmisión (cámara de TV) | SoccerNet **sn-gamestate / TrackLab**: YOLOv8, ReID, tracking, equipo y calibración de campo preentrenados | adaptador escrito; requiere GPU y no se ha ejecutado en el entorno de desarrollo |
| `topview` | **vídeo real de cámara fija**: dron cenital (por defecto, `VIEW=top`) o cámara a nivel de grada (`VIEW=side`), con el campo entero visible | **modelo preentrenado**: YOLO26s‑VisDrone (ONNX, onnxruntime) en vista cenital; YOLOX‑s COCO (ONNX, OpenCV DNN) en vista lateral. Homografía de 4 esquinas, seguimiento y k‑means por camiseta | cenital probado con un clip real de dron (véase *Resultados medidos*); lateral probado solo con imágenes sueltas y vídeo sintético. CPU, sin PyTorch |

### Activar `gamestate`

1. Instalar `sn-gamestate` y sus pesos siguiendo <https://github.com/SoccerNet/sn-gamestate>
   (Python 3.9, PyTorch con CUDA).
2. `export SN_GAMESTATE_DIR=/ruta/a/sn-gamestate` y arrancar `uvicorn` en ese mismo entorno.

### Usar `topview` con un vídeo real

La detección la hace un **modelo preentrenado** en formato ONNX ejecutado en CPU: no se entrena nada ni hace falta
PyTorch ni GPU. Según la vista (`VIEW`, por defecto `top`):

| Vista | Modelo (preentrenado) | Tamaño | Ejecución |
| --- | --- | --- | --- |
| `top` (dron cenital) | **YOLO26s entrenado con VisDrone** (`yolo26s_visdrone_640.onnx`, clases *pedestrian* y *people*) | 38 MB | onnxruntime |
| `side` (grada) | **YOLOX‑s entrenado con COCO** (`yolox_s.onnx`, clase *person* y *sports ball*) | 36 MB | OpenCV DNN |

Un detector COCO ve personas «de lado» y desde arriba detecta poco: en el clip de dron de prueba encontró 6 de ~15
jugadores de un recorte; el modelo aéreo, los 15. Por eso la vista cenital usa el modelo aéreo. VisDrone no tiene
clase balón, así que **en vista cenital no hay balón ni posesión** (`possession: null`).

Los modelos se bajan una sola vez (huella SHA‑256 verificada):

```bash
python -m app.tools.descargar_modelo            # el de la vista activa → backend/models/
python -m app.tools.descargar_modelo --todos    # ambos
```

(`iniciar_backend.bat` lo hace solo.) Sin red, copia el `.onnx` en `backend/models/` o apunta `AERIAL_MODEL` /
`YOLOX_MODEL` a él.

1. **Requisitos del vídeo (cenital)**: dron **quieto** todo el clip, **campo entero** con todas sus líneas blancas
   (las cuatro esquinas) y vista lo más vertical posible, **4K** si se puede: cada jugador debe medir más de ~9 px.
   Con 1 minuto basta para probar. Fuente de pruebas: dataset TeamTrack (soccer_top).
2. **Comprobar la calibración** (recomendado):

   ```bash
   python -m app.tools.calibrar mi_partido.mp4        # escribe calibracion.jpg
   ```

   A la izquierda se ve el rectángulo detectado sobre las líneas del campo; a la derecha, la vista cenital: debe
   ser un rectángulo con las líneas rectas. La herramienta imprime también la línea `PITCH_CORNERS=…` en píxeles.
   En vista cenital el campo se detecta por el **rectángulo de líneas blancas** (toma las líneas que forman un
   rectángulo 105:68 con más perímetro cubierto); si no lo encuentra, cae al mayor polígono verde.
3. **Si el campo no se detecta bien** (líneas tapadas, esquinas fuera de plano…), indica las esquinas a mano
   antes de arrancar el servidor, en píxeles del vídeo original y en cualquier orden:

   ```bash
   export PITCH_CORNERS="473,121,3404,121,3404,2002,473,2002"    # PowerShell: $env:PITCH_CORNERS="..."
   ```
4. Arrancar el servidor y subir el vídeo desde la app.

| Variable | Por defecto | Efecto |
| --- | --- | --- |
| `VIEW` | `top` | `top` (dron cenital) o `side` (cámara a nivel de grada) |
| `PITCH_CORNERS` | detección automática | 8 números `x1,y1,…,x4,y4`; esquinas del campo en píxeles |
| `AERIAL_MODEL` | `backend/models/yolo26s_visdrone_640.onnx` | Ruta de otro modelo aéreo `.onnx` (salida `[x1,y1,x2,y2,conf,clase]`) |
| `YOLOX_MODEL` | `backend/models/yolox_s.onnx` | Ruta de otro modelo YOLOX `.onnx` (vista `side`) |
| `DETECT_CONF` | `0.3` (`top`) / `0.2` (`side`) | Confianza mínima de persona (0‑1). Más baja = más jugadores lejanos pero más falsos positivos |
| `DETECT_ZOOM` | `1` (`top`) / automático (`side`) | Escala previa de la imagen |
| `SAMPLE_FPS` | `2` | Muestras analizadas por segundo de vídeo. El coste es proporcional |
| `MIN_TRACK_S` | `2.0` | Un track más corto que esto se descarta como ruido |

**Velocidad.** El fotograma se analiza en teselas de 640 px a resolución nativa. En 4K con el campo entero hay unas 24
teselas por muestra: en la máquina de desarrollo (4 núcleos compartidos) unos 6 s por muestra; con `SAMPLE_FPS=2`, un
minuto de vídeo son 120 muestras. Para probar, baja `SAMPLE_FPS` o recorta el clip.

**Resultados medidos** (clip real de dron de TeamTrack, 3840×2160, 30 fps, 60 s; sin anotaciones, comprobado a ojo):
- Calibración: el rectángulo detectado coincide con las líneas del campo y la escala sale coherente
  (27,9 px/m a lo largo y 27,7 px/m a lo ancho). La calibración por el polígono verde fallaba en este vídeo
  (cogía el césped de las bandas).
- Detección en un recorte con ~15 jugadores: YOLOX‑s COCO 6 (≈40 %); YOLO26s‑VisDrone 15 (incluye camisetas blancas).
- Motor completo sobre 12 s a 1 muestra/s: 22–26 jugadores por muestra, equipos repartidos 166/152 observaciones, 79 s.
  No se midió el error de posición contra una verdad terreno (el dataset incluye anotaciones; falta compararlas).

**Límites**: cámara en movimiento (se rechaza con un error claro), vídeo cenital desviado de la vertical o girado
(la detección de líneas asume el campo casi alineado con el fotograma; si no, usa `PITCH_CORNERS`), jugadores muy
pequeños, árbitros y porteros que se reparten entre los dos equipos por su color. En vista cenital no hay balón.
La calibración del campo (esquinas) es geometría, no un modelo: se fija con `PITCH_CORNERS` o se detecta sola.

## Formato del resultado

```jsonc
{ "engine": "demo", "simulated": true, "pitch": {"length": 105, "width": 68},
  "duration_s": 30.0, "minimap_fps": 5.0,
  "teams":   [{"id":0,"name":"Equipo A","distance_m":…,"possession_pct":…|null,
               "avg_width_m":…,"avg_length_m":…,"heatmap":[[…]]}],
  "players": [{"id":3,"team":0,"distance_m":…,"avg_speed_kmh":…,"max_speed_kmh":…,
               "sprints":…,"seconds":…,"heatmap":[[…]]}],
  "frames":  [{"t":0.0,"p":[[id,team,x,y],…],"b":[x,y]|null}] }
```

Coordenadas en metros con origen arriba‑izquierda. `heatmap` es una rejilla 14×21
(celdas de 5 m) normalizada a 0‑1. La posesión es `null` si el motor no detecta balón
(el baseline de SoccerNet-GSR solo detecta personas).

## Estadísticas

`app/stats.py` (funciones puras, testeadas): media móvil de 3 muestras, descarte de saltos
> 12 m/s (cambios de identidad), distancia, velocidad media/máxima, sprints (≥ 25 km/h),
compacidad del equipo y posesión (jugador a ≤ 3 m del balón).

## Licencias

Los modelos, datasets y librerías (YOLO26 / VisDrone, YOLOX / COCO, TeamTrack, SoccerNet / sn-gamestate, etc.)
tienen sus propias licencias y condiciones de uso (algunos datos de SoccerNet requieren
aceptar un acuerdo). Consúltalas en cada repositorio antes de redistribuir pesos o vídeos.
