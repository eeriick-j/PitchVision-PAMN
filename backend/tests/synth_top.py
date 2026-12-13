"""Fotogramas cenitales sintéticos (césped a franjas, líneas blancas, texto y banquillos) para probar la calibración."""
from __future__ import annotations

import cv2
import numpy as np

PX_PER_M = 10


def make_top_frame(width=1280, height=720, left=140, top=60, ratio=105 / 68, line_px=3, with_noise=True):
    """Devuelve (fotograma, esquinas reales del rectángulo de líneas)."""
    img = np.zeros((height, width, 3), np.uint8)
    for i in range(0, width, 80):  # franjas de césped alternas
        img[:, i:i + 80] = (60, 140, 70) if (i // 80) % 2 else (55, 120, 62)
    rh = height - 2 * top
    rw = int(rh * ratio)
    right, bottom = left + rw, top + rh
    white = (235, 235, 235)
    cv2.rectangle(img, (left, top), (right, bottom), white, line_px)
    cv2.line(img, ((left + right) // 2, top), ((left + right) // 2, bottom), white, line_px)
    cv2.circle(img, ((left + right) // 2, (top + bottom) // 2), rh // 7, white, line_px)
    cv2.rectangle(img, (left, top + rh // 4), (left + rw // 6, bottom - rh // 4), white, line_px)   # áreas
    cv2.rectangle(img, (right - rw // 6, top + rh // 4), (right, bottom - rh // 4), white, line_px)
    cv2.rectangle(img, (right + 40, top), (right + 120, bottom), (90, 90, 95), -1)                  # grada/banquillos
    cv2.putText(img, "IMAGINE THE FUTURE", (left + rw // 4, bottom + 40), cv2.FONT_HERSHEY_SIMPLEX, 1.2, white, 4)
    if with_noise:
        img = np.clip(img.astype(np.int16) + np.random.default_rng(0).integers(-6, 7, img.shape), 0, 255).astype(np.uint8)
    return img, np.array([[left, top], [right, top], [right, bottom], [left, bottom]], np.float32)
