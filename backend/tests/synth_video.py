"""Genera un partido sintético en perspectiva como .mp4 real, con la verdad de terreno en metros."""
from __future__ import annotations

import math

import cv2
import numpy as np

W, H = 960, 540
CORNERS_PX = np.array([[220, 110], [740, 110], [900, 500], [60, 500]], dtype=np.float32)  # sup-izq, sup-der, inf-der, inf-izq
PITCH = (105.0, 68.0)
RED, BLUE = (40, 40, 210), (210, 90, 30)

_HOMES = [(20, 15), (20, 34), (20, 53), (38, 10), (38, 25), (38, 43), (38, 58), (48, 34)]


def _h():
    dst = np.array([[0, 0], [PITCH[0], 0], [PITCH[0], PITCH[1]], [0, PITCH[1]]], dtype=np.float32)
    return cv2.getPerspectiveTransform(dst, CORNERS_PX)


def _px(h, x, y):
    return cv2.perspectiveTransform(np.array([[[x, y]]], dtype=np.float32), h)[0, 0]


def _background(h):
    img = np.full((H, W, 3), (30, 32, 34), np.uint8)
    cv2.fillConvexPoly(img, CORNERS_PX.astype(np.int32), (50, 140, 60))
    for k in range(0, 10, 2):  # franjas de césped
        quad = np.array([_px(h, k * 10.5, 0), _px(h, (k + 1) * 10.5, 0),
                         _px(h, (k + 1) * 10.5, PITCH[1]), _px(h, k * 10.5, PITCH[1])]).astype(np.int32)
        cv2.fillConvexPoly(img, quad, (56, 152, 66))
    white = (235, 235, 235)
    cv2.polylines(img, [CORNERS_PX.astype(np.int32)], True, white, 2)
    cv2.line(img, tuple(_px(h, 52.5, 0).astype(int)), tuple(_px(h, 52.5, 68).astype(int)), white, 2)
    circle = np.array([_px(h, 52.5 + 9.15 * math.cos(a), 34 + 9.15 * math.sin(a))
                       for a in np.linspace(0, 2 * math.pi, 40)]).astype(np.int32)
    cv2.polylines(img, [circle], True, white, 2)
    return img


def _players(seed: int):
    rng = np.random.default_rng(seed)
    out = []
    for team in (0, 1):
        for hx, hy in _HOMES:
            out.append(dict(team=team, hx=hx if team == 0 else PITCH[0] - hx, hy=hy,
                            ax=rng.uniform(0.5, 3.0), ay=rng.uniform(0.5, 3.0),
                            fx=rng.uniform(0.08, 0.2), fy=rng.uniform(0.08, 0.2),
                            px=rng.uniform(0, 6.28), py=rng.uniform(0, 6.28)))
    return out


def _pos(p, t):
    return (p["hx"] + p["ax"] * math.sin(2 * math.pi * p["fx"] * t + p["px"]),
            p["hy"] + p["ay"] * math.sin(2 * math.pi * p["fy"] * t + p["py"]))


def make_match_video(path, seconds: float = 12.0, fps: int = 25, seed: int = 1, shake_px: int = 0):
    """Escribe el vídeo y devuelve {'fps', 'frames': [[(team, x, y), ...], ...]} en metros."""
    h = _h()
    bg = _background(h)
    players = _players(seed)
    rng = np.random.default_rng(seed + 100)
    writer = cv2.VideoWriter(str(path), cv2.VideoWriter_fourcc(*"mp4v"), fps, (W, H))
    if not writer.isOpened():
        raise RuntimeError("OpenCV no puede escribir mp4 en este entorno")
    truth = []
    for i in range(int(seconds * fps)):
        t = i / fps
        frame = bg.copy()
        gt = []
        for p in sorted(players, key=lambda q: _pos(q, t)[1]):  # de lejos a cerca
            x, y = _pos(p, t)
            gt.append((p["team"], x, y))
            foot = _px(h, x, y)
            scale = float(np.linalg.norm(_px(h, x + 1, y) - foot))
            bw, bh = 0.55 * scale, 1.75 * scale * 1.4
            cx, cy = int(foot[0]), int(foot[1] - bh / 2)
            cv2.ellipse(frame, (cx, cy), (max(2, int(bw / 2)), max(3, int(bh / 2))), 0, 0, 360,
                        RED if p["team"] == 0 else BLUE, -1)
            cv2.ellipse(frame, (cx, int(foot[1] - bh * 0.12)), (max(2, int(bw / 2)), max(2, int(bh * 0.12))), 0, 0, 360,
                        (70, 70, 70), -1)
        frame = np.clip(frame.astype(np.int16) + rng.normal(0, 2, frame.shape), 0, 255).astype(np.uint8)
        if shake_px:  # cámara en movimiento: el encuadre se desplaza
            frame = np.roll(frame, int(shake_px * math.sin(t * 2)) + i * shake_px // 4, axis=1)
        writer.write(frame)
        truth.append(gt)
    writer.release()
    return {"fps": fps, "frames": truth}
