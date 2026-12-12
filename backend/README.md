# Pitch Vision · backend de análisis

Servicio FastAPI que recibe un vídeo de fútbol, lo procesa en segundo plano y devuelve
posiciones sobre un minimapa (metros) y estadísticas. La app Android solo se comunica con
esta API: así los modelos pesados (PyTorch, GPU) no se ejecutan en el móvil.

## Ejecución rápida (sin GPU)

```bash
cd backend
python -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python -m pytest                                    # 31 tests (incluye un vídeo .mp4 de extremo a extremo)
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

Desde el emulador Android el servidor es `http://10.0.2.2:8000`; desde un móvil físico,
la IP del PC en la red local.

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
| `topview` | **vídeo real de cámara fija** (dron estático, cenital, grada) con el campo entero visible | resta de fondo + `Tracker` propio + homografía de 4 esquinas (detectadas solas) + k‑means por camiseta; YOLO opcional | **probado con vídeo sintético con verdad de terreno** (error medio 0,57 m); falta medirlo con partidos reales. Funciona en CPU |

### Activar `gamestate`

1. Instalar `sn-gamestate` y sus pesos siguiendo <https://github.com/SoccerNet/sn-gamestate>
   (Python 3.9, PyTorch con CUDA).
2. `export SN_GAMESTATE_DIR=/ruta/a/sn-gamestate` y arrancar `uvicorn` en ese mismo entorno.

### Usar `topview` con un vídeo real

No necesita nada más que `requirements.txt` (OpenCV): ni GPU ni descargar modelos.

1. **Requisitos del vídeo**: cámara **fija** durante todo el clip, **campo entero visible** y césped verde
   que contraste con el entorno. Cuanto más alto y frontal el plano, mejor. 10–60 s bastan para probar.
2. **Comprobar la calibración** (recomendado):

   ```bash
   python -m app.tools.calibrar mi_partido.mp4        # escribe calibracion.jpg
   ```

   A la izquierda se ve el campo detectado con sus 4 esquinas; a la derecha, la vista cenital: debe ser un
   rectángulo con las líneas rectas. La herramienta imprime también la línea `PITCH_CORNERS=…` en píxeles.
3. **Si el campo no se detecta bien** (césped seco, esquinas fuera de plano…), indica las esquinas a mano
   antes de arrancar el servidor, en píxeles del vídeo original y en cualquier orden:

   ```bash
   export PITCH_CORNERS="120,80,3700,90,3720,2000,100,1990"      # PowerShell: $env:PITCH_CORNERS="..."
   ```
4. Arrancar el servidor, elegir el modo **Cámara fija** en la app y subir el vídeo.

| Variable | Por defecto | Efecto |
| --- | --- | --- |
| `PITCH_CORNERS` | detección automática | 8 números `x1,y1,…,x4,y4`; esquinas del campo en píxeles |
| `TOPVIEW_DETECTOR` | `auto` | `motion` (resta de fondo), `yolo` o `auto` (YOLO si está instalado, si no movimiento) |
| `YOLO_WEIGHTS` | `yolov8n.pt` | Pesos de ultralytics |
| `MOTION_THRESHOLD` | `32` | Sensibilidad (0‑255) de la detección por movimiento; bájalo si no detecta jugadores |
| `MIN_TRACK_S` | `2.0` | Un track más corto que esto se descarta como ruido |

**Detector YOLO (opcional)**: `pip install -r requirements-yolo.txt` (descarga PyTorch). Detecta también
el balón (activa la posesión) y los jugadores que no se mueven. No se ha podido ejecutar en el entorno de
desarrollo, por lo que es la parte menos probada.

**Límites**: cámara en movimiento (se rechaza con un error claro), dos jugadores pegados que se funden en
uno, árbitros y porteros que se reparten entre los dos equipos por su color, y sin balón no hay posesión.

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

Los modelos, datasets y librerías (SoccerNet / sn-gamestate, SoccerTrack, ultralytics, etc.)
tienen sus propias licencias y condiciones de uso (algunos datos de SoccerNet requieren
aceptar un acuerdo). Consúltalas en cada repositorio antes de redistribuir pesos o vídeos.
