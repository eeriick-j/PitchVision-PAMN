"""Detector de jugadores y balón: **modelo preentrenado** YOLOX-s (COCO) en ONNX, ejecutado con OpenCV DNN.

No hace falta PyTorch ni GPU: el modelo (36 MB) se descarga una sola vez y corre en CPU. Los fotogramas
grandes se trocean en teselas de 640 px (con solape) para no perder a los jugadores lejanos.
Clases COCO usadas: persona (0) y balón (32).
"""
from __future__ import annotations

import hashlib
import os
import urllib.request
from dataclasses import dataclass, field
from pathlib import Path

import cv2
import numpy as np

from .base import EngineError

MODEL_NAME = "yolox_s.onnx"
MODEL_URL = "https://github.com/Megvii-BaseDetection/YOLOX/releases/download/0.1.1rc0/yolox_s.onnx"
MODEL_SHA256 = "c5c2d13e59ae883e6af3b45daea64af4833a4951c92d116ec270d9ddbe998063"
INPUT = 640
STRIDES = (8, 16, 32)
PERSON, BALL = 0, 32
OVERLAP = 160   # solape entre teselas (px)
EDGE = 12       # margen de descarte junto al borde interior de una tesela (px)
BIG_PX = OVERLAP - EDGE  # más alta que esto (px) solo la ve la pasada global; más baja, siempre cabe entera en alguna tesela


def models_dir() -> Path:
    return Path(os.environ.get("PV_MODELS_DIR", Path(__file__).resolve().parents[2] / "models"))


def model_path() -> Path:
    return Path(os.environ.get("YOLOX_MODEL", models_dir() / MODEL_NAME))


def _sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def fetch_model(path: Path, url: str, sha256: str, label: str) -> Path:
    """Descarga `url` en `path` (si falta) y verifica su huella SHA-256."""
    if path.exists():
        return path
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(".part")
    try:
        urllib.request.urlretrieve(url, tmp)
    except Exception as exc:  # noqa: BLE001 - sin red, proxy, servidor caído…
        tmp.unlink(missing_ok=True)
        raise EngineError(f"No se pudo descargar el modelo de detección ({exc}). Ejecuta "
                          f"'python -m app.tools.descargar_modelo' con conexión o copia {label} en {path.parent}.") from exc
    if _sha256(tmp) != sha256:
        tmp.unlink(missing_ok=True)
        raise EngineError("El modelo descargado está corrupto (la huella SHA-256 no coincide).")
    tmp.replace(path)
    return path


def ensure_model() -> Path:
    """Devuelve la ruta del modelo YOLOX, descargándolo (y verificando su huella) si falta."""
    path = model_path()
    if "YOLOX_MODEL" in os.environ and not path.exists():
        raise EngineError(f"No existe el modelo indicado en YOLOX_MODEL: {path}")
    return fetch_model(path, MODEL_URL, MODEL_SHA256, MODEL_NAME)


@dataclass
class Person:
    bbox: tuple[float, float, float, float]  # x1, y1, x2, y2 en píxeles
    color: tuple[float, float, float]        # BGR medio del torso
    top: bool = False                        # vista cenital: el jugador se ancla en el centro de la caja, no en los pies

    @property
    def foot(self) -> tuple[float, float]:
        if self.top:
            return (self.bbox[0] + self.bbox[2]) / 2, (self.bbox[1] + self.bbox[3]) / 2
        return (self.bbox[0] + self.bbox[2]) / 2, self.bbox[3]


@dataclass
class Detections:
    people: list[Person] = field(default_factory=list)
    ball: tuple[float, float] | None = None  # píxeles


def _grid(size: int) -> tuple[np.ndarray, np.ndarray]:
    """Rejilla y zancada de cada celda de salida de YOLOX (8400 celdas para 640×640)."""
    grids, strides = [], []
    for s in STRIDES:
        n = size // s
        xv, yv = np.meshgrid(np.arange(n), np.arange(n))
        grids.append(np.stack((xv, yv), 2).reshape(-1, 2))
        strides.append(np.full((n * n, 1), s))
    return np.concatenate(grids).astype(np.float32), np.concatenate(strides).astype(np.float32)


