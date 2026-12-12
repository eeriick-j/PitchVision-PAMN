"""Comprueba la calibración del campo de un vídeo antes de analizarlo.

    python -m app.tools.calibrar partido.mp4 [salida.jpg]

Escribe una imagen con el campo detectado (verde), las esquinas numeradas en el orden
sup-izq, sup-der, inf-der, inf-izq del campo y, a la derecha, la vista cenital resultante
(el campo debe verse como un rectángulo con las líneas rectas). Imprime además la línea
`PITCH_CORNERS` en píxeles del vídeo original, lista para copiar si hay que corregirla.
"""
from __future__ import annotations

import sys

import cv2
import numpy as np

from app.engines.base import PITCH_LENGTH, PITCH_WIDTH, EngineError
from app.engines.topview import load_background, make_geometry


def main(argv: list[str]) -> int:
    if len(argv) < 2:
        print(__doc__)
        return 2
    out = argv[2] if len(argv) > 2 else "calibracion.jpg"
    try:
        background, scale, _, _ = load_background(argv[1])
        geo = make_geometry(background, scale)
    except EngineError as exc:
        print(f"ERROR: {exc}")
        return 1
    view = background.copy()
    cv2.polylines(view, [geo.corners.astype(np.int32)], True, (0, 255, 255), 2)
    for i, (x, y) in enumerate(geo.corners):
        cv2.circle(view, (int(x), int(y)), 6, (0, 0, 255), -1)
        cv2.putText(view, str(i + 1), (int(x) + 8, int(y) - 8), cv2.FONT_HERSHEY_SIMPLEX, 0.8, (0, 0, 255), 2)
    px_per_m = 8
    top = cv2.warpPerspective(background, np.diag([px_per_m, px_per_m, 1.0]) @ geo.h,
                              (int(PITCH_LENGTH * px_per_m), int(PITCH_WIDTH * px_per_m)))
    top = cv2.resize(top, (int(top.shape[1] * view.shape[0] / top.shape[0]), view.shape[0]))
    cv2.imwrite(out, np.hstack([view, top]))
    original = (geo.corners / scale).reshape(-1)
    print(f"Imagen de comprobación: {out}")
    print("PITCH_CORNERS=" + ",".join(f"{v:.0f}" for v in original))
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
