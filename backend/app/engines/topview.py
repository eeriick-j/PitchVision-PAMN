"""Motor para vídeo de cámara fija (dron estático, cenital o grada): vídeo → posiciones en metros.

Pipeline (apto para CPU, sin descargar modelos en el modo por defecto):
  1. Fondo = mediana de fotogramas repartidos por el vídeo (los jugadores se mueven y desaparecen).
  2. Campo = 4 esquinas, de `PITCH_CORNERS` o detectadas por el mayor polígono verde del fondo.
  3. Detector por fotograma muestreado a ~5 Hz: resta de fondo (por defecto) o YOLO si está instalado.
  4. Píxel→metro con una homografía y seguimiento con `Tracker`.
  5. Equipo por color de camiseta (k-means de 2 clusters en Lab sobre el color de cada track).

Variables de entorno (todas opcionales):
  PITCH_CORNERS     "x1,y1,x2,y2,x3,y3,x4,y4" en píxeles del vídeo original (cualquier orden)
  TOPVIEW_DETECTOR  auto (YOLO si está instalado, si no movimiento) | motion | yolo
  YOLO_WEIGHTS      pesos de ultralytics (por defecto yolov8n.pt, ligero para CPU)
  MOTION_THRESHOLD  umbral de diferencia con el fondo, 0-255 (por defecto 32)
  MIN_TRACK_S       duración mínima de un track para contarlo como jugador (por defecto 2.0)
"""
from __future__ import annotations

import os
import statistics

from .base import EngineError, Frame, ProgressFn, Tracks
from .tracking import Tracker

SAMPLE_FPS = 5.0
MAX_WIDTH = 960      # se procesa a esta anchura máxima: acelera y no pierde precisión útil
BG_SAMPLES = 25
MAX_FOREGROUND = 0.30  # si más del 30 % del campo "se mueve" de forma sostenida, la cámara no está fija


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
    """Devuelve (fondo ya reescalado, escala aplicada, fps, nº de fotogramas)."""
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
    width = frames[0].shape[1]
    scale = min(1.0, MAX_WIDTH / width)
    stack = np.stack([_resize(f, scale) for f in frames])
    return np.median(stack, axis=0).astype(np.uint8), scale, fps, total


def make_geometry(background, scale: float):
    from .calibration import PitchGeometry, detect_pitch_corners, parse_corners
    env = os.environ.get("PITCH_CORNERS")
    corners = parse_corners(env) * scale if env else detect_pitch_corners(background)
    return PitchGeometry(corners)


def _make_detector(background, geometry):
    from .detectors import MotionDetector, YoloDetector
    mode = os.environ.get("TOPVIEW_DETECTOR", "auto").lower()
    if mode not in ("auto", "motion", "yolo"):
        raise EngineError("TOPVIEW_DETECTOR debe ser auto, motion o yolo.")
    if mode in ("auto", "yolo"):
        try:
            return YoloDetector(os.environ.get("YOLO_WEIGHTS", "yolov8n.pt"))
        except EngineError:
            if mode == "yolo":
                raise
    return MotionDetector(background, geometry, int(os.environ.get("MOTION_THRESHOLD", "32")))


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
        geometry = make_geometry(background, scale)
        detector = _make_detector(background, geometry)
        progress(0.1)

        cap, fps, total = open_video(video_path)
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
                    det = detector.detect(_resize(frame, scale))
                    dets = []
                    for p in det.people:
                        x, y = geometry.to_pitch(*p.foot)
                        if geometry.inside(x, y):
                            dets.append((x, y, p.color))
                    tracker.update(t, dets)
                    if det.ball is not None:
                        bx, by = geometry.to_pitch(*det.ball)
                        if geometry.inside(bx, by):
                            ball_at[t] = (bx, by)
                    if hasattr(detector, "last_foreground_ratio"):
                        fg_ratios.append(detector.last_foreground_ratio)
            index += 1
            if total:
                progress(min(0.95, 0.1 + 0.85 * index / total))
        cap.release()

        if len(fg_ratios) >= 5 and statistics.median(fg_ratios) > MAX_FOREGROUND:
            raise EngineError("La cámara parece moverse o cambiar de plano: este modo necesita cámara fija.")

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
