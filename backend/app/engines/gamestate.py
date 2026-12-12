"""Motor SoccerNet Game State Reconstruction (vídeo de retransmisión → minimapa).

Ejecuta el baseline oficial `sn-gamestate` (TrackLab): detector YOLOv8, ReID,
tracking, afiliación a equipo y calibración de campo con modelos preentrenados.
Requisitos (GPU recomendable): https://github.com/SoccerNet/sn-gamestate

Variables de entorno:
  SN_GAMESTATE_DIR  carpeta del repositorio sn-gamestate (por defecto ./sn-gamestate)
  TRACKLAB_CMD      comando (por defecto "tracklab")

NOTA: el formato de salida de TrackLab está parseado de forma defensiva. No se ha
podido ejecutar en el entorno de desarrollo (sin GPU); ver apartado 7 de la memoria.
"""
from __future__ import annotations

import glob
import os
import pickle
import shlex
import subprocess
import zipfile

from .base import PITCH_LENGTH, PITCH_WIDTH, EngineError, Frame, ProgressFn, Tracks

SAMPLE_FPS = 5.0


class GameStateEngine:
    name = "gamestate"

    def run(self, video_path: str, progress: ProgressFn) -> Tracks:
        repo = os.environ.get("SN_GAMESTATE_DIR", "sn-gamestate")
        if not os.path.isdir(repo):
            raise EngineError(f"No se encuentra sn-gamestate en '{repo}'. Define SN_GAMESTATE_DIR.")
        cmd = shlex.split(os.environ.get("TRACKLAB_CMD", "tracklab")) + [
            "-cn", "soccernet", "dataset=video", f"dataset.video_path={os.path.abspath(video_path)}",
            "visualization=no_vis",
        ]
        progress(0.05)
        try:
            proc = subprocess.run(cmd, cwd=repo, capture_output=True, text=True, timeout=3 * 3600)
        except FileNotFoundError as exc:
            raise EngineError("No se pudo ejecutar TrackLab; instala sn-gamestate.") from exc
        if proc.returncode != 0:
            raise EngineError("TrackLab terminó con error: " + proc.stderr[-300:])
        progress(0.85)
        states = sorted(glob.glob(os.path.join(repo, "outputs", "**", "*.pklz"), recursive=True),
                        key=os.path.getmtime)
        if not states:
            raise EngineError("TrackLab no generó ningún estado (.pklz).")
        tracks = parse_state(states[-1])
        progress(1.0)
        return tracks


def parse_state(path: str) -> Tracks:
    """Lee la tabla de detecciones del estado de TrackLab y la pasa a metros."""
    import pandas as pd  # dependencia de TrackLab, siempre presente allí

    with zipfile.ZipFile(path) as zf:
        names = [n for n in zf.namelist() if "detections" in n and n.endswith(".pkl")]
        if not names:
            raise EngineError("El estado de TrackLab no contiene detecciones.")
        df = pickle.loads(zf.read(names[0]))
    if not isinstance(df, pd.DataFrame) or "bbox_pitch" not in df:
        raise EngineError("Formato de TrackLab inesperado (falta bbox_pitch).")
    df = df.dropna(subset=["bbox_pitch", "track_id"])
    if "role" in df:
        df = df[df["role"].isin(["player", "goalkeeper"])]

    by_image: dict[int, list[tuple[int, int, float, float]]] = {}
    for row in df.itertuples():
        bp = row.bbox_pitch
        x = float(bp["x_bottom_middle"]) + PITCH_LENGTH / 2  # TrackLab centra el origen en el campo
        y = float(bp["y_bottom_middle"]) + PITCH_WIDTH / 2
        if not (-2 <= x <= PITCH_LENGTH + 2 and -2 <= y <= PITCH_WIDTH + 2):
            continue
        team = 0 if str(getattr(row, "team", "left")) == "left" else 1
        image_id = int(getattr(row, "image_id", row.Index[0] if isinstance(row.Index, tuple) else row.Index))
        by_image.setdefault(image_id, []).append((int(row.track_id), team, x, y))

    video_fps = 25.0  # TrackLab no guarda el fps en la tabla; 25 es el de SoccerNet
    step = max(1, round(video_fps / SAMPLE_FPS))
    frames = [Frame(t=i / video_fps, players=by_image[i]) for i in sorted(by_image) if i % step == 0]
    return Tracks(fps=SAMPLE_FPS, frames=frames, engine="gamestate")
