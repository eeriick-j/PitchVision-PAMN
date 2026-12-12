# Pitch Vision · backend de análisis

Servicio FastAPI que recibe un vídeo de fútbol, lo procesa en segundo plano y devuelve
posiciones sobre un minimapa (metros) y estadísticas. La app Android solo se comunica con
esta API: así los modelos pesados (PyTorch, GPU) no se ejecutan en el móvil.

## Ejecución rápida (modo demo, sin GPU)

```bash
cd backend
python -m venv .venv && source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python -m pytest                                    # 12 tests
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
| `topview` | vídeo cenital/dron (estilo **SoccerTrack**) | YOLO preentrenado (ultralytics) + ByteTrack + homografía de 4 esquinas + k‑means por camiseta | adaptador escrito; sin ejecutar |

### Activar `gamestate`

1. Instalar `sn-gamestate` y sus pesos siguiendo <https://github.com/SoccerNet/sn-gamestate>
   (Python 3.9, PyTorch con CUDA).
2. `export SN_GAMESTATE_DIR=/ruta/a/sn-gamestate` y arrancar `uvicorn` en ese mismo entorno.

### Activar `topview`

```bash
pip install ultralytics opencv-python scikit-learn
export PITCH_CORNERS="120,80,3700,90,3720,2000,100,1990"   # esquinas del campo en píxeles
export YOLO_WEIGHTS=yolov8m.pt                              # mejor, pesos ajustados a SoccerTrack
```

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
