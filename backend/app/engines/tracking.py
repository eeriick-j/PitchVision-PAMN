"""Seguimiento multi-objeto sobre posiciones en metros (sin dependencias de visión).

Asociación voraz por distancia con predicción de velocidad constante. Está separado de
los detectores para poder probarlo con datos sintéticos y reutilizarlo con cualquier
detector (movimiento, YOLO…).
"""
from __future__ import annotations

import math
from dataclasses import dataclass, field

MAX_SPEED_MS = 9.0   # un jugador no supera ~36 km/h; margen sobre el pico real
GATE_MARGIN_M = 1.0  # tolerancia fija para el ruido de detección


@dataclass
class Observation:
    t: float
    x: float
    y: float
    color: tuple[float, float, float]


@dataclass
class Track:
    id: int
    obs: list[Observation] = field(default_factory=list)
    vx: float = 0.0
    vy: float = 0.0
    misses: int = 0

    @property
    def last(self) -> Observation:
        return self.obs[-1]

    def predict(self, t: float) -> tuple[float, float]:
        dt = t - self.last.t
        return self.last.x + self.vx * dt, self.last.y + self.vy * dt

    @property
    def duration(self) -> float:
        return self.obs[-1].t - self.obs[0].t


class Tracker:
    def __init__(self, max_gap_s: float = 2.0, min_hits: int = 3) -> None:
        self.max_gap_s = max_gap_s
        self.min_hits = min_hits
        self._active: list[Track] = []
        self._done: list[Track] = []
        self._next_id = 1

    def update(self, t: float, detections: list[tuple[float, float, tuple[float, float, float]]]) -> None:
        """Asocia las detecciones (x, y, color) del instante `t` con los tracks vivos."""
        pairs = []
        for ti, tr in enumerate(self._active):
            px, py = tr.predict(t)
            gate = MAX_SPEED_MS * max(t - tr.last.t, 1e-3) + GATE_MARGIN_M
            for di, (x, y, _) in enumerate(detections):
                d = math.hypot(x - px, y - py)
                if d <= gate:
                    pairs.append((d, ti, di))
        pairs.sort()
        used_t: set[int] = set()
        used_d: set[int] = set()
        for _, ti, di in pairs:
            if ti in used_t or di in used_d:
                continue
            used_t.add(ti)
            used_d.add(di)
            tr = self._active[ti]
            x, y, color = detections[di]
            dt = t - tr.last.t
            if dt > 0:  # velocidad suavizada: absorbe el temblor de las cajas
                tr.vx = 0.5 * tr.vx + 0.5 * (x - tr.last.x) / dt
                tr.vy = 0.5 * tr.vy + 0.5 * (y - tr.last.y) / dt
            tr.obs.append(Observation(t, x, y, color))
            tr.misses = 0

        for di, (x, y, color) in enumerate(detections):
            if di not in used_d:
                self._active.append(Track(self._next_id, [Observation(t, x, y, color)]))
                self._next_id += 1

        alive = []
        for ti, tr in enumerate(self._active):
            if ti not in used_t and tr.last.t != t:
                tr.misses += 1
            if t - tr.last.t > self.max_gap_s:
                self._done.append(tr)
            else:
                alive.append(tr)
        self._active = alive

    def tracks(self, min_duration_s: float = 0.0) -> list[Track]:
        """Tracks confirmados (≥ min_hits observaciones y duración mínima), por id."""
        everything = self._done + self._active
        return sorted((tr for tr in everything
                       if len(tr.obs) >= self.min_hits and tr.duration >= min_duration_s),
                      key=lambda tr: tr.id)
