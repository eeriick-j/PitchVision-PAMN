"""Motor para vídeo de cámara fija (dron estático, cenital o grada): vídeo → posiciones en metros.

Pipeline (CPU, sin PyTorch):
  1. Detección de jugadores con un **modelo preentrenado**, según la vista (`VIEW`):
       top  (por defecto) dron cenital: YOLO26s entrenado con VisDrone (onnxruntime), sin balón.
       side cámara a nivel de grada: YOLOX-s (COCO, OpenCV DNN), con balón.
  2. Campo = 4 esquinas, de `PITCH_CORNERS` o detectadas: en vista `top`, el rectángulo de líneas blancas;
     si no aparece (o en `side`), el mayor polígono verde de un fotograma de fondo (mediana de fotogramas).
     Es geometría, no un modelo: con `PITCH_CORNERS` no interviene.
  3. Píxel→metro con una homografía y seguimiento de los jugadores con `Tracker`.
  4. Equipo por color de camiseta (k-means de 2 clusters en Lab sobre el color de cada track).

Variables de entorno (todas opcionales):
  VIEW           "top" (por defecto, dron cenital) o "side" (cámara a nivel de grada)
  PITCH_CORNERS  "x1,y1,x2,y2,x3,y3,x4,y4" en píxeles del vídeo original (cualquier orden)
  AERIAL_MODEL   ruta de un modelo aéreo .onnx propio (por defecto se descarga yolo26s_visdrone_640.onnx)
  YOLOX_MODEL    ruta de un modelo YOLOX .onnx propio (vista side; por defecto se descarga yolox_s.onnx)
  PV_MODELS_DIR  carpeta donde se guardan los modelos descargados (por defecto backend/models)
  DETECT_CONF    confianza mínima de persona, 0-1 (por defecto 0.3 en top, 0.2 en side)
  DETECT_ZOOM    ampliación previa de la imagen; por defecto 1 en top y automática en side
  SAMPLE_FPS     muestras analizadas por segundo de vídeo (por defecto 2; bájalo para ir más rápido, súbelo para más detalle)
  MIN_TRACK_S    duración mínima de un track para contarlo como jugador (por defecto 2.0)
"""
from __future__ import annotations

import os
import statistics

from .base import EngineError, Frame, ProgressFn, Tracks
from .calibration import PitchGeometry, auto_corners, parse_corners
from .tracking import Tracker

SAMPLE_FPS = float(os.environ.get("SAMPLE_FPS", "2"))
TARGET_PLAYER_PX = 48  # altura a la que YOLOX detecta bien: se amplía o reduce el vídeo hasta que un jugador la alcance
MAX_ZOOM = 3.0
MIN_PLAYER_PX = 20     # por debajo de esta altura (tras ampliar al máximo) el modelo no es fiable
TOP_FOOTPRINT_M = 0.7  # vista cenital: un jugador ocupa unos 0,7 m de lado (hombros + cabeza)
MIN_TOP_PX = 9         # por debajo de este tamaño (px) el modelo aéreo no distingue a los jugadores
CALIB_WIDTH = 1280   # la calibración y el fondo se calculan a esta anchura (barato); la detección va a resolución nativa
BG_SAMPLES = 25
MAX_FOREGROUND = 0.30  # si más del 30 % del campo difiere del fondo de forma sostenida, la cámara no está fija
MIN_BALL_SHARE = 0.10  # el balón solo se usa si aparece en ≥ 10 % de las muestras (si no, son falsos positivos)


def view() -> str:
    """Tipo de vídeo: 'top' (dron cenital, por defecto) o 'side' (cámara a nivel de grada)."""
    v = os.environ.get("VIEW", "top").strip().lower()
    if v not in ("top", "side"):
        raise EngineError("VIEW debe ser 'top' (dron cenital) o 'side' (cámara a nivel de grada).")
    return v


def _import_cv():
    try:
        import cv2
        import numpy as np
    except ImportError as exc:
        raise EngineError("Falta OpenCV: pip install -r requirements.txt") from exc
    return cv2, np


def open_video(path: str):
    cv2, _ = _import_cv()
    cap = cv2.VideoCapture(path)
    if not cap.isOpened():
        raise EngineError("No se pudo abrir el vídeo (¿códec no admitido?).")
    fps = cap.get(cv2.CAP_PROP_FPS)
    fps = fps if fps and fps == fps and fps > 1 else 25.0
    total = int(cap.get(cv2.CAP_PROP_FRAME_COUNT) or 0)
    return cap, fps, max(total, 0)


