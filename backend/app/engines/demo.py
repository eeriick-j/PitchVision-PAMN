"""Motor de demostración: genera un partido sintético determinista.

No analiza el vídeo. Sirve para ejecutar la app y los tests sin GPU ni modelos;
el resultado se marca con `simulated=True` y la app lo indica en pantalla.
"""
from __future__ import annotations

import math
import random

from .base import PITCH_LENGTH, PITCH_WIDTH, Frame, ProgressFn, Tracks

DURATION_S = 30
SAMPLE_FPS = 5

# Alineación 4-4-2 (fracciones del campo propio, atacando de izquierda a derecha).
_FORMATION = [(0.04, 0.5)] + [(0.22, y) for y in (0.12, 0.38, 0.62, 0.88)] \
    + [(0.42, y) for y in (0.12, 0.38, 0.62, 0.88)] + [(0.62, 0.35), (0.62, 0.65)]


class DemoEngine:
    name = "demo"

    def run(self, video_path: str, progress: ProgressFn) -> Tracks:
        rng = random.Random(7)
        phases = [(rng.uniform(0, 6.28), rng.uniform(0, 6.28), rng.uniform(0.15, 0.45)) for _ in range(22)]
        frames: list[Frame] = []
        n = DURATION_S * SAMPLE_FPS
        for i in range(n):
            t = i / SAMPLE_FPS
            players = []
            for pid in range(22):
                team = 0 if pid < 11 else 1
                fx, fy = _FORMATION[pid % 11]
                if team == 1:  # el visitante ocupa la mitad contraria, espejado
                    fx, fy = 1 - fx, 1 - fy
                pa, pb, speed = phases[pid]
                x = fx * PITCH_LENGTH + 9 * math.sin(speed * t + pa)
                y = fy * PITCH_WIDTH + 6 * math.cos(speed * 1.3 * t + pb)
                players.append((pid, team, _clamp(x, 0, PITCH_LENGTH), _clamp(y, 0, PITCH_WIDTH)))
            # El balón cambia de poseedor cada 3 s y viaja suavemente hacia él.
            holder = players[(int(t // 3) * 5) % 22]
            ball = (holder[2], holder[3])
            frames.append(Frame(t=t, players=players, ball=ball))
            progress((i + 1) / n)
        return Tracks(fps=SAMPLE_FPS, frames=frames, engine=self.name, simulated=True)


def _clamp(v: float, lo: float, hi: float) -> float:
    return max(lo, min(hi, v))
