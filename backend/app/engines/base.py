"""Contrato común de los motores.

Sistema de coordenadas del minimapa: metros, origen en la esquina superior
izquierda del campo, x a lo largo (0..105) e y a lo ancho (0..68).
"""
from __future__ import annotations

from dataclasses import dataclass, field
from typing import Callable, Optional, Protocol

PITCH_LENGTH = 105.0
PITCH_WIDTH = 68.0

# Equipos: 0 = izquierda/local, 1 = derecha/visitante. Los árbitros se descartan.
ProgressFn = Callable[[float], None]


@dataclass
class Frame:
    t: float  # segundos desde el inicio del clip
    players: list[tuple[int, int, float, float]] = field(default_factory=list)  # (id, equipo, x, y)
    ball: Optional[tuple[float, float]] = None


@dataclass
class Tracks:
    fps: float  # frecuencia de muestreo de `frames`, no la del vídeo
    frames: list[Frame]
    engine: str
    simulated: bool = False


class EngineError(Exception):
    """Fallo controlado y explicable al usuario (dependencia ausente, vídeo ilegible…)."""


class Engine(Protocol):
    name: str

    def run(self, video_path: str, progress: ProgressFn) -> Tracks: ...