def _resize(frame, scale: float):
    if scale == 1.0:
        return frame
    cv2, _ = _import_cv()
    return cv2.resize(frame, None, fx=scale, fy=scale, interpolation=cv2.INTER_AREA)


def load_background(path: str):
    """Devuelve (fondo a anchura de calibración, escala respecto al vídeo original, fps, nº de fotogramas)."""
    cv2, np = _import_cv()
    cap, fps, total = open_video(path)
    frames = []
    if total > BG_SAMPLES * 2:  # con búsqueda directa, repartidos por todo el vídeo
        for pos in np.linspace(0, total - 1, BG_SAMPLES + 2)[1:-1].astype(int):
            cap.set(cv2.CAP_PROP_POS_FRAMES, int(pos))
            ok, fr = cap.read()
            if ok:
                frames.append(fr)
    if len(frames) < 5:  # contenedor sin búsqueda fiable: lectura secuencial, 1 de cada segundo
        cap.release()
        cap, fps, total = open_video(path)
        i = 0
        while len(frames) < 60:
            ok, fr = cap.read()
            if not ok:
                break
            if i % max(1, round(fps)) == 0:
                frames.append(fr)
            i += 1
    cap.release()
    if len(frames) < 3:
        raise EngineError("El vídeo es demasiado corto para analizarlo (mínimo unos segundos).")
    scale = min(1.0, CALIB_WIDTH / frames[0].shape[1])
    stack = np.stack([_resize(f, scale) for f in frames])
    return np.median(stack, axis=0).astype(np.uint8), scale, fps, total


def make_geometry(background, scale: float):
    env = os.environ.get("PITCH_CORNERS")
    corners = parse_corners(env) * scale if env else auto_corners(background, view())
    return PitchGeometry(corners)


def expected_player_px(geometry) -> float:
    """Tamaño aproximado (px) de un jugador en la zona más lejana del campo, a partir de la homografía:
    su altura en vista lateral o el lado de su huella en vista cenital."""
    _, np = _import_cv()
    size_m = TOP_FOOTPRINT_M if view() == "top" else 1.75
    heights = [size_m * geometry.pixels_per_meter(*geometry.to_pixel(x, y))
               for x in np.linspace(5, 100, 5) for y in np.linspace(5, 63, 4)]
    return float(np.percentile(heights, 25))


def auto_zoom(geometry) -> float:
    """Factor para que un jugador mida ~TARGET_PLAYER_PX: amplía si es pequeño, reduce si es muy grande."""
    return float(min(MAX_ZOOM, max(0.2, round(TARGET_PLAYER_PX / max(expected_player_px(geometry), 1.0) * 4) / 4)))


def _make_detector(background, geometry, roi=None):
    if view() == "top":
        from .aerial import AerialDetector
        return AerialDetector(conf=float(os.environ.get("DETECT_CONF", "0.3")),
                              zoom=float(os.environ.get("DETECT_ZOOM", "1")), roi=roi)
    from .detectors import YoloxDetector
    zoom = float(os.environ["DETECT_ZOOM"]) if "DETECT_ZOOM" in os.environ else auto_zoom(geometry)
    return YoloxDetector(conf=float(os.environ.get("DETECT_CONF", "0.2")), zoom=zoom, roi=roi)


def _foreground_ratio(frame, background, pitch_mask) -> float:
    """Fracción del campo que difiere del fondo: si es alta sostenidamente, la cámara se mueve."""
    cv2, np = _import_cv()
    changed = (cv2.absdiff(frame, background).max(axis=2) > 32) & (pitch_mask > 0)
    return float(np.count_nonzero(changed)) / max(1, np.count_nonzero(pitch_mask))