class YoloxDetector:
    def __init__(self, conf: float = 0.35, ball_conf: float = 0.30, nms: float = 0.45, zoom: float = 1.0,
                 roi: tuple[int, int, int, int] | None = None) -> None:
        self.conf, self.ball_conf, self.nms = conf, ball_conf, nms
        self.zoom = min(4.0, max(0.1, zoom))  # <1 reduce (jugadores grandes), >1 amplía (jugadores pequeños)
        self.roi = roi  # (x, y, ancho, alto): solo se analiza esta región; las cajas se devuelven en el fotograma completo
        try:
            self.net = cv2.dnn.readNetFromONNX(str(ensure_model()))
        except cv2.error as exc:
            raise EngineError(f"No se pudo cargar el modelo ONNX: {exc}") from exc
        self.grid, self.stride = _grid(INPUT)

    # -- inferencia sobre una tesela --------------------------------------------------------
    def _infer(self, tile: np.ndarray):
        h, w = tile.shape[:2]
        r = min(INPUT / h, INPUT / w)
        resized = cv2.resize(tile, (int(w * r), int(h * r)), interpolation=cv2.INTER_LINEAR) if r != 1 else tile
        canvas = np.full((INPUT, INPUT, 3), 114, np.uint8)  # relleno gris como en el entrenamiento
        canvas[:resized.shape[0], :resized.shape[1]] = resized
        self.net.setInput(cv2.dnn.blobFromImage(canvas, 1.0, (INPUT, INPUT), swapRB=False))  # BGR, 0-255
        out = self.net.forward()[0]
        xy = (out[:, :2] + self.grid) * self.stride
        wh = np.exp(out[:, 2:4]) * self.stride
        obj, cls = out[:, 4:5], out[:, 5:]
        return xy, wh, obj * cls, r

    def _tiles(self, h: int, w: int) -> list[tuple[int, int, int, int]]:
        step = INPUT - OVERLAP
        xs = sorted({*range(0, max(1, w - INPUT + 1), step), max(0, w - INPUT)})
        ys = sorted({*range(0, max(1, h - INPUT + 1), step), max(0, h - INPUT)})
        return [(x, y, min(INPUT, w - x), min(INPUT, h - y)) for y in ys for x in xs]

    def _collect(self, frame, x0, y0, tw, th, accept, boxes, scores, balls) -> None:
        """Ejecuta el modelo sobre una región y guarda sus detecciones (en píxeles del fotograma)."""
        xy, wh, sc, r = self._infer(frame[y0:y0 + th, x0:x0 + tw])
        for i in np.nonzero(sc[:, BALL] > self.ball_conf)[0]:
            cx, cy = xy[i] / r
            balls.append((float(sc[i, BALL]), (float(x0 + cx), float(y0 + cy))))
        for i in np.nonzero(sc[:, PERSON] > self.conf)[0]:
            cx, cy = xy[i] / r
            bw, bh = wh[i] / r
            x1, y1, x2, y2 = x0 + cx - bw / 2, y0 + cy - bh / 2, x0 + cx + bw / 2, y0 + cy + bh / 2
            if accept(x1, y1, x2, y2):
                boxes.append([float(x1), float(y1), float(x2 - x1), float(y2 - y1)])
                scores.append(float(sc[i, PERSON]))

    def detect(self, frame: np.ndarray) -> Detections:
        """Detecta personas y balón en el fotograma (coordenadas del fotograma completo)."""
        ox, oy = 0, 0
        if self.roi:
            ox, oy, rw, rh = self.roi
            frame = frame[oy:oy + rh, ox:ox + rw]
        z = self.zoom
        if z != 1.0:
            frame = cv2.resize(frame, None, fx=z, fy=z, interpolation=cv2.INTER_CUBIC if z > 1 else cv2.INTER_AREA)
        out = self._detect(frame)
        return Detections(
            [Person((p.bbox[0] / z + ox, p.bbox[1] / z + oy, p.bbox[2] / z + ox, p.bbox[3] / z + oy), p.color)
             for p in out.people],
            (out.ball[0] / z + ox, out.ball[1] / z + oy) if out.ball else None)

    def _detect(self, frame: np.ndarray) -> Detections:
        fh, fw = frame.shape[:2]
        boxes, scores, balls = [], [], []
        tiled = max(fh, fw) > INPUT * 1.2
        # Pasada global (fotograma entero reducido): personas grandes y cercanas.
        self._collect(frame, 0, 0, fw, fh, (lambda x1, y1, x2, y2: (y2 - y1) >= BIG_PX) if tiled else (lambda *_: True),
                      boxes, scores, balls)
        if tiled:  # teselas a resolución nativa: jugadores pequeños y lejanos (y el balón)
            for x0, y0, tw, th in self._tiles(fh, fw):
                def accept(x1, y1, x2, y2, x0=x0, y0=y0, tw=tw, th=th):
                    if y2 - y1 >= BIG_PX:
                        return False  # ya lo cubre la pasada global
                    # una caja pegada al borde interior de la tesela puede estar cortada: la verá entera otra tesela
                    return not ((x0 > 0 and x1 <= x0 + EDGE) or (y0 > 0 and y1 <= y0 + EDGE)
                                or (x0 + tw < fw and x2 >= x0 + tw - EDGE) or (y0 + th < fh and y2 >= y0 + th - EDGE))
                self._collect(frame, x0, y0, tw, th, accept, boxes, scores, balls)
        out = Detections()
        if boxes:
            for i in np.array(cv2.dnn.NMSBoxes(boxes, scores, self.conf, self.nms)).reshape(-1):
                x, y, bw, bh = boxes[int(i)]
                x1, y1, x2, y2 = max(0.0, x), max(0.0, y), min(float(fw), x + bw), min(float(fh), y + bh)
                if x2 - x1 >= 2 and y2 - y1 >= 2:
                    out.people.append(Person((x1, y1, x2, y2), self._torso_color(frame, x1, y1, x2, y2)))
        if balls:
            out.ball = max(balls)[1]
        return out

    @staticmethod
    def _torso_color(frame, x1, y1, x2, y2):
        h = y2 - y1
        torso = frame[int(y1 + 0.2 * h):max(int(y1 + 0.2 * h) + 1, int(y1 + 0.55 * h)), int(x1 + 0.2 * (x2 - x1)):max(int(x1) + 1, int(x2 - 0.2 * (x2 - x1)))]
        return tuple(float(c) for c in torso.reshape(-1, 3).mean(axis=0)) if torso.size else (0.0, 0.0, 0.0)
