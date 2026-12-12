"""Motores de análisis. Cada motor convierte un vídeo en `Tracks` (posiciones en metros)."""
from __future__ import annotations

from .base import Engine, Tracks

ENGINE_NAMES = ("demo", "gamestate", "topview")


def get_engine(name: str) -> Engine:
    # Importación perezosa: los motores reales arrastran dependencias pesadas.
    if name == "demo":
        from .demo import DemoEngine
        return DemoEngine()
    if name == "gamestate":
        from .gamestate import GameStateEngine
        return GameStateEngine()
    if name == "topview":
        from .topview import TopViewEngine
        return TopViewEngine()
    raise ValueError(f"Motor desconocido: {name}")


__all__ = ["Engine", "Tracks", "ENGINE_NAMES", "get_engine"]
