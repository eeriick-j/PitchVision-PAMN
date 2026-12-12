"""Motor para vídeo cenital/dron (estilo SoccerTrack).

SoccerTrack aporta vídeo desde arriba (ojo de pez 8K + dron 4K) con cajas y GNSS.
Aquí: detección+seguimiento con YOLO preentrenado (ultralytics, ByteTrack), paso
imagen→campo con una homografía calibrada a mano con las 4 esquinas del campo, y
equipo por color de camiseta (k-means de 2 clusters).

Variables de entorno:
  YOLO_WEIGHTS   pesos (por defecto yolov8m.pt, COCO; mejor unos ajustados a SoccerTrack)
  PITCH_CORNERS  "x1,y1,x2,y2,x3,y3,x4,y4" en píxeles: esquina sup-izq, sup-der, inf-der, inf-izq
"""
from __future__ import annotations

import os

from .base import PITCH_LENGTH, PITCH_WIDTH, EngineError, Frame, ProgressFn, Tracks

SAMPLE_FPS = 5.0


class TopViewEngine:
    name = "topview"

    def run(self, video_path: str, progress: ProgressFn) -> Tracks:
        try:
            import cv2
            import numpy as np
            from sklearn.cluster import KMeans
            from ultralytics import YOLO
        except ImportError as exc:
            raise EngineError("Faltan dependencias: pip install ultralytics opencv-python scikit-learn") from exc

        corners = os.environ.get("PITCH_CORNERS")
        if not corners:
            raise EngineError("Define PITCH_CORNERS con las 4 esquinas del campo en píxeles.")
        src = np.array(corners.split(","), dtype=np.float32).reshape(4, 2)
        dst = np.array([[0, 0], [PITCH_LENGTH, 0], [PITCH_LENGTH, PITCH_WIDTH], [0, PITCH_WIDTH]], dtype=np.float32)
        homography = cv2.getPerspectiveTransform(src, dst)

        cap = cv2.VideoCapture(video_path)
        if not cap.isOpened():
            raise EngineError("No se pudo abrir el vídeo.")
        fps = cap.get(cv2.CAP_PROP_FPS) or 25.0
        total = int(cap.get(cv2.CAP_PROP_FRAME_COUNT)) or 1
        step = max(1, round(fps / SAMPLE_FPS))
        model = YOLO(os.environ.get("YOLO_WEIGHTS", "yolov8m.pt"))

        raw: list[tuple[float, int, float, float, tuple[float, float, float]]] = []  # t,id,x,y,color
        index = 0
        while True:
            ok, frame = cap.read()
            if not ok:
                break
            if index % step == 0:
                res = model.track(frame, persist=True, classes=[0], tracker="bytetrack.yaml", verbose=False)[0]
                if res.boxes.id is not None:
                    for box, tid in zip(res.boxes.xyxy.cpu().numpy(), res.boxes.id.int().cpu().tolist()):
                        x1, y1, x2, y2 = box
                        foot = np.array([[[(x1 + x2) / 2, y2]]], dtype=np.float32)
                        px, py = cv2.perspectiveTransform(foot, homography)[0, 0]
                        if not (-2 <= px <= PITCH_LENGTH + 2 and -2 <= py <= PITCH_WIDTH + 2):
                            continue  # fuera del campo: público, banquillo…
                        torso = frame[int(y1 + 0.2 * (y2 - y1)):int(y1 + 0.5 * (y2 - y1)), int(x1):int(x2)]
                        color = tuple(torso.reshape(-1, 3).mean(axis=0)) if torso.size else (0, 0, 0)
                        raw.append((index / fps, tid, float(px), float(py), color))
            index += 1
            progress(min(0.95, index / total))
        cap.release()
        if not raw:
            raise EngineError("No se detectó ningún jugador dentro del campo.")

        # Equipo por track: color medio del torso → 2 clusters.
        ids = sorted({r[1] for r in raw})
        mean_color = {i: np.mean([r[4] for r in raw if r[1] == i], axis=0) for i in ids}
        labels = KMeans(n_clusters=2, n_init=5, random_state=0).fit_predict(np.array([mean_color[i] for i in ids])) \
            if len(ids) >= 2 else [0] * len(ids)
        team_of = dict(zip(ids, (int(l) for l in labels)))

        by_t: dict[float, list[tuple[int, int, float, float]]] = {}
        for t, tid, x, y, _ in raw:
            by_t.setdefault(t, []).append((tid, team_of[tid], x, y))
        progress(1.0)
        return Tracks(fps=SAMPLE_FPS, frames=[Frame(t=t, players=p) for t, p in sorted(by_t.items())], engine="topview")