def _assign_teams(tracks):
    """Equipo (0/1) por track según el color medio de camiseta; 0 = el que juega más a la izquierda."""
    cv2, np = _import_cv()
    if len(tracks) < 2:
        return {tr.id: 0 for tr in tracks}
    colors = []
    for tr in tracks:
        bgr = np.median(np.array([o.color for o in tr.obs]), axis=0).astype(np.uint8)
        colors.append(cv2.cvtColor(bgr.reshape(1, 1, 3), cv2.COLOR_BGR2LAB).reshape(3))
    data = np.array(colors, dtype=np.float32)
    criteria = (cv2.TERM_CRITERIA_EPS + cv2.TERM_CRITERIA_MAX_ITER, 50, 0.5)
    cv2.setRNGSeed(0)
    _, labels, _ = cv2.kmeans(data, 2, None, criteria, 5, cv2.KMEANS_PP_CENTERS)
    labels = labels.reshape(-1)
    mean_x = [statistics.fmean(o.x for tr, lab in zip(tracks, labels) if lab == k for o in tr.obs)
              if (labels == k).any() else 0.0 for k in (0, 1)]
    flip = mean_x[0] > mean_x[1]
    return {tr.id: int(lab) ^ int(flip) for tr, lab in zip(tracks, labels)}


class TopViewEngine:
    name = "topview"

    def run(self, video_path: str, progress: ProgressFn) -> Tracks:
        cv2, _ = _import_cv()
        background, scale, fps, total = load_background(video_path)
        calib = make_geometry(background, scale)               # coordenadas de la imagen de calibración
        pitch_mask = calib.mask(background.shape)
        cap, fps, total = open_video(video_path)
        native = PitchGeometry(calib.corners / scale)           # las mismas esquinas en píxeles del vídeo original
        width, height = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH)), int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
        if view() == "top" and "DETECT_ZOOM" not in os.environ and expected_player_px(native) < MIN_TOP_PX:
            raise EngineError("Los jugadores se ven demasiado pequeños para detectarlos desde arriba (menos de "
                              f"{MIN_TOP_PX} px). Usa un vídeo de mayor resolución (4K) o vuela más bajo.")
        if view() == "side" and "DETECT_ZOOM" not in os.environ and expected_player_px(native) * MAX_ZOOM < MIN_PLAYER_PX:
            raise EngineError("Los jugadores se ven demasiado pequeños para detectarlos (menos de "
                              f"{MIN_PLAYER_PX / MAX_ZOOM:.0f} px de alto). Usa un vídeo de mayor resolución o un plano más cercano.")
        progress(0.02)
        roi = cv2.boundingRect(native.mask((height, width)))   # solo se analiza la región del campo
        detector = _make_detector(background, native, roi)
        progress(0.1)

        step = max(1, round(fps / SAMPLE_FPS))
        tracker = Tracker()
        ball_at: dict[float, tuple[float, float]] = {}
        fg_ratios: list[float] = []
        index = 0
        while cap.grab():
            if index % step == 0:
                ok, frame = cap.retrieve()
                if ok:
                    t = round(index / fps, 3)
                    det = detector.detect(frame)
                    fg_ratios.append(_foreground_ratio(_resize(frame, scale), background, pitch_mask))
                    dets = []
                    for p in det.people:
                        x, y = native.to_pitch(*p.foot)
                        if native.inside(x, y):
                            dets.append((x, y, p.color))
                    tracker.update(t, dets)
                    if det.ball is not None:
                        bx, by = native.to_pitch(*det.ball)
                        if native.inside(bx, by):
                            ball_at[t] = (bx, by)
            index += 1
            if total:
                progress(min(0.95, 0.1 + 0.85 * index / total))
        cap.release()

        if len(fg_ratios) >= 5 and statistics.median(fg_ratios) > MAX_FOREGROUND:
            raise EngineError("La cámara parece moverse o cambiar de plano: este modo necesita cámara fija.")

        sampled = len(fg_ratios)
        if len(ball_at) < MIN_BALL_SHARE * max(1, sampled):
            ball_at = {}  # detecciones esporádicas = falsos positivos: sin balón fiable no hay posesión
        tracks = tracker.tracks(float(os.environ.get("MIN_TRACK_S", "2.0")))
        if not tracks:
            raise EngineError("No se detectó ningún jugador dentro del campo "
                              "(¿cámara fija y campo bien calibrado? Revisa PITCH_CORNERS).")
        team_of = _assign_teams(tracks)
        by_t: dict[float, list[tuple[int, int, float, float]]] = {}
        for tr in tracks:
            for o in tr.obs:
                by_t.setdefault(o.t, []).append((tr.id, team_of[tr.id], o.x, o.y))
        frames = [Frame(t=t, players=p, ball=ball_at.get(t)) for t, p in sorted(by_t.items())]
        progress(1.0)
        return Tracks(fps=fps / step, frames=frames, engine=self.name)
