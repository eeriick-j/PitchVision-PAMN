"""Detector de jugadores para vista cenital (dron): **modelo preentrenado** YOLO26s entrenado con VisDrone.

Los detectores COCO (como YOLOX) se entrenan con personas vistas de lado y fallan desde arriba (en las
pruebas con un clip real de dron detectaban en torno al 40 %). Este modelo se entrenó con imágenes de
dron (clases `pedestrian` y `people`), corre en CPU con onnxruntime y no necesita PyTorch.

  - Entrada 640×640 RGB (0-1); salida (1, 300, 6) = [x1, y1, x2, y2, confianza, clase] sin NMS.
  - El fotograma se trocea en teselas de 640 px a resolución nativa (con solape) para ver jugadores de ~25 px.
  - VisDrone no tiene la clase balón: con este detector no hay balón ni posesión.
  - Licencia: los pesos heredan la restricción académica/investigación de VisDrone (ver la memoria).

Modelo: https://huggingface.co/betty0/uav-traffic-vision (yolo26s_visdrone_640.onnx, 38 MB).
"""
from __future__ import annotations

import os
from pathlib import Path

import cv2
import numpy as np

from .base import EngineError
from .detectors import Detections, Person, fetch_model, models_dir

AERIAL_NAME = "yolo26s_visdrone_640.onnx"
AERIAL_URL = "https://huggingface.co/betty0/uav-traffic-vision/resolve/main/yolo26s_visdrone_640.onnx"
AERIAL_SHA256 = "985ac74079c8ed18da7ece617f09017a65fdbb83084ae78b6bdfbb27b8b87522"
INPUT = 640
OVERLAP = 64   # solape entre teselas (px): un jugador de ~25 px siempre cabe entero en alguna
EDGE = 6       # margen de descarte junto al borde interior de una tesela (px)
PEOPLE_CLASSES = (0, 1)  # pedestrian, people


def aerial_model_path() -> Path:
    return Path(os.environ.get("AERIAL_MODEL", models_dir() / AERIAL_NAME))


def ensure_aerial_model() -> Path:
    path = aerial_model_path()
    if "AERIAL_MODEL" in os.environ and not path.exists():
        raise EngineError(f"No existe el modelo indicado en AERIAL_MODEL: {path}")
    return fetch_model(path, AERIAL_URL, AERIAL_SHA256, AERIAL_NAME)


class AerialDetector:
    """Misma interfaz que YoloxDetector: `detect(frame) -> Detections` en píxeles del fotograma completo."""

    def __init__(self, conf: float = 0.3, nms: float = 0.45, zoom: float = 1.0,
                 roi: tuple[int, int, int, int] | None = None) -> None:
        self.conf, self.nms = conf, nms
        self.zoom = min(3.0, max(0.25, zoom))
        self.roi = roi  # (x, y, ancho, alto)
        try:
            import onnxruntime as ort
        except ImportError as exc:
            raise EngineError("Falta onnxruntime: pip install -r requirements.txt") from exc
        opts = ort.SessionOptions()
        opts.intra_op_num_threads = max(1, os.cpu_count() or 1)
        opts.log_severity_level = 3
        path = ensure_aerial_model()
        try:
            self.session = ort.InferenceSession(str(path), opts, providers=["CPUExecutionProvider"])
        except Exception as exc:  # noqa: BLE001 - fichero corrupto, versión de opset no soportada…
            raise EngineError(f"No se pudo cargar el modelo ONNX aéreo: {exc}") from exc
        self.input_name = self.session.get_inputs()[0].name

    # -- teselas ----------------------------------------------------------------------------
    @staticmethod
    def _tiles(h: int, w: int) -> list[tuple[int, int, int, int]]:
        step = INPUT - OVERLAP
        xs = sorted({*range(0, max(1, w - INPUT + 1), step), max(0, w - INPUT)})
        ys = sorted({*range(0, max(1, h - INPUT + 1), step), max(0, h - INPUT)})
        return [(x, y, min(INPUT, w - x), min(INPUT, h - y)) for y in ys for x in xs]

    def _infer(self, tile: np.ndarray) -> np.ndarray:
        h, w = tile.shape[:2]
        canvas = np.full((INPUT, INPUT, 3), 114, np.uint8)  # relleno gris como en el entrenamiento
        canvas[:h, :w] = tile
        blob = cv2.dnn.blobFromImage(canvas, 1 / 255.0, (INPUT, INPUT), swapRB=True)
        return self.session.run(None, {self.input_name: blob})[0][0]

    # -- API --------------------------------------------------------------------------------
    def detect(self, frame: np.ndarray) -> Detections:
        ox, oy = 0, 0
        if self.roi:
            ox, oy, rw, rh = self.roi
            frame = frame[oy:oy + rh, ox:ox + rw]
        z = self.zoom
        if z != 1.0:
            frame = cv2.resize(frame, None, fx=z, fy=z, interpolation=cv2.INTER_CUBIC if z > 1 else cv2.INTER_AREA)
        fh, fw = frame.shape[:2]
        boxes, scores = [], []
        for x0, y0, tw, th in self._tiles(fh, fw):
            rows = self._infer(frame[y0:y0 + th, x0:x0 + tw])
            rows = rows[(rows[:, 4] > self.conf) & np.isin(rows[:, 5], PEOPLE_CLASSES)]
            for x1, y1, x2, y2, sc, _ in rows:
                x1, x2 = x0 + max(0.0, float(x1)), x0 + min(float(x2), tw)
                y1, y2 = y0 + max(0.0, float(y1)), y0 + min(float(y2), th)
                # una caja pegada al borde interior de la tesela puede estar cortada: la verá entera otra tesela
                if ((x0 > 0 and x1 <= x0 + EDGE) or (y0 > 0 and y1 <= y0 + EDGE)
                        or (x0 + tw < fw and x2 >= x0 + tw - EDGE) or (y0 + th < fh and y2 >= y0 + th - EDGE)):
                    continue
                if x2 - x1 < 3 or y2 - y1 < 3:
                    continue
                boxes.append([x1, y1, x2 - x1, y2 - y1])
                scores.append(float(sc))
        out = Detections()
        if boxes:
            for i in np.array(cv2.dnn.NMSBoxes(boxes, scores, self.conf, self.nms)).reshape(-1):
                x, y, bw, bh = boxes[int(i)]
                color = self._shirt_color(frame, x, y, x + bw, y + bh)
                out.people.append(Person((x / z + ox, y / z + oy, (x + bw) / z + ox, (y + bh) / z + oy), color, top=True))
        return out  # sin balón: VisDrone no tiene esa clase

    @staticmethod
    def _shirt_color(frame, x1, y1, x2, y2):
        """Color medio de la zona central de la caja (hombros y camiseta vistos desde arriba, sin césped)."""
        w, h = x2 - x1, y2 - y1
        patch = frame[int(y1 + 0.25 * h):max(int(y1 + 0.25 * h) + 1, int(y2 - 0.25 * h)),
                      int(x1 + 0.25 * w):max(int(x1 + 0.25 * w) + 1, int(x2 - 0.25 * w))]
        return tuple(float(c) for c in patch.reshape(-1, 3).mean(axis=0)) if patch.size else (0.0, 0.0, 0.0)
