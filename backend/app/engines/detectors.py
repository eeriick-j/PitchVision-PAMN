"""Detectores de jugadores (y balón) por fotograma. Todos devuelven píxeles + color de camiseta."""
from __future__ import annotations

from dataclasses import dataclass, field

import cv2
import numpy as np

from .base import EngineError
from .calibration import PitchGeometry


@dataclass
class Person:
    bbox: tuple[float, float, float, float]  # x1, y1, x2, y2 en píxeles
    color: tuple[float, float, float]        # BGR medio de la camiseta

    @property
    def foot(self) -> tuple[float, float]:
        return (self.bbox[0] + self.bbox[2]) / 2, self.bbox[3]


@dataclass
class Detections:
    people: list[Person] = field(default_factory=list)
    ball: tuple[float, float] | None = None  # píxeles; solo lo aporta YOLO


class MotionDetector:
    """Resta de fondo para cámara fija: lo que se mueve sobre el campo es un jugador.

    El fondo es la mediana de fotogramas repartidos por todo el vídeo, así que los jugadores
    (que se mueven) desaparecen de él y los que están quietos un rato siguen detectándose.
    Filtra por tamaño físico (metros) usando la escala local de la homografía.
    """

    def __init__(self, background: np.ndarray, geometry: PitchGeometry, threshold: int = 32) -> None:
        self.bg = background
        self.geo = geometry
        self.threshold = threshold
        self.mask = geometry.mask(background.shape)
        self.open_k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (3, 3))
        self.close_k = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5))
        self.last_foreground_ratio = 0.0

    def detect(self, frame: np.ndarray) -> Detections:
        diff = cv2.absdiff(frame, self.bg).max(axis=2)
        fg = ((diff > self.threshold).astype(np.uint8) * 255) & self.mask
        self.last_foreground_ratio = float(np.count_nonzero(fg)) / max(1, np.count_nonzero(self.mask))
        fg = cv2.morphologyEx(fg, cv2.MORPH_OPEN, self.open_k)
        fg = cv2.morphologyEx(fg, cv2.MORPH_CLOSE, self.close_k)
        n, labels, stats, _ = cv2.connectedComponentsWithStats(fg, connectivity=8)
        people = []
        for i in range(1, n):
            x, y, w, h, area = stats[i]
            if area < 12:
                continue
            ppm = self.geo.pixels_per_meter(x + w / 2, y + h)
            wm, hm = w / ppm, h / ppm
            # Una persona mide ~0,3-1 m de ancho y hasta ~2 m de alto (más si se ve en escorzo);
            # dos jugadores pegados pueden formar un blob de hasta ~2,5 m.
            if not (0.15 <= wm <= 2.5 and 0.15 <= hm <= 4.5):
                continue
            ys, xs = np.nonzero(labels[y:y + h, x:x + w] == i)
            pix = frame[y + ys, x + xs]
            color = tuple(float(c) for c in pix.mean(axis=0))
            people.append(Person((float(x), float(y), float(x + w), float(y + h)), color))
        return Detections(people)


class YoloDetector:
    """YOLO preentrenado (COCO): persona = clase 0, balón = clase 32. Requiere `ultralytics`."""

    def __init__(self, weights: str = "yolov8n.pt", imgsz: int = 1280, conf: float = 0.25) -> None:
        try:
            from ultralytics import YOLO
        except ImportError as exc:
            raise EngineError("Falta ultralytics: pip install -r requirements-yolo.txt") from exc
        try:
            self.model = YOLO(weights)
        except Exception as exc:  # noqa: BLE001 - descarga de pesos fallida, ruta errónea…
            raise EngineError(f"No se pudieron cargar los pesos YOLO '{weights}': {exc}") from exc
        self.imgsz, self.conf = imgsz, conf

    def detect(self, frame: np.ndarray) -> Detections:
        res = self.model.predict(frame, imgsz=self.imgsz, conf=self.conf, classes=[0, 32], verbose=False)[0]
        out = Detections()
        best_ball = 0.0
        h, w = frame.shape[:2]
        for (x1, y1, x2, y2), cls, score in zip(res.boxes.xyxy.cpu().numpy(),
                                                res.boxes.cls.cpu().numpy(), res.boxes.conf.cpu().numpy()):
            if int(cls) == 32:
                if score > best_ball:
                    best_ball, out.ball = float(score), (float((x1 + x2) / 2), float((y1 + y2) / 2))
                continue
            ty1, ty2 = int(y1 + 0.2 * (y2 - y1)), int(y1 + 0.55 * (y2 - y1))  # torso
            torso = frame[max(0, ty1):min(h, ty2), max(0, int(x1)):min(w, int(x2))]
            color = tuple(float(c) for c in torso.reshape(-1, 3).mean(axis=0)) if torso.size else (0.0, 0.0, 0.0)
            out.people.append(Person((float(x1), float(y1), float(x2), float(y2)), color))
        return out
