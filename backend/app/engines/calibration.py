"""Calibración del campo: de píxeles a metros con una homografía de 4 esquinas.

Supuesto: cámara fija (dron estático, cenital, o una grada fija). Las esquinas se leen de
`PITCH_CORNERS` o se detectan solas buscando el mayor polígono verde del fondo del vídeo.
"""
from __future__ import annotations

import math

import cv2
import numpy as np

from .base import PITCH_LENGTH, PITCH_WIDTH, EngineError

MIN_PITCH_FRACTION = 0.12  # el campo debe ocupar al menos el 12 % del fotograma


def parse_corners(text: str) -> np.ndarray:
    try:
        vals = [float(v) for v in text.replace(";", ",").split(",") if v.strip()]
    except ValueError as exc:
        raise EngineError("PITCH_CORNERS no es numérico (esperado: x1,y1,x2,y2,x3,y3,x4,y4).") from exc
    if len(vals) != 8:
        raise EngineError("PITCH_CORNERS necesita 8 números: 4 esquinas x,y en píxeles.")
    return order_corners(np.array(vals, dtype=np.float32).reshape(4, 2))


def order_corners(pts: np.ndarray) -> np.ndarray:
    """Ordena como: sup-izq, sup-der, inf-der, inf-izq (en la imagen)."""
    pts = np.asarray(pts, dtype=np.float32).reshape(4, 2)
    s = pts.sum(axis=1)
    d = pts[:, 0] - pts[:, 1]
    tl, br = pts[np.argmin(s)], pts[np.argmax(s)]
    tr, bl = pts[np.argmax(d)], pts[np.argmin(d)]
    ordered = np.array([tl, tr, br, bl], dtype=np.float32)
    if len({tuple(p) for p in ordered.tolist()}) < 4:
        raise EngineError("Las 4 esquinas del campo no son distintas.")
    return ordered


def orient_long_side(corners: np.ndarray) -> np.ndarray:
    """Hace que el eje x del minimapa (105 m) recorra el lado largo del campo."""
    horiz = (np.linalg.norm(corners[1] - corners[0]) + np.linalg.norm(corners[2] - corners[3])) / 2
    vert = (np.linalg.norm(corners[3] - corners[0]) + np.linalg.norm(corners[2] - corners[1])) / 2
    return corners if horiz >= vert else np.roll(corners, -1, axis=0)


def detect_pitch_corners(background: np.ndarray) -> np.ndarray:
    """Esquinas del campo a partir de un fotograma limpio (mediana, sin jugadores)."""
    h, w = background.shape[:2]
    hsv = cv2.cvtColor(cv2.GaussianBlur(background, (5, 5), 0), cv2.COLOR_BGR2HSV)
    green = cv2.inRange(hsv, (30, 55, 35), (95, 255, 255))
    k = max(5, (min(h, w) // 60) | 1)
    green = cv2.morphologyEx(green, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (k * 3, k * 3)))
    green = cv2.morphologyEx(green, cv2.MORPH_OPEN, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (k, k)))
    contours, _ = cv2.findContours(green, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    if not contours:
        raise EngineError(_NO_PITCH)
    biggest = max(contours, key=cv2.contourArea)
    if cv2.contourArea(biggest) < MIN_PITCH_FRACTION * w * h:
        raise EngineError(_NO_PITCH)
    hull = cv2.convexHull(biggest)
    peri = cv2.arcLength(hull, True)
    quad = None
    for eps in np.linspace(0.01, 0.12, 12):  # simplifica el casco hasta quedarse con 4 vértices
        approx = cv2.approxPolyDP(hull, eps * peri, True)
        if len(approx) == 4:
            quad = approx.reshape(4, 2)
            break
    if quad is None:
        quad = cv2.boxPoints(cv2.minAreaRect(hull))
    return order_corners(quad)


_NO_PITCH = ("No se pudo detectar el campo (zona verde grande y fija en el vídeo). "
             "Define PITCH_CORNERS con las 4 esquinas del campo en píxeles.")


class PitchGeometry:
    """Conversión píxel ↔ metro y utilidades de escala sobre la homografía."""

    def __init__(self, corners: np.ndarray) -> None:
        self.corners = orient_long_side(order_corners(corners))
        dst = np.array([[0, 0], [PITCH_LENGTH, 0], [PITCH_LENGTH, PITCH_WIDTH], [0, PITCH_WIDTH]], dtype=np.float32)
        self.h = cv2.getPerspectiveTransform(self.corners, dst)
        self.h_inv = np.linalg.inv(self.h)

    def to_pitch(self, px: float, py: float) -> tuple[float, float]:
        out = cv2.perspectiveTransform(np.array([[[px, py]]], dtype=np.float32), self.h)[0, 0]
        return float(out[0]), float(out[1])

    def to_pixel(self, x: float, y: float) -> tuple[float, float]:
        out = cv2.perspectiveTransform(np.array([[[x, y]]], dtype=np.float32), self.h_inv)[0, 0]
        return float(out[0]), float(out[1])

    def pixels_per_meter(self, px: float, py: float) -> float:
        """Escala local sobre el suelo (media de los dos ejes) en el punto dado."""
        x, y = self.to_pitch(px, py)
        x2, y2 = (x - 1.0, y) if x > PITCH_LENGTH - 1 else (x + 1.0, y)
        x3, y3 = (x, y - 1.0) if y > PITCH_WIDTH - 1 else (x, y + 1.0)
        p0 = np.array(self.to_pixel(x, y))
        sx = np.linalg.norm(np.array(self.to_pixel(x2, y2)) - p0)
        sy = np.linalg.norm(np.array(self.to_pixel(x3, y3)) - p0)
        return float(max(1e-3, (sx + sy) / 2))

    def inside(self, x: float, y: float, margin: float = 1.5) -> bool:
        return -margin <= x <= PITCH_LENGTH + margin and -margin <= y <= PITCH_WIDTH + margin

    def mask(self, shape: tuple[int, int], margin_m: float = 1.0) -> np.ndarray:
        """Máscara binaria del campo (con un margen para los jugadores junto a la línea)."""
        pts = [self.to_pixel(*p) for p in ((-margin_m, -margin_m), (PITCH_LENGTH + margin_m, -margin_m),
                                           (PITCH_LENGTH + margin_m, PITCH_WIDTH + margin_m),
                                           (-margin_m, PITCH_WIDTH + margin_m))]
        m = np.zeros(shape[:2], dtype=np.uint8)
        cv2.fillConvexPoly(m, np.round(np.array(pts)).astype(np.int32), 255)
        return m

    def side_lengths_px(self) -> list[float]:
        return [math.dist(self.corners[i], self.corners[(i + 1) % 4]) for i in range(4)]
